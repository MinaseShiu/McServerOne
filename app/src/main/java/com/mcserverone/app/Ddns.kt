package com.mcserverone.app

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

internal class DdnsException(message: String) : Exception(message)

private const val CF_TOKEN_PREF = "ddns_cf_token_enc"
internal const val DDNS_HOST_PREF = "ddns_host"
internal const val DDNS_SRV_PREF = "ddns_srv"

/** The Cloudflare token is kept encrypted with the Android Keystore and never logged or shown again. */
internal fun hasDdnsToken(prefs: SharedPreferences) = prefs.contains(CF_TOKEN_PREF)
internal fun loadDdnsToken(prefs: SharedPreferences): String =
    prefs.getString(CF_TOKEN_PREF, null)?.let { runCatching { SecretStore.decrypt(it) }.getOrNull() }.orEmpty()
internal fun saveDdnsToken(prefs: SharedPreferences, token: String): Boolean =
    runCatching { prefs.edit().putString(CF_TOKEN_PREF, SecretStore.encrypt(token)).apply() }.isSuccess
internal fun clearDdnsToken(prefs: SharedPreferences) { prefs.edit().remove(CF_TOKEN_PREF).apply() }

/** Cloudflare DNS client. Blocking; use on an IO dispatcher. Error messages never contain the token. */
internal class CloudflareDdns(private val token: String) {
    private val base = "https://api.cloudflare.com/client/v4"

    private fun call(method: String, path: String, body: JSONObject? = null): JSONObject {
        val c = (URL(base + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method; connectTimeout = 10000; readTimeout = 15000
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("User-Agent", APP_USER_AGENT)
            if (body != null) doOutput = true
        }
        try {
            if (body != null) c.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = c.responseCode
            val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = runCatching { JSONObject(text) }.getOrNull()
            if (json == null || !json.optBoolean("success", false)) {
                val msg = json?.optJSONArray("errors")?.optJSONObject(0)?.optString("message").orEmpty().ifBlank { "HTTP $code" }
                throw DdnsException(tr(R.string.ddns_err_api, msg))
            }
            return json
        } finally {
            c.disconnect()
        }
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    fun findZone(host: String): String {
        val labels = host.lowercase().split('.')
        for (i in 0..labels.size - 2) {
            val candidate = labels.drop(i).joinToString(".")
            val result: JSONArray = call("GET", "/zones?name=${enc(candidate)}").optJSONArray("result") ?: continue
            if (result.length() > 0) return result.getJSONObject(0).getString("id")
        }
        throw DdnsException(tr(R.string.ddns_err_zone))
    }

    private fun upsert(zone: String, type: String, name: String, payload: JSONObject) {
        val list = call("GET", "/zones/$zone/dns_records?type=$type&name=${enc(name)}").optJSONArray("result")
        val id = if (list != null && list.length() > 0) list.getJSONObject(0).getString("id") else null
        if (id != null) call("PUT", "/zones/$zone/dns_records/$id", payload) else call("POST", "/zones/$zone/dns_records", payload)
    }

    /** Writes A / AAAA for [host] and optionally an SRV record carrying [port]. Returns a short summary. */
    fun sync(host: String, v4: String?, v6: String?, port: Int, srv: Boolean): String {
        if (v4 == null && v6 == null) throw DdnsException(tr(R.string.ddns_err_no_ip))
        val zone = findZone(host)
        val done = mutableListOf<String>()
        if (v4 != null) {
            upsert(zone, "A", host, JSONObject().put("type", "A").put("name", host).put("content", v4).put("ttl", 60).put("proxied", false)); done += "A $v4"
        }
        if (v6 != null) {
            upsert(zone, "AAAA", host, JSONObject().put("type", "AAAA").put("name", host).put("content", v6).put("ttl", 60).put("proxied", false)); done += "AAAA $v6"
        }
        if (srv) {
            val data = JSONObject().put("service", "_minecraft").put("proto", "_tcp").put("name", host)
                .put("priority", 0).put("weight", 5).put("port", port).put("target", host)
            upsert(zone, "SRV", "_minecraft._tcp.$host", JSONObject().put("type", "SRV").put("name", "_minecraft._tcp.$host").put("data", data).put("ttl", 60))
            done += "SRV :$port"
        }
        return done.joinToString(" / ")
    }
}

internal fun validDdnsHost(host: String) = Regex("^[A-Za-z0-9]([A-Za-z0-9-]*[A-Za-z0-9])?(\\.[A-Za-z0-9]([A-Za-z0-9-]*[A-Za-z0-9])?)+$").matches(host)

internal const val DDNS_AUTO_PREF = "ddns_auto"

/** Blocking: resolves the public addresses and writes the saved domain's records. Returns a short result text (never the token). */
internal fun runSavedDdnsSync(prefs: SharedPreferences, port: Int): String = runCatching {
    val host = prefs.getString(DDNS_HOST_PREF, "").orEmpty()
    if (!validDdnsHost(host)) throw DdnsException(tr(R.string.ddns_err_host))
    val token = loadDdnsToken(prefs)
    if (token.isBlank()) throw DdnsException(tr(R.string.ddns_err_token))
    val v4 = fetchIp(listOf("https://4.ipw.cn", "https://api.ipify.org", "https://ipv4.icanhazip.com"), false)?.takeIf { !isPrivateOrCgnatV4(it) }
    val v6 = fetchIp(listOf("https://6.ipw.cn", "https://api6.ipify.org", "https://ipv6.icanhazip.com"), true)
    tr(R.string.ddns_done, CloudflareDdns(token).sync(host, v4, v6, port, prefs.getBoolean(DDNS_SRV_PREF, false)))
}.getOrElse { it.message ?: tr(R.string.upnp_err_unknown) }
