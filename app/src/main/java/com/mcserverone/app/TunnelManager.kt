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
    var autoEnabled by mutableStateOf(false)
    /** Human readable cause plus the suggested fix of the latest failure, or null when all is well. */
    var problem by mutableStateOf<String?>(null)
    @Volatile var fatal = false
    @Volatile var stopRequested = false
    @Volatile var connected = false

    fun setProblem(text: String?, isFatal: Boolean = false) {
        android.os.Handler(android.os.Looper.getMainLooper()).post { problem = text; fatal = isFatal }
        fatal = isFatal
    }
    @Volatile var process: Process? = null
    @Volatile var secret: String = ""

    fun append(line: String) {
        val clean = if (secret.isNotBlank()) line.replace(secret, "****") else line
        // SakuraFrp prints: "... connect to your tunnel with >> address << ", sometimes wrapped in ANSI colours.
        val plain = clean.replace(Regex("\u001B\\[[0-9;]*[A-Za-z]"), "")
        val found = Regex("connect to your tunnel with\\s*>>\\s*(.+?)\\s*<<", RegexOption.IGNORE_CASE).find(plain)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }
            ?: Regex("([A-Za-z0-9][A-Za-z0-9.-]*\\.[A-Za-z]{2,}:\\d{2,5})").find(plain)?.value
                ?.takeIf { (plain.contains("成功") || plain.contains("success", true)) && !it.startsWith("127.") }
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

private class TunnelProblem(val message: String, val fatal: Boolean)

/** Maps frpc output to a cause and a remedy. Returns null for ordinary lines. */
private fun classifyTunnelLine(raw: String): TunnelProblem? {
    val l = raw.lowercase()
    return when {
        "token" in l && ("invalid" in l || "auth" in l) || "访问密钥" in l && ("错误" in l || "无效" in l) || "认证失败" in l || "登录失败" in l && "密钥" in l ->
            TunnelProblem("访问密钥无效或已被重置。请到 SakuraFrp 官网重新复制访问密钥，粘贴后再启动。", true)
        "隧道不存在" in l || "tunnel not found" in l || "不存在" in l && "隧道" in l ->
            TunnelProblem("隧道 ID 不存在。请检查隧道 ID 是否填对。", true)
        "已在线" in l || "already" in l && ("online" in l || "in use" in l || "exist" in l) || "已被使用" in l ->
            TunnelProblem("这条隧道已在别处运行（电脑或其他设备）。请先关闭那边，再重新连接。", true)
        "实名" in l || "流量不足" in l || "traffic" in l && "limit" in l || "未购买" in l ->
            TunnelProblem("账号未实名、流量不足或受套餐限制。请到 SakuraFrp 官网查看账号状态。", true)
        "no such host" in l || "lookup " in l && "server misbehaving" in l || "dns" in l && ("fail" in l || "error" in l) ->
            TunnelProblem("域名解析失败。可以换一个网络（Wi-Fi/移动数据）试试；若一直失败，可能是 frpc 在本机无法解析域名，请把日志发给开发者。正在自动重试。", false)
        "network is unreachable" in l || "i/o timeout" in l || "dial tcp" in l && "127.0.0.1" !in l || "connection reset" in l || "eof" in l && "login" in l ->
            TunnelProblem("网络异常，连不上穿透节点。请检查手机网络；省电模式下后台网络可能被限制，建议开启设置里的“悬浮窗保活”。正在自动重试。", false)
        "127.0.0.1" in l && ("refused" in l || "拒绝" in l) || "connect to local service" in l ->
            TunnelProblem("本地服务器没有响应。请先启动 Minecraft 服务器，并确认隧道的本地地址是 127.0.0.1:25565（端口与服务器设置一致）。", false)
        else -> null
    }
}

private fun hasNetwork(context: Context): Boolean = runCatching {
    val cm = context.getSystemService(android.net.ConnectivityManager::class.java)
    cm.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
}.getOrDefault(true)

class TunnelService : Service() {
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            TunnelState.stopRequested = true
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
            TunnelState.setProblem("还没有配置完整：请先下载或导入 frpc，并填写访问密钥和隧道 ID。", true)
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
        TunnelState.stopRequested = false
        TunnelState.connected = false
        TunnelState.setProblem(null)
        thread(name = "frpc") {
            try {
                var attempt = 0
                while (!TunnelState.stopRequested) {
                    val startedAt = System.currentTimeMillis()
                    val code = runFrpcOnce(bin, key, ids)
                    if (TunnelState.stopRequested) break
                    // A session that had been connected for a while counts as a fresh start for the retry budget.
                    if (TunnelState.connected) { attempt = 0; TunnelState.connected = false }
                    if (TunnelState.fatal) break
                    attempt++
                    if (attempt > MAX_RETRIES) {
                        TunnelState.append("[内网穿透] 已连续重试 $MAX_RETRIES 次仍失败，已停止")
                        if (TunnelState.problem == null) TunnelState.setProblem("连续多次连接失败（退出代码 $code）。请查看日志，检查网络与设置后手动重试。")
                        break
                    }
                    val wait = minOf(5L shl (attempt - 1), 60L)
                    TunnelState.status = "重连中（第 $attempt 次）"
                    TunnelState.append("[内网穿透] ${wait} 秒后重试（第 $attempt/$MAX_RETRIES 次）")
                    var waited = 0L
                    while (!TunnelState.stopRequested && (waited < wait || !hasNetwork(this))) {
                        if (!hasNetwork(this)) TunnelState.status = "等待网络…"
                        Thread.sleep(1000); waited++
                        if (waited > 600) break
                    }
                }
            } catch (e: Exception) {
                TunnelState.append("[内网穿透] 启动失败：${e.message}")
                TunnelState.setProblem("frpc 无法启动：${e.message}。请尝试重新下载或导入 frpc。", true)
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

    /** Runs frpc once and returns its exit code. A watchdog kills a session that never connects. */
    private fun runFrpcOnce(bin: File, key: String, ids: String): Int {
        TunnelState.status = "启动中"
        val builder = ProcessBuilder(bin.absolutePath, "-f", "$key:$ids")
            .directory(bin.parentFile).redirectErrorStream(true)
        builder.environment()["HOME"] = filesDir.absolutePath
        val child = builder.start()
        TunnelState.process = child
        TunnelState.append("[内网穿透] frpc 已启动")
        val begun = System.currentTimeMillis()
        val watchdog = thread(name = "frpc-watchdog") {
            try {
                Thread.sleep(CONNECT_TIMEOUT_MS)
                if (child.isAlive && !TunnelState.connected && !TunnelState.stopRequested) {
                    TunnelState.append("[内网穿透] ${CONNECT_TIMEOUT_MS / 1000} 秒内没有连接成功，重新连接")
                    if (TunnelState.problem == null) TunnelState.setProblem("连接超时：长时间没有连上穿透节点。请检查网络；若多次失败，请确认访问密钥与隧道 ID。正在自动重试。")
                    child.destroy()
                }
            } catch (_: InterruptedException) {
            }
        }
        child.inputStream.bufferedReader().forEachLine { line ->
            if (line.contains("启动成功") || line.contains("start proxy success", true)) {
                TunnelState.status = "已连接"; TunnelState.connected = true; TunnelState.setProblem(null)
            } else {
                classifyTunnelLine(line)?.let { TunnelState.setProblem(it.message, it.fatal) }
            }
            TunnelState.append(line)
        }
        val code = child.waitFor()
        watchdog.interrupt()
        TunnelState.append("[内网穿透] frpc 已退出（代码 $code，运行 ${(System.currentTimeMillis() - begun) / 1000} 秒）")
        return code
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
        private const val MAX_RETRIES = 5
        private const val CONNECT_TIMEOUT_MS = 45_000L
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
