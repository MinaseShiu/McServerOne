package com.mcserverone.app

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

internal const val SAKURA_ID = "sakura"
internal const val OPENFRP_ID = "openfrp"
internal const val CHMLFRP_ID = "chmlfrp"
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
    /** True when the tunnel list may be unavailable for this credential, so tunnel ids can also be typed in by hand. */
    val manualTunnelIds: Boolean get() = false
    /** Arguments for frpc; may write a temporary config first (removed by [cleanup]). */
    fun launchArgs(context: Context, key: String, ids: String): List<String>
    fun cleanup(context: Context) {}
    /** Client downloads for this phone, best first, each with whether it is an Android build (false = generic Linux build). */
    fun findClientUrls(): List<Pair<String, Boolean>>
}

internal object TunnelProviders {
    val all: List<TunnelProvider> = listOf(SakuraProvider, OpenFrpProvider, ChmlFrpProvider)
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
    override fun launchArgs(context: Context, key: String, ids: String) = listOf("-f", "$key:$ids")
    override fun findClientUrls() = listOfNotNull(findSakuraFrpcUrl())
}

internal object OpenFrpProvider : TunnelProvider {
    override val id = OPENFRP_ID
    override val displayName = "OpenFrp"
    override val siteUrl = "https://console.openfrp.net/"
    override val keyLabel = "用户密钥"
    override val keyGuide = "1. 点下面的按钮打开 OpenFrp 控制台并登录\n2. 在个人中心找到“用户密钥”（32 位字符）并复制\n3. 回到这里点“设置”粘贴。OpenFrp 已不再支持直接用密钥换登录凭证，所以这里只用密钥读取隧道、启动 frpc。密钥经系统密钥库加密，只保存在本机。"
    override fun createGuide(localPort: Int) =
        "在控制台的“隧道列表”里新建隧道：类型选 TCP（Minecraft Java 版），本地地址填 127.0.0.1，本地端口填 $localPort（当前服务器的 server-port），选一个可用节点。创建后回到这里点“刷新”，再勾选它。"

    override fun fetchTunnels(key: String): List<TunnelInfo> {
        val conn = URL("https://api.openfrp.net/api?action=getallproxies&user=" + java.net.URLEncoder.encode(key, "UTF-8")).openConnection() as HttpURLConnection
        conn.connectTimeout = 10000; conn.readTimeout = 15000
        conn.setRequestProperty("User-Agent", APP_USER_AGENT)
        val code = conn.responseCode
        val body = runCatching { (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.readText() }.getOrNull().orEmpty()
        if (code !in 200..299) error("HTTP $code ${body.take(120)}")
        val root = runCatching { JSONObject(body) }.getOrNull() ?: error("返回内容无法解析")
        if (!root.optBoolean("success", false)) {
            // The docs list no error format; a refused key is the only realistic failure of this call.
            val status = root.optInt("status", 401)
            if (status in 500..599) error(root.optString("message").ifBlank { "OpenFrp 服务异常" })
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

internal object ChmlFrpProvider : TunnelProvider {
    override val id = CHMLFRP_ID
    override val displayName = "ChmlFrp"
    override val siteUrl = "https://panel.chmlfrp.net/"
    override val keyLabel = "用户密钥"
    override val keyGuide = "1. 点下面的按钮打开 ChmlFrp 面板并登录\n2. 在“隧道管理”里生成配置文件，复制其中 user = \"…\" 引号里的那串字符（24 位用户密钥）\n3. 回到这里点“设置”粘贴。密钥经系统密钥库加密，只保存在本机。\n隧道 ID 在面板的隧道列表里，到“隧道”页手动填写。"
    override fun createGuide(localPort: Int) =
        "在面板的“隧道管理”里新建隧道：类型选 TCP，本地地址填 127.0.0.1，本地端口填 $localPort（当前服务器的 server-port），选一个可用节点。创建后回到这里点“刷新”，再勾选它。"

    private const val BASE = "https://cf-v2.uapis.cn"
    private val authWords = listOf("令牌", "token", "登录", "认证", "授权", "unauthorized")

    private fun get(path: String, vararg params: Pair<String, String>): JSONObject {
        val q = params.joinToString("&") { it.first + "=" + java.net.URLEncoder.encode(it.second, "UTF-8") }
        val conn = URL("$BASE/$path?$q").openConnection() as HttpURLConnection
        conn.connectTimeout = 10000; conn.readTimeout = 15000
        conn.setRequestProperty("User-Agent", APP_USER_AGENT)
        val code = conn.responseCode
        val body = runCatching { (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.readText() }.getOrNull().orEmpty()
        val root = runCatching { JSONObject(body) }.getOrNull()
        if (code in 401..403) error("HTTP $code ${body.take(120)}")
        if (code !in 200..299 && root == null) error("HTTP $code ${body.take(120)}")
        root ?: error("返回内容无法解析")
        val ok = root.optString("state") == "success" || root.optInt("code") == 200
        if (!ok) {
            val msg = root.optString("msg")
            if (root.optInt("code") in 401..403 || authWords.any { msg.contains(it, ignoreCase = true) }) error("HTTP 401 $msg")
            error(msg.ifBlank { "ChmlFrp 返回失败" })
        }
        return root
    }

    override fun fetchTunnels(key: String): List<TunnelInfo> {
        val arr = get("tunnel", "token" to key).optJSONArray("data") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }.map { t ->
            val dorp = t.optString("dorp").takeIf { it.isNotBlank() && it != "null" }.orEmpty()
            val host = t.optString("ip").takeIf { it.isNotBlank() && it != "null" }
            TunnelInfo(
                id = t.optInt("id"), name = t.optString("name"), type = t.optString("type").uppercase(),
                localPort = if (t.isNull("nport")) "" else t.opt("nport")?.toString().orEmpty(),
                address = when {
                    dorp.isBlank() -> null
                    dorp.matches(Regex("\\d{2,5}")) -> host?.let { "$it:$dorp" }
                    else -> dorp
                },
                node = t.optString("node")
            )
        }
    }

    // The frpc user key (the "user" line of the generated config) is not necessarily the API token, so the list may
    // be refused for it.
    override val manualTunnelIds = true
    override fun check(key: String): KeyCheck =
        runCatching { KeyCheck.Valid(fetchTunnels(key)) }.getOrElse { KeyCheck.Valid(emptyList()) }

    private fun configFile(context: Context) = java.io.File(context.cacheDir, "frpc-chmlfrp.toml")

    /** What the client itself downloads at start (`/cfg?action=getcfg`), fetched here so DNS works (see launchArgs). */
    private fun fetchConfig(key: String, tunnelId: String): String {
        val url = "$BASE/cfg?action=getcfg&id=" + java.net.URLEncoder.encode(tunnelId, "UTF-8") + "&token=" + java.net.URLEncoder.encode(key, "UTF-8")
        fun looksLikeConfig(t: String) = t.contains("serverAddr") || t.contains("server_addr")
        /** First string anywhere in the JSON that is a config. */
        fun findConfig(v: Any?): String? = when (v) {
            is String -> v.takeIf { looksLikeConfig(it) }
            is JSONObject -> v.keys().asSequence().firstNotNullOfOrNull { findConfig(v.opt(it)) }
            is org.json.JSONArray -> (0 until v.length()).firstNotNullOfOrNull { findConfig(v.opt(it)) }
            else -> null
        }
        var lastCode = 0
        var lastBody = ""
        // The first request looks like this app; if the server answers with nothing, try presenting as the client does.
        for (ua in listOf(APP_USER_AGENT, "ChmlFrp", "Go-http-client/1.1")) {
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 10000; conn.readTimeout = 15000
            conn.setRequestProperty("User-Agent", ua)
            val code = conn.responseCode
            val body = runCatching { (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.readText() }.getOrNull().orEmpty().trim()
            lastCode = code; lastBody = body
            val text = if (body.startsWith("{") || body.startsWith("[")) runCatching { findConfig(JSONObject(if (body.startsWith("[")) "{\"a\":$body}" else body)) }.getOrNull() else body.takeIf { looksLikeConfig(it) }
            if (text != null) return text
            if (code in 401..403) break
        }
        val shown = lastBody.replace(key, "****").take(200)
        error(if (lastCode in 401..403) "HTTP $lastCode 用户密钥被拒绝" else "ChmlFrp 没有返回隧道 $tunnelId 的配置（HTTP $lastCode，返回内容：${shown.ifBlank { "空" }}）")
    }

    /**
     * The ChmlFrp client downloads its own config, but as a plain Linux Go build it cannot resolve names on Android
     * (no /etc/resolv.conf, so it asks [::1]:53). The generated config carries a dnsServer line the client does honour,
     * so the config is fetched here and handed over with `-c`.
     */
    override fun launchArgs(context: Context, key: String, ids: String): List<String> {
        val picked = ids.split(',').filter { it.isNotBlank() }
        if (picked.isEmpty()) error("没有找到已选的隧道，请重新选择")
        val configs = picked.map { fetchConfig(key, it) }
        fun head(c: String, name: String) = Regex("(?m)^\\s*$name\\s*=\\s*\"?([^\"\\r\\n]+)\"?").find(c)?.groupValues?.get(1)?.trim()
        val node = head(configs[0], "serverAddr") to head(configs[0], "serverPort")
        if (configs.any { head(it, "serverAddr") to head(it, "serverPort") != node }) error("ChmlFrp 一次只能连接同一个节点的隧道，所选隧道不在同一个节点上")
        val merged = StringBuilder(configs[0])
        configs.drop(1).forEach { c -> c.indexOf("[[proxies]]").takeIf { it >= 0 }?.let { merged.append("\n").append(c.substring(it)) } }
        var text = merged.toString()
        if (!text.contains("dnsServer")) text = "dnsServer = \"223.6.6.6\"\n$text"
        val addrs = configs.flatMap { c ->
            val host = head(c, "serverAddr") ?: return@flatMap emptyList<String>()
            Regex("(?m)^\\s*remotePort\\s*=\\s*(\\d+)").findAll(c).map { "$host:${it.groupValues[1]}" }.toList()
        }
        if (addrs.isNotEmpty()) TunnelState.knownAddresses = addrs
        val file = configFile(context)
        file.writeText(text)
        return listOf("-c", file.absolutePath)
    }

    override fun cleanup(context: Context) { runCatching { configFile(context).delete() } }

    override fun findClientUrls(): List<Pair<String, Boolean>> = listOf(
        // Only the amd64 link is documented; the arm64 build is assumed to sit next to it under the same naming.
        "https://cf-v1.uapis.cn/download/ChmlFrp-0.51.2_251023_linux_arm64.tar.gz" to false
    )
}
