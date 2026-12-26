package com.mcserverone.app

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * EasyTier（虚拟局域网）：作为“服务商”之一接入内网穿透页。
 * easytier-core 以独立进程运行（LGPL-3.0，与 frpc 一样不链接进应用），用户态网络栈（--no-tun），无需 VPN 权限。
 * 房间 = 网络名 + 网络密钥；网络密钥走 Keystore（SecretStore），其余是普通设置。
 */
internal const val EASYTIER_ID = "easytier"
private const val ET_NETWORK_PREF = "easytier_network"
private const val ET_PEERS_PREF = "easytier_peers"
private const val ET_IP_PREF = "easytier_host_ip"
private const val ET_SECURE_PREF = "easytier_secure_mode"
internal const val ET_COMMUNITY_PEER = "tcp://dreamlife.indevs.in:11010" // community node (the official public nodes are down); it only introduces peers, it does not relay
internal const val ET_DEFAULT_PEERS = ET_COMMUNITY_PEER
private val ET_DEAD_DEFAULTS = setOf("tcp://public.easytier.top:11010", "tcp://public.easytier.cn:11010")
internal const val ET_DEFAULT_IP = "10.144.144.1"
internal const val ET_SITE = "https://easytier.cn/"
internal const val ET_RELEASES_API = "https://api.github.com/repos/EasyTier/EasyTier/releases/latest"

internal class EasyTierRoom(val network: String, val secret: String, val peers: List<String>, val hostIp: String, val secure: Boolean = false)

internal fun easyTierFile(context: Context): File = File(File(context.filesDir, "easytier"), "easytier-core")
internal fun easyTierInstalled(context: Context): Boolean = easyTierFile(context).let { it.isFile && it.canExecute() }

internal fun loadEasyTierNetwork(prefs: SharedPreferences): String = prefs.getString(ET_NETWORK_PREF, "").orEmpty()
internal fun loadEasyTierPeers(prefs: SharedPreferences): String =
    prefs.getString(ET_PEERS_PREF, ET_DEFAULT_PEERS).orEmpty().let { if (it.trim() in ET_DEAD_DEFAULTS) ET_DEFAULT_PEERS else it } // old defaults pointed at the (now offline) official node
internal fun loadEasyTierIp(prefs: SharedPreferences): String = prefs.getString(ET_IP_PREF, ET_DEFAULT_IP).orEmpty().ifBlank { ET_DEFAULT_IP }
internal fun saveEasyTierPeers(prefs: SharedPreferences, v: String) { prefs.edit().putString(ET_PEERS_PREF, v.trim()).apply() }
internal fun saveEasyTierIp(prefs: SharedPreferences, v: String) { prefs.edit().putString(ET_IP_PREF, v.trim()).apply() }
/** Secure mode of newer EasyTier versions; a client that has it switched on cannot talk to a node that does not. Off unless asked for. */
internal fun loadEasyTierSecure(prefs: SharedPreferences): Boolean = prefs.getBoolean(ET_SECURE_PREF, false)
internal fun saveEasyTierSecure(prefs: SharedPreferences, on: Boolean) { prefs.edit().putBoolean(ET_SECURE_PREF, on).apply() }

internal fun easyTierRoomReady(prefs: SharedPreferences): Boolean =
    if (easyTierTerracottaMode(prefs)) loadScaffoldingChars(prefs) != null
    else loadEasyTierNetwork(prefs).isNotBlank() && loadTunnelKey(prefs, EASYTIER_ID).isNotBlank()

internal fun isValidIpv4(s: String): Boolean =
    Regex("^(25[0-5]|2[0-4]\\d|1?\\d?\\d)(\\.(25[0-5]|2[0-4]\\d|1?\\d?\\d)){3}$").matches(s.trim())

private fun randomToken(length: Int): String {
    val chars = "abcdefghjkmnpqrstuvwxyz23456789" // no look-alike characters
    val rnd = java.security.SecureRandom()
    return buildString { repeat(length) { append(chars[rnd.nextInt(chars.length)]) } }
}

internal fun isValidEasyTierNetwork(s: String): Boolean = Regex("^[A-Za-z0-9_-]{3,32}$").matches(s.trim())
internal fun isValidEasyTierSecret(s: String): Boolean = s.length in 6..64 && s.none { it.isWhitespace() }

/** Stores a room the user typed (network name and secret). Returns false when the secret could not be stored safely. */
internal fun saveEasyTierRoom(prefs: SharedPreferences, network: String, secret: String): Boolean {
    if (!isValidEasyTierNetwork(network) || !isValidEasyTierSecret(secret)) return false
    if (!saveTunnelKey(prefs, EASYTIER_ID, secret)) return false
    prefs.edit().putString(ET_NETWORK_PREF, network.trim()).apply()
    return true
}

/** Makes a new random room (network name and secret). Returns false when the secret could not be stored safely. */
internal fun createEasyTierRoom(prefs: SharedPreferences): Boolean {
    val secret = randomToken(12)
    if (!saveTunnelKey(prefs, EASYTIER_ID, secret)) return false
    prefs.edit().putString(ET_NETWORK_PREF, "mcs-" + randomToken(8)).apply()
    return true
}

private fun peerLines(prefs: SharedPreferences) = loadEasyTierPeers(prefs).lines().map { it.trim() }.filter { it.isNotEmpty() }

/** The plain room (network name and secret typed or generated), whichever room type is active. */
internal fun loadPlainEasyTierRoom(prefs: SharedPreferences): EasyTierRoom? {
    val network = loadEasyTierNetwork(prefs); val secret = loadTunnelKey(prefs, EASYTIER_ID)
    if (network.isBlank() || secret.isBlank()) return null
    return EasyTierRoom(network, secret, peerLines(prefs), loadEasyTierIp(prefs), loadEasyTierSecure(prefs))
}

/** The Terracotta room, whichever room type is active. */
internal fun loadTerracottaEasyTierRoom(prefs: SharedPreferences): EasyTierRoom? {
    val chars = loadScaffoldingChars(prefs) ?: return null
    return EasyTierRoom(ScaffoldingRoom.networkName(chars), ScaffoldingRoom.secret(chars), peerLines(prefs), ET_DEFAULT_IP, false)
}

/** The room that will be used when the tunnel starts. */
internal fun loadEasyTierRoom(prefs: SharedPreferences): EasyTierRoom? =
    if (easyTierTerracottaMode(prefs)) loadTerracottaEasyTierRoom(prefs) else loadPlainEasyTierRoom(prefs)

/**
 * The static EasyTier binary has no /etc/resolv.conf on Android, so it cannot resolve domain names itself.
 * Peer addresses are resolved here and handed over as IPs.
 */
internal fun resolveEasyTierPeer(url: String): String {
    val m = Regex("^(tcp|udp)://([^:/\\[\\]]+)(:\\d+)?(.*)$", RegexOption.IGNORE_CASE).find(url.trim()) ?: return url.trim()
    val host = m.groupValues[2]
    if (isValidIpv4(host)) return url.trim()
    val problems = mutableListOf<String>()
    val ip = resolveHost(host, problems)
        ?: cachedPeerIp(host)?.also { android.util.Log.w("EasyTier", "using cached address $it for $host") }
        ?: error(tr(R.string.easytier_err_resolve, host) + if (problems.isEmpty()) "" else "（" + problems.joinToString("；") + "）")
    rememberPeerIp(host, ip)
    return "${m.groupValues[1].lowercase()}://$ip${m.groupValues[3]}${m.groupValues[4]}"
}

/** System resolver first, then plain DNS queries straight to public resolvers, then DNS over HTTPS. */
private fun resolveHost(host: String, problems: MutableList<String>): String? {
    runCatching {
        java.net.InetAddress.getAllByName(host).firstOrNull { it is java.net.Inet4Address }?.hostAddress
    }.onFailure { problems.add("system: ${it.javaClass.simpleName}") }.getOrNull()?.let { return it }
    for (server in listOf("223.5.5.5", "119.29.29.29", "114.114.114.114", "1.1.1.1")) {
        runCatching { queryDnsA(server, host) }
            .onFailure { problems.add("$server: ${it.javaClass.simpleName}") }
            .getOrNull()?.let { return it }
    }
    resolveByDoh(host, problems)?.let { return it }
    return null
}

private const val ET_DNS_CACHE_PREFIX = "easytier_dns_"
private fun cachedPeerIp(host: String): String? =
    McApp.appContext?.getSharedPreferences("download_settings", Context.MODE_PRIVATE)?.getString(ET_DNS_CACHE_PREFIX + host, null)?.takeIf { isValidIpv4(it) }
private fun rememberPeerIp(host: String, ip: String) {
    McApp.appContext?.getSharedPreferences("download_settings", Context.MODE_PRIVATE)?.edit()?.putString(ET_DNS_CACHE_PREFIX + host, ip)?.apply()
}

/** A bare UDP DNS "A" query (no TLS, no system resolver), so it works where the system DNS or HTTPS lookups do not. */
private fun queryDnsA(server: String, host: String): String? {
    val id = java.security.SecureRandom().nextInt(0x10000)
    val out = java.io.ByteArrayOutputStream()
    fun u16(v: Int) { out.write(v shr 8); out.write(v and 0xff) }
    u16(id); u16(0x0100); u16(1); u16(0); u16(0); u16(0)
    host.split('.').filter { it.isNotEmpty() }.forEach { label -> out.write(label.length); out.write(label.toByteArray(Charsets.US_ASCII)) }
    out.write(0); u16(1); u16(1)
    val query = out.toByteArray()
    java.net.DatagramSocket().use { socket ->
        socket.soTimeout = 3000
        socket.send(java.net.DatagramPacket(query, query.size, java.net.InetAddress.getByName(server), 53))
        val buf = ByteArray(1500)
        val packet = java.net.DatagramPacket(buf, buf.size)
        socket.receive(packet)
        val r = buf.copyOf(packet.length)
        if (r.size < 12 || ((r[0].toInt() and 0xff) shl 8 or (r[1].toInt() and 0xff)) != id) return null
        val answers = ((r[6].toInt() and 0xff) shl 8) or (r[7].toInt() and 0xff)
        var pos = 12
        fun skipName() {
            while (pos < r.size) {
                val len = r[pos].toInt() and 0xff
                if (len == 0) { pos++; return }
                if (len and 0xC0 == 0xC0) { pos += 2; return }
                pos += len + 1
            }
        }
        skipName(); pos += 4 // question: name + type + class
        repeat(answers) {
            skipName()
            if (pos + 10 > r.size) return null
            val type = ((r[pos].toInt() and 0xff) shl 8) or (r[pos + 1].toInt() and 0xff)
            val rdLen = ((r[pos + 8].toInt() and 0xff) shl 8) or (r[pos + 9].toInt() and 0xff)
            pos += 10
            if (type == 1 && rdLen == 4 && pos + 4 <= r.size) {
                return (0 until 4).joinToString(".") { (r[pos + it].toInt() and 0xff).toString() }
            }
            pos += rdLen
        }
    }
    return null
}

/** The system resolver is sometimes polluted or blocked; ask AliDNS over HTTPS (by IP, so no DNS is needed) instead. */
private fun resolveByDoh(host: String, problems: MutableList<String>): String? = runCatching {
    val conn = URL("https://223.5.5.5/resolve?type=A&name=" + java.net.URLEncoder.encode(host, "UTF-8")).openConnection() as HttpURLConnection
    conn.connectTimeout = 6000; conn.readTimeout = 6000
    val body = conn.inputStream.bufferedReader().use { it.readText() }
    val answers = JSONObject(body).optJSONArray("Answer") ?: return@runCatching null
    (0 until answers.length()).map { answers.getJSONObject(it) }
        .firstOrNull { it.optInt("type") == 1 && isValidIpv4(it.optString("data")) }?.optString("data")
}.onFailure { problems.add("DoH: ${it.javaClass.simpleName}") }.getOrNull()

/** What a Terracotta (Scaffolding) room host needs on top of a plain room; null for ordinary rooms. */
internal class ScaffoldingArgs(val port: Int, val minecraftPort: Int, val whitelist: Boolean, val kcp: Boolean)

internal fun easyTierArgs(room: EasyTierRoom, resolvedPeers: List<String>, secure: Boolean = false, scaffolding: ScaffoldingArgs? = null): List<String> = buildList {
    add("--no-tun")
    if (secure) add("--secure-mode")
    add("--no-listener") // a phone behind mobile data cannot be reached anyway, and a fixed port clashes with other EasyTier instances
    add("--network-name"); add(room.network)
    add("--network-secret"); add(room.secret)
    add("--ipv4"); add(if (scaffolding != null) ET_DEFAULT_IP else room.hostIp) // Terracotta guests expect the centre at 10.144.144.1
    add("--hostname"); add(if (scaffolding != null) ScaffoldingRoom.HOST_NAME_PREFIX + scaffolding.port else "mcserverone-host")
    add("--console-log-level"); add("info")
    if (scaffolding != null) {
        if (scaffolding.whitelist) {
            add("--tcp-whitelist"); add(scaffolding.port.toString())
            add("--tcp-whitelist"); add(scaffolding.minecraftPort.toString())
            add("--udp-whitelist"); add(scaffolding.minecraftPort.toString())
        }
        if (scaffolding.kcp) add("--enable-kcp-proxy")
    }
    resolvedPeers.forEach { add("-p"); add(it) }
}

/** Text a friend needs to join: network name, secret, and the address to type into Minecraft. */
internal fun easyTierInvite(room: EasyTierRoom, port: Int): String = tr(
    R.string.easytier_invite_text, room.network, room.secret, room.peers.joinToString("\n").ifBlank { "-" }, "${room.hostIp}:$port"
)

private val helpCache = java.util.concurrent.ConcurrentHashMap<String, String>()

/** `easytier-core --help`, cached per binary version. Older builds refuse unknown options and would not start, so options are only used when listed here. */
internal fun easyTierHelp(file: File): String = helpCache.getOrPut(file.absolutePath + file.lastModified()) {
    runCatching {
        val p = ProcessBuilder(file.absolutePath, "--help").redirectErrorStream(true).start()
        val out = StringBuilder()
        val reader = kotlin.concurrent.thread { runCatching { p.inputStream.bufferedReader().forEachLine { if (out.length < 60000) out.appendLine(it) } } }
        if (!p.waitFor(8, java.util.concurrent.TimeUnit.SECONDS)) { p.destroyForcibly(); return@runCatching "" }
        reader.join(1000)
        out.toString()
    }.getOrDefault("")
}

internal fun easyTierSupports(file: File, option: String): Boolean = easyTierHelp(file).contains(option)

/** Whether this easytier-core already knows `--secure-mode`. */
internal fun easyTierSupportsSecureMode(file: File): Boolean = easyTierSupports(file, "--secure-mode")

/**
 * Terracotta's public nodes are given as http(s) addresses that answer with the peer list. The bundled binary cannot resolve
 * names, so the list is fetched here and its addresses are handed over as IPs.
 */
internal fun fetchHttpPeers(url: String): List<String> {
    val conn = URL(url).openConnection() as HttpURLConnection
    conn.connectTimeout = 8000; conn.readTimeout = 8000; conn.instanceFollowRedirects = true
    conn.setRequestProperty("User-Agent", APP_USER_AGENT)
    if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
    val body = conn.inputStream.bufferedReader().use { it.readText().take(20000) }
    return Regex("(?:tcp|udp)://[^\\s\"',\\[\\]<>]+", RegexOption.IGNORE_CASE).findAll(body).map { it.value }.distinct().toList()
}

private fun smokeTestEasyTier(file: File): String {
    val p = ProcessBuilder(file.absolutePath, "--version").redirectErrorStream(true).start()
    val out = StringBuilder()
    val reader = kotlin.concurrent.thread { runCatching { p.inputStream.bufferedReader().forEachLine { if (out.length < 400) out.appendLine(it) } } }
    if (!p.waitFor(8, java.util.concurrent.TimeUnit.SECONDS)) { p.destroyForcibly(); error(tr(R.string.tunnel_manager_011)) }
    reader.join(1000)
    val text = out.toString().trim()
    if (p.exitValue() != 0 && text.isBlank()) error(tr(R.string.tunnel_manager_012, p.exitValue()))
    return text.lineSequence().firstOrNull().orEmpty()
}

private fun installEasyTierBinary(context: Context, source: java.io.InputStream, total: Long, progress: (Float) -> Unit): String {
    val target = easyTierFile(context)
    target.parentFile?.mkdirs()
    val temp = File(target.parentFile, "easytier-core.download")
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
        smokeTestEasyTier(temp)
        if (target.exists()) target.delete()
        if (!temp.renameTo(target)) error(tr(R.string.server_file_tools_184))
        return smokeTestEasyTier(target)
    } finally { temp.delete() }
}

/** Accepts the release .zip (easytier-core is inside) or the bare executable, told apart by the "PK" magic. */
private fun installEasyTierAuto(context: Context, source: java.io.InputStream, total: Long, progress: (Float) -> Unit): String {
    val input = java.io.BufferedInputStream(source)
    input.mark(4)
    val b0 = input.read(); val b1 = input.read()
    input.reset()
    if (b0 != 'P'.code || b1 != 'K'.code) return installEasyTierBinary(context, input, total, progress)
    val tmp = File(context.cacheDir, "easytier-extract.bin")
    try {
        java.util.zip.ZipInputStream(input).use { zip ->
            var found = false
            while (true) {
                val e = zip.nextEntry ?: break
                if (!e.isDirectory && e.name.substringAfterLast('/') == "easytier-core") {
                    tmp.outputStream().use { zip.copyTo(it) }; found = true; break
                }
            }
            if (!found) error(tr(R.string.easytier_err_no_core))
        }
        return tmp.inputStream().use { installEasyTierBinary(context, it, tmp.length(), progress) }
    } finally { tmp.delete() }
}

/** Finds the linux-aarch64 release zip of the newest EasyTier version. */
internal fun findEasyTierUrls(): List<String> {
    val body = githubApiText(ET_RELEASES_API)
    val assets = JSONObject(body).optJSONArray("assets") ?: return emptyList()
    val urls = mutableListOf<String>()
    for (i in 0 until assets.length()) {
        val a = assets.optJSONObject(i) ?: continue
        val name = a.optString("name"); val url = a.optString("browser_download_url")
        if (url.isNotBlank() && name.contains("linux-aarch64", true) && name.endsWith(".zip", true)) urls += url
    }
    return urls
}

internal fun downloadEasyTier(context: Context, url: String, progress: (Float) -> Unit): String {
    val conn = URL(url).openConnection() as HttpURLConnection
    conn.connectTimeout = 10000; conn.readTimeout = 30000; conn.instanceFollowRedirects = true
    conn.setRequestProperty("User-Agent", APP_USER_AGENT)
    if (conn.responseCode !in 200..299) error(tr(R.string.tunnel_manager_017, conn.responseCode))
    return CancellableInputStream(conn.inputStream) { ClientDownload.cancelled }.use { installEasyTierAuto(context, it, conn.contentLengthLong, progress) }
}

internal fun importEasyTier(context: Context, uri: Uri, progress: (Float) -> Unit): String {
    val input = context.contentResolver.openInputStream(uri) ?: error(tr(R.string.server_file_tools_007))
    return input.use { installEasyTierAuto(context, it, 0, progress) }
}

/** Turns a line of easytier-core output into a problem message when it points at a known failure. */
internal fun classifyEasyTierLine(line: String): String? {
    val l = line.lowercase()
    return when {
        l.contains("address already in use") -> tr(R.string.easytier_err_port)
        l.contains("secret") && (l.contains("mismatch") || l.contains("invalid")) -> tr(R.string.easytier_err_secret)
        else -> null
    }
}

/** Runs easytier-core once and returns its exit code. Called on the service's worker thread. */
internal fun runEasyTierOnce(context: Context, room: EasyTierRoom, hostPort: Int): Int {
    TunnelState.setStatus(R.string.tunnel_manager_042)
    val code = room.scaffoldingCode
    val peerList = if (code != null) (room.peers + ScaffoldingRoom.PUBLIC_NODES.filter { it !in room.peers }) else room.peers
    val resolved = mutableListOf<String>()
    var resolveError: Exception? = null
    for (peer in peerList) {
        try {
            if (peer.startsWith("http://", true) || peer.startsWith("https://", true)) {
                val found = fetchHttpPeers(peer).mapNotNull { runCatching { resolveEasyTierPeer(it) }.getOrNull() }
                if (found.isEmpty()) error(tr(R.string.easytier_log_http_peers_empty, peer))
                resolved += found
            } else resolved += resolveEasyTierPeer(peer)
        } catch (e: Exception) {
            resolveError = e
            TunnelState.append(tr(R.string.easytier_log_resolve_failed, e.message))
        }
    }
    // Some peers resolving is enough to start; only give up (and retry later) when none of the entered nodes could be resolved.
    if (resolved.isEmpty() && resolveError != null) {
        TunnelState.setProblem(tr(R.string.easytier_err_resolve_hint, resolveError.message), false)
        return -1
    }
    TunnelState.append("[EasyTier] peers: " + resolved.distinct().joinToString(", ").ifBlank { "(none)" })
    val bin = easyTierFile(context)
    // A Terracotta room also needs the small Scaffolding service, on a port that goes into this node's host name.
    var scaffolding: ScaffoldingServer? = null
    var scaffoldingArgs: ScaffoldingArgs? = null
    if (code != null) {
        val prefs = context.getSharedPreferences("download_settings", Context.MODE_PRIVATE)
        val server = ScaffoldingServer(tr(R.string.scaffolding_host_name), ScaffoldingServer.machineId(prefs)) {
            if (ServerRuntimeState.running) currentServerPort(context) ?: 25565 else null
        }
        val sp = try { server.start() } catch (e: Exception) {
            TunnelState.setProblem(tr(R.string.scaffolding_err_server, e.message), true); return -1
        }
        scaffolding = server
        val help = easyTierHelp(bin)
        scaffoldingArgs = ScaffoldingArgs(sp, hostPort, help.contains("--tcp-whitelist"), help.contains("--enable-kcp-proxy"))
        TunnelState.append(tr(R.string.scaffolding_log_started, code, sp))
    }
    try {
        return runEasyTierProcess(context, room, hostPort, bin, resolved.distinct(), scaffoldingArgs, code)
    } finally {
        scaffolding?.stop()
    }
}

private fun runEasyTierProcess(context: Context, room: EasyTierRoom, hostPort: Int, bin: File, resolved: List<String>, scaffoldingArgs: ScaffoldingArgs?, roomCode: String?): Int {
    // Known up front so the log scraper (which would pick up EasyTier's STUN server address) stays switched off; shown once running.
    TunnelState.knownAddresses = listOf(roomCode ?: "${room.hostIp}:$hostPort")
    val secure = room.secure && scaffoldingArgs == null && easyTierSupportsSecureMode(bin) // Terracotta clients do not use secure mode
    if (room.secure && scaffoldingArgs == null && !secure) TunnelState.append(tr(R.string.easytier_log_secure_unsupported))
    else if (secure) TunnelState.append(tr(R.string.easytier_log_secure_on))
    val builder = ProcessBuilder(listOf(bin.absolutePath) + easyTierArgs(room, resolved, secure, scaffoldingArgs)).directory(bin.parentFile).redirectErrorStream(true)
    builder.environment()["HOME"] = context.filesDir.absolutePath
    val child = builder.start()
    TunnelState.process = child
    TunnelState.append(tr(R.string.tunnel_manager_055))
    val begun = System.currentTimeMillis()
    // easytier-core gives no single "connected" line we can rely on, so staying alive for a few seconds counts as running.
    val ticker = kotlin.concurrent.thread(name = "easytier-ready") {
        try {
            Thread.sleep(6000)
            if (child.isAlive && !TunnelState.stopRequested) {
                TunnelState.setStatus(R.string.easytier_status_running); TunnelState.connected = true; TunnelState.setProblem(null)
                // The address friends type is the host's virtual IP and the server port. Without this the log scraper picked up
                // whatever "host:port" showed up next to a success message (e.g. EasyTier's own STUN server).
                TunnelState.publishKnownAddresses()
                val addr = roomCode ?: "${room.hostIp}:$hostPort"
                android.os.Handler(android.os.Looper.getMainLooper()).post { TunnelState.addresses.clear(); TunnelState.addresses.add(addr) }
            }
        } catch (_: InterruptedException) {}
    }
    child.inputStream.bufferedReader().forEachLine { line ->
        if (!TunnelState.stopRequested) classifyEasyTierLine(line)?.let { TunnelState.setProblem(it, true) }
        TunnelState.append(line)
    }
    val code = child.waitFor()
    ticker.interrupt()
    TunnelState.append(tr(R.string.tunnel_manager_059, code, (System.currentTimeMillis() - begun) / 1000))
    return code
}
