package com.mcserverone.app

import android.content.Context
import android.net.wifi.WifiManager
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.SocketTimeoutException
import java.net.URL

/** A router's WAN connection service found through UPnP IGD. */
internal data class UpnpGateway(val controlUrl: String, val serviceType: String, val localIp: String)

internal class UpnpException(message: String) : Exception(message)

/** Minimal UPnP-IGD client: discover, read external IP, add/remove a TCP port mapping. Blocking; use on an IO dispatcher. */
internal object Upnp {
    private const val MAPPING_NAME = "MSO Minecraft"

    fun discover(context: Context): UpnpGateway {
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val lock = runCatching { wifi?.createMulticastLock("mso-upnp")?.apply { setReferenceCounted(false); acquire() } }.getOrNull()
        try {
            val locations = ssdpSearch()
            if (locations.isEmpty()) throw UpnpException(tr(R.string.upnp_err_no_gateway))
            for (loc in locations) {
                val gw = runCatching { readGateway(loc) }.getOrNull()
                if (gw != null) return gw
            }
            throw UpnpException(tr(R.string.upnp_err_no_service))
        } finally {
            runCatching { lock?.release() }
        }
    }

    private fun ssdpSearch(): List<String> {
        val found = LinkedHashSet<String>()
        val targets = listOf("urn:schemas-upnp-org:device:InternetGatewayDevice:1", "urn:schemas-upnp-org:device:InternetGatewayDevice:2", "upnp:rootdevice")
        DatagramSocket().use { socket ->
            socket.soTimeout = 1200
            val group = InetSocketAddress(InetAddress.getByName("239.255.255.250"), 1900)
            for (st in targets) {
                val msg = ("M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nMAN: \"ssdp:discover\"\r\nMX: 2\r\nST: $st\r\n\r\n").toByteArray()
                runCatching { socket.send(DatagramPacket(msg, msg.size, group)) }
            }
            val end = System.currentTimeMillis() + 3500
            val buf = ByteArray(2048)
            while (System.currentTimeMillis() < end) {
                try {
                    val p = DatagramPacket(buf, buf.size)
                    socket.receive(p)
                    val text = String(p.data, 0, p.length)
                    Regex("(?im)^location:\\s*(\\S+)").find(text)?.groupValues?.get(1)?.let { found += it }
                } catch (_: SocketTimeoutException) {
                    if (found.isNotEmpty()) break
                }
            }
        }
        return found.toList()
    }

    private fun readGateway(location: String): UpnpGateway? {
        val xml = httpGetText(location, connectMs = 4000, readMs = 6000)
        val services = Regex("(?s)<service>(.*?)</service>").findAll(xml).map { it.groupValues[1] }
        for (s in services) {
            val type = Regex("<serviceType>\\s*(.*?)\\s*</serviceType>").find(s)?.groupValues?.get(1) ?: continue
            if (!type.contains("WANIPConnection") && !type.contains("WANPPPConnection")) continue
            val control = Regex("<controlURL>\\s*(.*?)\\s*</controlURL>").find(s)?.groupValues?.get(1) ?: continue
            val base = URL(location)
            val controlUrl = URL(base, control).toString()
            val local = DatagramSocket().use { it.connect(InetAddress.getByName(base.host), base.port.takeIf { p -> p > 0 } ?: 80); it.localAddress.hostAddress.orEmpty() }
            return UpnpGateway(controlUrl, type, local)
        }
        return null
    }

    private fun soap(gw: UpnpGateway, action: String, args: String): String {
        val body = "<?xml version=\"1.0\"?><s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\">" +
            "<s:Body><u:$action xmlns:u=\"${gw.serviceType}\">$args</u:$action></s:Body></s:Envelope>"
        val c = (URL(gw.controlUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; doOutput = true; connectTimeout = 5000; readTimeout = 8000
            setRequestProperty("Content-Type", "text/xml; charset=\"utf-8\"")
            setRequestProperty("SOAPAction", "\"${gw.serviceType}#$action\"")
        }
        try {
            c.outputStream.use { it.write(body.toByteArray()) }
            val code = c.responseCode
            val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val err = Regex("<errorCode>(.*?)</errorCode>").find(text)?.groupValues?.get(1)
                val desc = Regex("<errorDescription>(.*?)</errorDescription>").find(text)?.groupValues?.get(1)
                throw UpnpException(tr(R.string.upnp_err_router, listOfNotNull(err, desc).joinToString(" ").ifBlank { "HTTP $code" }))
            }
            return text
        } finally {
            c.disconnect()
        }
    }

    fun externalIp(gw: UpnpGateway): String? =
        Regex("<NewExternalIPAddress>(.*?)</NewExternalIPAddress>").find(soap(gw, "GetExternalIPAddress", ""))?.groupValues?.get(1)?.takeIf { it.isNotBlank() }

    fun addMapping(gw: UpnpGateway, port: Int) {
        fun args(lease: Int) = "<NewRemoteHost></NewRemoteHost><NewExternalPort>$port</NewExternalPort><NewProtocol>TCP</NewProtocol>" +
            "<NewInternalPort>$port</NewInternalPort><NewInternalClient>${gw.localIp}</NewInternalClient><NewEnabled>1</NewEnabled>" +
            "<NewPortMappingDescription>$MAPPING_NAME</NewPortMappingDescription><NewLeaseDuration>$lease</NewLeaseDuration>"
        // Some routers refuse a permanent lease (error 725); retry with a finite one.
        try { soap(gw, "AddPortMapping", args(0)) } catch (e: UpnpException) { soap(gw, "AddPortMapping", args(7200)) }
    }

    fun removeMapping(gw: UpnpGateway, port: Int) {
        soap(gw, "DeletePortMapping", "<NewRemoteHost></NewRemoteHost><NewExternalPort>$port</NewExternalPort><NewProtocol>TCP</NewProtocol>")
    }
}

internal fun isPrivateOrCgnatV4(ip: String): Boolean {
    val p = ip.split('.').mapNotNull { it.toIntOrNull() }
    if (p.size != 4) return false
    return p[0] == 10 || (p[0] == 172 && p[1] in 16..31) || (p[0] == 192 && p[1] == 168) || (p[0] == 100 && p[1] in 64..127)
}
