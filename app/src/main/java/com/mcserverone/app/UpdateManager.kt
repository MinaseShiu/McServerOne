package com.mcserverone.app

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

internal const val RELEASES_REPO = "MinaseShiu/McServerOne"
internal const val RELEASES_PAGE = "https://github.com/$RELEASES_REPO/releases"

internal data class UpdateInfo(
    val tag: String,
    val notes: String,
    val pageUrl: String,
    val apkName: String?,
    val apkUrl: String?,
    val apkSize: Long,
    val sha256: String?,
    val sha256FileUrl: String?
)

/** Checks GitHub for a newer *stable* release and downloads/verifies/installs its APK. */
internal object UpdateManager {
    // Stable tags only: v2.6.0 or v2.5.2-fix / v2.5.2-fix2. alpha/beta/rc never match.
    private val releaseTag = Regex("^v?(\\d+)\\.(\\d+)\\.(\\d+)(?:-fix(\\d*))?$", RegexOption.IGNORE_CASE)
    // Installed name may carry a CI run number: v2.6.0.575, v2.5.2-fix.570.
    private val installedName = Regex("^v?(\\d+)\\.(\\d+)\\.(\\d+)(?:-fix(\\d*))?(?:\\.\\d+)?(?:-.+)?$", RegexOption.IGNORE_CASE)

    private fun key(match: MatchResult): List<Int> {
        val g = match.groupValues
        val fix = if (match.groups[4] == null) 0 else (g[4].toIntOrNull() ?: 1)
        return listOf(g[1].toInt(), g[2].toInt(), g[3].toInt(), fix)
    }

    private fun compare(a: List<Int>, b: List<Int>): Int {
        for (i in a.indices) if (a[i] != b[i]) return a[i].compareTo(b[i])
        return 0
    }

    private fun mirrors(url: String) = listOf(
        DownloadSources.tagged("GH-Proxy", true) to "https://gh-proxy.org/$url",
        DownloadSources.tagged("GH-Proxy.com", true) to "https://gh-proxy.com/$url",
        DownloadSources.tagged("ghproxy.net", true) to "https://ghproxy.net/$url"
    )

    private fun sourcesFor(mode: String, url: String): List<Pair<String, String>> {
        val official = DownloadSources.tagged("GitHub", false) to url
        return when (mode) {
            DownloadSources.OFFICIAL -> listOf(official)
            DownloadSources.MIRROR -> mirrors(url)
            else -> mirrors(url) + official
        }
    }

    /** Returns the newest stable release that is newer than [currentVersionName], or null when up to date. */
    fun checkLatest(currentVersionName: String, mode: String): UpdateInfo? {
        val current = installedName.matchEntire(currentVersionName.trim())?.let { key(it) }
        val api = "https://api.github.com/repos/$RELEASES_REPO/releases?per_page=30"
        // The API is fetched directly first (it is small and usually reachable); mirrors are the fallback.
        val candidates = when (mode) {
            DownloadSources.OFFICIAL -> listOf(api)
            DownloadSources.MIRROR -> mirrors(api).map { it.second } + api
            else -> listOf(api) + mirrors(api).map { it.second }
        }
        var body: String? = null
        val errors = mutableListOf<String>()
        for (address in candidates) {
            try {
                body = httpGetText(address, mapOf("Accept" to "application/vnd.github+json"), connectMs = 8000, readMs = 15000, errorPrefix = tr(R.string.update_manager_001))
                JSONArray(body)
                break
            } catch (error: Exception) {
                body = null
                errors.add(error.message ?: error.javaClass.simpleName)
            }
        }
        if (body == null) throw IOException(tr(R.string.update_manager_002) + errors.firstOrNull().orEmpty())
        val releases = JSONArray(body)
        // Only a release that already has its APK attached counts: right after a tag is created the release can exist
        // while CI is still building the APK, and offering it would only end in "no APK" (until the next, later check).
        var best: Triple<List<Int>, org.json.JSONObject, org.json.JSONObject>? = null
        for (i in 0 until releases.length()) {
            val release = releases.getJSONObject(i)
            if (release.optBoolean("draft") || release.optBoolean("prerelease")) continue
            val match = releaseTag.matchEntire(release.optString("tag_name")) ?: continue
            val assetList = release.optJSONArray("assets")
            val files = (0 until (assetList?.length() ?: 0)).map { assetList!!.getJSONObject(it) }
            val apkFile = (files.firstOrNull { it.optString("name").endsWith(".apk", true) && !it.optString("name").contains("debug", true) }
                ?: files.firstOrNull { it.optString("name").endsWith(".apk", true) })
                ?.takeIf { it.optString("browser_download_url").startsWith("https://github.com/$RELEASES_REPO/releases/download/") && it.optLong("size") > 0L }
                ?: continue
            val k = key(match)
            if (best == null || compare(k, best.first) > 0) best = Triple(k, release, apkFile)
        }
        val (latestKey, latest, apk) = best ?: return null
        if (current != null && compare(latestKey, current) <= 0) return null
        val assets = latest.optJSONArray("assets")
        val allAssets = (0 until (assets?.length() ?: 0)).map { assets!!.getJSONObject(it) }
        val apkName = apk.optString("name")
        val digest = apk.optString("digest").orEmpty().removePrefix("sha256:").takeIf { Regex("[0-9a-fA-F]{64}").matches(it) }
        val shaFile = allAssets.firstOrNull { it.optString("name").equals("$apkName.sha256", true) }?.optString("browser_download_url")
        return UpdateInfo(
            tag = latest.optString("tag_name"),
            notes = latest.optString("body").trim(),
            pageUrl = latest.optString("html_url").ifBlank { RELEASES_PAGE },
            apkName = apkName,
            apkUrl = apk.optString("browser_download_url"),
            apkSize = apk.optLong("size"),
            sha256 = digest,
            sha256FileUrl = shaFile
        )
    }

    private fun updatesDir(context: Context) = File(context.cacheDir, "updates").apply { mkdirs() }

    /** Downloads the APK (mirrors/official per [mode]), verifies SHA-256 when known, then verifies package + signature. */
    fun download(context: Context, info: UpdateInfo, mode: String, onProgress: (Float, String) -> Unit): File {
        val url = info.apkUrl ?: throw IOException(tr(R.string.update_manager_003))
        val dir = updatesDir(context)
        dir.listFiles()?.forEach { it.delete() }
        val name = (info.apkName ?: "update.apk").replace(Regex("[^A-Za-z0-9._-]"), "_")
        val target = File(dir, name)
        val partial = File(dir, "$name.part")
        var expectedSha = info.sha256
        if (expectedSha == null && info.sha256FileUrl != null) {
            expectedSha = runCatching {
                httpGetText(info.sha256FileUrl, connectMs = 8000, readMs = 15000).trim().split(Regex("\\s+")).firstOrNull()
            }.getOrNull()?.takeIf { Regex("[0-9a-fA-F]{64}").matches(it) }
        }
        val failures = mutableListOf<String>()
        var from: String? = null
        for ((sourceName, address) in sourcesFor(mode, url)) {
            partial.delete()
            onProgress(0f, tr(R.string.update_manager_004, sourceName))
            val connection = (URL(address).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000
                readTimeout = 30000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", APP_USER_AGENT)
            }
            try {
                val code = connection.responseCode
                if (code !in 200..299) throw IOException("HTTP $code")
                val total = connection.contentLengthLong.takeIf { it > 0 } ?: info.apkSize
                val digest = MessageDigest.getInstance("SHA-256")
                var downloaded = 0L
                var lastReport = 0L
                connection.inputStream.use { input ->
                    FileOutputStream(partial).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            if (count == 0) continue
                            output.write(buffer, 0, count)
                            digest.update(buffer, 0, count)
                            downloaded += count
                            if (downloaded - lastReport >= 256 * 1024) {
                                lastReport = downloaded
                                val fraction = if (total > 0) (downloaded.toFloat() / total).coerceIn(0f, 1f) else 0f
                                onProgress(fraction, tr(R.string.java_runtime_manager_028, sourceName, formatSize(downloaded)) + if (total > 0) " / ${formatSize(total)}" else "")
                            }
                        }
                        output.fd.sync()
                    }
                }
                if (downloaded == 0L) throw IOException(tr(R.string.java_runtime_manager_025))
                if (info.apkSize > 0 && downloaded != info.apkSize) throw IOException(tr(R.string.update_manager_005, downloaded, info.apkSize))
                val actual = digest.digest().joinToString("") { "%02x".format(it) }
                if (expectedSha != null && !actual.equals(expectedSha, ignoreCase = true)) throw IOException(tr(R.string.java_runtime_manager_026))
                if (target.exists()) target.delete()
                if (!partial.renameTo(target)) throw IOException(tr(R.string.java_runtime_manager_027))
                from = sourceName
                break
            } catch (error: Exception) {
                partial.delete()
                failures.add(tr(R.string.java_runtime_manager_028, sourceName, error.message ?: error.javaClass.simpleName))
            } finally {
                connection.disconnect()
            }
        }
        if (from == null) throw IOException(tr(R.string.update_manager_006) + failures.joinToString("\n"))
        onProgress(1f, tr(R.string.update_manager_007, from))
        verifyApk(context, target)
        onProgress(1f, tr(R.string.update_manager_008, from) + if (expectedSha == null) tr(R.string.update_manager_009) else tr(R.string.update_manager_010))
        return target
    }

    @Suppress("DEPRECATION")
    private fun signerHashes(info: android.content.pm.PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= 28) {
            info.signingInfo?.apkContentsSigners
        } else info.signatures
        return signatures.orEmpty().map { MessageDigest.getInstance("SHA-256").digest(it.toByteArray()).joinToString("") { b -> "%02x".format(b) } }.toSet()
    }

    @Suppress("DEPRECATION")
    private fun versionCodeOf(info: android.content.pm.PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()

    /** Same package, same signing certificate, and a higher versionCode — otherwise the system installer would refuse it anyway. */
    fun verifyApk(context: Context, file: File) {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES
        val archive = pm.getPackageArchiveInfo(file.absolutePath, flags) ?: throw IOException(tr(R.string.update_manager_011))
        if (archive.packageName != context.packageName) throw IOException(tr(R.string.update_manager_012))
        val installed = pm.getPackageInfo(context.packageName, flags)
        val newSigners = signerHashes(archive)
        if (newSigners.isEmpty() || newSigners != signerHashes(installed)) {
            throw IOException(tr(R.string.update_manager_013))
        }
        if (versionCodeOf(archive) <= versionCodeOf(installed)) {
            throw IOException(tr(R.string.update_manager_014, versionCodeOf(archive), versionCodeOf(installed)))
        }
    }

    /**
     * Hands the APK to the system installer. Without the "install unknown apps" permission the installer itself asks
     * for it (many phones show a bottom "allow this app to install apps?" prompt with an "allow" button), so the
     * permission is not checked up front. Returns false only when no installer could be opened, in which case the
     * permission page is opened as a fallback.
     */
    fun install(context: Context, file: File): Boolean {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
        return try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            true
        } catch (error: Exception) {
            if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                false
            } else throw error
        }
    }
}
