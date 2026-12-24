package com.mcserverone.app

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

internal data class ServerCoreArtifact(
    val url: String,
    val fileName: String,
    val loaderVersion: String,
    val checksum: String = "",
    val checksumAlgorithm: String = ""
)

/**
 * Public metadata adapters for server cores that provide a ready-to-run server JAR.
 * Forge and NeoForge are deliberately not treated as installed: their installer workflows
 * require executing Java installer programs, which the current Android runtime layer cannot do.
 */
internal object ServerCoreCatalog {
    private const val USER_AGENT = "MCServerOne/0.6 (https://github.com/MinaseShiu/McServerOne)"

    /** [source]: "official", "bmclapi" or anything else (auto / custom) which asks every source and takes the first answer. */
    fun gameVersions(core: String, source: String = "auto"): List<String> = when (core) {
        "Fabric" -> readVersionArray("https://meta.fabricmc.net/v2/versions/game", "version")
        "Quilt" -> readVersionArray("https://meta.quiltmc.org/v3/versions/game", "version")
        "CatServer" -> catServerArtifacts().keys.sortedWith(minecraftVersionComparator().reversed())
        "Arclight" -> arclightGameVersions()
        "Forge" -> forgeGameVersions(source)
        "NeoForge" -> neoForgeVersionMap(source).keys.sortedWith(minecraftVersionComparator().reversed())
        else -> throw IOException(tr(R.string.server_core_catalog_001, core))
    }

    fun loaderVersions(core: String, minecraftVersion: String, source: String = "auto"): List<String> {
        requireSafeVersion(minecraftVersion)
        if (core == "Forge") return forgeLoaderVersions(minecraftVersion, source)
        if (core == "NeoForge") return neoForgeVersionMap(source)[minecraftVersion].orEmpty()
        if (core == "Arclight") return arclightVariants(minecraftVersion).keys.toList()
        val address = when (core) {
            "Fabric" -> "https://meta.fabricmc.net/v2/versions/loader/$minecraftVersion"
            "Quilt" -> "https://meta.quiltmc.org/v3/versions/loader/$minecraftVersion"
            else -> throw IOException(tr(R.string.server_core_catalog_002, core))
        }
        val json = JSONArray(httpGet(address))
        val versions = mutableListOf<String>()
        for (i in 0 until json.length()) {
            val item = json.getJSONObject(i)
            val loader = item.optJSONObject("loader")
            val version = loader?.optString("version").orEmpty()
            if (version.isNotBlank()) versions.add(version)
        }
        return versions.distinct()
    }

    fun serverArtifact(core: String, minecraftVersion: String, loaderVersion: String): ServerCoreArtifact {
        requireSafeVersion(minecraftVersion)
        requireSafeVersion(loaderVersion)
        return when (core) {
            "Fabric" -> {
                val installers = JSONArray(httpGet("https://meta.fabricmc.net/v2/versions/installer"))
                val installer = (0 until installers.length()).map { installers.getJSONObject(it) }
                    .firstOrNull { it.optBoolean("stable", false) }
                    ?.optString("version").orEmpty()
                if (installer.isBlank()) throw IOException(tr(R.string.server_core_catalog_003))
                ServerCoreArtifact(
                    "https://meta.fabricmc.net/v2/versions/loader/$minecraftVersion/$loaderVersion/$installer/server/jar",
                    "fabric-server-mc$minecraftVersion-loader$loaderVersion.jar",
                    loaderVersion
                )
            }
            "Quilt" -> throw IOException(tr(R.string.server_core_catalog_004))
            "Arclight" -> arclightVariants(minecraftVersion)[loaderVersion]
                ?: throw IOException(tr(R.string.server_core_catalog_005, minecraftVersion, loaderVersion))
            "CatServer" -> catServerArtifacts()[minecraftVersion]
                ?: throw IOException(tr(R.string.server_core_catalog_006, minecraftVersion))
            else -> throw IOException(tr(R.string.server_core_catalog_007, core))
        }
    }

    /** Forge/NeoForge ship an installer JAR (run with --installServer) instead of a ready-made server JAR. */
    fun installerArtifact(core: String, loaderVersion: String, source: String): ServerCoreArtifact {
        requireSafeVersion(loaderVersion)
        if (core == "Quilt") {
            if (source != "official") throw IOException(tr(R.string.server_core_catalog_008))
            val versions = JSONArray(httpGet("https://meta.quiltmc.org/v3/versions/installer"))
            if (versions.length() == 0) throw IOException(tr(R.string.server_core_catalog_009))
            val latest = versions.getJSONObject(0)
            val installerVersion = latest.optString("version")
            val url = latest.optString("url")
            if (installerVersion.isBlank() || url.isBlank()) throw IOException(tr(R.string.server_core_catalog_010))
            val sha256 = latest.optJSONObject("hashes")?.optString("sha256").orEmpty()
            return ServerCoreArtifact(url, "quilt-installer-$installerVersion.jar", loaderVersion, sha256, if (sha256.isBlank()) "" else "SHA-256")
        }
        val (mavenPath, prefix) = when (core) {
            "Forge" -> "net/minecraftforge/forge" to "forge"
            // 1.20.1 builds ("1.20.1-47.1.106") are published as net.neoforged:forge
            "NeoForge" -> if (loaderVersion.startsWith("1.")) "net/neoforged/forge" to "forge" else "net/neoforged/neoforge" to "neoforge"
            else -> throw IOException(tr(R.string.server_core_catalog_011, core))
        }
        val file = "$prefix-$loaderVersion-installer.jar"
        val base = if (source == "bmclapi") "https://bmclapi2.bangbang93.com/maven"
        else if (core == "Forge") "https://maven.minecraftforge.net" else "https://maven.neoforged.net/releases"
        return ServerCoreArtifact("$base/$mavenPath/$loaderVersion/$file", file, loaderVersion)
    }


    @Volatile private var catServerCache: Map<String, ServerCoreArtifact>? = null

    /** CatServer publishes ready-to-run JARs as GitHub Release assets. */
    private fun catServerArtifacts(): Map<String, ServerCoreArtifact> = catServerCache ?: run {
        val releases = JSONArray(httpGet("https://api.github.com/repos/Luohuayu/CatServer/releases?per_page=100"))
        val result = LinkedHashMap<String, ServerCoreArtifact>()
        val versionPattern = Regex("\\((1\\.\\d+(?:\\.\\d+)?)\\)")
        for (i in 0 until releases.length()) {
            val release = releases.getJSONObject(i)
            if (release.optBoolean("draft", false) || release.optBoolean("prerelease", false)) continue
            val releaseName = release.optString("name") + " " + release.optString("tag_name")
            val minecraftVersion = versionPattern.find(releaseName)?.groupValues?.get(1) ?: continue
            val assets = release.optJSONArray("assets") ?: continue
            val asset = (0 until assets.length()).map { assets.getJSONObject(it) }.firstOrNull {
                it.optString("name").endsWith(".jar", ignoreCase = true) &&
                    it.optString("browser_download_url").startsWith("https://github.com/Luohuayu/CatServer/releases/download/")
            } ?: continue
            val url = asset.optString("browser_download_url")
            val fileName = asset.optString("name")
            if (url.isNotBlank() && fileName.isNotBlank()) result[minecraftVersion] = ServerCoreArtifact(url, fileName, "")
        }
        if (result.isEmpty()) throw IOException(tr(R.string.server_core_catalog_012))
        catServerCache = result
        result
    }

    fun catServerArtifact(minecraftVersion: String): ServerCoreArtifact {
        requireSafeVersion(minecraftVersion)
        return catServerArtifacts()[minecraftVersion]
            ?: throw IOException(tr(R.string.server_core_catalog_006, minecraftVersion))
    }

    private const val ARCLIGHT_SITE = "https://files.hypertention.cn/v1/files/arclight"
    private val arclightVariantCache = java.util.concurrent.ConcurrentHashMap<String, Map<String, ServerCoreArtifact>>()

    private fun arclightSiteList(path: String): List<JSONObject> {
        val files = JSONObject(httpGet("$ARCLIGHT_SITE$path")).optJSONArray("files") ?: return emptyList()
        return (0 until files.length()).map { files.getJSONObject(it) }
    }

    /** Human-readable result of the last official-site lookup, shown under the version list for troubleshooting. */
    @Volatile var arclightSiteNote: String = ""

    /** Minecraft versions known to the official download API, plus any only found on GitHub. */
    private fun arclightGameVersions(): List<String> {
        val versions = LinkedHashSet<String>()
        arclightSiteNote = ""
        try {
            val items = arclightSiteList("/minecraft")
            items.forEach { item ->
                val name = item.optString("name").ifBlank { item.optString("key").substringAfterLast('/') }
                if (Regex("[A-Za-z0-9._+-]+").matches(name) && name.any { it.isDigit() }) versions.add(name)
            }
            arclightSiteNote = tr(R.string.server_core_catalog_013, items.size, versions.size)
        } catch (e: Exception) {
            arclightSiteNote = tr(R.string.server_core_catalog_014, e.message ?: e.javaClass.simpleName)
        }
        try { versions.addAll(arclightGithubArtifacts().keys) } catch (_: Exception) {}
        if (versions.isEmpty()) throw IOException(tr(R.string.server_core_catalog_015))
        return versions.sortedWith(minecraftVersionComparator().reversed())
    }

    /**
     * "<loader>-<version>" -> artifact for one Minecraft version, from the official download API
     * (stable builds first, then snapshots, newest first) with GitHub Releases as fallback.
     */
    private fun arclightVariants(minecraftVersion: String): Map<String, ServerCoreArtifact> {
        requireSafeVersion(minecraftVersion)
        arclightVariantCache[minecraftVersion]?.let { return it }
        val result = LinkedHashMap<String, ServerCoreArtifact>()
        val safe = Regex("[A-Za-z0-9._+-]+")
        try {
            val loaders = arclightSiteList("/minecraft/$minecraftVersion/loaders").map { it.optString("name") }.filter { safe.matches(it) }
            for (kind in listOf("stable", "snapshot")) {
                for (loader in loaders) {
                    val entries = try {
                        arclightSiteList("/minecraft/$minecraftVersion/loaders/$loader/versions-$kind")
                    } catch (_: Exception) { emptyList() }
                    for (entry in entries.sortedByDescending { it.optString("last-modified") }) {
                        val name = entry.optString("name")
                        val url = entry.optString("permlink").ifBlank { entry.optString("link") }
                        if (!safe.matches(name) || !url.startsWith("https://files.hypertention.cn/v1/")) continue
                        if (entry.optString("type") == "directory" && entry.optString("permlink").isBlank()) continue
                        var label = "$loader-$name"
                        if (kind == "snapshot" && !label.contains("snapshot", ignoreCase = true)) label += "-snapshot"
                        result.putIfAbsent(label, ServerCoreArtifact(url, "arclight-$loader-$minecraftVersion-$name.jar", label))
                    }
                }
            }
        } catch (_: Exception) {}
        try { arclightGithubArtifacts()[minecraftVersion]?.forEach { (k, v) -> result.putIfAbsent(k, v) } } catch (_: Exception) {}
        if (result.isEmpty()) throw IOException(tr(R.string.server_core_catalog_016, minecraftVersion))
        arclightVariantCache[minecraftVersion] = result
        return result
    }

    @Volatile private var arclightGithubCache: Map<String, Map<String, ServerCoreArtifact>>? = null

    /**
     * Arclight (Bukkit API on Forge/NeoForge/Fabric) publishes ready-to-run JARs as GitHub Release assets named
     * `arclight-<loader>-<minecraft>-<version>.jar`. Result: Minecraft version -> ("<loader>-<version>" -> artifact).
     * Pre-releases get a "-snapshot" suffix so they stay hidden unless test versions are enabled.
     */
    private fun arclightGithubArtifacts(): Map<String, Map<String, ServerCoreArtifact>> = arclightGithubCache ?: run {
        val releases = JSONArray(httpGet("https://api.github.com/repos/IzzelAliz/Arclight/releases?per_page=100"))
        val result = LinkedHashMap<String, LinkedHashMap<String, ServerCoreArtifact>>()
        val loaderPattern = Regex("(neoforge|forge|fabric)", RegexOption.IGNORE_CASE)
        val mcPattern = Regex("(?<![\\d.])((?:1\\.\\d{1,2}(?:\\.\\d{1,2})?)|(?:2\\d\\.\\d{1,2}(?:\\.\\d{1,2})?))(?![\\d])")
        for (i in 0 until releases.length()) {
            val release = releases.getJSONObject(i)
            if (release.optBoolean("draft", false)) continue
            val prerelease = release.optBoolean("prerelease", false)
            val assets = release.optJSONArray("assets") ?: continue
            // Tag looks like "FeudalKings/1.0.1"; the part after "/" is the Arclight version.
            val tagVersion = release.optString("tag_name").substringAfterLast('/')
            val releaseText = release.optString("name") + " " + release.optString("body")
            for (j in 0 until assets.length()) {
                val asset = assets.getJSONObject(j)
                val fileName = asset.optString("name")
                val url = asset.optString("browser_download_url")
                if (!url.startsWith("https://github.com/IzzelAliz/Arclight/releases/download/")) continue
                if (!fileName.endsWith(".jar", ignoreCase = true)) continue
                if (fileName.contains("sources", ignoreCase = true) || fileName.contains("javadoc", ignoreCase = true)) continue
                val loader = loaderPattern.find(fileName)?.value?.lowercase() ?: continue
                // Arclight's own version (1.0.x) also looks like "1.x.y", so only real Minecraft minors count.
                fun plausible(v: String) = !v.startsWith("1.") || (v.split('.')[1].toIntOrNull() ?: 0) >= 7
                val minecraft = mcPattern.findAll(fileName.substringBefore(".jar")).map { it.groupValues[1] }.firstOrNull(::plausible)
                    ?: mcPattern.findAll(releaseText).map { it.groupValues[1] }.firstOrNull(::plausible) ?: continue
                val version = tagVersion.ifBlank { fileName.removeSuffix(".jar") }
                var label = "$loader-$version"
                if (prerelease && !label.contains("snapshot", ignoreCase = true)) label += "-snapshot"
                if (!Regex("[A-Za-z0-9._+-]+").matches(label)) continue
                result.getOrPut(minecraft) { LinkedHashMap() }.putIfAbsent(label, ServerCoreArtifact(url, fileName, label))
            }
        }
        if (result.isEmpty()) throw IOException(tr(R.string.server_core_catalog_017))
        arclightGithubCache = result
        result
    }

    private val forgeCache = java.util.concurrent.ConcurrentHashMap<String, Map<String, List<String>>>()
    private val neoForgeCache = java.util.concurrent.ConcurrentHashMap<String, Map<String, List<String>>>()
    private const val MIRROR = "https://bmclapi2.bangbang93.com"

    /** Minecraft version -> Forge versions (newest first), from the official promotions index. */
    private fun forgeOfficialMap(): Map<String, List<String>> = forgeCache.getOrPut("official") {
        val json = JSONObject(httpGet("https://files.minecraftforge.net/net/minecraftforge/forge/maven-metadata.json", 8000, 12000))
        val result = LinkedHashMap<String, List<String>>()
        val keys = json.keys()
        while (keys.hasNext()) {
            val mc = keys.next()
            val array = json.optJSONArray(mc) ?: continue
            val versions = (0 until array.length()).map { array.getString(it) }
                .filter { it.matches(Regex("[A-Za-z0-9._+-]+")) }
            if (versions.isNotEmpty()) result[mc] = versions.asReversed()
        }
        result
    }

    private fun forgeMirrorGameVersions(): List<String> {
        val array = JSONArray(httpGet("$MIRROR/forge/minecraft", 8000, 12000))
        return (0 until array.length()).map { array.getString(it) }.filter { it.matches(Regex("[A-Za-z0-9._+-]+")) }
            .also { if (it.isEmpty()) throw IOException(tr(R.string.server_core_catalog_018)) }
    }

    private fun forgeMirrorLoaderVersions(mc: String): List<String> {
        val array = JSONArray(httpGet("$MIRROR/forge/minecraft/$mc", 8000, 12000))
        val versions = (0 until array.length()).mapNotNull { array.optJSONObject(it)?.optString("version")?.takeIf { v -> v.isNotBlank() } }
            .filter { it.matches(Regex("[A-Za-z0-9._+-]+")) }.distinct()
        return versions.sortedWith(minecraftVersionComparator().reversed())
    }

    private fun forgeGameVersions(source: String): List<String> {
        val cmp = minecraftVersionComparator().reversed()
        return when (source) {
            "official" -> forgeOfficialMap().keys.sortedWith(cmp)
            "bmclapi" -> forgeMirrorGameVersions().sortedWith(cmp)
            else -> firstSuccessful({ forgeOfficialMap().keys.toList() }, { forgeMirrorGameVersions() }).sortedWith(cmp)
        }
    }

    private fun forgeLoaderVersions(mc: String, source: String): List<String> = when (source) {
        "official" -> forgeOfficialMap()[mc].orEmpty()
        "bmclapi" -> forgeMirrorLoaderVersions(mc)
        else -> firstSuccessful({ forgeOfficialMap()[mc].orEmpty().ifEmpty { throw IOException(tr(R.string.server_core_catalog_019)) } }, { forgeMirrorLoaderVersions(mc) })
    }

    private fun groupNeoForge(all: List<String>): Map<String, List<String>> {
        val result = LinkedHashMap<String, MutableList<String>>()
        for (version in all) {
            if (!version.matches(Regex("[A-Za-z0-9._+-]+"))) continue
            // NeoForge for Minecraft 1.20.1 lives in the older "net.neoforged:forge" artifact, versioned "1.20.1-47.1.106".
            val legacy = Regex("^(1\\.\\d+(?:\\.\\d+)?)-.+").find(version)?.groupValues?.get(1)
            val mc = legacy ?: neoForgeMinecraftVersion(version) ?: continue
            result.getOrPut(mc) { mutableListOf() }.add(version)
        }
        // Maven listings are oldest first; keep versions newest first.
        return result.mapValues { it.value.asReversed().toList() }
    }

    private fun neoForgeOfficialMap(): Map<String, List<String>> {
        val json = JSONObject(httpGet("https://maven.neoforged.net/api/maven/versions/releases/net/neoforged/neoforge", 8000, 12000))
        val array = json.optJSONArray("versions") ?: throw IOException(tr(R.string.server_core_catalog_020))
        val legacy = runCatching {
            val old = JSONObject(httpGet("https://maven.neoforged.net/api/maven/versions/releases/net/neoforged/forge", 8000, 12000)).optJSONArray("versions")
            if (old == null) emptyList() else (0 until old.length()).map { old.getString(it) }
        }.getOrDefault(emptyList())
        return groupNeoForge((0 until array.length()).map { array.getString(it) } + legacy)
    }

    /** BMCLAPI only lists NeoForge per Minecraft version, so ask for every release since 1.20.1. */
    private fun neoForgeMirrorMap(): Map<String, List<String>> {
        val manifest = JSONObject(httpGet("$MIRROR/mc/game/version_manifest_v2.json", 8000, 12000)).getJSONArray("versions")
        val cmp = minecraftVersionComparator()
        val releases = (0 until manifest.length()).mapNotNull { manifest.getJSONObject(it).takeIf { o -> o.optString("type") == "release" }?.optString("id") }
            .filter { cmp.compare(it, "1.20.1") >= 0 }
        val pool = java.util.concurrent.Executors.newFixedThreadPool(8)
        try {
            val jobs = releases.map { mc ->
                pool.submit(java.util.concurrent.Callable {
                    runCatching {
                        val array = JSONArray(httpGet("$MIRROR/neoforge/list/$mc", 8000, 12000))
                        val versions = (0 until array.length()).mapNotNull { i ->
                            val o = array.optJSONObject(i) ?: return@mapNotNull null
                            o.optString("version").ifBlank { o.optString("rawVersion").removePrefix("neoforge-") }.takeIf { v -> v.isNotBlank() }
                        }.filter { it.matches(Regex("[A-Za-z0-9._+-]+")) }
                        mc to versions
                    }.getOrNull()
                })
            }
            val result = LinkedHashMap<String, List<String>>()
            jobs.forEach { job -> job.get()?.let { (mc, v) -> if (v.isNotEmpty()) result[mc] = v.sortedWith(minecraftVersionComparator().reversed()) } }
            if (result.isEmpty()) throw IOException(tr(R.string.server_core_catalog_021))
            return result
        } finally {
            pool.shutdownNow()
        }
    }

    private fun neoForgeMirrorMetadataMap(): Map<String, List<String>> {
        val xml = httpGet("$MIRROR/maven/net/neoforged/neoforge/maven-metadata.xml", 8000, 12000)
        val versions = Regex("<version>([^<]+)</version>").findAll(xml).map { it.groupValues[1].trim() }.toList()
        if (versions.isEmpty()) throw IOException(tr(R.string.server_core_catalog_022))
        val legacy = runCatching {
            Regex("<version>([^<]+)</version>").findAll(httpGet("$MIRROR/maven/net/neoforged/forge/maven-metadata.xml", 8000, 12000))
                .map { it.groupValues[1].trim() }.toList()
        }.getOrDefault(emptyList())
        return groupNeoForge(versions + legacy)
    }

    private fun neoForgeVersionMap(source: String): Map<String, List<String>> {
        val key = if (source == "official" || source == "bmclapi") source else "race"
        neoForgeCache[key]?.let { return it }
        val map = when (key) {
            "official" -> neoForgeOfficialMap()
            "bmclapi" -> firstSuccessful({ neoForgeMirrorMetadataMap() }, { neoForgeMirrorMap() })
            else -> firstSuccessful({ neoForgeOfficialMap() }, { neoForgeMirrorMetadataMap() }, { neoForgeMirrorMap() })
        }
        if (map.isEmpty()) throw IOException(tr(R.string.server_core_catalog_023))
        neoForgeCache[key] = map
        return map
    }

    /** Runs every task at once and returns the first result that does not throw. */
    private fun <T> firstSuccessful(vararg tasks: () -> T): T {
        val pool = java.util.concurrent.Executors.newFixedThreadPool(tasks.size)
        try {
            val completion = java.util.concurrent.ExecutorCompletionService<T>(pool)
            tasks.forEach { task -> completion.submit(java.util.concurrent.Callable { task() }) }
            var last: Exception? = null
            repeat(tasks.size) {
                try { return completion.take().get() } catch (e: Exception) { last = e }
            }
            throw IOException(tr(R.string.server_core_catalog_024) + (last?.cause?.message ?: last?.message ?: tr(R.string.mod_repository_020)) + tr(R.string.server_core_catalog_025))
        } finally {
            pool.shutdownNow()
        }
    }

    /** Chosen automatically: label for the UI plus the source key understood by [installerArtifact]. */
    data class SourceChoice(val source: String, val label: String)

    private fun probeSpeed(address: String): Long? = runCatching {
        val connection = (URL(address).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5000
            readTimeout = 6000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Range", "bytes=0-262143")
        }
        try {
            val started = System.nanoTime()
            val code = connection.responseCode
            if (code != 200 && code != 206) return@runCatching null
            var total = 0L
            val buffer = ByteArray(16 * 1024)
            connection.inputStream.use { input ->
                while (total < 262144) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    total += n
                    if ((System.nanoTime() - started) / 1_000_000 > 9000) break
                }
            }
            val ms = ((System.nanoTime() - started) / 1_000_000).coerceAtLeast(1)
            // An error page served with status 200 is tiny; every jar/installer here is far bigger than this.
            if (total < 64 * 1024) null else total * 1000 / ms
        } finally {
            connection.disconnect()
        }
    }.getOrNull()

    /** The official server.jar address of a vanilla version (resolved through Mojang's metadata), or null when unreachable. */
    private fun vanillaOfficialServerUrl(version: String): String? = runCatching {
        val manifest = JSONObject(httpGet("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json")).getJSONArray("versions")
        val metaUrl = (0 until manifest.length()).map { manifest.getJSONObject(it) }.first { it.getString("id") == version }.getString("url")
        JSONObject(httpGet(metaUrl)).getJSONObject("downloads").getJSONObject("server").getString("url")
    }.getOrNull()

    /**
     * Downloads the first 256 KB of the REAL file from each source at the same time and ranks the sources that answered,
     * fastest first. Probing the actual jar (not a metadata file) matters: a mirror can serve its metadata and still not
     * have this particular version yet, which used to end in an HTTP 404 after "auto" had picked it.
     * Only Vanilla, Forge and NeoForge have a mirror; every other core only has its official source. Official is always
     * kept as the last resort, even when its probe failed, so the caller has something to fall back to.
     */
    fun rankSources(core: String, minecraftVersion: String, loaderVersion: String): List<SourceChoice> {
        val candidates: Map<String, () -> String?> = when (core) {
            "Forge", "NeoForge" -> mapOf(
                "official" to { installerArtifact(core, loaderVersion, "official").url },
                "bmclapi" to { installerArtifact(core, loaderVersion, "bmclapi").url }
            )
            "Vanilla" -> mapOf(
                "official" to { vanillaOfficialServerUrl(minecraftVersion) },
                "bmclapi" to { "https://bmclapi2.bangbang93.com/version/$minecraftVersion/server" }
            )
            else -> return listOf(SourceChoice("official", tr(R.string.server_core_catalog_026)))
        }
        val results = java.util.concurrent.ConcurrentHashMap<String, Long>()
        val threads = candidates.map { (key, address) ->
            Thread { address()?.let { probeSpeed(it) }?.let { results[key] = it } }.also { it.start() }
        }
        threads.forEach { it.join(14000) }
        fun label(key: String, speed: Long?) =
            (if (key == "bmclapi") DownloadSources.tagged("BMCLAPI", true) else tr(R.string.server_core_catalog_026)) +
                (if (speed != null) tr(R.string.server_core_catalog_028, speed / 1024) else "")
        val ranked = results.entries.sortedByDescending { it.value }.map { SourceChoice(it.key, label(it.key, it.value)) }.toMutableList()
        if (ranked.none { it.source == "official" }) ranked += SourceChoice("official", label("official", null))
        return ranked
    }

    private fun readVersionArray(address: String, key: String): List<String> {
        val json = JSONArray(httpGet(address))
        val versions = mutableListOf<String>()
        for (i in 0 until json.length()) {
            val item = json.getJSONObject(i)
            val version = item.optString(key)
            if (version.isNotBlank()) versions.add(version)
        }
        return versions.distinct()
    }

    private fun requireSafeVersion(value: String) {
        if (value.isBlank() || !value.matches(Regex("[A-Za-z0-9._+-]+"))) {
            throw IOException(tr(R.string.server_core_catalog_029))
        }
    }

    private fun httpGet(address: String, connectMs: Int = 15000, readMs: Int = 25000): String =
        httpGetText(address, connectMs = connectMs, readMs = readMs, errorPrefix = tr(R.string.server_core_catalog_030), userAgent = USER_AGENT)
}

/**
 * NeoForge 21.1.172 -> Minecraft 1.21.1, 21.0.5 -> 1.21, 20.4.80-beta -> 1.20.4.
 * Since Minecraft dropped the leading "1." (26.1, 26.1.1 ...), NeoForge follows it: 26.1.0.5 -> 26.1, 26.1.2.3 -> 26.1.2.
 */
internal fun neoForgeMinecraftVersion(neoForgeVersion: String): String? {
    val parts = neoForgeVersion.split('.', '-')
    val major = parts.getOrNull(0)?.toIntOrNull() ?: return null
    val minor = parts.getOrNull(1)?.toIntOrNull() ?: return null
    if (major < 20) return null
    if (major == 47) return "1.20.1" // 1.20.1 builds are numbered 47.1.x
    if (major >= 26) {
        val patch = parts.getOrNull(2)?.toIntOrNull() ?: 0
        return if (patch == 0) "$major.$minor" else "$major.$minor.$patch"
    }
    return if (minor == 0) "1.$major" else "1.$major.$minor"
}

/** Orders Minecraft release versions numerically (1.9 < 1.12.2 < 1.20.1). */
internal fun minecraftVersionComparator(): Comparator<String> = Comparator { a, b ->
    val pa = a.split('.', '-').map { it.toIntOrNull() ?: 0 }
    val pb = b.split('.', '-').map { it.toIntOrNull() ?: 0 }
    for (i in 0 until maxOf(pa.size, pb.size)) {
        val d = pa.getOrElse(i) { 0 }.compareTo(pb.getOrElse(i) { 0 })
        if (d != 0) return@Comparator d
    }
    0
}
