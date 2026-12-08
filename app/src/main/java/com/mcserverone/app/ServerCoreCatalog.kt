package com.mcserverone.app

import org.json.JSONArray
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
        else -> throw IOException("暂不支持查询 $core 的游戏版本")
    }

    fun loaderVersions(core: String, minecraftVersion: String): List<String> {
        requireSafeVersion(minecraftVersion)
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
            "Quilt" -> ServerCoreArtifact(
                "https://meta.quiltmc.org/v3/versions/loader/$minecraftVersion/$loaderVersion/server/jar",
                "quilt-server-mc$minecraftVersion-loader$loaderVersion.jar",
                loaderVersion
            )
            else -> throw IOException("$core 需要专用安装器，当前 Android 安装执行引擎尚未接入")
        }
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
