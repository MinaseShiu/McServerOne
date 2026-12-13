package com.mcserverone.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.IBinder
import android.os.PowerManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

internal const val TUNNEL_KEY_PREF = "tunnel_access_key"
internal const val TUNNEL_IDS_PREF = "tunnel_ids"
internal const val TUNNEL_URL_PREF = "tunnel_frpc_url"
internal const val TUNNEL_AUTO_PREF = "tunnel_auto"

/** Starts and stops frpc together with the Minecraft server when the user switched that on. */
internal object TunnelAuto {
    @Volatile private var startedByServer = false

    fun canRun(context: Context): Boolean {
        val prefs = context.getSharedPreferences("download_settings", Context.MODE_PRIVATE)
        return prefs.getBoolean(TUNNEL_AUTO_PREF, false) && frpcFile(context).canExecute() &&
            prefs.getString(TUNNEL_KEY_PREF, "").orEmpty().isNotBlank() && prefs.getString(TUNNEL_IDS_PREF, "").orEmpty().isNotBlank()
    }

    fun onServerStart(context: Context) {
        if (!canRun(context) || TunnelState.running) return
        startedByServer = true
        try { TunnelService.start(context) } catch (e: Exception) { startedByServer = false }
    }

    fun onServerStop(context: Context) {
        if (!startedByServer) return
        startedByServer = false
        try { TunnelService.stop(context) } catch (_: Exception) {}
    }
}

internal data class TunnelInfo(val id: Int, val name: String, val type: String, val localPort: String, val address: String?)

private fun apiGet(path: String, key: String): String {
    val conn = URL("https://api.natfrp.com/v4$path").openConnection() as HttpURLConnection
    conn.connectTimeout = 10000; conn.readTimeout = 15000
    conn.setRequestProperty("Authorization", "Bearer $key")
    if (conn.responseCode !in 200..299) {
        val body = runCatching { conn.errorStream?.bufferedReader()?.readText() }.getOrNull().orEmpty().take(120)
        error("HTTP ${conn.responseCode} $body")
    }
    return conn.inputStream.bufferedReader().use { it.readText() }
}

private fun jsonItems(text: String): List<JSONObject> {
    val root: Any = runCatching { JSONArray(text) }.getOrNull() ?: JSONObject(text)
    return when (root) {
        is JSONArray -> (0 until root.length()).mapNotNull { root.optJSONObject(it) }
        is JSONObject -> root.keys().asSequence().mapNotNull { k -> root.optJSONObject(k)?.also { if (!it.has("id")) it.put("id", k) } }.toList()
        else -> emptyList()
    }
}

/** Best effort: field names follow SakuraFrp's v4 API as far as known; missing fields are simply left blank. */
internal fun fetchSakuraTunnels(key: String): List<TunnelInfo> {
    val nodes = runCatching { jsonItems(apiGet("/nodes", key)).associateBy { it.opt("id").toString() } }.getOrDefault(emptyMap())
    return jsonItems(apiGet("/tunnels", key)).map { t ->
        val host = nodes[t.opt("node").toString()]?.optString("host").orEmpty()
        val remote = t.opt("remote")?.toString().orEmpty()
        TunnelInfo(
            id = t.optInt("id"), name = t.optString("name"), type = t.optString("type").uppercase(),
            localPort = t.optString("local_port"),
            address = if (host.isNotBlank() && remote.matches(Regex("\\d{2,5}"))) "$host:$remote" else null
        )
    }
}

internal fun frpcFile(context: Context): File = File(File(context.filesDir, "frpc"), "frpc")

/** Reads the e_machine field: 183 is AArch64. */
internal fun isArm64Executable(file: File): Boolean = runCatching {
    file.inputStream().use { s ->
        val h = ByteArray(20)
        if (s.read(h) < 20) return@use false
        h[0] == 0x7f.toByte() && h[1] == 'E'.code.toByte() && h[2] == 'L'.code.toByte() && h[3] == 'F'.code.toByte() &&
            ((h[18].toInt() and 0xff) or ((h[19].toInt() and 0xff) shl 8)) == 183
    }
}.getOrDefault(false)

internal object TunnelState {
    var running by mutableStateOf(false)
    var status by mutableStateOf("未启动")
    val log = mutableStateListOf<String>()
    val addresses = mutableStateListOf<String>()
    @Volatile var process: Process? = null
    @Volatile var secret: String = ""

    fun append(line: String) {
        val clean = if (secret.isNotBlank()) line.replace(secret, "****") else line
        val found = Regex("([A-Za-z0-9][A-Za-z0-9.-]*\\.[A-Za-z]{2,}:\\d{2,5})").find(clean)?.value
            ?.takeIf { (clean.contains("成功") || clean.contains("success", true)) && !it.startsWith("127.") }
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            if (found != null && found !in addresses) addresses.add(found)
            log.add(clean)
            while (log.size > 500) log.removeAt(0)
        }
    }
}

/** Looks for a frpc download for this device in SakuraFrp's client list; the JSON layout is walked generically. */
internal fun findSakuraFrpcUrl(): String? {
    val conn = URL("https://api.natfrp.com/v4/system/clients").openConnection() as HttpURLConnection
    conn.connectTimeout = 10000; conn.readTimeout = 15000
    val text = conn.inputStream.bufferedReader().use { it.readText() }
    val urls = mutableListOf<String>()
    fun walk(node: Any?) {
        when (node) {
            is JSONObject -> node.keys().forEach { walk(node.opt(it)) }
            is JSONArray -> for (i in 0 until node.length()) walk(node.opt(i))
            is String -> if (node.startsWith("http") && node.contains("frpc", true)) urls += node
        }
    }
    walk(runCatching { JSONObject(text) }.getOrNull() ?: JSONArray(text))
    return urls.firstOrNull { it.contains("android_arm64", true) } ?: urls.firstOrNull { it.contains("linux_arm64", true) }
}

internal fun installFrpc(context: Context, source: java.io.InputStream, total: Long, progress: (Float) -> Unit) {
    val target = frpcFile(context)
    target.parentFile?.mkdirs()
    val temp = File(target.parentFile, "frpc.download")
    try {
        var done = 0L
        temp.outputStream().use { out ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = source.read(buf); if (n < 0) break
                out.write(buf, 0, n); done += n
                if (total > 0) progress((done.toFloat() / total).coerceIn(0f, 1f))
            }
        }
        if (!isArm64Executable(temp)) error("这不是 ARM64 的 frpc 可执行文件（不支持压缩包，请解压后导入）")
        if (!temp.setExecutable(true, false)) error("无法赋予执行权限")
        if (target.exists()) target.delete()
        if (!temp.renameTo(target)) error("保存失败")
    } finally {
        temp.delete()
    }
}

internal fun downloadFrpc(context: Context, url: String, progress: (Float) -> Unit) {
    val conn = URL(url).openConnection() as HttpURLConnection
    conn.connectTimeout = 15000; conn.readTimeout = 30000; conn.instanceFollowRedirects = true
    if (conn.responseCode !in 200..299) error("下载失败：HTTP ${conn.responseCode}")
    conn.inputStream.use { installFrpc(context, it, conn.contentLengthLong, progress) }
}

internal fun importFrpc(context: Context, uri: Uri, progress: (Float) -> Unit) {
    val input = context.contentResolver.openInputStream(uri) ?: error("无法读取文件")
    input.use { installFrpc(context, it, 0, progress) }
}

class TunnelService : Service() {
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            TunnelState.process?.destroy()
            return START_NOT_STICKY
        }
        startForeground(NOTIFICATION_ID, notification())
        if (TunnelState.process?.isAlive == true) return START_NOT_STICKY
        val prefs = getSharedPreferences("download_settings", MODE_PRIVATE)
        val key = prefs.getString(TUNNEL_KEY_PREF, "").orEmpty().trim()
        val ids = prefs.getString(TUNNEL_IDS_PREF, "").orEmpty().replace(" ", "").replace("，", ",").trim(',')
        val bin = frpcFile(this)
        if (key.isBlank() || ids.isBlank() || !bin.canExecute()) {
            TunnelState.append("[内网穿透] 缺少 frpc、访问密钥或隧道 ID")
            stopForeground(STOP_FOREGROUND_REMOVE); stopSelf()
            return START_NOT_STICKY
        }
        TunnelState.secret = key
        android.os.Handler(android.os.Looper.getMainLooper()).post { TunnelState.addresses.clear() }
        TunnelState.running = true
        TunnelState.status = "启动中"
        try {
            wakeLock = getSystemService(PowerManager::class.java)?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "McServerOne:tunnel")
                ?.apply { setReferenceCounted(false); acquire() }
        } catch (_: Exception) {
        }
        if (prefs.getBoolean(KeepAliveOverlay.PREF, false)) KeepAliveOverlay.show(this)
        thread(name = "frpc") {
            try {
                val builder = ProcessBuilder(bin.absolutePath, "-f", "$key:$ids")
                    .directory(bin.parentFile).redirectErrorStream(true)
                builder.environment()["HOME"] = filesDir.absolutePath
                val child = builder.start()
                TunnelState.process = child
                TunnelState.append("[内网穿透] frpc 已启动")
                child.inputStream.bufferedReader().forEachLine { line ->
                    if (line.contains("启动成功") || line.contains("start proxy success", true)) TunnelState.status = "已连接"
                    else if (line.contains("失败") || line.contains("error", true)) if (TunnelState.status == "启动中") TunnelState.status = "启动中（有错误，见日志）"
                    TunnelState.append(line)
                }
                val code = child.waitFor()
                TunnelState.append("[内网穿透] frpc 已退出（代码 $code）")
            } catch (e: Exception) {
                TunnelState.append("[内网穿透] 启动失败：${e.message}")
            } finally {
                TunnelState.process = null
                TunnelState.running = false
                TunnelState.status = "未启动"
                TunnelState.secret = ""
                android.os.Handler(android.os.Looper.getMainLooper()).post { TunnelState.addresses.clear() }
                try { wakeLock?.takeIf { it.isHeld }?.release() } catch (_: Exception) {}
                wakeLock = null
                if (!ServerRuntimeState.running) KeepAliveOverlay.hide(this)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        TunnelState.process?.destroy()
        super.onDestroy()
    }

    private fun notification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "内网穿透", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentTitle("MC Server One")
            .setContentText("内网穿透运行中")
            .setContentIntent(open)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "tunnel"
        private const val NOTIFICATION_ID = 7313
        const val ACTION_START = "com.mcserverone.action.START_TUNNEL"
        const val ACTION_STOP = "com.mcserverone.action.STOP_TUNNEL"

        fun start(context: Context) {
            context.startForegroundService(Intent(context, TunnelService::class.java).setAction(ACTION_START))
        }

        fun stop(context: Context) {
            context.startService(Intent(context, TunnelService::class.java).setAction(ACTION_STOP))
        }
    }
}
