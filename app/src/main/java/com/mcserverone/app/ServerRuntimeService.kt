package com.mcserverone.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.Handler
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.BufferedWriter
import java.io.File
import java.io.OutputStreamWriter
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

internal object ServerRuntimeState {
    var running by mutableStateOf(false)
    var starting by mutableStateOf(false)
    var status by mutableStateOf("服务器尚未启动")
    var activeInstanceId by mutableStateOf<String?>(null)
    var logs by mutableStateOf<List<String>>(emptyList())
    @Volatile var process: Process? = null
    @Volatile var input: BufferedWriter? = null

    @Synchronized fun append(line: String) {
        logs = (logs + line).takeLast(500)
    }
}

class ServerRuntimeService : Service() {
    private fun memoryToMb(value: String): Int? {
        val match = Regex("^(\\d+)([mMgG])$").matchEntire(value.trim()) ?: return null
        val amount = match.groupValues[1].toIntOrNull() ?: return null
        val multiplier = if (match.groupValues[2].equals("G", true)) 1024 else 1
        return (amount.toLong() * multiplier).takeIf { it <= Int.MAX_VALUE }?.toInt()
    }
    private val worker = Executors.newCachedThreadPool()
    private val main = Handler(Looper.getMainLooper())
    private var stopping = false
    @Volatile private var launched = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                startForeground(NOTIFICATION_ID, notification("正在准备 Minecraft 服务器"))
                val java = intent.getStringExtra(EXTRA_JAVA)?.let(::File)
                val runtime = intent.getStringExtra(EXTRA_RUNTIME)?.let(::File)
                val working = intent.getStringExtra(EXTRA_WORKING)?.let(::File)
                val jar = intent.getStringExtra(EXTRA_JAR)
                val instanceId = intent.getStringExtra(EXTRA_INSTANCE_ID)
                val xms = intent.getStringExtra(EXTRA_XMS) ?: "512M"
                val xmx = intent.getStringExtra(EXTRA_XMX) ?: "1G"
                val jvmArgs = intent.getStringExtra(EXTRA_JVM_ARGS).orEmpty()
                val serverArgs = intent.getStringExtra(EXTRA_SERVER_ARGS) ?: "nogui"
                if (java == null || runtime == null || working == null || jar.isNullOrBlank()) {
                    updateStatus("启动参数不完整")
                    stopSelf(startId)
                } else {
                    ServerRuntimeState.activeInstanceId = instanceId
                    worker.execute { launch(java, runtime, working, jar, xms, xmx, jvmArgs, serverArgs) }
                }
            }
            ACTION_INPUT -> {
                val command = intent.getStringExtra(EXTRA_COMMAND)
                if (!command.isNullOrBlank()) worker.execute { writeCommand(command) }
            }
            ACTION_STOP -> worker.execute { stopServer() }
        }
        return START_NOT_STICKY
    }

    private fun launch(
        java: File,
        runtime: File,
        working: File,
        jarName: String,
        xms: String,
        xmx: String,
        jvmArgsText: String,
        serverArgsText: String
    ) {
        if (launched || ServerRuntimeState.process?.isAlive == true) return
        launched = true
        if (!java.isFile || !java.canExecute()) {
            updateStatus("Java 启动文件不存在或不可执行：${java.absolutePath}")
            stopSelf()
            return
        }
        if (!working.isDirectory) {
            updateStatus("服务器工作目录不存在：${working.absolutePath}")
            stopSelf()
            return
        }
        val jar = File(working, jarName)
        if (!jar.isFile) {
            updateStatus("找不到服务端 JAR：${jar.absolutePath}")
            stopSelf()
            return
        }
        val temp = File(filesDir, "server-runtime/tmp").apply { mkdirs() }
        val home = File(filesDir, "server-runtime/home").apply { mkdirs() }
        if (!temp.isDirectory || !home.isDirectory) {
            updateStatus("无法创建 JVM 临时目录或用户目录")
            stopSelf()
            return
        }

        val xmsMb = memoryToMb(xms)
        val xmxMb = memoryToMb(xmx)
        if (xmsMb == null || xmxMb == null || xmsMb > xmxMb || xmsMb < 128 || xmxMb > 16384) {
            updateStatus("内存参数无效：请使用 128M–16G，且 Xms 不得大于 Xmx")
            launched = false
            stopSelf()
            return
        }
        val jvmArgs = jvmArgsText.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        val blockedJvmArgs = listOf("-jar", "-cp", "-classpath", "-javaagent", "-agentlib", "-agentpath", "-xbootclasspath")
        if (jvmArgs.any { arg -> blockedJvmArgs.any { arg.startsWith(it, ignoreCase = true) } }) {
            updateStatus("自定义 JVM 参数包含受保护或高风险参数，已取消启动")
            launched = false
            stopSelf()
            return
        }
        val serverArgs = serverArgsText.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (serverArgs.any { it.length > 512 } || jvmArgs.any { it.length > 512 }) {
            updateStatus("启动参数单项过长（最多 512 个字符）")
            launched = false
            stopSelf()
            return
        }

        updateStatus("正在启动 Java 运行环境…", starting = true)
        try {
            val command = buildList {
                add(java.absolutePath)
                add("-Xms$xms")
                add("-Xmx$xmx")
                addAll(jvmArgs)
                add("-Djava.io.tmpdir=${temp.absolutePath}")
                add("-Duser.home=${home.absolutePath}")
                add("-Djava.awt.headless=true")
                add("-jar")
                add(jar.absolutePath)
                addAll(serverArgs)
            }
            val builder = ProcessBuilder(command)
                .directory(working)
                .redirectErrorStream(true)
            builder.environment().apply {
                put("JAVA_HOME", runtime.absolutePath)
                put("HOME", home.absolutePath)
                put("TMPDIR", temp.absolutePath)
                val libraryPath = runtime.walkTopDown()
                    .filter { directory ->
                        directory.isDirectory && directory.listFiles()?.any { file ->
                            file.isFile && file.name.endsWith(".so")
                        } == true
                    }
                    .map { it.absolutePath }
                    .distinct()
                    .joinToString(File.pathSeparator)
                put("LD_LIBRARY_PATH", libraryPath + (get("LD_LIBRARY_PATH")?.let { File.pathSeparator + it } ?: ""))
            }
            val child = builder.start()
            ServerRuntimeState.process = child
            ServerRuntimeState.input = BufferedWriter(OutputStreamWriter(child.outputStream, Charsets.UTF_8))
            main.post {
                ServerRuntimeState.running = true
                ServerRuntimeState.starting = false
                ServerRuntimeState.status = "服务器进程已启动"
                ServerRuntimeState.append("[MC Server One] Java 进程已启动")
            }
            updateNotification("Minecraft 服务器正在运行")
            child.inputStream.bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.forEach { line -> main.post { ServerRuntimeState.append(line) } }
            }
            val exitCode = child.waitFor()
            launched = false
            ServerRuntimeState.process = null
            ServerRuntimeState.input = null
            main.post {
                ServerRuntimeState.running = false
                ServerRuntimeState.starting = false
                ServerRuntimeState.status = if (stopping) "服务器已停止" else "服务器进程已退出（代码 $exitCode）"
                ServerRuntimeState.append("[MC Server One] 进程退出，代码：$exitCode")
            }
        } catch (error: Exception) {
            updateStatus("启动失败：${error.message ?: error.javaClass.simpleName}")
            main.post { ServerRuntimeState.append("[启动错误] ${error.stackTraceToString()}") }
        } finally {
            ServerRuntimeState.process = null
            ServerRuntimeState.input = null
            main.post {
                ServerRuntimeState.running = false
                ServerRuntimeState.starting = false
                ServerRuntimeState.activeInstanceId = null
            }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun writeCommand(command: String) {
        try {
            synchronized(ServerRuntimeState) {
                ServerRuntimeState.input?.apply {
                    write(command)
                    newLine()
                    flush()
                } ?: throw IllegalStateException("服务器控制台输入流尚未就绪")
            }
        } catch (error: Exception) {
            main.post { ServerRuntimeState.append("[命令发送失败] ${error.message}") }
        }
    }

    private fun stopServer() {
        val child = ServerRuntimeState.process
        if (child == null || !child.isAlive) {
            updateStatus("服务器当前未运行")
            stopSelf()
            return
        }
        stopping = true
        updateStatus("正在发送 stop 指令…")
        writeCommand("stop")
        try {
            if (!child.waitFor(20, TimeUnit.SECONDS)) {
                updateStatus("服务器未及时响应，正在结束进程…")
                child.destroy()
                if (!child.waitFor(5, TimeUnit.SECONDS)) child.destroyForcibly()
            }
        } catch (error: InterruptedException) {
            Thread.currentThread().interrupt()
            child.destroy()
        }
    }

    private fun updateStatus(value: String, starting: Boolean = false) {
        main.post {
            ServerRuntimeState.status = value
            ServerRuntimeState.starting = starting
            if (!starting) ServerRuntimeState.running = false
            ServerRuntimeState.append("[MC Server One] $value")
        }
    }

    private fun notification(text: String): Notification {
        val channelId = "mc_server_runtime"
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(channelId, "Minecraft 服务器", NotificationManager.IMPORTANCE_LOW)
            )
        }
        return NotificationCompat.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle("MC Server One")
            .setContentText(text)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(text: String) {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(text))
    }

    override fun onDestroy() {
        if (ServerRuntimeState.process?.isAlive == true) ServerRuntimeState.process?.destroy()
        worker.shutdownNow()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.mcserverone.action.START_SERVER"
        const val ACTION_STOP = "com.mcserverone.action.STOP_SERVER"
        const val ACTION_INPUT = "com.mcserverone.action.SERVER_INPUT"
        const val EXTRA_JAVA = "java"
        const val EXTRA_RUNTIME = "runtime"
        const val EXTRA_WORKING = "working"
        const val EXTRA_JAR = "jar"
        const val EXTRA_COMMAND = "command"
        const val EXTRA_INSTANCE_ID = "instance_id"
        const val EXTRA_XMS = "xms"
        const val EXTRA_XMX = "xmx"
        const val EXTRA_JVM_ARGS = "jvm_args"
        const val EXTRA_SERVER_ARGS = "server_args"
        private const val NOTIFICATION_ID = 4101
    }
}
