package com.mcserverone.app

import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray
import org.json.JSONObject
import java.io.DataInputStream
import java.io.EOFException
import java.net.ServerSocket
import java.net.Socket
import java.security.SecureRandom
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread

/**
 * 陶瓦联机（Terracotta）兼容：按公开的 Scaffolding 协议（MIT，Scaffolding-MC/Scaffolding-MC）充当“联机中心”（房主端）。
 * 玩家用 HMCL、PCL-CE、FCL、ZL2 等支持陶瓦的客户端输入房间码即可加入。本应用不包含、不链接陶瓦本体。
 *
 * 房间码 U/NNNN-NNNN-SSSS-SSSS：字符集 0-9 A-H J-N P-Z 共 34 个，按顺序读作 0..33，第一个字符为最低位的整数必须能被 7 整除。
 * EasyTier 网络名 = scaffolding-mc-NNNN-NNNN，网络密钥 = SSSS-SSSS，房主主机名 = scaffolding-mc-server-<脚手架端口>。
 */
internal object ScaffoldingRoom {
    const val ALPHABET = "0123456789ABCDEFGHJKLMNPQRSTUVWXYZ"
    const val NETWORK_PREFIX = "scaffolding-mc-"
    const val HOST_NAME_PREFIX = "scaffolding-mc-server-"
    /** The public EasyTier nodes Terracotta ships with; guests connect through them, so the host has to meet them there. */
    val PUBLIC_NODES = listOf("https://etnode.zkitefly.eu.org/node1", "https://etnode.zkitefly.eu.org/node2")

    private fun divisibleBy7(chars: String): Boolean {
        var acc = 0; var pow = 1
        for (c in chars) { acc = (acc + ALPHABET.indexOf(c) * pow) % 7; pow = pow * (34 % 7) % 7 }
        return acc == 0
    }

    /** 16 room characters (no dashes, upper case) or null when [input] is not a valid room code. */
    fun parseChars(input: String): String? {
        val text = input.trim().uppercase()
        val m = Regex("U/([0-9A-Z]{4})-([0-9A-Z]{4})-([0-9A-Z]{4})-([0-9A-Z]{4})").find(text) ?: return null
        val chars = m.groupValues.drop(1).joinToString("")
        if (chars.any { ALPHABET.indexOf(it) < 0 }) return null
        return chars.takeIf { divisibleBy7(it) }
    }

    fun generateChars(): String {
        val rnd = SecureRandom()
        while (true) {
            val chars = buildString { repeat(16) { append(ALPHABET[rnd.nextInt(34)]) } }
            if (divisibleBy7(chars)) return chars
        }
    }

    fun code(chars: String) = "U/" + chars.chunked(4).joinToString("-")
    fun networkName(chars: String) = NETWORK_PREFIX + chars.substring(0, 4) + "-" + chars.substring(4, 8)
    fun secret(chars: String) = chars.substring(8, 12) + "-" + chars.substring(12, 16)

    /** The room code of a stored room (network name + secret), or null when that room was not made from a room code. */
    fun codeOf(network: String, secret: String): String? {
        if (!network.startsWith(NETWORK_PREFIX)) return null
        val chars = (network.removePrefix(NETWORK_PREFIX) + secret).replace("-", "").uppercase()
        if (chars.length != 16 || chars.any { ALPHABET.indexOf(it) < 0 } || !divisibleBy7(chars)) return null
        return code(chars)
    }
}

private const val ET_MODE_PREF = "easytier_terracotta_mode"
private const val ET_SCAFFOLD_KEY_ID = "easytier_scaffolding" // Keystore slot of the room code characters (the whole code is the secret)

/**
 * Plain EasyTier rooms and Terracotta rooms are kept side by side; this says which one is active.
 * An early build stored a Terracotta room in the plain slot: it is moved over once.
 */
internal fun easyTierTerracottaMode(prefs: SharedPreferences): Boolean {
    if (!prefs.contains(ET_MODE_PREF)) {
        val network = prefs.getString("easytier_network", "").orEmpty()
        val old = ScaffoldingRoom.codeOf(network, loadTunnelKey(prefs, EASYTIER_ID))?.let { ScaffoldingRoom.parseChars(it) }
        if (old != null && saveTunnelKey(prefs, ET_SCAFFOLD_KEY_ID, old)) {
            prefs.edit().remove("easytier_network").putBoolean(ET_MODE_PREF, true).apply()
        } else prefs.edit().putBoolean(ET_MODE_PREF, false).apply()
    }
    return prefs.getBoolean(ET_MODE_PREF, false)
}

private const val ET_SCAFFOLD_PEERS_PREF = "easytier_peers_terracotta"
internal val SCAFFOLDING_DEFAULT_PEERS get() = ScaffoldingRoom.PUBLIC_NODES.joinToString("\n")

/** Nodes of a Terracotta room: Terracotta's own public nodes unless the user changed them (guests connect through these). */
internal fun loadScaffoldingPeers(prefs: SharedPreferences): String =
    prefs.getString(ET_SCAFFOLD_PEERS_PREF, null)?.takeIf { it.isNotBlank() } ?: SCAFFOLDING_DEFAULT_PEERS
internal fun saveScaffoldingPeers(prefs: SharedPreferences, v: String) { prefs.edit().putString(ET_SCAFFOLD_PEERS_PREF, v.trim()).apply() }

internal fun loadScaffoldingChars(prefs: SharedPreferences): String? {
    val chars = loadTunnelKey(prefs, ET_SCAFFOLD_KEY_ID).uppercase()
    return chars.takeIf { it.length == 16 && ScaffoldingRoom.parseChars(ScaffoldingRoom.code(it)) != null }
}

/** Stores a Terracotta room and makes it the active one. The plain room is left alone. */
internal fun saveScaffoldingRoom(prefs: SharedPreferences, chars: String): Boolean {
    if (!saveTunnelKey(prefs, ET_SCAFFOLD_KEY_ID, chars)) return false
    prefs.edit().putBoolean(ET_MODE_PREF, true).apply()
    return true
}

internal fun createScaffoldingRoom(prefs: SharedPreferences): Boolean = saveScaffoldingRoom(prefs, ScaffoldingRoom.generateChars())

/** Switches between the plain and the Terracotta room, making the missing one first. Returns false when that could not be stored. */
internal fun switchEasyTierMode(prefs: SharedPreferences, terracotta: Boolean): Boolean {
    easyTierTerracottaMode(prefs)
    if (terracotta) {
        if (loadScaffoldingChars(prefs) == null) return createScaffoldingRoom(prefs)
        prefs.edit().putBoolean(ET_MODE_PREF, true).apply(); return true
    }
    prefs.edit().putBoolean(ET_MODE_PREF, false).apply()
    if (loadEasyTierNetwork(prefs).isBlank() || loadTunnelKey(prefs, EASYTIER_ID).isBlank()) return createEasyTierRoom(prefs)
    return true
}

internal val EasyTierRoom.scaffoldingCode: String? get() = ScaffoldingRoom.codeOf(network, secret)

/** Players currently in the room, for the UI (refreshed from the Scaffolding server's heartbeats). */
internal object ScaffoldingState {
    val players = mutableStateListOf<String>()
}

/**
 * The small TCP service every Scaffolding room host runs. Requests: u8 kindLen | kind | u32 bodyLen | body; responses: u8 status | u32 bodyLen | body
 * (big endian). Guests keep one connection open and send a `c:player_ping` heartbeat every few seconds.
 */
internal class ScaffoldingServer(
    private val hostName: String,
    private val machineId: String,
    private val minecraftPort: () -> Int?,
) {
    private class Guest(var name: String, val vendor: String, var lastSeen: Long)

    private var socket: ServerSocket? = null
    private val guests = ConcurrentHashMap<String, Guest>()
    @Volatile private var stopped = false
    val port: Int get() = socket?.localPort ?: -1

    fun start(): Int {
        // Any free port above 1024 is fine: the guests learn it from this node's host name.
        val s = ServerSocket(0)
        socket = s
        thread(name = "scaffolding-accept", isDaemon = true) {
            while (!stopped) {
                val client = try { s.accept() } catch (_: Exception) { break }
                thread(name = "scaffolding-client", isDaemon = true) { serve(client) }
            }
        }
        thread(name = "scaffolding-roster", isDaemon = true) {
            while (!stopped) { publish(); try { Thread.sleep(2000) } catch (_: InterruptedException) { break } }
        }
        return s.localPort
    }

    fun stop() {
        stopped = true
        runCatching { socket?.close() }
        guests.clear()
        android.os.Handler(android.os.Looper.getMainLooper()).post { ScaffoldingState.players.clear() }
    }

    private fun publish() {
        val now = System.currentTimeMillis()
        guests.entries.removeIf { now - it.value.lastSeen > GUEST_TIMEOUT_MS }
        val names = listOf(hostName) + guests.values.map { it.name }
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            if (ScaffoldingState.players.toList() != names) { ScaffoldingState.players.clear(); ScaffoldingState.players.addAll(names) }
        }
    }

    private fun serve(client: Socket) {
        client.use {
            it.soTimeout = 60_000
            val input = DataInputStream(it.getInputStream().buffered())
            val output = it.getOutputStream()
            try {
                while (!stopped) {
                    val kindLength = input.readUnsignedByte()
                    val kind = ByteArray(kindLength).also { input.readFully(it) }.toString(Charsets.UTF_8)
                    val bodyLength = input.readInt()
                    if (bodyLength < 0 || bodyLength > MAX_BODY) return
                    val body = ByteArray(bodyLength).also { input.readFully(it) }
                    val (status, data) = try { handle(kind, body) } catch (e: Exception) { 255 to (e.message ?: e.javaClass.simpleName).toByteArray() }
                    val frame = java.io.ByteArrayOutputStream(5 + data.size)
                    frame.write(status)
                    frame.write(java.nio.ByteBuffer.allocate(4).putInt(data.size).array())
                    frame.write(data)
                    output.write(frame.toByteArray()); output.flush()
                }
            } catch (_: EOFException) {
            } catch (_: java.io.IOException) {
            }
        }
    }

    private fun handle(kind: String, body: ByteArray): Pair<Int, ByteArray> = when (kind) {
        "c:ping" -> 0 to body
        "c:protocols" -> 0 to PROTOCOLS.joinToString("\u0000").toByteArray()
        "c:server_port" -> {
            val p = minecraftPort()
            if (p == null) 32 to ByteArray(0) else 0 to byteArrayOf((p shr 8).toByte(), p.toByte())
        }
        "c:player_ping" -> {
            val json = JSONObject(String(body, Charsets.UTF_8))
            val id = json.getString("machine_id")
            if (id == machineId) error("machine_id conflicts with the host")
            val name = json.getString("name"); val vendor = json.getString("vendor")
            val g = guests.getOrPut(id) { Guest(name, vendor, 0) }
            g.name = name; g.lastSeen = System.currentTimeMillis()
            0 to ByteArray(0)
        }
        "c:player_profiles_list" -> {
            val list = JSONArray()
            list.put(JSONObject().put("name", hostName).put("machine_id", machineId).put("vendor", VENDOR).put("kind", "HOST"))
            guests.forEach { (id, g) -> list.put(JSONObject().put("name", g.name).put("machine_id", id).put("vendor", g.vendor).put("kind", "GUEST")) }
            0 to list.toString().toByteArray()
        }
        else -> 255 to "Requested protocol hasn't been implemented.".toByteArray()
    }

    companion object {
        const val VENDOR = "McServerOne"
        private const val MAX_BODY = 64 * 1024
        private const val GUEST_TIMEOUT_MS = 20_000L
        private val PROTOCOLS = listOf("c:ping", "c:protocols", "c:server_port", "c:player_ping", "c:player_profiles_list")

        /** A random per-install id; the protocol only needs it to be stable and unlikely to collide. */
        fun machineId(prefs: SharedPreferences): String =
            prefs.getString("scaffolding_machine_id", null) ?: UUID.randomUUID().toString().replace("-", "").also {
                prefs.edit().putString("scaffolding_machine_id", it).apply()
            }
    }
}
