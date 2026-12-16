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
    override val keyGuide = "1. 点下面的按钮打开 ChmlFrp 面板并登录\n2. 在“隧道管理”里生成配置文件，复制 [common] 中 user = \"…\" 对应的用户密钥\n3. 回到这里点“设置”粘贴。密钥经系统密钥库加密，只保存在本机。\n此密钥用于 API 查询和 FRPC 连接；如果面板提供单独的 OAuth/API 令牌，请使用面板为客户端提供的 API 授权令牌。"
    override fun createGuide(localPort: Int) =
        "在面板的“隧道管理”里新建隧道：类型选 TCP，本地地址填 127.0.0.1，本地端口填 $localPort（当前服务器的 server-port），选一个可用节点。创建后回到这里点“刷新”，再勾选它。"

    private const val BASE = "https://cf-v2.uapis.cn"

    /**
     * ChmlFrp API v2 accepts the account token as a Bearer credential. The legacy
     * query parameter is also sent for compatibility with the documented SDK.
     */
    private fun api(path: String, params: List<Pair<String, String>>, key: String): JSONObject {
        val q = params.joinToString("&") {
            it.first + "=" + java.net.URLEncoder.encode(it.second, "UTF-8")
        }
        val conn = URL("$BASE/$path" + if (q.isBlank()) "" else "?$q")
            .openConnection() as HttpURLConnection
        conn.connectTimeout = 10000
        conn.readTimeout = 20000
        conn.setRequestProperty("User-Agent", APP_USER_AGENT)
        conn.setRequestProperty("Authorization", "Bearer $key")
        val code = conn.responseCode
        val body = runCatching {
            (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        }.getOrNull().orEmpty()
        conn.disconnect()
        if (code in 401..403) error("HTTP 401 ChmlFrp 拒绝了用户密钥：${body.take(160)}")
        if (code !in 200..299) error("HTTP $code ChmlFrp API 请求失败：${body.take(160)}")
        val root = runCatching { JSONObject(body) }.getOrNull()
            ?: error("ChmlFrp API 返回了无法解析的数据：${body.take(120)}")
        val state = root.optString("state")
        val apiCode = root.optInt("code", -1)
        if (apiCode != 200 || state != "success") {
            val msg = root.optString("msg").ifBlank { "ChmlFrp API 返回失败（code=$apiCode）" }
            if (apiCode in 401..403 || msg.contains("token", true) || msg.contains("授权") || msg.contains("认证")) {
                error("HTTP 401 $msg")
            }
            error(msg)
        }
        return root
    }

    private fun jsonValue(obj: JSONObject, vararg names: String): String {
        for (name in names) {
            if (!obj.has(name) || obj.isNull(name)) continue
            val value = obj.opt(name)?.toString()?.trim().orEmpty()
            if (value.isNotBlank() && value != "null") return value
        }
        return ""
    }

    override fun fetchTunnels(key: String): List<TunnelInfo> {
        val root = api("tunnel", listOf("token" to key), key)
        val arr = root.optJSONArray("data") ?: error("ChmlFrp API 响应缺少隧道列表 data 字段")
        return (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }.mapNotNull { t ->
            // These names follow ChmlFrp's Tunnel API model (id/name/localip/type/nport/dorp/node/ip).
            // Keep aliases as a defensive fallback for older panel responses.
            val idText = jsonValue(t, "id", "tunnelid", "tunnelID")
            val id = idText.toLongOrNull()?.takeIf { it in 1..Int.MAX_VALUE.toLong() }?.toInt()
                ?: return@mapNotNull null
            val remote = jsonValue(t, "dorp", "remotePort", "remote_port")
            val host = jsonValue(t, "ip", "node_ip", "nodeIp")
            val address = when {
                remote.isBlank() -> null
                remote.matches(Regex("\\d{2,5}")) && host.isNotBlank() -> "$host:$remote"
                else -> remote
            }
            TunnelInfo(
                id = id,
                name = jsonValue(t, "name", "tunnelname", "tunnelName").ifBlank { "隧道 #$id" },
                type = jsonValue(t, "type", "porttype", "portType").uppercase(),
                localPort = jsonValue(t, "nport", "localport", "localPort"),
                address = address,
                node = jsonValue(t, "node")
            )
        }
    }

    override val manualTunnelIds = true

    override fun check(key: String): KeyCheck = try {
        KeyCheck.Valid(fetchTunnels(key))
    } catch (e: Exception) {
        val message = (e.message ?: e.javaClass.simpleName).replace(key, "****")
        if (message.startsWith("HTTP 401") || message.startsWith("HTTP 403")) KeyCheck.Invalid
        else KeyCheck.Failed(message)
    }

    private fun configFile(context: Context) = java.io.File(context.cacheDir, "frpc-chmlfrp.ini")

    /**
     * Resolve manually entered IDs through the account tunnel API, then use the official
     * /tunnel_config endpoint. That endpoint requires Bearer auth plus node and tunnel_names;
     * it does not accept a tunnel ID at /cfg?action=getcfg.
     */
    private fun fetchConfig(key: String, tunnelIds: List<String>): Pair<String, List<TunnelInfo>> {
        val all = fetchTunnels(key)
        val selected = tunnelIds.map { id ->
            all.firstOrNull { it.id.toString() == id }
                ?: error("找不到隧道 ID $id。请刷新隧道列表，确认密钥有效且该隧道属于当前账号。")
        }
        val nodes = selected.map { it.node }.distinct()
        if (nodes.size != 1 || nodes.firstOrNull().isNullOrBlank()) {
            error("ChmlFrp 一份配置只能连接同一个节点，请只选择同一节点下的隧道。")
        }
        val names = selected.map { it.name }.distinct()
        val root = api(
            "tunnel_config",
            listOf("node" to nodes.single(), "tunnel_names" to names.joinToString(",")),
            key
        )
        val config = root.optString("data").trim()
        if (config.isBlank() || config == "null") {
            error("ChmlFrp 没有返回所选隧道的配置：${root.optString("msg")}")
        }
        return config to selected
    }

    /**
     * ChmlFrp's official client config is INI ([common] + one section per tunnel).
     * Keep that format intact. On Android, explicitly set DNS and enable TLS; ChmlFrp
     * nodes commonly reject a client config with tls_enable=false.
     */
    override fun launchArgs(context: Context, key: String, ids: String): List<String> {
        val picked = ids.split(',', '，', ' ').map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (picked.isEmpty()) error("没有找到已选的隧道，请重新选择")
        val (source, selected) = fetchConfig(key, picked)
        if (!Regex("(?im)^\\s*\\[common]\\s*$").containsMatchIn(source) ||
            !Regex("(?im)^\\s*server_addr\\s*=").containsMatchIn(source) ||
            !Regex("(?im)^\\s*server_port\\s*=").containsMatchIn(source)
        ) {
            error("ChmlFrp 返回的配置不是有效的 frpc.ini（缺少 [common]、server_addr 或 server_port）")
        }

        // Update only the common section; do not alter per-tunnel options or duplicate common blocks.
        val common = Regex("(?ims)^\\s*\\[common]\\s*\\r?\\n(.*?)(?=^\\s*\\[[^]]+\\]\\s*$|\\z)")
        val match = common.find(source) ?: error("ChmlFrp 配置缺少 [common] 区段")
        var commonBody = match.groupValues[1]
        commonBody = Regex("(?im)^(\\s*tls_enable\\s*=\\s*)false\\s*$")
            .replace(commonBody) { "${it.groupValues[1]}true" }
        if (!Regex("(?im)^\\s*tls_enable\\s*=").containsMatchIn(commonBody)) {
            commonBody = "tls_enable = true\\n" + commonBody
        }
        if (!Regex("(?im)^\\s*dns_server\\s*=").containsMatchIn(commonBody)) {
            commonBody = "dns_server = 223.6.6.6\\n" + commonBody
        }
        val text = source.replaceRange(match.range, "[common]\\n$commonBody")

        val addresses = selected.mapNotNull { it.address }.distinct()
        TunnelState.knownAddresses = addresses
        val file = configFile(context)
        file.writeText(text)
        return listOf("-c", file.absolutePath)
    }

    override fun cleanup(context: Context) {
        runCatching { configFile(context).delete() }
    }

    override fun findClientUrls(): List<Pair<String, Boolean>> = listOf(
        "https://cf-v1.uapis.cn/download/ChmlFrp-0.51.2_251023_linux_arm64.tar.gz" to false
    )
}