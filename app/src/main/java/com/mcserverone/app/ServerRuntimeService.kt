package com.mcserverone.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import java.io.File
import java.util.concurrent.TimeUnit

internal object ServerRuntimeState {
    @Volatile var running = androidx.compose.runtime.mutableStateOf(false)
    @Volatile var starting = androidx.compose.runtime.mutableStateOf(false)
    @Volatile var stopping = androidx.compose.runtime.mutableStateOf(false)
    @Volatile var status = androidx.compose.runtime.mutableStateOf("服务器尚未启动")
    @Volatile var logs = androidx.compose.runtime.mutableStateOf<List<String>>(emptyList())

    fun append(line: String) {
        val current = logs.value
        logs.value = (current + line).takeLast(500)
    }
}

class ServerRuntimeService : Service() {
    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile private var serverProcess: Process? = null
    @Volatile private var serverInput: java.io.BufferedWriter? = null
    @Volatile private var stopRequested = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                startForeground(NOTIFICATION_ID, notification("正在准备 Minecraft 服务端"))
                if (ServerRuntimeState.running.value || ServerRuntimeState.starting.value) return START_NOT_STICKY
                ServerRuntimeState.starting.value = true
                ServerRuntimeState.stopping.value = false
                ServerRuntimeState.logs.value = emptyList()
                ServerRuntimeState.status.value = "正在启动服务器…"
                val directory = intent.getStringExtra(EXTRA_DIRECTORY).orEmpty()
                val jar = intent.getStringExtra(EXTRA_JAR).orEmpty()
                Thread({ launchServer(File(directory), File(jar)) }, "mcso-server-launch").start()
            }
            ACTION_INPUT -> {
                val command = intent.getStringExtra(EXTRA_COMMAND).orEmpty()
                if (command.isNotBlank()) writeCommand(command)
            }
            ACTION_STOP -> stopServer()
        }
        return START_NOT_STICKY
    }

    private fun launchServer(directory: File, jar: File) {
        try {
            val process = startEmbeddedServerProcess(this, directory, jar)
            serverProcess = process
            serverInput = process.outputStream.bufferedWriter(Charsets.UTF_8)
            mainHandler.post {
                ServerRuntimeState.starting.value = false
                ServerRuntimeState.running.value = true
                ServerRuntimeState.status.value = "服务器进程已启动"
                updateNotification("Minecraft 服务端正在运行")
            }
            Thread({ drain(process.inputStream, "INFO") }, "mcso-server-stdout").start()
            Thread({ drain(process.errorStream, "ERROR") }, "mcso-server-stderr").start()
            val exitCode = process.waitFor()
            mainHandler.post {
                ServerRuntimeState.running.value = false
                ServerRuntimeState.starting.value = false
                ServerRuntimeState.stopping.value = false
                ServerRuntimeState.status.value = "服务器已退出（代码 $exitCode）"
                ServerRuntimeState.append("进程已退出，代码：$exitCode")
                serverProcess = null
                serverInput = null
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        } catch (error: Exception) {
            mainHandler.post {
                ServerRuntimeState.running.value = false
                ServerRuntimeState.starting.value = false
                ServerRuntimeState.stopping.value = false
                ServerRuntimeState.status.value = "启动失败：${error.message ?: "未知错误"}"
                ServerRuntimeState.append("启动失败：${error.message ?: "未知错误"}")
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private fun drain(stream: java.io.InputStream, level: String) {
        try {
            stream.bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.forEach { line ->
                    mainHandler.post { ServerRuntimeState.append("[$level] $line") }
                }
            }
        } catch (error: Exception) {
            mainHandler.post { ServerRuntimeState.append("[$level] 日志读取失败：${error.message}") }
        }
    }

    private fun writeCommand(command: String) {
        try {
            serverInput?.apply {
                write(command)
                newLine()
                flush()
            } ?: mainHandler.post { ServerRuntimeState.append("服务器输入通道尚未就绪") }
        } catch (error: Exception) {
            mainHandler.post { ServerRuntimeState.append("指令发送失败：${error.message}") }
        }
    }

    private fun stopServer() {
        val process = serverProcess
        if (process == null) {
            stopSelf()
            return
        }
        if (ServerRuntimeState.stopping.value) return
        ServerRuntimeState.stopping.value = true
        ServerRuntimeState.status.value = "正在请求服务器正常停止…"
        Thread({
            writeCommand("stop")
            val stopped = try { process.waitFor(30, TimeUnit.SECONDS) } catch (_: InterruptedException) { false }
            if (!stopped && process.isAlive) {
                mainHandler.post { ServerRuntimeState.append("服务器未在 30 秒内退出，正在强制结束进程") }
                process.destroy()
                if (!process.waitFor(3, TimeUnit.SECONDS)) process.destroyForcibly()
            }
        }, "mcso-server-stop").start()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Minecraft 服务器", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    private fun notification(text: String): Notification {
        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle("MC Server One")
            .setContentText(text)
            .setContentIntent(openApp)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun updateNotification(text: String) {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(text))
    }

    companion object {
        const val ACTION_START = "com.mcserverone.app.action.START_SERVER"
        const val ACTION_INPUT = "com.mcserverone.app.action.SERVER_INPUT"
        const val ACTION_STOP = "com.mcserverone.app.action.STOP_SERVER"
        const val EXTRA_DIRECTORY = "server_directory"
        const val EXTRA_JAR = "server_jar"
        const val EXTRA_COMMAND = "server_command"
        private const val CHANNEL_ID = "mcserverone_server"
        private const val NOTIFICATION_ID = 2101
    }
}
