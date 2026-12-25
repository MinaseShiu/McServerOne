package com.mcserverone.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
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

/** Public GitHub proxies (the gh-proxy family listed by EasyTier's own download page; ghfast.top does not answer on many networks). */
internal val GITHUB_MIRRORS = listOf(
    "https://hk.gh-proxy.org/", "https://cdn.gh-proxy.org/", "https://edgeone.gh-proxy.org/",
    "https://v6.gh-proxy.org/", "https://gh-proxy.org/", "https://gh-proxy.com/"
)

/** Bytes per second of the first 256 KB of [address], or null when it does not answer in time or serves an error page. */
internal fun probeDownloadSpeed(address: String, deadlineMs: Long = 4500): Long? = runCatching {
    val connection = (URL(address).openConnection() as HttpURLConnection).apply {
        connectTimeout = 3500
        readTimeout = 4000
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", APP_USER_AGENT)
        setRequestProperty("Range", "bytes=0-131071")
    }
    try {
        val started = System.nanoTime()
        val code = connection.responseCode
        if (code != 200 && code != 206) return@runCatching null
        var total = 0L
        val buffer = ByteArray(16 * 1024)
        connection.inputStream.use { input ->
            while (total < 131072) {
                val n = input.read(buffer)
                if (n < 0) break
                total += n
                if ((System.nanoTime() - started) / 1_000_000 > deadlineMs) break
            }
        }
        val ms = ((System.nanoTime() - started) / 1_000_000).coerceAtLeast(1)
        if (total < 48 * 1024) null else total * 1000 / ms
    } finally {
        connection.disconnect()
    }
}.getOrNull()

private val rankCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, List<String>>>()

/**
 * Probes all [urls] at the same time with a real partial download and returns them fastest first; addresses that did not
 * answer keep their original order behind the ones that did. Blocking (about 10 s at most): call from a background thread.
 */
internal fun rankByRealSpeed(urls: List<String>, useCache: Boolean = true): List<String> {
    if (urls.size < 2) return urls
    // A ranking made a few minutes ago (for example by the background warm-up when the page opened) is still good.
    val key = urls.joinToString("|")
    if (useCache) rankCache[key]?.let { (time, ranked) -> if (System.currentTimeMillis() - time < 10 * 60_000) return ranked }
    val speeds = arrayOfNulls<Long>(urls.size)
    val threads = urls.mapIndexed { index, address ->
        Thread { speeds[index] = probeDownloadSpeed(address) }.apply { isDaemon = true; start() }
    }
    val end = System.currentTimeMillis() + 5_500
    threads.forEach { it.join((end - System.currentTimeMillis()).coerceAtLeast(1)) }
    val snapshot = speeds.toList()
    return urls.indices.sortedWith(compareBy<Int> { if (snapshot[it] == null) 1 else 0 }.thenByDescending { snapshot[it] ?: 0L }.thenBy { it })
        .map { urls[it] }
        .also { ranked -> if (snapshot.any { it != null }) rankCache[key] = System.currentTimeMillis() to ranked }
}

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
internal object ClientDownload {
    @Volatile var cancelled = false
    /** Download state lives here, not in the screen, so leaving the page neither stops the download nor loses its progress bar. */
    var working by androidx.compose.runtime.mutableStateOf(false)
    var progress by androidx.compose.runtime.mutableStateOf(-1f)
    val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Default)
}

internal class DownloadCancelledException : IOException(tr(R.string.download_cancelled))

internal class CancellableInputStream(private val inner: java.io.InputStream, private val isCancelled: () -> Boolean) : java.io.InputStream() {
    private fun check() { if (isCancelled()) throw DownloadCancelledException() }
    override fun read(): Int { check(); return inner.read() }
    override fun read(b: ByteArray, off: Int, len: Int): Int { check(); return inner.read(b, off, len) }
    override fun available(): Int = inner.available()
    override fun close() = inner.close()
}
