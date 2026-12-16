package com.mcserverone.app

import android.content.SharedPreferences
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

internal const val SAKURA_ID = "sakura"
internal const val OPENFRP_ID = "openfrp"
private const val PROVIDER_PREF = "tunnel_provider"

internal fun currentProviderId(prefs: SharedPreferences): String =
    prefs.getString(PROVIDER_PREF, null)?.takeIf { id -> TunnelProviders.all.any { it.id == id } } ?: SAKURA_ID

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
    fun launchArgs(key: String, ids: String): List<String>
    /** A client download for this phone and whether it is an Android build (false = generic Linux build). */
    fun findClientUrl(): Pair<String, Boolean>?
}

internal object TunnelProviders {
    val all: List<TunnelProvider> = listOf(SakuraProvider, OpenFrpProvider)
    fun get(id: String): TunnelProvider = all.firstOrNull { it.id == id } ?: SakuraProvider
}

internal object SakuraProvider : TunnelProvider {
    override val id = SAKURA_ID
    override val displayName = "SakuraFrp"
    override val siteUrl = "https://www.natfrp.com/"
    override val keyLabel = "访问密钥"
    override val keyGuide = "1. 点下面的按钮打开 SakuraFrp 官网并登录\n2. 在“用户信息”里找到“访问密钥”并复制\n3. 回到这里点“设置”粘贴。密钥经系统密钥库加密，只保存在本机。"
    override fun createGuide(localPort: Int) =
        "在官网的隧道页面新建隧道：类型选 TCP，本地地址填 127.0.0.1，本地端口填 $localPort（当前服务器的 server-port），节点任选一个可用的。创建后回到这里点“刷新”，再勾选它。"
    override fun fetchTunnels(key: String) = fetchSakuraTunnels(key)
    override fun check(key: String) = checkSakuraKey(key)
    override fun launchArgs(key: String, ids: String) = listOf("-f", "$key:$ids")
    override fun findClientUrl() = findSakuraFrpcUrl()
}

internal object OpenFrpProvider : TunnelProvider {
    override val id = OPENFRP_ID
    override val displayName = "OpenFrp"
    override val siteUrl = "https://console.openfrp.net/"
    override val keyLabel = "授权令牌"
    override val keyGuide = "1. 点下面的按钮打开 OpenFrp 控制台并登录\n2. 在控制台里找到“第三方客户端安全登录”，复制其中的 Authorization 值\n3. 回到这里点“设置”粘贴。令牌最长 30 天有效，过期后需要重新复制。令牌经系统密钥库加密，只保存在本机。"
    override fun createGuide(localPort: Int) =
        "在控制台的“隧道列表”里新建隧道：类型选 TCP（Minecraft Java 版），本地地址填 127.0.0.1，本地端口填 $localPort（当前服务器的 server-port），选一个可用节点。创建后回到这里点“刷新”，再勾选它。"

    private val authWords = listOf("登录", "授权", "令牌", "token", "authorization", "unauthorized", "过期", "未登录")

    override fun fetchTunnels(key: String): List<TunnelInfo> {
        val conn = URL("https://api.openfrp.net/frp/api/getUserProxies").openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.connectTimeout = 10000; conn.readTimeout = 15000
        conn.setRequestProperty("Authorization", key)
        conn.setRequestProperty("User-Agent", APP_USER_AGENT)
        conn.setRequestProperty("Content-Type", "application/json")
        val code = conn.responseCode
        val body = runCatching { (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.readText() }.getOrNull().orEmpty()
        if (code !in 200..299) error("HTTP $code ${body.take(120)}")
        val root = runCatching { JSONObject(body) }.getOrNull() ?: error("返回内容无法解析")
        val msg = root.optString("msg")
        if (!root.optBoolean("flag", false)) {
            if (authWords.any { msg.contains(it, ignoreCase = true) }) error("HTTP 401 $msg")
            error(msg.ifBlank { "OpenFrp 返回失败" })
        }
        val list = root.optJSONObject("data")?.optJSONArray("list") ?: return emptyList()
        return (0 until list.length()).mapNotNull { list.optJSONObject(it) }.map { t ->
            val host = t.optString("connectAddress").takeIf { it.isNotBlank() && it != "null" }
            val remote = if (t.isNull("remotePort")) "" else t.opt("remotePort")?.toString().orEmpty()
            TunnelInfo(
                id = t.optInt("id"), name = t.optString("proxyName"), type = t.optString("proxyType").uppercase(),
                localPort = if (t.isNull("localPort")) "" else t.opt("localPort")?.toString().orEmpty(),
                address = when {
                    host != null && remote.matches(Regex("\\d{2,5}")) -> "$host:$remote"
                    host != null -> host
                    else -> null
                },
                node = t.optString("friendlyNode")
            )
        }
    }

    override fun launchArgs(key: String, ids: String) = listOf("-u", key, "-p", ids)

    override fun findClientUrl(): Pair<String, Boolean>? {
        val conn = URL("https://api.openfrp.net/commonQuery/get?key=software").openConnection() as HttpURLConnection
        conn.connectTimeout = 10000; conn.readTimeout = 15000
        conn.setRequestProperty("User-Agent", APP_USER_AGENT)
        val text = conn.inputStream.bufferedReader().use { it.readText() }
        val version = Regex("\"latest_full\"\\s*:\\s*\"([^\"]+)\"").find(text)?.groupValues?.get(1) ?: return null
        // OpenFrp publishes no Android build; the Linux arm64 one is checked and test-run before it is accepted.
        return "https://r.zyghit.cn/download/client/$version/frpc_linux_arm64.tar.gz" to false
    }
}
