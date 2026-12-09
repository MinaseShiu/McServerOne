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
    val checksumAlgorithm: String = "",
    val fallbackUrl: String? = null
)

/**
 * Public metadata adapters for server cores that provide a ready-to-run server JAR.
 * Forge and NeoForge are deliberately not treated as installed: their installer workflows
 * require executing Java installer programs, which the current Android runtime layer cannot do.
 */
internal object ServerCoreCatalog {
    private const val USER_AGENT = "MCServerOne/0.6 (https://github.com/MinaseShiu/McServerOne)"

    fun gameVersions(core: String): List<String> = when (core) {
        "Fabric" -> readVersionArray("https://meta.fabricmc.net/v2/versions/game", "version")
        "Quilt" -> readVersionArray("https://meta.quiltmc.org/v3/versions/game", "version")
        "CatServer" -> catServerArtifacts().keys.sortedWith(minecraftVersionComparator().reversed())
        "Forge" -> forgeVersionMap().keys.sortedWith(minecraftVersionComparator().reversed())
        "NeoForge" -> neoForgeVersionMap().keys.sortedWith(minecraftVersionComparator().reversed())
        else -> throw IOException("暂不支持查询 $core 的游戏版本")
    }

    fun loaderVersions(core: String, minecraftVersion: String): List<String> {
        requireSafeVersion(minecraftVersion)
        if (core == "Forge") return forgeVersionMap()[minecraftVersion].orEmpty()
        if (core == "NeoForge") return neoForgeVersionMap()[minecraftVersion].orEmpty()
        val address = when (core) {
            "Fabric" -> "https://meta.fabricmc.net/v2/versions/loader/$minecraftVersion"
            "Quilt" -> "https://meta.quiltmc.org/v3/versions/loader/$minecraftVersion"
            else -> throw IOException("$core 不需要或暂不支持此加载器版本查询")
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
                if (installer.isBlank()) throw IOException("Fabric 暂无可用的稳定安装器版本")
                ServerCoreArtifact(
                    "https://meta.fabricmc.net/v2/versions/loader/$minecraftVersion/$loaderVersion/$installer/server/jar",
                    "fabric-server-mc$minecraftVersion-loader$loaderVersion.jar",
                    loaderVersion
                )
            }
            "Quilt" -> throw IOException("Quilt 需要使用官方安装器完成服务端安装")
            "CatServer" -> catServerArtifacts()[minecraftVersion]
                ?: throw IOException("CatServer 暂无 Minecraft $minecraftVersion 的官方构建")
            else -> throw IOException("$core 需要专用安装器，当前 Android 安装执行引擎尚未接入")
        }
    }

    /** Quilt keeps its original three-argument installer lookup. */
    fun installerArtifact(core: String, loaderVersion: String, source: String): ServerCoreArtifact =
        installerArtifact(core, "", loaderVersion, source)

    /** Forge/NeoForge ship an installer JAR (run with --installServer) instead of a ready-made server JAR. */
    fun installerArtifact(core: String, minecraftVersion: String, loaderVersion: String, source: String): ServerCoreArtifact {
        requireSafeVersion(loaderVersion)
        if (core == "Quilt") {
            if (source != "official") throw IOException("Quilt 当前仅支持官方安装器下载源")
            val versions = JSONArray(httpGet("https://meta.quiltmc.org/v3/versions/installer"))
            if (versions.length() == 0) throw IOException("Quilt 官方暂未返回安装器版本")
            val latest = versions.getJSONObject(0)
            val installerVersion = latest.optString("version")
            val url = latest.optString("url")
            if (installerVersion.isBlank() || url.isBlank()) throw IOException("Quilt 安装器元数据不完整")
            val sha256 = latest.optJSONObject("hashes")?.optString("sha256").orEmpty()
            val fileName = "quilt-installer-$installerVersion.jar"
            val canonicalUrl = "https://maven.quiltmc.org/repository/release/org/quiltmc/quilt-installer/$installerVersion/$fileName"
            return ServerCoreArtifact(
                url, fileName, loaderVersion, sha256,
                if (sha256.isBlank()) "" else "SHA-256",
                if (url != canonicalUrl) canonicalUrl else null
            )
        }
        val (mavenPath, prefix) = when (core) {
            "Forge" -> "net/minecraftforge/forge" to "forge"
            "NeoForge" -> "net/neoforged/neoforge" to "neoforge"
            else -> throw IOException("$core 不是安装器类核心")
        }
        // Forge Maven coordinates include both Minecraft and Forge versions.
        // NeoForge coordinates use the NeoForge version directly.
        if (core == "Forge") requireSafeVersion(minecraftVersion)
        // Resolve Forge coordinates from the actual Maven metadata. Some historical Forge
        // releases append an additional Minecraft suffix, so guessing the coordinate from
        // the displayed loader version can produce a valid-looking URL that returns 404.
        val artifactVersion = if (core == "Forge") {
            resolveForgeMavenCoordinate(minecraftVersion, loaderVersion, forgeMavenCoordinates())
                ?: throw IOException("Forge Maven 中不存在 Minecraft $minecraftVersion / Forge $loaderVersion 对应的安装器坐标")
        } else loaderVersion
        val file = "$prefix-$artifactVersion-installer.jar"
        val officialBase = if (core == "Forge") "https://maven.minecraftforge.net" else "https://maven.neoforged.net/releases"
        val base = if (source == "bmclapi") "https://bmclapi2.bangbang93.com/maven" else officialBase
        val artifactUrl = "$base/$mavenPath/$artifactVersion/$file"
        val fallback = if (source == "bmclapi") "$officialBase/$mavenPath/$artifactVersion/$file" else null
        return ServerCoreArtifact(artifactUrl, file, loaderVersion, fallbackUrl = fallback)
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
        if (result.isEmpty()) throw IOException("CatServer 官方 Releases 暂无可用的服务端 JAR")
        catServerCache = result
        result
    }

    fun catServerArtifact(minecraftVersion: String): ServerCoreArtifact {
        requireSafeVersion(minecraftVersion)
        return catServerArtifacts()[minecraftVersion]
            ?: throw IOException("CatServer 暂无 Minecraft $minecraftVersion 的官方构建")
    }

    @Volatile private var forgeCache: Map<String, List<String>>? = null
    @Volatile private var neoForgeCache: Map<String, List<String>>? = null

    /** Complete Forge Maven versions, used as the source of truth for both listing and downloads. */
    @Volatile private var forgeMavenCache: List<String>? = null

    private fun forgeMavenCoordinates(): List<String> = forgeMavenCache ?: run {
        val xml = httpGet("https://maven.minecraftforge.net/net/minecraftforge/forge/maven-metadata.xml")
        val versions = Regex("<version>\\s*([^<]+?)\\s*</version>")
            .findAll(xml).map { it.groupValues[1].trim() }
            .filter { it.matches(Regex("[A-Za-z0-9._+-]+")) }
            .distinct().toList()
        if (versions.isEmpty()) throw IOException("Forge Maven 未返回任何可用版本坐标")
        forgeMavenCache = versions
        versions
    }

    /** Minecraft version -> displayed Forge versions (newest first), derived from exact Maven coordinates. */
    private fun forgeVersionMap(): Map<String, List<String>> = forgeCache ?: run {
        val result = forgeVersionsByMinecraft(forgeMavenCoordinates())
        forgeCache = result
        result
    }

    /** Minecraft version -> NeoForge versions (newest first), from the NeoForged maven. */
    private fun neoForgeVersionMap(): Map<String, List<String>> = neoForgeCache ?: run {
        val json = JSONObject(httpGet("https://maven.neoforged.net/api/maven/versions/releases/net/neoforged/neoforge"))
        val array = json.optJSONArray("versions") ?: throw IOException("NeoForge 版本清单格式无效")
        val result = LinkedHashMap<String, MutableList<String>>()
        for (i in 0 until array.length()) {
            val version = array.getString(i)
            val mc = neoForgeMinecraftVersion(version) ?: continue
            result.getOrPut(mc) { mutableListOf() }.add(version)
        }
        val mapped = result.mapValues { it.value.asReversed().toList() }
        neoForgeCache = mapped
        mapped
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
            throw IOException("服务端版本号格式无效")
        }
    }

    private fun httpGet(address: String): String {
        val connection = (URL(address).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 25000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", USER_AGENT)
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IOException("版本服务器返回 HTTP $code")
            return connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}

/** NeoForge 21.1.172 -> Minecraft 1.21.1, 21.0.5 -> 1.21, 20.4.80-beta -> 1.20.4. */
/** Minecraft version -> displayed Forge versions (newest first), derived from exact Maven coordinates. */
internal fun forgeVersionsByMinecraft(coordinates: List<String>): Map<String, List<String>> {
    val result = LinkedHashMap<String, MutableList<String>>()
    for (coordinate in coordinates) {
        val match = Regex("^(\\d+\\.\\d+(?:\\.\\d+)?)-(.+)$").matchEntire(coordinate) ?: continue
        val minecraftVersion = match.groupValues[1]
        val loaderVersion = match.groupValues[2]
        result.getOrPut(minecraftVersion) { mutableListOf() }.add(loaderVersion)
    }
    return result.mapValues { (_, versions) -> versions.distinct().asReversed() }
}

/** Returns the exact published Maven coordinate for a selected Minecraft/Forge pair. */
internal fun resolveForgeMavenCoordinate(
    minecraftVersion: String,
    loaderVersion: String,
    coordinates: List<String>
): String? {
    val expected = "$minecraftVersion-$loaderVersion"
    return coordinates.firstOrNull { it == expected }
}

/** Maps exact Forge Maven coordinates to the versions displayed by the app. */
internal fun neoForgeMinecraftVersion(neoForgeVersion: String): String? {
    val parts = neoForgeVersion.split('.', '-')
    val major = parts.getOrNull(0)?.toIntOrNull() ?: return null
    val minor = parts.getOrNull(1)?.toIntOrNull() ?: return null
    if (major < 20) return null
    // NeoForge switched to Minecraft's year-based version scheme at 26.1.
    // 26.1.x targets Minecraft 26.1, not the legacy 1.26.1 format.
    if (major >= 26) return "$major.$minor"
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
