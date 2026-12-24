package com.mcserverone.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

internal const val APP_USER_AGENT = "MinaseShiu/McServerOne (https://github.com/MinaseShiu/McServerOne)"

/** Plain GET returning the response body as text; throws [IOException] with [errorPrefix] on a non-2xx status. */
internal fun httpGetText(
    address: String,
    headers: Map<String, String> = emptyMap(),
    connectMs: Int = 15000,
    readMs: Int = 25000,
    errorPrefix: String = tr(R.string.net_001),
    userAgent: String = APP_USER_AGENT
): String {
    val connection = (URL(address).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = connectMs
        readTimeout = readMs
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", userAgent)
        headers.forEach { (k, v) -> setRequestProperty(k, v) }
    }
    try {
        val code = connection.responseCode
        if (code !in 200..299) throw IOException("$errorPrefix HTTP $code")
        return connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    } finally {
        connection.disconnect()
    }
}

internal fun copyToClipboard(context: Context, label: String, text: String) {
    (context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)
        ?.setPrimaryClip(ClipData.newPlainText(label, text))
}

/** Public GitHub proxies, the same ones the Java runtime download uses. */
internal val GITHUB_MIRRORS = listOf("https://gh-proxy.org/", "https://gh-proxy.com/", "https://ghproxy.net/")

/**
 * Download addresses for one GitHub address: mirrors first (GitHub itself is slow or unreachable on many networks), the
 * original last, narrowed by the chosen source. Anything that is not a github.com address is returned unchanged.
 */
internal fun githubDownloadCandidates(url: String, mode: String = DownloadSources.AUTO): List<String> {
    if (!url.startsWith("https://github.com/")) return listOf(url)
    val mirrors = GITHUB_MIRRORS.map { it + url }
    return when (DownloadSources.normalize(mode)) {
        DownloadSources.OFFICIAL -> listOf(url)
        DownloadSources.MIRROR -> mirrors
        else -> mirrors + url
    }
}

/** GET of a GitHub API address; falls back to the proxies when api.github.com does not answer. Returns JSON text. */
internal fun githubApiText(apiUrl: String): String {
    var last: Exception? = null
    for (candidate in listOf(apiUrl) + GITHUB_MIRRORS.map { it + apiUrl }) {
        try {
            val connection = URL(candidate).openConnection() as HttpURLConnection
            connection.connectTimeout = 8000; connection.readTimeout = 12000; connection.instanceFollowRedirects = true
            connection.setRequestProperty("User-Agent", APP_USER_AGENT)
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            try {
                if (connection.responseCode !in 200..299) throw IOException("HTTP ${connection.responseCode}")
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val head = body.trimStart().take(1)
                if (head != "{" && head != "[") throw IOException("not JSON")
                return body
            } finally { connection.disconnect() }
        } catch (e: Exception) { last = e }
    }
    throw last ?: IOException("GitHub API")
}

/** The download-source choice made in Settings (official / mirror / auto). */
internal fun globalDownloadSource(context: Context): String =
    DownloadSources.global(context.getSharedPreferences("download_settings", Context.MODE_PRIVATE))

/** Set by the cancel button of a client download (frpc / easytier-core); the download stream checks it on every read. */
internal object ClientDownload { @Volatile var cancelled = false }

internal class DownloadCancelledException : IOException(tr(R.string.download_cancelled))

internal class CancellableInputStream(private val inner: java.io.InputStream, private val isCancelled: () -> Boolean) : java.io.InputStream() {
    private fun check() { if (isCancelled()) throw DownloadCancelledException() }
    override fun read(): Int { check(); return inner.read() }
    override fun read(b: ByteArray, off: Int, len: Int): Int { check(); return inner.read(b, off, len) }
    override fun available(): Int = inner.available()
    override fun close() = inner.close()
}
