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

internal const val TUNNEL_KEY_PREF = "tunnel_access_key" // legacy plain text, migrated away
internal const val TUNNEL_KEY_ENC_PREF = "tunnel_access_key_enc"

/** The access key is stored AES-GCM encrypted with a key that never leaves the Android Keystore. */
internal object SecretStore {
    private const val ALIAS = "mcserverone_tunnel_key"

    private fun secretKey(): javax.crypto.SecretKey {
        val ks = java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? javax.crypto.SecretKey)?.let { return it }
        val gen = javax.crypto.KeyGenerator.getInstance(android.security.keystore.KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            android.security.keystore.KeyGenParameterSpec.Builder(
                ALIAS,
                android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or android.security.keystore.KeyProperties.PURPOSE_DECRYPT
            ).setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build()
        )
        return gen.generateKey()
    }

    fun encrypt(plain: String): String {
        val c = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
        c.init(javax.crypto.Cipher.ENCRYPT_MODE, secretKey())
        return android.util.Base64.encodeToString(c.iv + c.doFinal(plain.toByteArray()), android.util.Base64.NO_WRAP)
    }

    fun decrypt(encoded: String): String {
        val raw = android.util.Base64.decode(encoded, android.util.Base64.NO_WRAP)
        val c = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
        c.init(javax.crypto.Cipher.DECRYPT_MODE, secretKey(), javax.crypto.spec.GCMParameterSpec(128, raw, 0, 12))
        return String(c.doFinal(raw, 12, raw.size - 12))
    }
}

/** Returns the saved key; an old plain-text one is encrypted and removed on first use. */
private fun keyPrefName(providerId: String) = if (providerId == SAKURA_ID) TUNNEL_KEY_ENC_PREF else "${TUNNEL_KEY_ENC_PREF}_$providerId"

internal fun loadTunnelKey(prefs: android.content.SharedPreferences, providerId: String): String {
    val legacy = if (providerId == SAKURA_ID) prefs.getString(TUNNEL_KEY_PREF, null) else null
    if (!legacy.isNullOrBlank()) {
        runCatching { prefs.edit().putString(TUNNEL_KEY_ENC_PREF, SecretStore.encrypt(legacy)).remove(TUNNEL_KEY_PREF).apply() }
        return legacy
    }
    val enc = prefs.getString(keyPrefName(providerId), null) ?: return ""
    return runCatching { SecretStore.decrypt(enc) }.getOrDefault("")
}

/** Returns false when the key could not be stored safely (nothing is written in that case). */
internal fun saveTunnelKey(prefs: android.content.SharedPreferences, providerId: String, key: String): Boolean {
    val name = keyPrefName(providerId)
    if (key.isBlank()) { prefs.edit().remove(name).remove(TUNNEL_KEY_PREF).apply(); return true }
    return runCatching { prefs.edit().putString(name, SecretStore.encrypt(key)).remove(TUNNEL_KEY_PREF).apply() }.isSuccess
}
internal const val TUNNEL_IDS_PREF = "tunnel_ids" // legacy global selection, migrated to per-server bindings
internal fun tunnelIdsPref(instanceId: String, providerId: String) =
    if (providerId == SAKURA_ID) "tunnel_ids_$instanceId" else "tunnel_ids_${providerId}_$instanceId"

/** Tunnel ids bound to one server; an unbound server starts no tunnel. */
internal fun loadTunnelIds(prefs: android.content.SharedPreferences, instanceId: String?, providerId: String): String {
    if (instanceId.isNullOrBlank()) return ""
    migrateTunnelBinding(prefs)
    return prefs.getString(tunnelIdsPref(instanceId, providerId), "").orEmpty().replace(" ", "").replace("，", ",").trim(',')
}

internal fun saveTunnelIds(prefs: android.content.SharedPreferences, instanceId: String, providerId: String, ids: String) {
    prefs.edit().putString(tunnelIdsPref(instanceId, providerId), ids).apply()
}

/** One-time move of the old global selection onto the server that was selected back then. */
internal fun migrateTunnelBinding(prefs: android.content.SharedPreferences) {
    val old = prefs.getString(TUNNEL_IDS_PREF, null) ?: return
    val target = prefs.getString("selected_instance", null)
    val e = prefs.edit().remove(TUNNEL_IDS_PREF)
    if (old.isNotBlank() && target != null && !prefs.contains(tunnelIdsPref(target, SAKURA_ID))) e.putString(tunnelIdsPref(target, SAKURA_ID), old)
    e.apply()
}
internal const val TUNNEL_URL_PREF = "tunnel_frpc_url"
internal fun tunnelUrlPref(providerId: String) = if (providerId == SAKURA_ID) TUNNEL_URL_PREF else "${TUNNEL_URL_PREF}_$providerId"
internal const val TUNNEL_AUTO_PREF = "tunnel_auto"

/** Starts and stops frpc together with the Minecraft server when the user switched that on. */
internal object TunnelAuto {
    @Volatile private var startedByServer = false

    fun canRun(context: Context, instanceId: String?): Boolean {
        val prefs = context.getSharedPreferences("download_settings", Context.MODE_PRIVATE)
        val pid = currentProviderId(prefs)
        if (pid == EASYTIER_ID) return prefs.getBoolean(TUNNEL_AUTO_PREF, false) && easyTierInstalled(context) && easyTierRoomReady(prefs)
        return prefs.getBoolean(TUNNEL_AUTO_PREF, false) && frpcFile(context, pid).canExecute() &&
            loadTunnelKey(prefs, pid).isNotBlank() && loadTunnelIds(prefs, instanceId, pid).isNotBlank()
    }

    fun onServerStart(context: Context, instanceId: String?) {
        if (!canRun(context, instanceId)) return
        // Already serving this very server (for example it was started by hand first).
        if (TunnelState.running && TunnelState.boundInstanceId == instanceId) { startedByServer = true; return }
        startedByServer = true
        TunnelState.boundInstanceId = instanceId // claimed now so a late stop of the previous server leaves it alone
        kotlin.concurrent.thread(name = "tunnel-auto-start") {
            // Switching servers: the previous server's connection may still be up, so replace it.
            if (TunnelState.running) {
                try { TunnelService.stop(context) } catch (_: Exception) {}
                var waited = 0
                while (TunnelState.running && waited < 80) { Thread.sleep(100); waited++ }
            }
            try { TunnelService.start(context, instanceId) } catch (e: Exception) { startedByServer = false }
        }
    }

    fun onServerStop(context: Context, crashed: Boolean = false, instanceId: String? = null) {
        val prefs = context.getSharedPreferences("download_settings", Context.MODE_PRIVATE)
        // A tunnel that belongs to a different server now (the next one already started) is not ours to close.
        val bound = TunnelState.boundInstanceId
        if (instanceId != null && bound != null && bound != instanceId) return
        // With auto start/stop on, the server's tunnel also closes when it was started by hand.
        val owned = startedByServer || (prefs.getBoolean(TUNNEL_AUTO_PREF, false) && TunnelState.running && bound == instanceId)
        if (!owned) return
        if (crashed) AppSnackbar.show(tr(R.string.tunnel_manager_001))
        startedByServer = false
        try { TunnelService.stop(context) } catch (_: Exception) {}
    }
}

/** The port the Minecraft server really listens on (server.properties), for the instance in use. */
internal fun currentServerPort(context: Context): Int? = runCatching {
    val prefs = context.getSharedPreferences("download_settings", Context.MODE_PRIVATE)
    val id = ServerRuntimeState.activeInstanceId ?: prefs.getString("selected_instance", null) ?: return null
    val tree = prefs.getString("selected_tree_uri", null) ?: return null
    val dir = resolveServerDirectory(context, Uri.parse(tree), prefs.getString("instance_folder_$id", id) ?: id)
    val props = File(dir, "server.properties")
    if (!props.isFile) 25565
    else Regex("(?m)^[ \\t]*server-port[ \\t]*=[ \\t]*(\\d+)").find(props.readText())?.groupValues?.get(1)?.toIntOrNull() ?: 25565
}.getOrNull()

/** A warning when a chosen tunnel forwards to another local port than the server uses. */
internal fun portMismatchWarning(serverPort: Int?, tunnels: List<TunnelInfo>, ids: List<String>, site: String = "SakuraFrp"): String? {
    if (serverPort == null) return null
    val bad = tunnels.filter { it.id.toString() in ids && it.localPort.toIntOrNull()?.let { p -> p != serverPort } == true }
    if (bad.isEmpty()) return null
    return tr(R.string.tunnel_manager_002, serverPort) + bad.joinToString(tr(R.string.server_runtime_service_029)) { tr(R.string.tunnel_manager_003, it.id, it.localPort) } +
        tr(R.string.tunnel_manager_004, site, serverPort)
}

internal data class TunnelInfo(val id: Int, val name: String, val type: String, val localPort: String, val address: String?, val node: String = "")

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

/** Result of asking SakuraFrp whether an access key works (it is verified by listing the account's tunnels). */
internal sealed class KeyCheck {
    data class Valid(val tunnels: List<TunnelInfo>) : KeyCheck()
    object Invalid : KeyCheck()
    data class Failed(val message: String) : KeyCheck()
}

internal fun checkSakuraKey(key: String): KeyCheck = checkKeyWith(key) { fetchSakuraTunnels(key) }

/** Lists the account's tunnels; a rejection must surface as an error starting with "HTTP 401"/"HTTP 403". */
internal fun checkKeyWith(key: String, fetch: () -> List<TunnelInfo>): KeyCheck = try {
    KeyCheck.Valid(fetch())
} catch (e: Exception) {
    val message = (e.message ?: e.javaClass.simpleName).replace(key, "****")
    if (message.startsWith("HTTP 401") || message.startsWith("HTTP 403")) KeyCheck.Invalid else KeyCheck.Failed(message)
}

internal fun frpcFile(context: Context, providerId: String): File =
    if (providerId == SAKURA_ID) File(File(context.filesDir, "frpc"), "frpc") else File(File(File(context.filesDir, "frpc"), providerId), "frpc")

/**
 * Checks that the file is an AArch64 ELF a plain Android process can run. A glibc build (interpreter
 * /lib/ld-linux-aarch64.so.1) cannot load on Bionic even though the CPU matches; a static build or one
 * linked against Android's linker64 can. Returns an error text, or null when the file looks usable.
 */
internal fun checkFrpcElf(file: File): String? = runCatching {
    java.io.RandomAccessFile(file, "r").use { f ->
        val h = ByteArray(64)
        if (f.read(h) < 64) return@use tr(R.string.tunnel_manager_005)
        val bb = java.nio.ByteBuffer.wrap(h).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        if (h[0] != 0x7f.toByte() || h[1] != 'E'.code.toByte() || h[2] != 'L'.code.toByte() || h[3] != 'F'.code.toByte())
            return@use tr(R.string.tunnel_manager_006)
        if (h[4].toInt() != 2) return@use tr(R.string.tunnel_manager_007)
        if ((bb.getShort(18).toInt() and 0xffff) != 183) return@use tr(R.string.tunnel_manager_008)
        val phoff = bb.getLong(32); val phentsize = bb.getShort(54).toInt() and 0xffff; val phnum = bb.getShort(56).toInt() and 0xffff
        for (i in 0 until phnum) {
            val ph = ByteArray(phentsize)
            f.seek(phoff + i.toLong() * phentsize); f.readFully(ph)
            val pb = java.nio.ByteBuffer.wrap(ph).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            if (pb.getInt(0) == 3) { // PT_INTERP
                val off = pb.getLong(8); val size = pb.getLong(32).toInt().coerceIn(1, 256)
                val buf = ByteArray(size); f.seek(off); f.readFully(buf)
                val interp = String(buf).trim('\u0000')
                return@use if (interp.contains("linker")) null
                else tr(R.string.tunnel_manager_009, interp)
            }
        }
        null // statically linked
    }
}.getOrElse { tr(R.string.tunnel_manager_010, it.message) }

/** Runs "frpc -v" to prove the binary really starts on this phone. Returns the version line. */
internal fun smokeTestFrpc(file: File): String {
    val p = ProcessBuilder(file.absolutePath, "-v").redirectErrorStream(true).start()
    val out = StringBuilder()
    val reader = kotlin.concurrent.thread { runCatching { p.inputStream.bufferedReader().forEachLine { if (out.length < 400) out.appendLine(it) } } }
    if (!p.waitFor(8, java.util.concurrent.TimeUnit.SECONDS)) { p.destroyForcibly(); error(tr(R.string.tunnel_manager_011)) }
    reader.join(1000)
    val text = out.toString().trim()
    if (p.exitValue() != 0 && text.isBlank()) error(tr(R.string.tunnel_manager_012, p.exitValue()))
    return text.lineSequence().firstOrNull().orEmpty()
}

internal object TunnelState {
    var running by mutableStateOf(false)
    // 状态保存为资源 ID（而非已翻译的文字），这样切换语言后会自动显示新语言。
    private var statusId by mutableStateOf(R.string.tunnel_manager_013)
    private var statusArgs by mutableStateOf<List<Any?>>(emptyList())
    val status: String get() = tr(statusId, *statusArgs.toTypedArray())
    fun isConnectedStatus(): Boolean = statusId == R.string.tunnel_manager_058 || statusId == R.string.easytier_status_running
    fun setStatus(id: Int, vararg args: Any?) { statusId = id; statusArgs = args.toList() }
    val log = mutableStateListOf<String>()
    val addresses = mutableStateListOf<String>()
    var autoEnabled by mutableStateOf(false)
    /** The server whose tunnels the running connection belongs to. */
    var boundInstanceId by mutableStateOf<String?>(null)
    /** Config warnings that stay even while connected (for example a wrong local port). */
    var warning by mutableStateOf<String?>(null)
    /** Human readable cause plus the suggested fix of the latest failure, or null when all is well. */
    var problem by mutableStateOf<String?>(null)
    @Volatile var fatal = false
    @Volatile var stopRequested = false
    @Volatile var connected = false

    fun setProblem(text: String?, isFatal: Boolean = false) {
        android.os.Handler(android.os.Looper.getMainLooper()).post { problem = text; fatal = isFatal }
        fatal = isFatal
    }
    /** Last access key SakuraFrp accepted in this process, with its tunnels, so reopening the page does not verify again. */
    /** 本次运行已验证过的“服务商|密钥” → 隧道列表，切换服务商/回到页面时不必重复验证。 */
    val verified = java.util.concurrent.ConcurrentHashMap<String, List<TunnelInfo>>()
    @Volatile var process: Process? = null
    @Volatile var secret: String = ""
    /** Addresses of the selected tunnels from the provider's API, used when the frpc log does not print one. */
    @Volatile var knownAddresses: List<String> = emptyList()

    /** Shows the API's addresses of the selected tunnels (replacing whatever was scraped from the log). */
    fun publishKnownAddresses() {
        val known = knownAddresses
        if (known.isEmpty()) return
        android.os.Handler(android.os.Looper.getMainLooper()).post { addresses.clear(); addresses.addAll(known.distinct()) }
    }
    /** OpenFrp: only the address inside the brackets of its "启动成功, 请使用 [ … ] 来连接服务" line counts. */
    @Volatile var bracketAddressOnly = false

    fun append(line: String) {
        val clean = if (secret.isNotBlank()) line.replace(secret, "****") else line
        // SakuraFrp prints: "... connect to your tunnel with >> address << ", sometimes wrapped in ANSI colours.
        val plain = clean.replace(Regex("\u001B\\[[0-9;]*[A-Za-z]"), "")
        val bracket = Regex("启动成功[,，]?\\s*请使用\\s*\\[\\s*([^\\]]+?)\\s*\\]\\s*来连接服务").find(plain)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }
        // The tunnel list already carries each tunnel's full address; scraping the log is only the fallback.
        val found = if (knownAddresses.isNotEmpty()) null else if (bracketAddressOnly) bracket else bracket ?: Regex("connect to your tunnel with\\s*>>\\s*(.+?)\\s*<<", RegexOption.IGNORE_CASE).find(plain)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }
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
internal fun findSakuraFrpcUrl(): Pair<String, Boolean>? {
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
    urls.firstOrNull { it.contains("android_arm64", true) }?.let { return it to true }
    return urls.firstOrNull { it.contains("linux_arm64", true) }?.let { it to false }
}

internal fun installFrpc(context: Context, providerId: String, source: java.io.InputStream, total: Long, progress: (Float) -> Unit): String {
    val target = frpcFile(context, providerId)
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
        checkFrpcElf(temp)?.let { error(it) }
        if (!temp.setExecutable(true, false)) error(tr(R.string.tunnel_manager_014))
        smokeTestFrpc(temp)
        if (target.exists()) target.delete()
        if (!temp.renameTo(target)) error(tr(R.string.server_file_tools_184))
        return smokeTestFrpc(target)
    } finally {
        temp.delete()
    }
}

private fun skipFully(ins: java.io.InputStream, count: Long) {
    var left = count
    val buf = ByteArray(8192)
    while (left > 0) { val n = ins.read(buf, 0, minOf(left, buf.size.toLong()).toInt()); if (n < 0) error(tr(R.string.tunnel_manager_015)); left -= n }
}

/** Some providers ship frpc inside a .tar.gz; pulls the frpc executable out of it into [dest]. */
private fun extractFrpcFromTgz(source: java.io.InputStream, dest: File) {
    val ins = java.util.zip.GZIPInputStream(source)
    val hdr = ByteArray(512)
    while (true) {
        var got = 0
        while (got < 512) { val n = ins.read(hdr, got, 512 - got); if (n < 0) break; got += n }
        if (got < 512 || hdr.all { it == 0.toByte() }) error(tr(R.string.tunnel_manager_016))
        val name = String(hdr, 0, 100).trim('\u0000')
        val size = String(hdr, 124, 12).trim('\u0000', ' ').toLongOrNull(8) ?: 0L
        val type = hdr[156].toInt()
        val base = name.substringAfterLast('/')
        val padded = (size + 511) / 512 * 512
        val lower = base.lowercase()
        val isBinary = (lower.contains("frpc") || lower.contains("chml")) && listOf(".ini", ".md", ".toml", ".txt", ".json", ".yaml", ".yml").none { lower.endsWith(it) }
        if ((type == 0 || type == '0'.code) && isBinary) {
            dest.outputStream().use { out ->
                var left = size
                val buf = ByteArray(64 * 1024)
                while (left > 0) { val n = ins.read(buf, 0, minOf(left, buf.size.toLong()).toInt()); if (n < 0) error(tr(R.string.tunnel_manager_015)); out.write(buf, 0, n); left -= n }
            }
            return
        }
        skipFully(ins, padded)
    }
}

/** Installs from a plain executable or a .tar.gz, told apart by the gzip magic bytes. */
private fun installFrpcAuto(context: Context, providerId: String, source: java.io.InputStream, total: Long, progress: (Float) -> Unit): String {
    val input = java.io.BufferedInputStream(source)
    input.mark(2)
    val b0 = input.read(); val b1 = input.read()
    input.reset()
    if (b0 != 0x1f || b1 != 0x8b) return installFrpc(context, providerId, input, total, progress)
    val tmp = File(context.cacheDir, "frpc-extract.bin")
    try {
        extractFrpcFromTgz(input, tmp)
        return tmp.inputStream().use { installFrpc(context, providerId, it, tmp.length(), progress) }
    } finally { tmp.delete() }
}

internal fun downloadFrpc(context: Context, providerId: String, url: String, progress: (Float) -> Unit): String {
    val conn = URL(url).openConnection() as HttpURLConnection
    conn.connectTimeout = 10000; conn.readTimeout = 30000; conn.instanceFollowRedirects = true
    conn.setRequestProperty("User-Agent", APP_USER_AGENT)
    if (conn.responseCode !in 200..299) error(tr(R.string.tunnel_manager_017, conn.responseCode))
    return CancellableInputStream(conn.inputStream) { ClientDownload.cancelled }.use { installFrpcAuto(context, providerId, it, conn.contentLengthLong, progress) }
}

internal fun importFrpc(context: Context, providerId: String, uri: Uri, progress: (Float) -> Unit): String {
    val input = context.contentResolver.openInputStream(uri) ?: error(tr(R.string.server_file_tools_007))
    return input.use { installFrpcAuto(context, providerId, it, 0, progress) }
}

private class TunnelProblem(val message: String, val fatal: Boolean)

/** First x.y.z number found in [text]. */
internal fun versionTriple(text: String): List<Int>? =
    Regex("(\\d+)\\.(\\d+)\\.(\\d+)").find(text)?.groupValues?.drop(1)?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size == 3 }

internal fun versionIsOlder(a: List<Int>, b: List<Int>): Boolean {
    for (i in 0 until minOf(a.size, b.size)) if (a[i] != b[i]) return a[i] < b[i]
    return false
}

/** Maps frpc output to a cause and a remedy. Returns null for ordinary lines. */
private fun classifyTunnelLine(raw: String, provider: TunnelProvider): TunnelProblem? {
    val l = raw.lowercase()
    return when {
        // The provider's server turns an outdated client away; retrying cannot help, a fresh download does.
        "版本过低" in l || "版本太低" in l || "版本过旧" in l || "版本太旧" in l || "请更新" in l && "客户端" in l ||
            "client version" in l && ("old" in l || "outdated" in l || "unsupported" in l || "not supported" in l) || "too old" in l && "client" in l ||
            "please update" in l && ("client" in l || "frpc" in l) ->
            TunnelProblem(tr(R.string.frp_client_outdated_server, provider.displayName), true)
        "token" in l && ("invalid" in l || "auth" in l) || "访问密钥" in l && ("错误" in l || "无效" in l) || "认证失败" in l || "登录失败" in l && "密钥" in l ->
            TunnelProblem(tr(R.string.tunnel_manager_024, provider.keyLabel, provider.displayName, provider.keyLabel), true)
        "隧道不存在" in l || "tunnel not found" in l || "不存在" in l && "隧道" in l ->
            TunnelProblem(tr(R.string.tunnel_manager_028), true)
        "已在线" in l || "already" in l && ("online" in l || "in use" in l || "exist" in l) || "已被使用" in l ->
            TunnelProblem(tr(R.string.tunnel_manager_031), true)
        "实名" in l || "流量不足" in l || "traffic" in l && "limit" in l || "未购买" in l ->
            TunnelProblem(tr(R.string.tunnel_manager_035, provider.displayName), true)
        "no such host" in l || "lookup " in l && "server misbehaving" in l || "dns" in l && ("fail" in l || "error" in l) ->
            TunnelProblem(tr(R.string.tunnel_manager_036), false)
        "network is unreachable" in l || "i/o timeout" in l || "dial tcp" in l && "127.0.0.1" !in l || "connection reset" in l || "eof" in l && "login" in l ->
            TunnelProblem(tr(R.string.tunnel_manager_037), false)
        "127.0.0.1" in l && ("refused" in l || "拒绝" in l) || "connect to local service" in l ->
            TunnelProblem(tr(R.string.tunnel_manager_039), false)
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
        if (currentProviderId(prefs) == EASYTIER_ID) return startEasyTier(prefs, intent?.getStringExtra(EXTRA_INSTANCE_ID))
        val provider = TunnelProviders.get(currentProviderId(prefs))
        val key = loadTunnelKey(prefs, provider.id).trim()
        val ids = loadTunnelIds(prefs, intent?.getStringExtra(EXTRA_INSTANCE_ID), provider.id)
        TunnelState.boundInstanceId = intent?.getStringExtra(EXTRA_INSTANCE_ID)
        TunnelState.knownAddresses = emptyList()
        TunnelState.bracketAddressOnly = provider.id == OPENFRP_ID
        val bin = frpcFile(this, provider.id)
        if (key.isBlank() || ids.isBlank() || !bin.canExecute()) {
            TunnelState.append(tr(R.string.tunnel_manager_040))
            TunnelState.setProblem(tr(R.string.tunnel_manager_041, provider.keyLabel), true)
            stopForeground(STOP_FOREGROUND_REMOVE); stopSelf()
            return START_NOT_STICKY
        }
        TunnelState.secret = key
        android.os.Handler(android.os.Looper.getMainLooper()).post { TunnelState.addresses.clear() }
        TunnelState.running = true
        TunnelState.setStatus(R.string.tunnel_manager_042)
        try {
            wakeLock = getSystemService(PowerManager::class.java)?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "McServerOne:tunnel")
                ?.apply { setReferenceCounted(false); acquire() }
        } catch (_: Exception) {
        }
        if (prefs.getBoolean(KeepAliveOverlay.PREF, false)) KeepAliveOverlay.show(this)
        TunnelState.stopRequested = false
        TunnelState.connected = false
        TunnelState.warning = null
        thread(name = "frpc-portcheck") {
            runCatching {
                val all = provider.fetchTunnels(key)
                val picked = ids.split(',').filter { it.isNotBlank() }
                TunnelState.knownAddresses = all.filter { it.id.toString() in picked }.mapNotNull { it.address }
                if (TunnelState.connected) TunnelState.publishKnownAddresses()
                val warn = portMismatchWarning(currentServerPort(this), all, picked, provider.displayName)
                if (warn != null) { TunnelState.append(tr(R.string.tunnel_manager_043, warn)); android.os.Handler(android.os.Looper.getMainLooper()).post { TunnelState.warning = warn } }
            }
        }
        TunnelState.setProblem(null)
        thread(name = "frpc") {
            try {
                var attempt = 0
                // A rejected key can never connect; stop here with a clear message instead of retrying.
                if (provider.check(key) === KeyCheck.Invalid) {
                    TunnelState.append(tr(R.string.tunnel_manager_044, provider.displayName, provider.keyLabel))
                    TunnelState.setProblem(tr(R.string.tunnel_manager_045, provider.keyLabel), true)
                }
                // A newer client on offer means the installed one may be turned away: stop here and ask for a re-download.
                if (!TunnelState.fatal) runCatching {
                    val latest = provider.latestClientVersion()?.let { versionTriple(it) }
                    val installed = versionTriple(runCatching { smokeTestFrpc(bin) }.getOrDefault(""))
                    if (latest != null && installed != null && versionIsOlder(installed, latest)) {
                        val a = installed.joinToString("."); val b = latest.joinToString(".")
                        TunnelState.append(tr(R.string.frp_client_outdated_log, a, b))
                        TunnelState.setProblem(tr(R.string.frp_client_outdated, provider.displayName, a, b), true)
                    }
                }
                while (!TunnelState.stopRequested && !TunnelState.fatal) {
                    val startedAt = System.currentTimeMillis()
                    val code = runFrpcOnce(bin, provider, key, ids)
                    if (TunnelState.stopRequested) break
                    // A session that had been connected for a while counts as a fresh start for the retry budget.
                    if (TunnelState.connected) { attempt = 0; TunnelState.connected = false }
                    if (TunnelState.fatal) break
                    attempt++
                    if (attempt > MAX_RETRIES) {
                        TunnelState.append(tr(R.string.tunnel_manager_046, MAX_RETRIES))
                        if (TunnelState.problem == null) TunnelState.setProblem(tr(R.string.tunnel_manager_047, code))
                        break
                    }
                    val wait = minOf(5L shl (attempt - 1), 60L)
                    TunnelState.setStatus(R.string.tunnel_manager_048, attempt)
                    TunnelState.append(tr(R.string.tunnel_manager_049, wait, attempt, MAX_RETRIES))
                    var waited = 0L
                    while (!TunnelState.stopRequested && (waited < wait || !hasNetwork(this))) {
                        if (!hasNetwork(this)) TunnelState.setStatus(R.string.tunnel_manager_050)
                        Thread.sleep(1000); waited++
                        if (waited > 600) break
                    }
                }
            } catch (e: Exception) {
                TunnelState.append(tr(R.string.tunnel_manager_051, e.message))
                TunnelState.setProblem(tr(R.string.tunnel_manager_052, e.message), true)
            } finally {
                if (TunnelState.stopRequested) TunnelState.setProblem(null) // a stop asked for by the app is not a failure
                TunnelState.process = null
                TunnelState.running = false
                TunnelState.setStatus(R.string.tunnel_manager_013)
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

    /** EasyTier provider: runs easytier-core in the same foreground service, reporting through [TunnelState]. */
    private fun startEasyTier(prefs: android.content.SharedPreferences, instanceId: String?): Int {
        TunnelState.boundInstanceId = instanceId
        TunnelState.knownAddresses = emptyList()
        val room = loadEasyTierRoom(prefs)
        if (room == null || !easyTierInstalled(this)) {
            TunnelState.append(tr(R.string.easytier_log_not_ready))
            TunnelState.setProblem(tr(R.string.easytier_err_not_ready), true)
            stopForeground(STOP_FOREGROUND_REMOVE); stopSelf()
            return START_NOT_STICKY
        }
        TunnelState.secret = room.secret
        android.os.Handler(android.os.Looper.getMainLooper()).post { TunnelState.addresses.clear() }
        TunnelState.running = true
        TunnelState.setStatus(R.string.tunnel_manager_042)
        try {
            wakeLock = getSystemService(PowerManager::class.java)?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "McServerOne:easytier")
                ?.apply { setReferenceCounted(false); acquire() }
        } catch (_: Exception) {}
        if (prefs.getBoolean(KeepAliveOverlay.PREF, false)) KeepAliveOverlay.show(this)
        TunnelState.stopRequested = false; TunnelState.connected = false; TunnelState.warning = null
        TunnelState.setProblem(null)
        val port = currentServerPort(this) ?: 25565
        thread(name = "easytier") {
            try {
                var attempt = 0
                while (!TunnelState.stopRequested && !TunnelState.fatal) {
                    val code = runEasyTierOnce(this, room, port)
                    if (TunnelState.stopRequested || TunnelState.fatal) break
                    if (TunnelState.connected) { attempt = 0; TunnelState.connected = false }
                    attempt++
                    if (attempt > MAX_RETRIES) {
                        TunnelState.append(tr(R.string.tunnel_manager_046, MAX_RETRIES))
                        if (TunnelState.problem == null) TunnelState.setProblem(tr(R.string.tunnel_manager_047, code))
                        break
                    }
                    val wait = minOf(5L shl (attempt - 1), 60L)
                    TunnelState.setStatus(R.string.tunnel_manager_048, attempt)
                    TunnelState.append(tr(R.string.tunnel_manager_049, wait, attempt, MAX_RETRIES))
                    var waited = 0L
                    while (!TunnelState.stopRequested && (waited < wait || !hasNetwork(this))) {
                        if (!hasNetwork(this)) TunnelState.setStatus(R.string.tunnel_manager_050)
                        Thread.sleep(1000); waited++
                        if (waited > 600) break
                    }
                }
            } catch (e: Exception) {
                TunnelState.append(tr(R.string.tunnel_manager_051, e.message))
                TunnelState.setProblem(tr(R.string.tunnel_manager_052, e.message), true)
            } finally {
                if (TunnelState.stopRequested) TunnelState.setProblem(null)
                TunnelState.process = null
                TunnelState.running = false
                TunnelState.setStatus(R.string.tunnel_manager_013)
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
    private fun runFrpcOnce(bin: File, provider: TunnelProvider, key: String, ids: String): Int {
        TunnelState.setStatus(R.string.tunnel_manager_042)
        val args = try { provider.launchArgs(this, key, ids) } catch (e: Exception) {
            val reason = (e.message ?: e.javaClass.simpleName).replace(key, "****")
            TunnelState.append(tr(R.string.tunnel_manager_053, reason))
            // A rejected credential or a bad selection will not fix itself by retrying; a network hiccup might.
            val fatal = reason.startsWith("HTTP 40") || e is TunnelConfigException
            TunnelState.setProblem(if (reason.startsWith("HTTP 40")) tr(R.string.tunnel_manager_045, provider.keyLabel) else tr(R.string.tunnel_manager_054, reason), fatal)
            return -1
        }
        val builder = ProcessBuilder(listOf(bin.absolutePath) + args)
            .directory(bin.parentFile).redirectErrorStream(true)
        builder.environment()["HOME"] = filesDir.absolutePath
        // A Linux (non-Android) Go build looks for root certificates in /etc/ssl, which Android does not have,
        // so every HTTPS call it makes fails. Point it at the system store.
        builder.environment()["SSL_CERT_DIR"] = "/system/etc/security/cacerts:/apex/com.android.conscrypt/cacerts"
        val child = builder.start()
        TunnelState.process = child
        TunnelState.append(tr(R.string.tunnel_manager_055))
        val begun = System.currentTimeMillis()
        val watchdog = thread(name = "frpc-watchdog") {
            try {
                Thread.sleep(CONNECT_TIMEOUT_MS)
                if (child.isAlive && !TunnelState.connected && !TunnelState.stopRequested) {
                    TunnelState.append(tr(R.string.tunnel_manager_056, CONNECT_TIMEOUT_MS / 1000))
                    if (TunnelState.problem == null) TunnelState.setProblem(tr(R.string.tunnel_manager_057))
                    child.destroy()
                }
            } catch (_: InterruptedException) {
            }
        }
        child.inputStream.bufferedReader().forEachLine { line ->
            if (line.contains("启动成功") || line.contains("start proxy success", true)) {
                TunnelState.setStatus(R.string.tunnel_manager_058); TunnelState.connected = true; TunnelState.setProblem(null)
                TunnelState.publishKnownAddresses()
            } else {
                if (!TunnelState.stopRequested) classifyTunnelLine(line, provider)?.let { TunnelState.setProblem(it.message, it.fatal) }
            }
            TunnelState.append(line)
        }
        val code = child.waitFor()
        provider.cleanup(this)
        watchdog.interrupt()
        TunnelState.append(tr(R.string.tunnel_manager_059, code, (System.currentTimeMillis() - begun) / 1000))
        return code
    }

    override fun onDestroy() {
        TunnelState.process?.destroy()
        super.onDestroy()
    }

    private fun notification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, tr(R.string.tunnel_manager_060), NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentTitle("MC Server One")
            .setContentText(tr(R.string.tunnel_manager_061))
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

        const val EXTRA_INSTANCE_ID = "instance_id"

        fun start(context: Context, instanceId: String?) {
            context.startForegroundService(Intent(context, TunnelService::class.java).setAction(ACTION_START).putExtra(EXTRA_INSTANCE_ID, instanceId))
        }

        fun stop(context: Context) {
            context.startService(Intent(context, TunnelService::class.java).setAction(ACTION_STOP))
        }
    }
}


// 隧道列表（不含密钥）的本地缓存：下次打开页面时先显示上次的结果，再在后台静默刷新。
private fun tunnelCachePref(providerId: String) = "tunnel_cache_$providerId"

internal fun loadTunnelCache(prefs: android.content.SharedPreferences, providerId: String): List<TunnelInfo>? = runCatching {
    val text = prefs.getString(tunnelCachePref(providerId), null) ?: return null
    val array = org.json.JSONArray(text)
    (0 until array.length()).map {
        val o = array.getJSONObject(it)
        TunnelInfo(o.getInt("id"), o.getString("name"), o.getString("type"), o.getString("port"), o.optString("address").ifBlank { null }, o.optString("node"))
    }
}.getOrNull()

internal fun saveTunnelCache(prefs: android.content.SharedPreferences, providerId: String, tunnels: List<TunnelInfo>?) {
    val edit = prefs.edit()
    if (tunnels == null) edit.remove(tunnelCachePref(providerId)) else {
        val array = org.json.JSONArray()
        tunnels.forEach {
            array.put(org.json.JSONObject().put("id", it.id).put("name", it.name).put("type", it.type).put("port", it.localPort).put("address", it.address ?: "").put("node", it.node))
        }
        edit.putString(tunnelCachePref(providerId), array.toString())
    }
    edit.apply()
}
