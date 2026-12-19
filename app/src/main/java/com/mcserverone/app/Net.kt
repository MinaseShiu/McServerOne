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
