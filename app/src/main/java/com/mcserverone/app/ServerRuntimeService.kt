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
import android.os.PowerManager
import android.net.wifi.WifiManager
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
    var stopping by mutableStateOf(false)
    /** True once the server printed its "Done ... For help, type "help"" line, i.e. it accepts players. */
    var ready by mutableStateOf(false)
    val isStarting: Boolean get() = starting || (running && !ready)
    val isOnline: Boolean get() = running && ready
    // 状态保存为资源 ID + 参数（而不是已翻译的文字），切换语言后会自动显示新语言。
    private var statusId by mutableStateOf(R.string.server_runtime_service_001)
    private var statusArgs by mutableStateOf<List<Any?>>(emptyList())
    private var statusRaw by mutableStateOf<String?>(null)
    var status: String
        get() = statusRaw ?: tr(statusId, *statusArgs.toTypedArray())
        set(value) { statusRaw = value }
    fun setStatus(id: Int, vararg args: Any?) { statusId = id; statusArgs = args.toList(); statusRaw = null }
    var activeInstanceId by mutableStateOf<String?>(null)
    /** Instance that owns the most recent status, retained after the process exits. */
    var statusInstanceId by mutableStateOf<String?>(null)
    /** Instance that owns the currently displayed console buffer. */
    var logsInstanceId by mutableStateOf<String?>(null)
    var logs by mutableStateOf<List<String>>(emptyList())
    /** Live figures of the Java process, sampled every 2 s while it runs. */
    var startedAtMs by mutableStateOf(0L)
    var cpuPercent by mutableStateOf(0f)
    var rssMb by mutableStateOf(0)
    /** Online players as tracked from join/leave log lines and calibrated by periodic `list` replies. */
    var players by mutableStateOf<List<String>>(emptyList())
    /** Max players from the last `list` reply, or -1 while unknown. */
    var maxPlayers by mutableStateOf(-1)
    /** True from the moment Force Close is accepted until the Java process is confirmed gone. */
    var killing by mutableStateOf(false)
    @Volatile var process: Process? = null
    @Volatile var input: BufferedWriter? = null

    private const val MAX_LOG_LINES = 500
    private const val LOG_FLUSH_DELAY_MS = 120L
    private val buffer = ArrayDeque<String>()
    private val handler = Handler(Looper.getMainLooper())
    private var flushScheduled = false
    private val flushRunnable = Runnable {
        synchronized(this@ServerRuntimeState) {
            flushScheduled = false
            logs = buffer.toList()
        }
    }

    /** Adds a line to a ring buffer and publishes it to the UI at most every ~120 ms. */
    @Synchronized fun append(line: String) {
        buffer.addLast(line)
        while (buffer.size > MAX_LOG_LINES) buffer.removeFirst()
        if (!flushScheduled) {
            flushScheduled = true
            handler.postDelayed(flushRunnable, LOG_FLUSH_DELAY_MS)
        }
    }

    @Synchronized fun beginSession(instanceId: String?) {
        players = emptyList()
        maxPlayers = -1
        killing = false
        buffer.clear()
        logs = emptyList()
        logsInstanceId = instanceId
        statusInstanceId = instanceId
        stopping = false
        setStatus(R.string.server_runtime_service_002)
    }

    /** Marks a start as requested the moment the user taps Start, so the UI never shows a gap before the service reacts. */
    fun markStartRequested(instanceId: String?) {
        activeInstanceId = instanceId
        statusInstanceId = instanceId
        ready = false
        stopping = false
        starting = true
    }

    /** Drops every transient flag. Used when nothing is running but the UI could still be showing a stale state. */
    fun resetToIdle(statusText: String) {
        if (process?.isAlive != true) {
            process = null
            input = null
        }
        running = false
        starting = false
        ready = false
        stopping = false
        killing = false
        activeInstanceId = null
        status = statusText
    }

    @Synchronized fun clearLogs() {
        buffer.clear()
        logs = emptyList()
    }

    @Synchronized fun clearInstanceState(instanceId: String) {
        if (statusInstanceId == instanceId) {
            statusInstanceId = null
            setStatus(R.string.server_runtime_service_001)
        }
        if (logsInstanceId == instanceId) {
            buffer.clear()
            logs = emptyList()
            logsInstanceId = null
        }
    }
}

class ServerRuntimeService : Service() {
    /** The server this run belongs to; the global active id may already point at the next server when this one ends. */
    @Volatile private var runInstanceId: String? = null
    /** Vanilla/Fabric/Forge/Paper finish startup with: Done (x.xs)! For help, type "help" */
    private fun isServerReadyLine(line: String): Boolean = line.contains("For help, type \"help\"")

    private fun memoryToMb(value: String): Int? = parseMemoryMb(value)

    private fun pidOf(child: Process): Int? = try {
        (Process::class.java.getMethod("pid").invoke(child) as Long).toInt()
    } catch (_: Exception) {
        try {
            child.javaClass.getDeclaredField("pid").let { it.isAccessible = true; it.getInt(child) }
        } catch (_: Exception) { null }
    }

    /** Reads CPU time and resident memory of the server process from /proc; this app owns the process, so it is readable. */
    private fun startStatsSampler(child: Process) {
        val pid = pidOf(child) ?: return
        worker.execute {
            val ticksPerSecond = try { android.system.Os.sysconf(android.system.OsConstants._SC_CLK_TCK).toDouble() } catch (_: Exception) { 100.0 }
            val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
            var lastTicks = -1L
            var lastAt = 0L
            var statTick = 0
            while (child.isAlive) {
                try {
                    val stat = File("/proc/$pid/stat").readText()
                    val fields = stat.substring(stat.lastIndexOf(')') + 2).split(' ')
                    val ticks = fields[11].toLong() + fields[12].toLong()
                    val now = System.nanoTime()
                    var cpu = ServerRuntimeState.cpuPercent
                    if (lastTicks >= 0 && now > lastAt) {
                        val cpuSeconds = (ticks - lastTicks) / ticksPerSecond
                        val wallSeconds = (now - lastAt) / 1_000_000_000.0
                        cpu = ((cpuSeconds / wallSeconds) * 100.0 / cores).toFloat().coerceIn(0f, 100f)
                    }
                    lastTicks = ticks
                    lastAt = now
                    val rssKb = File("/proc/$pid/status").useLines { lines ->
                        lines.firstOrNull { it.startsWith("VmRSS:") }?.filter { it.isDigit() }?.toLongOrNull() ?: 0L
                    }
                    main.post {
                        ServerRuntimeState.cpuPercent = cpu
                        ServerRuntimeState.rssMb = (rssKb / 1024).toInt()
                    }
                    // Refresh the ongoing notification's numbers every few seconds (the system rate-limits updates).
                    if (++statTick % 3 == 0 && notificationStatus.isNotEmpty() && !stopping) main.post { updateNotification(notificationStatus) }
                } catch (_: Exception) {
                    // The process may be gone or /proc may be restricted; keep the last values.
                }
                try { Thread.sleep(2000) } catch (_: InterruptedException) { break }
            }
            main.post {
                ServerRuntimeState.cpuPercent = 0f
                ServerRuntimeState.rssMb = 0
                ServerRuntimeState.startedAtMs = 0L
            }
        }
    }
    // The server process blocks its worker for as long as it runs, so console input and stop commands
    // use their own single thread. That also keeps commands in the order they were sent.
    private val worker = Executors.newCachedThreadPool()
    private val commandWorker = Executors.newSingleThreadExecutor()
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private val main = Handler(Looper.getMainLooper())
    private var stopping = false
    @Volatile private var launched = false
    @Volatile private var forceStopRequested = false
    @Volatile private var launchTaskActive = false
    /** Replies to our own periodic `list` are hidden from the console until this time (uptime millis). */
    @Volatile private var hideListReplyUntil = 0L
    private var expectLegacyNames = false

    private val listReply = Regex("""There are (\d+)(?: of a max of |/)(\d+) players online:?\s*(.*)$""")

    // CraftBukkit-based cores (CatServer) colour console lines with ANSI escapes and legacy section-sign codes.
    private val ansiCodes = Regex("""\u001B\[[0-9;?]*[ -/]*[@-~]|\u00A7.""")
    private val loggedIn = Regex("""^(\S+?)\[/[^\]]*\] logged in with entity id""")
    private val lostConnection = Regex("""^(\S+) lost connection:""")

    /** `max-players` from server.properties; vanilla's default of 20 when the file or key is missing. */
    private fun readMaxPlayers(dir: File): Int = runCatching {
        val file = File(dir, "server.properties")
        if (!file.isFile) return@runCatching 20
        val props = java.util.Properties()
        file.inputStream().use { props.load(it) }
        props.getProperty("max-players")?.trim()?.toIntOrNull()?.takeIf { it > 0 } ?: 20
    }.getOrDefault(20)

    private fun logBody(line: String): String = ansiCodes.replace(line, "").substringAfter("]: ", ansiCodes.replace(line, "")).trim()

    /** Updates the player state from one console line. Returns true when the line is our own `list` reply and must be hidden. */
    private fun handlePlayerLine(line: String): Boolean {
        val body = logBody(line)
        if (expectLegacyNames) {
            expectLegacyNames = false
            val hide = android.os.SystemClock.uptimeMillis() < hideListReplyUntil
            val names = body.split(',').map { it.trim() }.filter { it.isNotEmpty() && !it.contains(' ') }
            if (names.isNotEmpty()) main.post { ServerRuntimeState.players = names.sorted() }
            return hide
        }
        if (body.startsWith("<")) return false // chat message, not a server event
        val reply = listReply.find(body)
        if (reply != null) {
            val count = reply.groupValues[1].toInt()
            val max = reply.groupValues[2].toInt()
            val names = reply.groupValues[3].split(',').map { it.trim() }.filter { it.isNotEmpty() }
            val hide = android.os.SystemClock.uptimeMillis() < hideListReplyUntil
            if (count > 0 && names.isEmpty()) expectLegacyNames = true // 1.12 and older print names on the next line
            main.post {
                ServerRuntimeState.maxPlayers = max
                if (count == 0) ServerRuntimeState.players = emptyList()
                else if (names.isNotEmpty()) ServerRuntimeState.players = names.sorted()
            }
            return hide
        }
        loggedIn.find(body)?.let { match ->
            val name = match.groupValues[1]
            main.post { if (name !in ServerRuntimeState.players) ServerRuntimeState.players = (ServerRuntimeState.players + name).sorted() }
            return false
        }
        lostConnection.find(body)?.let { match ->
            val name = match.groupValues[1]
            main.post { ServerRuntimeState.players = ServerRuntimeState.players - name }
            return false
        }
        when {
            body.endsWith(" joined the game") -> {
                val name = body.removeSuffix(" joined the game").substringAfterLast(' ')
                if (name.isNotEmpty()) main.post {
                    if (name !in ServerRuntimeState.players) ServerRuntimeState.players = (ServerRuntimeState.players + name).sorted()
                }
            }
            body.endsWith(" left the game") -> {
                val name = body.removeSuffix(" left the game").substringAfterLast(' ')
                if (name.isNotEmpty()) main.post { ServerRuntimeState.players = ServerRuntimeState.players - name }
            }
        }
        return false
    }

    /** Asks for `list` once the server is ready and then every minute, to correct drift in the join/leave tracking. */
    private fun startPlayerPoll(child: Process) {
        worker.execute {
            try {
                Thread.sleep(300) // the server just printed "Done", it already accepts commands
                while (child.isAlive && ServerRuntimeState.process === child) {
                    if (ServerRuntimeState.ready && !stopping && !forceStopRequested) {
                        hideListReplyUntil = android.os.SystemClock.uptimeMillis() + 3000
                        writeCommand("list")
                    }
                    var waited = 0
                    while (waited < 60 && child.isAlive) { Thread.sleep(1000); waited++ }
                }
            } catch (_: InterruptedException) { }
        }
    }

    /** Periodic backup while the server is online. Settings are re-read each tick so changes apply without a restart. */
    private fun startAutoBackupTimer(child: Process, working: File, instanceId: String?) {
        if (instanceId == null) return
        val prefs = getSharedPreferences("download_settings", MODE_PRIVATE)
        worker.execute {
            try {
                var lastInterval = -1
                var next = Long.MAX_VALUE
                while (child.isAlive && ServerRuntimeState.process === child && !stopping && !forceStopRequested) {
                    Thread.sleep(1000)
                    val cfg = autoBackupSettings(prefs, instanceId)
                    val interval = if (cfg.enabled) cfg.intervalMinutes else 0
                    if (interval != lastInterval) {
                        lastInterval = interval
                        next = if (interval > 0) android.os.SystemClock.uptimeMillis() + interval * 60_000L else Long.MAX_VALUE
                    }
                    if (interval <= 0 || android.os.SystemClock.uptimeMillis() < next) continue
                    next = android.os.SystemClock.uptimeMillis() + interval * 60_000L
                    ServerRuntimeState.append(tr(R.string.server_runtime_service_003))
                    writeCommand("save-off")
                    writeCommand("save-all flush")
                    Thread.sleep(5000)
                    try {
                        val name = runAutoBackup(working, cfg.keep, { _, _ -> }, { stopping || forceStopRequested || !child.isAlive })
                        ServerRuntimeState.append(when (name) { null -> tr(R.string.server_runtime_service_004); SKIPPED_UNCHANGED -> tr(R.string.server_runtime_service_005); else -> tr(R.string.server_runtime_service_006, name) })
                    } catch (error: Exception) {
                        ServerRuntimeState.append(tr(R.string.server_runtime_service_007, error.message ?: error.javaClass.simpleName))
                    } finally {
                        if (child.isAlive) writeCommand("save-on")
                    }
                }
            } catch (_: InterruptedException) { }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                startForeground(NOTIFICATION_ID, notification(tr(R.string.server_runtime_service_008)))
                getSystemService(NotificationManager::class.java).cancel(ALERT_NOTIFICATION_ID)
                val java = intent.getStringExtra(EXTRA_JAVA)?.let(::File)
                val runtime = intent.getStringExtra(EXTRA_RUNTIME)?.let(::File)
                val working = intent.getStringExtra(EXTRA_WORKING)?.let(::File)
                val jar = intent.getStringExtra(EXTRA_JAR)
                val instanceId = intent.getStringExtra(EXTRA_INSTANCE_ID)
                if (launchTaskActive || launched || ServerRuntimeState.process?.isAlive == true) {
                    ServerRuntimeState.append(tr(R.string.server_runtime_service_009))
                } else if (java == null || runtime == null || working == null || jar.isNullOrBlank()) {
                    updateStatus(R.string.server_runtime_service_010)
                    stopSelf(startId)
                } else {
                    launchTaskActive = true
                    forceStopRequested = false
                    stopping = false
                    ServerRuntimeState.beginSession(instanceId)
                    // Known before the server even starts, so the console never shows "0/?" (the `list` reply later corrects it).
                    ServerRuntimeState.maxPlayers = readMaxPlayers(working)
                    ServerRuntimeState.activeInstanceId = instanceId
                    ServerRuntimeState.statusInstanceId = instanceId
                    ServerRuntimeState.starting = true
                    ServerRuntimeState.ready = false
                    val xms = intent.getStringExtra(EXTRA_XMS) ?: "1024M"
                    val xmx = intent.getStringExtra(EXTRA_XMX) ?: "2048M"
                    val jvmArgs = intent.getStringExtra(EXTRA_JVM_ARGS).orEmpty()
                    val serverArgs = intent.getStringExtra(EXTRA_SERVER_ARGS) ?: "nogui"
                    worker.execute { launch(java, runtime, working, jar, xms, xmx, jvmArgs, serverArgs, startId) }
                }
            }
            ACTION_INPUT -> {
                val command = intent.getStringExtra(EXTRA_COMMAND)
                if (!command.isNullOrBlank()) commandWorker.execute { writeCommand(command) }
            }
            ACTION_STOP -> commandWorker.execute { stopServer() }
            // Always honoured, even when the service believes it is idle, so a stale "starting" state can be cleared.
            ACTION_KILL -> {
                // Order matters: raise the flag first, then look for the process. launch() publishes the process
                // first and then looks at the flag, so at least one side always sees the other.
                forceStopRequested = true
                val child = ServerRuntimeState.process
                if (launchTaskActive || child?.isAlive == true) {
                    stopping = true
                    ServerRuntimeState.stopping = true
                    if (!ServerRuntimeState.killing) {
                        ServerRuntimeState.killing = true
                        ServerRuntimeState.setStatus(R.string.server_runtime_service_011)
                        ServerRuntimeState.append(tr(R.string.server_runtime_service_012))
                    }
                    if (child?.isAlive == true) {
                        worker.execute { try { child.destroyForcibly() } catch (_: Exception) { } }
                    }
                    // launch() finishes the shutdown: it waits for the real exit and then resets all state.
                } else {
                    forceStopRequested = false
                    ServerRuntimeState.resetToIdle(tr(R.string.server_runtime_service_013))
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            }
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
        serverArgsText: String,
        startId: Int
    ) {
        if (!launchTaskActive || launched || ServerRuntimeState.process?.isAlive == true) return
        launched = true
        try {
        if (forceStopRequested) return
        if (!java.isFile || !java.canExecute()) {
            updateStatus(R.string.server_runtime_service_014, java.absolutePath)
            stopSelf()
            return
        }
        if (!working.isDirectory) {
            updateStatus(R.string.server_runtime_service_015, working.absolutePath)
            stopSelf()
            return
        }
        val jar = File(working, jarName.removePrefix("@"))
        if (!jar.isFile) {
            updateStatus(R.string.server_runtime_service_016, jar.absolutePath)
            stopSelf()
            return
        }
        val backupInstance = ServerRuntimeState.activeInstanceId
        val backupPrefs = getSharedPreferences("download_settings", MODE_PRIVATE)
        // 看门狗默认禁用：用户没有手动改过时，启动前把 max-tick-time 设为 -1（手机偶发卡顿不会被误判为卡死）。
        if (backupInstance != null && !backupPrefs.getBoolean("watchdog_user_set_$backupInstance", false)) {
            runCatching {
                val props = File(working, "server.properties")
                if (props.isFile) {
                    val text = props.readText()
                    val updated = setProperty(text, "max-tick-time", "-1")
                    if (updated != text) props.writeText(updated)
                }
                val spigot = File(working, "spigot.yml")
                if (spigot.isFile) {
                    val yml = spigot.readText()
                    val updated = Regex("(?m)^(\\s*)timeout-time:\\s*\\S+").replace(yml) { "${it.groupValues[1]}timeout-time: 86400" }
                    if (updated != yml) spigot.writeText(updated)
                }
            }
        }
        val startCfg = backupInstance?.let { autoBackupSettings(backupPrefs, it) }
        if (startCfg != null && startCfg.enabled && startCfg.onStart) {
            ServerRuntimeState.append(tr(R.string.server_runtime_service_017))
            updateStatus(R.string.server_runtime_service_018, starting = true)
            try {
                val name = runAutoBackup(working, startCfg.keep, { _, _ -> }, { forceStopRequested })
                ServerRuntimeState.append(when (name) { null -> tr(R.string.server_runtime_service_004); SKIPPED_UNCHANGED -> tr(R.string.server_runtime_service_005); else -> tr(R.string.server_runtime_service_006, name) })
            } catch (error: Exception) {
                ServerRuntimeState.append(tr(R.string.server_runtime_service_019, error.message ?: error.javaClass.simpleName))
            }
            if (forceStopRequested) return
        }
        val temp = File(filesDir, "server-runtime/tmp").apply { mkdirs() }
        val home = File(filesDir, "server-runtime/home").apply { mkdirs() }
        if (!temp.isDirectory || !home.isDirectory) {
            updateStatus(R.string.server_runtime_service_020)
            stopSelf()
            return
        }

        val xmsMb = memoryToMb(xms)
        val xmxMb = memoryToMb(xmx)
        if (xmsMb == null || xmxMb == null || xmsMb > xmxMb || xmsMb < 128 || xmxMb > 16384) {
            updateStatus(R.string.server_runtime_service_021)
            launched = false
            stopSelf()
            return
        }
        val jvmArgs = jvmArgsText.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        val blockedJvmArgs = listOf("-jar", "-cp", "-classpath", "-javaagent", "-agentlib", "-agentpath", "-xbootclasspath")
        if (jvmArgs.any { arg -> blockedJvmArgs.any { arg.startsWith(it, ignoreCase = true) } }) {
            updateStatus(R.string.server_runtime_service_022)
            launched = false
            stopSelf()
            return
        }
        val serverArgs = serverArgsText.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (serverArgs.any { it.length > 512 } || jvmArgs.any { it.length > 512 }) {
            updateStatus(R.string.server_runtime_service_023)
            launched = false
            stopSelf()
            return
        }

        if (jarName.startsWith("@") && (runtime.name == "jre-8" ||
                File(runtime, "release").let { it.isFile && it.readText().contains("JAVA_VERSION=\"1.8") })) {
            ServerRuntimeState.append(tr(R.string.server_runtime_service_024, jarName))
            updateStatus(R.string.server_runtime_service_025)
            launched = false
            stopSelf()
            return
        }
        updateStatus(R.string.server_runtime_service_026, starting = true)
            acquireLocks()
            runInstanceId = ServerRuntimeState.activeInstanceId
            TunnelAuto.onServerStart(this, runInstanceId)
            // The aarch64 OpenJDK 8 interpreter crashes on Android ("Field too big for insn") when the
            // Parallel/Serial collector is used. G1 avoids that code path, so use it unless the user chose a GC.
            val isJava8 = runtime.name == "jre-8" ||
                File(runtime, "release").let { it.isFile && it.readText().contains("JAVA_VERSION=\"1.8") }
            val userChoseGc = jvmArgs.any { Regex("^-XX:[+-]Use[A-Za-z0-9]+GC$", RegexOption.IGNORE_CASE).matches(it) }
            var autoConfirmFml = false
            // Forge/NeoForge's SecureJarHandler fails ("Bad escape") when a jar path holds non-ASCII characters.
            // Give the JVM an ASCII symlink to the server folder as its working directory instead.
            val asciiLink: File? = if (jarName.startsWith("@") && working.absolutePath.any { it.code > 127 }) runCatching {
                val linksDir = File(filesDir, "server-runtime/links").apply { mkdirs() }
                val id = (runInstanceId ?: "server").filter { it.code < 128 && (it.isLetterOrDigit() || it == '-' || it == '_') }.ifEmpty { "server" }
                val link = File(linksDir, id)
                val target = working.toPath()
                val linkPath = link.toPath()
                if (java.nio.file.Files.isSymbolicLink(linkPath)) {
                    if (java.nio.file.Files.readSymbolicLink(linkPath) != target) { java.nio.file.Files.delete(linkPath); java.nio.file.Files.createSymbolicLink(linkPath, target) }
                } else {
                    link.delete()
                    java.nio.file.Files.createSymbolicLink(linkPath, target)
                }
                link
            }.onFailure { ServerRuntimeState.append("[MC Server One] ASCII link failed: " + it) }.getOrNull() else null
            val command = buildList {
                add(java.absolutePath)
                add("-Xms$xms")
                add("-Xmx$xmx")
                if (isJava8 && !userChoseGc) add("-XX:+UseG1GC")
                addAll(jvmArgs)
                add("-Djava.io.tmpdir=${temp.absolutePath}")
                add("-Duser.home=${home.absolutePath}")
                add("-Djava.awt.headless=true")
                addAll(UTF8_JVM_FLAGS)
                if (asciiLink != null) add("-Duser.dir=${asciiLink.absolutePath}")
                // Forge 1.12–1.16 在世界与模组不一致时会要求在控制台输入 /fml confirm。启动前已自动备份世界时，
                // 直接自动确认，省去手动输入（数据有备份可回滚）。
                if (!jarName.startsWith("@") && startCfg != null && startCfg.enabled && startCfg.onStart &&
                    jvmArgs.none { it.startsWith("-Dfml.queryResult") }
                ) {
                    add("-Dfml.queryResult=confirm")
                    autoConfirmFml = true
                }
                if (jarName.startsWith("@")) {
                    // Modern Forge/NeoForge: java [jvm args] @libraries/.../unix_args.txt [server args]
                    add(jarName)
                } else {
                    add("-jar")
                    add(jar.absolutePath)
                }
                addAll(serverArgs)
            }
            ServerRuntimeState.append(tr(R.string.server_runtime_service_027) + command.joinToString(" "))
            // Diagnostic for non-ASCII server folders: show which encodings this JVM really ends up with.
            if (working.absolutePath.any { it.code > 127 }) runCatching {
                val probe = ProcessBuilder(java.absolutePath, *UTF8_JVM_FLAGS, "-XshowSettings:properties", "-version").redirectErrorStream(true)
                configureJavaEnvironment(this, probe.environment(), runtime, home, temp, isJava8) { }
                val out = probe.start().inputStream.bufferedReader(Charsets.UTF_8).readText()
                val lines = out.lines().map { it.trim() }.filter { it.startsWith("sun.jnu.encoding") || it.startsWith("file.encoding") || it.startsWith("native.encoding") || it.startsWith("user.language") }
                ServerRuntimeState.append("[MC Server One] JVM encoding: " + lines.joinToString("; "))
            }
            if (autoConfirmFml) ServerRuntimeState.append(tr(R.string.fml_auto_confirm))
            // Helps diagnose "missing dependency" crashes: show exactly which mods the process will see.
            runCatching {
                val mods = File(working, "mods").listFiles()?.map { it.name }?.filter { it.endsWith(".jar") || it.endsWith(".jar.disabled") }?.sorted().orEmpty()
                if (mods.isNotEmpty()) ServerRuntimeState.append(tr(R.string.server_runtime_service_028, mods.size) + mods.joinToString(tr(R.string.server_runtime_service_029)))
            }
            if (asciiLink != null) ServerRuntimeState.append("[MC Server One] non-ASCII folder: using " + asciiLink.absolutePath)
            val builder = ProcessBuilder(command)
                .directory(working)
                .redirectErrorStream(true)
            configureJavaEnvironment(this, builder.environment(), runtime, home, temp, isJava8) { ServerRuntimeState.append(it) }
            if (forceStopRequested) return
            val child = builder.start()
            ServerRuntimeState.process = child
            if (forceStopRequested) child.destroyForcibly()
            ServerRuntimeState.input = BufferedWriter(OutputStreamWriter(child.outputStream, Charsets.UTF_8))
            main.post { ServerRuntimeState.startedAtMs = System.currentTimeMillis() }
            startStatsSampler(child)
            main.post {
                ServerRuntimeState.ready = false
                ServerRuntimeState.running = true
                ServerRuntimeState.starting = false
                ServerRuntimeState.setStatus(R.string.server_runtime_service_030)
                ServerRuntimeState.append(tr(R.string.server_runtime_service_031))
            }
            updateNotification(tr(R.string.server_runtime_service_032))
            child.inputStream.bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.forEach { line ->
                    if (!handlePlayerLine(line)) ServerRuntimeState.append(line)
                    if (!ServerRuntimeState.ready && isServerReadyLine(line)) {
                        main.post {
                            if (ServerRuntimeState.running && !ServerRuntimeState.ready) {
                                ServerRuntimeState.ready = true
                                ServerRuntimeState.setStatus(R.string.server_runtime_service_033)
                            }
                        }
                        updateNotification(tr(R.string.server_runtime_service_034))
                        // server.properties may have been generated by this very start.
                        readMaxPlayers(working).let { max -> main.post { if (ServerRuntimeState.running) ServerRuntimeState.maxPlayers = max } }
                        startPlayerPoll(child)
                        startAutoBackupTimer(child, working, backupInstance)
                    }
                }
            }
            val exitCode = child.waitFor()
            if (!stopping && !forceStopRequested && exitCode != 0) notifyServerCrashed(exitCode)
            val stopCfg = backupInstance?.let { autoBackupSettings(backupPrefs, it) }
            if (stopCfg != null && stopCfg.enabled && stopCfg.onStop && !forceStopRequested) {
                ServerRuntimeState.append(tr(R.string.server_runtime_service_035))
                try {
                    val name = runAutoBackup(working, stopCfg.keep, { _, _ -> }, { forceStopRequested })
                    ServerRuntimeState.append(when (name) { null -> tr(R.string.server_runtime_service_004); SKIPPED_UNCHANGED -> tr(R.string.server_runtime_service_005); else -> tr(R.string.server_runtime_service_006, name) })
                } catch (error: Exception) {
                    ServerRuntimeState.append(tr(R.string.server_runtime_service_007, error.message ?: error.javaClass.simpleName))
                }
            }
            main.post {
                if (ServerRuntimeState.process === child) {
                    ServerRuntimeState.running = false
                    ServerRuntimeState.ready = false
                    ServerRuntimeState.starting = false
                    ServerRuntimeState.stopping = false
                    if (stopping) ServerRuntimeState.setStatus(R.string.server_runtime_service_036) else ServerRuntimeState.setStatus(R.string.server_runtime_service_037, exitCode)
                    ServerRuntimeState.append(tr(R.string.server_runtime_service_038, exitCode))
                }
            }
        } catch (error: Exception) {
            if (forceStopRequested) {
                ServerRuntimeState.append(tr(R.string.server_runtime_service_039, error.message ?: error.javaClass.simpleName))
            } else {
                updateStatus(R.string.server_runtime_service_040, error.message ?: error.javaClass.simpleName)
                main.post { ServerRuntimeState.append(tr(R.string.server_runtime_service_041, error.stackTraceToString())) }
            }
        } finally {
            // launch() owns the Java process: whatever ended this method, do not leave it running behind the UI.
            val child = ServerRuntimeState.process
            if (child != null && child.isAlive) {
                try {
                    child.destroyForcibly()
                    // A process stuck in disk I/O on shared storage only dies once that I/O returns, which can take a while.
                    var waited = 0
                    while (child.isAlive && waited < 20) {
                        child.waitFor(1, TimeUnit.SECONDS)
                        waited++
                        if (child.isAlive && waited % 4 == 0) {
                            ServerRuntimeState.append(tr(R.string.server_runtime_service_042, waited))
                        }
                    }
                } catch (error: Exception) {
                    ServerRuntimeState.append(tr(R.string.server_runtime_service_043, error.message))
                }
            }
            val wasForced = forceStopRequested
            // Stopped from the app (stop, restart, force close) or ended by itself with exit code 0 (/stop) is normal.
            val crashed = !(stopping || forceStopRequested) && (ServerRuntimeState.process?.let { runCatching { it.exitValue() }.getOrNull() } ?: 0) != 0
            stopping = false
            TunnelAuto.onServerStop(this, crashed, runInstanceId)
            releaseLocks()
            ServerRuntimeState.process = null
            ServerRuntimeState.input = null
            launched = false
            // The task flags are cleared on the main thread together with the UI state, so a new Start can only be
            // accepted after this session's reset has been published (otherwise the reset would wipe the new session).
            main.post {
                ServerRuntimeState.running = false
                ServerRuntimeState.ready = false
                ServerRuntimeState.starting = false
                ServerRuntimeState.stopping = false
                ServerRuntimeState.players = emptyList()
                ServerRuntimeState.maxPlayers = -1
                ServerRuntimeState.killing = false
                if (wasForced) {
                    ServerRuntimeState.setStatus(R.string.server_runtime_service_013)
                    ServerRuntimeState.append(tr(R.string.server_runtime_service_044))
                }
                ServerRuntimeState.activeInstanceId = null
                launchTaskActive = false
                forceStopRequested = false
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf(startId)
            }
        }
    }

    private fun writeCommand(command: String) {
        try {
            synchronized(ServerRuntimeState) {
                ServerRuntimeState.input?.apply {
                    write(command)
                    newLine()
                    flush()
                } ?: throw IllegalStateException(tr(R.string.server_runtime_service_045))
            }
        } catch (error: Exception) {
            main.post { ServerRuntimeState.append(tr(R.string.server_runtime_service_046, error.message)) }
        }
    }

    private fun stopServer() {
        val child = ServerRuntimeState.process
        if (child == null || !child.isAlive) {
            updateStatus(R.string.server_runtime_service_047)
            stopSelf()
            return
        }
        stopping = true
        main.post {
            ServerRuntimeState.stopping = true
            ServerRuntimeState.setStatus(R.string.server_runtime_service_048)
            ServerRuntimeState.append(tr(R.string.server_runtime_service_049))
        }
        writeCommand("stop")
        try {
            if (!child.waitFor(20, TimeUnit.SECONDS)) {
                main.post {
                    ServerRuntimeState.setStatus(R.string.server_runtime_service_050)
                    ServerRuntimeState.append(tr(R.string.server_runtime_service_051))
                }
                child.destroy()
                if (!child.waitFor(5, TimeUnit.SECONDS)) child.destroyForcibly()
            }
        } catch (error: InterruptedException) {
            Thread.currentThread().interrupt()
            child.destroy()
        }
    }

    private fun updateStatus(id: Int, vararg args: Any?, starting: Boolean = false) {
        val value = tr(id, *args)
        main.post {
            ServerRuntimeState.setStatus(id, *args)
            ServerRuntimeState.starting = starting
            ServerRuntimeState.ready = false
            if (!starting) ServerRuntimeState.running = false
            ServerRuntimeState.append("[MC Server One] $value")
        }
    }

    @Volatile private var notificationStatus = ""

    private fun openAppIntent(): android.app.PendingIntent = android.app.PendingIntent.getActivity(
        this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT
    )

    /** Title line: "CPU 12% · RAM 5.2/11.7 GB · Players 2/20" (system memory, like the server page); null when the server is not running. */
    private fun statsLine(): String? {
        if (!ServerRuntimeState.running || ServerRuntimeState.startedAtMs <= 0L) return null
        val players = if (ServerRuntimeState.isOnline) "${ServerRuntimeState.players.size}/" + (ServerRuntimeState.maxPlayers.takeIf { it > 0 }?.toString() ?: "?") else "-/-"
        val ram = runCatching {
            val info = android.app.ActivityManager.MemoryInfo()
            getSystemService(android.app.ActivityManager::class.java).getMemoryInfo(info)
            val gb = 1024.0 * 1024.0 * 1024.0
            "%.1f/%.1f GB".format((info.totalMem - info.availMem) / gb, info.totalMem / gb)
        }.getOrDefault("--")
        return tr(R.string.notif_stats, "%.0f".format(ServerRuntimeState.cpuPercent), ram, players)
    }

    private fun uptimeText(): String {
        val secs = ((System.currentTimeMillis() - ServerRuntimeState.startedAtMs) / 1000).coerceAtLeast(0)
        return tr(R.string.notif_uptime, "%02d:%02d:%02d".format(secs / 3600, (secs % 3600) / 60, secs % 60))
    }

    private fun notification(text: String): Notification {
        val channelId = "mc_server_runtime"
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(channelId, tr(R.string.server_runtime_service_052), NotificationManager.IMPORTANCE_LOW)
            )
        }
        val stats = statsLine()
        return NotificationCompat.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle(stats ?: "MC Server One")
            .setContentText(if (stats != null) uptimeText() + " · " + text else text)
            .setContentIntent(openAppIntent())
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(text: String) {
        notificationStatus = text
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(text))
    }

    /** One-off heads-up when the server process dies without the user asking for it. */
    private fun notifyServerCrashed(exitCode: Int) {
        val channelId = "mc_server_alert"
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(channelId, tr(R.string.notif_alert_channel), NotificationManager.IMPORTANCE_HIGH))
        }
        val id = ServerRuntimeState.activeInstanceId
        val name = id?.let { getSharedPreferences("download_settings", MODE_PRIVATE).getString("instance_name_$it", it) } ?: "MC Server One"
        manager.notify(
            ALERT_NOTIFICATION_ID,
            NotificationCompat.Builder(this, channelId)
                .setSmallIcon(android.R.drawable.stat_notify_error)
                .setContentTitle(tr(R.string.notif_crash_title))
                .setContentText(tr(R.string.notif_crash_text, name, exitCode))
                .setStyle(NotificationCompat.BigTextStyle().bigText(tr(R.string.notif_crash_text, name, exitCode)))
                .setContentIntent(openAppIntent())
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .build()
        )
    }

    @Suppress("DEPRECATION")
    private fun acquireLocks() {
        if (getSharedPreferences("download_settings", MODE_PRIVATE).getBoolean(KeepAliveOverlay.PREF, false)) KeepAliveOverlay.show(this)
        try {
            wakeLock = getSystemService(PowerManager::class.java)
                ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "McServerOne:server")
                ?.apply {
                    setReferenceCounted(false)
                    acquire()
                }
        } catch (error: Exception) {
            ServerRuntimeState.append(tr(R.string.server_runtime_service_053, error.message))
        }
        try {
            wifiLock = applicationContext.getSystemService(WifiManager::class.java)
                ?.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "McServerOne:wifi")
                ?.apply {
                    setReferenceCounted(false)
                    acquire()
                }
        } catch (error: Exception) {
            ServerRuntimeState.append(tr(R.string.server_runtime_service_054, error.message))
        }
    }

    private fun releaseLocks() {
        KeepAliveOverlay.hide(this)
        try {
            wakeLock?.takeIf { it.isHeld }?.release()
        } catch (error: Exception) {
            // Nothing useful to do if the lock was already released.
        }
        try {
            wifiLock?.takeIf { it.isHeld }?.release()
        } catch (error: Exception) {
            // Nothing useful to do if the lock was already released.
        }
        wakeLock = null
        wifiLock = null
    }

    override fun onDestroy() {
        val child = ServerRuntimeState.process
        if (child?.isAlive == true) {
            // Ask the server to save and stop before the process is torn down.
            try {
                synchronized(ServerRuntimeState) {
                    ServerRuntimeState.input?.apply {
                        write("stop")
                        newLine()
                        flush()
                    }
                }
                if (!child.waitFor(4, TimeUnit.SECONDS)) child.destroy()
            } catch (error: Exception) {
                child.destroy()
            }
        }
        releaseLocks()
        worker.shutdownNow()
        commandWorker.shutdownNow()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.mcserverone.action.START_SERVER"
        const val ACTION_STOP = "com.mcserverone.action.STOP_SERVER"
        const val ACTION_KILL = "com.mcserverone.action.KILL_SERVER"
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
        private const val ALERT_NOTIFICATION_ID = 4102
    }
}
