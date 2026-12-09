package com.mcserverone.app

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

internal data class ServerCoreArtifact(
    val url: String,
    val fileName: String,
    val loaderVersion: String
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
            "Quilt" -> throw IOException(
                "Quilt 官方 Meta API 没有 /server/jar 下载接口（该地址会返回 HTTP 404）。Quilt 官方安装需要下载 Installer 并运行 Java 安装器；当前应用尚未接入安装器执行引擎，因此已阻止错误下载。"
            )
            else -> throw IOException("$core 需要专用安装器，当前 Android 安装执行引擎尚未接入")
        }
    }

    /** Forge/NeoForge ship an installer JAR (run with --installServer) instead of a ready-made server JAR. */
    fun installerArtifact(core: String, loaderVersion: String, source: String): ServerCoreArtifact {
        requireSafeVersion(loaderVersion)
        val (mavenPath, prefix) = when (core) {
            "Forge" -> "net/minecraftforge/forge" to "forge"
            "NeoForge" -> "net/neoforged/neoforge" to "neoforge"
            else -> throw IOException("$core 不是安装器类核心")
        }
        val file = "$prefix-$loaderVersion-installer.jar"
        val base = if (source == "bmclapi") "https://bmclapi2.bangbang93.com/maven"
        else if (core == "Forge") "https://maven.minecraftforge.net" else "https://maven.neoforged.net/releases"
        return ServerCoreArtifact("$base/$mavenPath/$loaderVersion/$file", file, loaderVersion)
    }

    @Volatile private var forgeCache: Map<String, List<String>>? = null
    @Volatile private var neoForgeCache: Map<String, List<String>>? = null

    /** Minecraft version -> Forge versions (newest first), from the official promotions index. */
    private fun forgeVersionMap(): Map<String, List<String>> = forgeCache ?: run {
        val json = JSONObject(httpGet("https://files.minecraftforge.net/net/minecraftforge/forge/maven-metadata.json"))
        val result = LinkedHashMap<String, List<String>>()
        val keys = json.keys()
        while (keys.hasNext()) {
            val mc = keys.next()
            val array = json.optJSONArray(mc) ?: continue
            val versions = (0 until array.length()).map { array.getString(it) }
                .filter { it.matches(Regex("[A-Za-z0-9._+-]+")) }
            if (versions.isNotEmpty()) result[mc] = versions.asReversed()
        }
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
internal fun neoForgeMinecraftVersion(neoForgeVersion: String): String? {
    val parts = neoForgeVersion.split('.', '-')
    val major = parts.getOrNull(0)?.toIntOrNull() ?: return null
    val minor = parts.getOrNull(1)?.toIntOrNull() ?: return null
    if (major < 20) return null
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
