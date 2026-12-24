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
    /** True when the tunnel list may be unavailable for this credential, so tunnel ids can also be typed in by hand. */
    val manualTunnelIds: Boolean get() = false
    /** True when the user pastes the provider's generated config file instead of picking tunnels. */
    val usesPastedConfig: Boolean get() = false
    /** Why the last automatic tunnel lookup did not work, for providers that tolerate that (see [manualTunnelIds]). */
    val lastListError: String? get() = null
    /** Arguments for frpc; may write a temporary config first (removed by [cleanup]). */
    fun launchArgs(context: Context, key: String, ids: String): List<String>
    fun cleanup(context: Context) {}
    /** Client downloads for this phone, best first, each with whether it is an Android build (false = generic Linux build). */
    fun findClientUrls(): List<Pair<String, Boolean>>
    /** Newest client version the provider currently offers (any text holding a x.y.z number), or null when unknown. */
    fun latestClientVersion(): String? = null
}

internal object TunnelProviders {
    val all: List<TunnelProvider> = listOf(SakuraProvider, OpenFrpProvider, ChmlFrpProvider)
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

    override fun latestClientVersion(): String? {
        val conn = URL("https://api.openfrp.net/commonQuery/get?key=software").openConnection() as HttpURLConnection
        conn.connectTimeout = 6000; conn.readTimeout = 8000
        conn.setRequestProperty("User-Agent", APP_USER_AGENT)
        val data = JSONObject(conn.inputStream.bufferedReader().use { it.readText() }).optJSONObject("data") ?: return null
        // The client may come from either of the two; only a version below BOTH counts as outdated, so the lower one is used.
        return listOfNotNull(data.optString("latest_full"), data.optString("latest"))
            .mapNotNull { v -> versionTriple(v)?.let { v to it } }
            .minWithOrNull(Comparator { a, b -> if (versionIsOlder(a.second, b.second)) -1 else if (versionIsOlder(b.second, a.second)) 1 else 0 })?.first
    }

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

/** A configuration problem retrying cannot fix. */
internal class TunnelConfigException(message: String) : Exception(message)

internal object ChmlFrpProvider : TunnelProvider {
    override val id = CHMLFRP_ID
    override val displayName = "ChmlFrp"
    override val siteUrl = "https://panel.chmlfrp.net/"
    override val keyLabel get() = tr(R.string.chml_key_label)
    override val keyGuide get() = tr(R.string.chml_key_guide)
    override fun createGuide(localPort: Int) =
        tr(R.string.chml_create_guide, localPort)

    private const val BASE = "https://cf-v2.uapis.cn"

    /**
     * ChmlFrp API v2 accepts the account token as a Bearer credential. The legacy
     * query parameter is also sent for compatibility with the documented SDK.
     */
    /**
     * The docs describe `token` as a query parameter, the Rust SDK uses a Bearer header for some routes, and a Bearer
     * header holding the wrong kind of credential can make the server answer "无效的登录状态" even though the query
     * token is fine. So the plain query form is tried first, and the other forms only after an authorization failure.
     */
    private fun api(path: String, params: List<Pair<String, String>>, key: String): JSONObject {
        var last: Exception? = null
        for (mode in 0..2) {
            try { return apiOnce(path, params, key, mode) } catch (e: Exception) {
                last = e
                val m = e.message.orEmpty()
                if (!m.startsWith("HTTP 401")) throw e
            }
        }
        throw last ?: IllegalStateException()
    }

    /** mode 0: token in the query only; 1: query plus Bearer header; 2: Bearer header only. */
    private fun apiOnce(path: String, params: List<Pair<String, String>>, key: String, mode: Int): JSONObject {
        val q = params.filter { mode != 2 || it.first != "token" }.joinToString("&") {
            it.first + "=" + java.net.URLEncoder.encode(it.second, "UTF-8")
        }
        val conn = URL("$BASE/$path" + if (q.isBlank()) "" else "?$q")
            .openConnection() as HttpURLConnection
        conn.connectTimeout = 10000
        conn.readTimeout = 20000
        conn.setRequestProperty("User-Agent", APP_USER_AGENT)
        if (mode != 0) conn.setRequestProperty("Authorization", "Bearer $key")
        val code = conn.responseCode
        val body = runCatching {
            (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        }.getOrNull().orEmpty()
        conn.disconnect()
        if (code in 401..403) error("HTTP 401 " + tr(R.string.chml_err_rejected, body.take(160)))
        if (code !in 200..299) error("HTTP $code " + tr(R.string.chml_err_request_failed, body.take(160)))
        val root = runCatching { JSONObject(body) }.getOrNull()
            ?: error(tr(R.string.chml_err_unparsable, body.take(120)))
        val state = root.optString("state")
        val apiCode = root.optInt("code", -1)
        if (apiCode != 200 || state != "success") {
            val msg = root.optString("msg").ifBlank { tr(R.string.chml_err_api_failed, apiCode) }
            if (apiCode in 401..403 || msg.contains("token", true) || msg.contains("授权") || msg.contains("认证") || msg.contains("登录")) {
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
        val arr = root.optJSONArray("data") ?: error(tr(R.string.chml_err_no_data))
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
                name = jsonValue(t, "name", "tunnelname", "tunnelName").ifBlank { tr(R.string.chml_tunnel_default_name, id) },
                type = jsonValue(t, "type", "porttype", "portType").uppercase(),
                localPort = jsonValue(t, "nport", "localport", "localPort"),
                address = address,
                node = jsonValue(t, "node")
            )
        }
    }

    override val manualTunnelIds = true
    override val usesPastedConfig = true

    /**
     * The frpc user key (`user = "…"` in the generated config) may not be accepted as the API v2 token, so a
     * rejected key is not treated as invalid here: frpc and the /cfg endpoint it uses itself may still accept it.
     */
    @Volatile override var lastListError: String? = null
        private set

    override fun check(key: String): KeyCheck = try {
        KeyCheck.Valid(fetchTunnels(key)).also { lastListError = null }
    } catch (e: Exception) {
        val message = (e.message ?: e.javaClass.simpleName).replace(key, "****")
        if (message.startsWith("HTTP 401") || message.startsWith("HTTP 403")) {
            lastListError = message.removePrefix("HTTP 401 ").removePrefix("HTTP 403 ").ifBlank { tr(R.string.chml_err_key_refused) }
            KeyCheck.Valid(emptyList())
        } else KeyCheck.Failed(message)
    }

    private fun configFile(context: Context, ext: String) = java.io.File(context.cacheDir, "frpc-chmlfrp.$ext")

    /** Documented route: resolve the ids through the tunnel list, then ask /tunnel_config for the node's config. */
    private fun configViaApi(key: String, tunnelIds: List<String>): Pair<String, List<TunnelInfo>> {
        val all = fetchTunnels(key)
        val selected = tunnelIds.map { id ->
            all.firstOrNull { it.id.toString() == id } ?: error(tr(R.string.chml_err_tunnel_not_found, id))
        }
        val nodes = selected.map { it.node }.distinct()
        if (nodes.size != 1 || nodes.first().isBlank()) throw TunnelConfigException(tr(R.string.chml_err_one_node))
        val root = api(
            "tunnel_config",
            listOf("token" to key, "node" to nodes.single(), "tunnel_names" to selected.map { it.name }.distinct().joinToString(",")),
            key
        )
        val config = root.optString("data").trim()
        if (config.isBlank() || config == "null") error(tr(R.string.chml_err_no_config, root.optString("msg")))
        return config to selected
    }

    private fun looksLikeConfig(t: String) =
        t.contains("serverAddr") || (t.contains("server_addr") && t.contains("[common]"))

    /** Route the client itself uses (`cfg?action=getcfg`), one tunnel id per request; the user key is enough. */
    private fun configViaClientEndpoint(key: String, id: String): String {
        val url = "$BASE/cfg?action=getcfg&id=" + java.net.URLEncoder.encode(id, "UTF-8") + "&token=" + java.net.URLEncoder.encode(key, "UTF-8")
        fun find(v: Any?): String? = when (v) {
            is String -> v.takeIf { looksLikeConfig(it) }
            is JSONObject -> v.keys().asSequence().firstNotNullOfOrNull { find(v.opt(it)) }
            is org.json.JSONArray -> (0 until v.length()).firstNotNullOfOrNull { find(v.opt(it)) }
            else -> null
        }
        var lastCode = 0
        var lastBody = ""
        for (ua in listOf(APP_USER_AGENT, "ChmlFrp", "Go-http-client/1.1")) {
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 10000; conn.readTimeout = 15000
            conn.setRequestProperty("User-Agent", ua)
            val code = conn.responseCode
            val body = runCatching { (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.readText() }.getOrNull().orEmpty().trim()
            conn.disconnect()
            lastCode = code; lastBody = body
            val text = if (body.startsWith("{")) runCatching { find(JSONObject(body)) }.getOrNull()
                else if (body.startsWith("[")) runCatching { find(org.json.JSONArray(body)) }.getOrNull()
                else body.takeIf { looksLikeConfig(it) }
            if (text != null) return text
            if (code in 401..403) break
        }
        error(tr(R.string.chml_err_cfg_empty, id, lastCode, lastBody.replace(key, "****").take(160).ifBlank { tr(R.string.chml_empty) }))
    }

    private fun head(c: String, vararg names: String): String? = names.firstNotNullOfOrNull { n ->
        Regex("(?m)^\\s*$n\\s*=\\s*\"?([^\"\\r\\n]+)\"?").find(c)?.groupValues?.get(1)?.trim()
    }

    /** Joins configs of the same node: the shared header of the first one plus every config's tunnel sections. */
    private fun mergeConfigs(configs: List<String>): String {
        if (configs.size == 1) return configs[0]
        val node = head(configs[0], "serverAddr", "server_addr") to head(configs[0], "serverPort", "server_port")
        if (configs.any { head(it, "serverAddr", "server_addr") to head(it, "serverPort", "server_port") != node }) {
            throw TunnelConfigException(tr(R.string.chml_err_one_node))
        }
        val out = StringBuilder(configs[0].trimEnd())
        for (c in configs.drop(1)) {
            val cut = if (c.contains("[[proxies]]")) c.indexOf("[[proxies]]")
                else Regex("(?m)^\\s*\\[(?!common\\])[^\\]]+\\]").find(c)?.range?.first ?: -1
            if (cut >= 0) out.append("\n\n").append(c.substring(cut).trimEnd())
        }
        return out.toString()
    }

    /**
     * The panel hands out TOML (serverAddr, [[proxies]]) while the API docs describe INI ([common], server_addr), so
     * the format is detected from the content and the file gets the matching extension. Either way the client gets
     * a DNS server, because as a plain Linux Go build it cannot resolve names on Android. TLS is left as delivered.
     */
    override fun launchArgs(context: Context, key: String, ids: String): List<String> {
        val pasted = isPastedSelection(ids)
        val picked = if (pasted) listOf(ids) else ids.split(',', '，', ' ').map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (picked.isEmpty()) throw TunnelConfigException(tr(R.string.chml_err_none_selected))
        val reasons = mutableListOf<String>()
        var source: String? = null
        var known: List<String> = emptyList()
        if (pasted) {
            val all = loadPastedConfigs(context, TunnelState.boundInstanceId)
            if (all.isEmpty()) throw TunnelConfigException(tr(R.string.chml_err_no_saved_cfg))
            val wanted = pastedSelectedIds(ids)
            val chosen = if (ids == PASTED_CONFIG_IDS) all else all.filter { it.id in wanted }
            if (chosen.isEmpty()) throw TunnelConfigException(tr(R.string.chml_err_none_selected))
            source = mergeConfigs(chosen.map { it.config })
        } else try {
            val (cfg, selected) = configViaApi(key, picked)
            if (looksLikeConfig(cfg)) { source = cfg; known = selected.mapNotNull { it.address } }
            else reasons += tr(R.string.chml_err_tc_not_config)
        } catch (e: Exception) { reasons += "tunnel_config: " + (e.message ?: e.javaClass.simpleName) }
        if (source == null && !pasted) {
            try { source = mergeConfigs(picked.map { configViaClientEndpoint(key, it) }) }
            catch (e: Exception) { reasons += (e.message ?: e.javaClass.simpleName) }
        }
        val raw = source ?: error(reasons.joinToString("; ").replace(key, "****"))

        val toml = raw.contains("serverAddr")
        if (toml) {
            // TOML needs frp >= 0.52; ChmlFrp's own 0.51.x client reads it as INI and fails with "not found [common] section".
            val ver = runCatching { smokeTestFrpc(frpcFile(context, id)) }.getOrDefault("")
            val m = Regex("(\\d+)\\.(\\d+)").find(ver)
            if (m != null && m.groupValues[1] == "0" && m.groupValues[2].toInt() < 52)
                throw TunnelConfigException(tr(R.string.chml_err_old_client, ver))
        }
        val text = if (toml) {
            if (Regex("(?m)^\\s*dnsServer\\s*=").containsMatchIn(raw)) raw else "dnsServer = \"223.6.6.6\"\n$raw"
        } else if (Regex("(?m)^\\s*dns_server\\s*=").containsMatchIn(raw)) raw
        else raw.replaceFirst(Regex("(?m)^\\s*\\[common]\\s*$"), "[common]\ndns_server = 223.6.6.6")

        if (known.isEmpty()) {
            val host = head(raw, "serverAddr", "server_addr")
            if (host != null) known = Regex("(?m)^\\s*(?:remotePort|remote_port)\\s*=\\s*(\\d+)").findAll(raw).map { "$host:${it.groupValues[1]}" }.toList()
        }
        if (known.isNotEmpty()) TunnelState.knownAddresses = known.distinct()
        // Diagnostics that contain no secrets: what the node expects, and whether this phone can reach it at all.
        val node = head(raw, "serverAddr", "server_addr")
        val port = head(raw, "serverPort", "server_port")
        val tls = head(raw, "tls_enable", "tls.enable") ?: tr(R.string.chml_unset)
        val proto = head(raw, "protocol") ?: "tcp"
        TunnelState.append(tr(R.string.chml_log_config, if (toml) "TOML" else "INI", node, port, proto, tls))
        if (node != null && port?.toIntOrNull() != null) {
            val probe = runCatching { java.net.Socket().use { it.connect(java.net.InetSocketAddress(node, port.toInt()), 5000) } }
            TunnelState.append(
                if (probe.isSuccess) tr(R.string.chml_log_probe_ok, node, port)
                else tr(R.string.chml_log_probe_fail, node, port, probe.exceptionOrNull()?.let { it.message ?: it.javaClass.simpleName })
            )
        }
        val file = configFile(context, if (toml) "toml" else "ini")
        file.writeText(text)
        return listOf("-c", file.absolutePath)
    }

    override fun cleanup(context: Context) {
        runCatching { configFile(context, "toml").delete(); configFile(context, "ini").delete() }
    }

    /**
     * The panel's current configs are TOML for newer nodes (port 7200, own `[auth]` token), which the old
     * ChmlFrp 0.51.2 client cannot read, while the API still hands out legacy INI for port 7000. The standard frp
     * client reads TOML and talks to these nodes, so it is offered first.
     */
    override fun findClientUrls(): List<Pair<String, Boolean>> = officialFrpUrls() + listOf(
        "https://cf-v1.uapis.cn/download/ChmlFrp-0.51.2_251023_linux_arm64.tar.gz" to false
    )
}
/** Marker stored as the tunnel selection when a server uses a pasted config file. */
internal const val PASTED_CONFIG_IDS = "cfg"

private const val PASTED_CONFIGS_GLOBAL_PREF = "tunnel_chml_cfgs_global"
private const val PASTED_CONFIG_LEGACY_PREFIX = "tunnel_chml_cfg_" // also covers "tunnel_chml_cfgs_<id>" from the per-server era

/** One saved config file (one tunnel card). [id] is stable; selection is stored as "cfg:<id>,…". */
internal class PastedConfig(val id: String, val config: String)

internal fun isPastedSelection(ids: String): Boolean = ids == PASTED_CONFIG_IDS || ids.startsWith("$PASTED_CONFIG_IDS:")
internal fun pastedSelectedIds(ids: String): List<String> =
    ids.split(',').map { it.trim() }.filter { it.startsWith("$PASTED_CONFIG_IDS:") }.map { it.removePrefix("$PASTED_CONFIG_IDS:") }

/**
 * The config list belongs to the account, not to a server (like the tunnel list of the other providers): every
 * server sees the same cards and only chooses which ones to enable. Configs saved per server by earlier builds are
 * merged into the shared list the first time it is read.
 */
internal fun loadPastedConfigs(context: Context, @Suppress("UNUSED_PARAMETER") instanceId: String? = null): List<PastedConfig> {
    val prefs = context.getSharedPreferences("download_settings", Context.MODE_PRIVATE)
    prefs.getString(PASTED_CONFIGS_GLOBAL_PREF, null)?.let { enc ->
        val arr = runCatching { org.json.JSONArray(SecretStore.decrypt(enc)) }.getOrNull() ?: return emptyList()
        return (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
            .map { PastedConfig(it.optString("id"), it.optString("cfg")) }.filter { it.id.isNotBlank() && it.config.isNotBlank() }
    }
    val texts = mutableListOf<String>()
    prefs.all.filterKeys { (it.startsWith(PASTED_CONFIG_LEGACY_PREFIX) || it.startsWith("tunnel_chml_cfgs_")) && it != PASTED_CONFIGS_GLOBAL_PREF }.toSortedMap().forEach { (key, value) ->
        val enc = value as? String ?: return@forEach
        val plain = runCatching { SecretStore.decrypt(enc) }.getOrNull()?.takeIf { it.isNotBlank() } ?: return@forEach
        if (key.startsWith("tunnel_chml_cfgs_")) {
            val arr = runCatching { org.json.JSONArray(plain) }.getOrNull() ?: return@forEach
            for (n in 0 until arr.length()) arr.optJSONObject(n)?.optString("cfg")?.takeIf { it.isNotBlank() }?.let { texts += it }
        } else texts += plain
    }
    val merged = texts.distinct().mapIndexed { n, t -> PastedConfig((n + 1).toString(), t) }
    if (merged.isNotEmpty()) savePastedConfigs(prefs, "", merged)
    return merged
}

/** The configs hold the user key and node token, so the whole list is kept encrypted like the access keys. */
internal fun savePastedConfigs(prefs: SharedPreferences, @Suppress("UNUSED_PARAMETER") instanceId: String, list: List<PastedConfig>): Boolean {
    if (list.isEmpty()) { prefs.edit().putString(PASTED_CONFIGS_GLOBAL_PREF, SecretStore.encrypt("[]")).apply(); return true }
    val arr = org.json.JSONArray()
    list.forEach { arr.put(JSONObject().put("id", it.id).put("cfg", it.config)) }
    return runCatching { prefs.edit().putString(PASTED_CONFIGS_GLOBAL_PREF, SecretStore.encrypt(arr.toString())).apply() }.isSuccess
}

internal fun newPastedConfigId(list: List<PastedConfig>): String =
    ((list.mapNotNull { it.id.toIntOrNull() }.maxOrNull() ?: 0) + 1).toString()

/** What a card shows for one config: tunnel name, node address, and the local port it forwards. */
internal class PastedConfigInfo(val name: String?, val address: String?, val localPort: String?)

internal fun describePastedConfig(config: String): PastedConfigInfo {
    fun first(vararg names: String) = names.firstNotNullOfOrNull { n ->
        Regex("(?m)^\\s*$n\\s*=\\s*\"?([^\"\\r\\n]+)\"?").find(config)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }
    }
    val host = first("serverAddr", "server_addr")
    val remote = first("remotePort", "remote_port")
    val name = Regex("(?s)\\[\\[proxies]].*?^\\s*name\\s*=\\s*\"([^\"]+)\"", RegexOption.MULTILINE).find(config)?.groupValues?.get(1)
        ?: first("name")
    return PastedConfigInfo(name, if (host != null && remote != null) "$host:$remote" else null, first("localPort", "local_port"))
}

/** `user = "…"` from a pasted config, the value frpc and the API call the user key. */
internal fun userKeyFromConfig(config: String): String? =
    Regex("(?m)^\\s*user\\s*=\\s*\"?([^\"\\r\\n]+)\"?").find(config)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }

/** Latest standard frp release for linux/arm64 from GitHub, resolved at call time; empty when GitHub is unreachable. */
private fun officialFrpUrls(): List<Pair<String, Boolean>> = runCatching {
    val assets = JSONObject(githubApiText("https://api.github.com/repos/fatedier/frp/releases/latest")).optJSONArray("assets") ?: return@runCatching emptyList()
    (0 until assets.length()).mapNotNull { assets.optJSONObject(it)?.optString("browser_download_url") }
        .filter { it.endsWith("_linux_arm64.tar.gz") }.map { it to false }
}.getOrDefault(emptyList())
