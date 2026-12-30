package com.mcserverone.app

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket

/** Result of one public-address diagnosis. Nothing here is a credential; it only describes the network. */
internal data class DirectReport(
    val transport: String,            // "wifi", "cellular", "other", "none"
    val localV4: List<String>,
    val globalV6: List<String>,
    val publicV4: String?,
    val publicV6: String?,
    val cgnat: Boolean,
    val behindNat: Boolean,
    val v6Listening: Boolean?         // null = not tested (server not running / no IPv6)
)

private fun isCgnat(a: Inet4Address): Boolean {
    val b = a.address
    return (b[0].toInt() and 0xFF) == 100 && (b[1].toInt() and 0xC0) == 64
}

private fun isGlobalV6(a: Inet6Address): Boolean {
    if (a.isLoopbackAddress || a.isLinkLocalAddress || a.isSiteLocalAddress || a.isMulticastAddress || a.isAnyLocalAddress) return false
    val first = a.address[0].toInt() and 0xFF
    return first and 0xFE != 0xFC && first and 0xE0 == 0x20 // 2000::/3 only (excludes fc00::/7 unique-local)
}

internal fun detectTransport(context: Context): String = runCatching {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return@runCatching "none"
    when {
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "cellular"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "other"
        else -> "other"
    }
}.getOrDefault("other")

internal fun fetchIp(urls: List<String>, v6: Boolean): String? {
    for (u in urls) {
        val text = runCatching { httpGetText(u, connectMs = 6000, readMs = 8000).trim() }.getOrNull() ?: continue
        val line = text.lineSequence().firstOrNull()?.trim().orEmpty()
        val ok = if (v6) line.contains(':') && line.length < 46 && line.all { it.isLetterOrDigit() || it == ':' || it == '.' }
        else Regex("""\d{1,3}(\.\d{1,3}){3}""").matches(line)
        if (ok) return line
    }
    return null
}

/** Blocking; call from an IO dispatcher. [serverPort] with [serverRunning] enables the local IPv6 listen test. */
internal fun runDirectDiagnosis(context: Context, serverPort: Int?, serverRunning: Boolean): DirectReport {
    val v4 = mutableListOf<Inet4Address>()
    val v6 = mutableListOf<Inet6Address>()
    runCatching {
        for (nif in NetworkInterface.getNetworkInterfaces().toList()) {
            if (!nif.isUp || nif.isLoopback) continue
            for (addr in nif.inetAddresses.toList()) {
                if (addr is Inet4Address && !addr.isLoopbackAddress) v4 += addr
                if (addr is Inet6Address && isGlobalV6(addr)) v6 += addr
            }
        }
    }
    val pubV4 = fetchIp(listOf("https://4.ipw.cn", "https://api.ipify.org", "https://ipv4.icanhazip.com"), false)
    val pubV6 = if (v6.isEmpty()) null else fetchIp(listOf("https://6.ipw.cn", "https://api6.ipify.org", "https://ipv6.icanhazip.com"), true)
    val localV4Text = v4.map { it.hostAddress.orEmpty() }
    val cgnat = v4.any { isCgnat(it) } || (pubV4 != null && runCatching { isCgnat(InetAddress.getByName(pubV4) as Inet4Address) }.getOrDefault(false))
    val behindNat = pubV4 != null && localV4Text.none { it == pubV4 }
    val listening = if (serverRunning && serverPort != null && v6.isNotEmpty()) runCatching {
        Socket().use { it.connect(InetSocketAddress(v6.first(), serverPort), 2000); true }
    }.getOrDefault(false) else null
    return DirectReport(
        transport = detectTransport(context),
        localV4 = localV4Text,
        globalV6 = v6.map { it.hostAddress.orEmpty().substringBefore('%') },
        publicV4 = pubV4,
        publicV6 = pubV6,
        cgnat = cgnat,
        behindNat = behindNat,
        v6Listening = listening
    )
}
