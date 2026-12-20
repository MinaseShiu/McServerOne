package com.mcserverone.app

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

internal const val SAKURA_ID = "sakura"
internal const val OPENFRP_ID = "openfrp"
private const val PROVIDER_PREF = "tunnel_provider"

internal fun currentProviderId(prefs: SharedPreferences): String =
    prefs.getString(PROVIDER_PREF, null)?.takeIf { id -> id == EASYTIER_ID || TunnelProviders.all.any { it.id == id } } ?: SAKURA_ID

internal fun saveCurrentProvider(prefs: SharedPreferences, id: String) {
    prefs.edit().putString(PROVIDER_PREF, id).apply()
}

/** What the app needs to know about one frp service: how to sign in, list tunnels, download and launch its client. */
internal interface TunnelProvider {
    val id: String
    val displayName: String
    val siteUrl: String
    /** What the credential is called on the provider's site, e.g. "访问密钥". */
    val keyLabel: String
    val keyGuide: String
    fun createGuide(localPort: Int): String
    /** Lists the account's tunnels; a rejected credential must surface as an error starting with "HTTP 401". */
    fun fetchTunnels(key: String): List<TunnelInfo>
    fun check(key: String): KeyCheck = checkKeyWith(key) { fetchTunnels(key) }
    /** Arguments for frpc; may write a temporary config first (removed by [cleanup]). */
    fun launchArgs(context: Context, key: String, ids: String): List<String>
    fun cleanup(context: Context) {}
    /** Client downloads for this phone, best first, each with whether it is an Android build (false = generic Linux build). */
    fun findClientUrls(): List<Pair<String, Boolean>>
}

internal object TunnelProviders {
    val all: List<TunnelProvider> = listOf(SakuraProvider, OpenFrpProvider)
    fun get(id: String): TunnelProvider = all.firstOrNull { it.id == id } ?: SakuraProvider
}

internal object SakuraProvider : TunnelProvider {
    override val id = SAKURA_ID
    override val displayName = "SakuraFrp"
    override val siteUrl = "https://www.natfrp.com/"
    override val keyLabel get() = tr(R.string.tunnel_providers_001)
    override val keyGuide get() = tr(R.string.tunnel_providers_002)
    override fun createGuide(localPort: Int) =
        tr(R.string.tunnel_providers_003, localPort)
    override fun fetchTunnels(key: String) = fetchSakuraTunnels(key)
    override fun check(key: String) = checkSakuraKey(key)
    override fun launchArgs(context: Context, key: String, ids: String) = listOf("-f", "$key:$ids")
    override fun findClientUrls() = listOfNotNull(findSakuraFrpcUrl())
}

internal object OpenFrpProvider : TunnelProvider {
    override val id = OPENFRP_ID
    override val displayName = "OpenFrp"
    override val siteUrl = "https://console.openfrp.net/"
    override val keyLabel get() = tr(R.string.tunnel_providers_004)
    override val keyGuide get() = tr(R.string.tunnel_providers_005)
    override fun createGuide(localPort: Int) =
        tr(R.string.tunnel_providers_006, localPort)

    override fun fetchTunnels(key: String): List<TunnelInfo> {
        val conn = URL("https://api.openfrp.net/api?action=getallproxies&user=" + java.net.URLEncoder.encode(key, "UTF-8")).openConnection() as HttpURLConnection
        conn.connectTimeout = 10000; conn.readTimeout = 15000
        conn.setRequestProperty("User-Agent", APP_USER_AGENT)
        val code = conn.responseCode
        val body = runCatching { (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.readText() }.getOrNull().orEmpty()
        if (code !in 200..299) error("HTTP $code ${body.take(120)}")
        val root = runCatching { JSONObject(body) }.getOrNull() ?: error(tr(R.string.tunnel_providers_007))
        if (!root.optBoolean("success", false)) {
            // The docs list no error format; a refused key is the only realistic failure of this call.
            val status = root.optInt("status", 401)
            if (status in 500..599) error(root.optString("message").ifBlank { tr(R.string.tunnel_providers_008) })
            error("HTTP 401 ${root.optString("message")}")
        }
        val nodes = root.optJSONArray("data") ?: return emptyList()
        val out = mutableListOf<TunnelInfo>()
        for (i in 0 until nodes.length()) {
            val n = nodes.optJSONObject(i) ?: continue
            val proxies = n.optJSONArray("proxies") ?: continue
            for (j in 0 until proxies.length()) {
                val t = proxies.optJSONObject(j) ?: continue
                out += TunnelInfo(
                    id = t.optInt("id"), name = t.optString("name"), type = t.optString("type").uppercase(),
                    localPort = t.optString("local").substringAfterLast(':', ""),
                    address = t.optString("remote").takeIf { it.isNotBlank() && it != "null" },
                    node = n.optString("node")
                )
            }
        }
        return out
    }

    override fun launchArgs(context: Context, key: String, ids: String) = listOf("-u", key, "-p", ids)

    override fun findClientUrls(): List<Pair<String, Boolean>> {
        val conn = URL("https://api.openfrp.net/commonQuery/get?key=software").openConnection() as HttpURLConnection
        conn.connectTimeout = 10000; conn.readTimeout = 15000
        conn.setRequestProperty("User-Agent", APP_USER_AGENT)
        val text = conn.inputStream.bufferedReader().use { it.readText() }
        val data = runCatching { JSONObject(text).optJSONObject("data") }.getOrNull()
        val versions = listOfNotNull(data?.optString("latest_full"), data?.optString("latest")).filter { it.isNotBlank() && it != "null" }.distinct()
        if (versions.isEmpty()) return emptyList()
        // The response lists the mirrors it wants clients to use; the documented ZGIT one is the fallback.
        val sources = buildList {
            val arr = data?.optJSONArray("source")
            if (arr != null) for (i in 0 until arr.length()) arr.optJSONObject(i)?.optString("value")?.takeIf { it.startsWith("http") }?.let { add(it.trimEnd('/')) }
            add("https://r.zyghit.cn/download/client")
        }.distinct()
        // An Android build is tried first in case one is published; the Linux arm64 one (checked and test-run
        // before it is accepted) is the fallback.
        return versions.flatMap { v -> sources.map { src -> "$src/$v/frpc_android_arm64.tar.gz" to true } } +
            versions.flatMap { v -> sources.map { src -> "$src/$v/frpc_linux_arm64.tar.gz" to false } }
    }
}
