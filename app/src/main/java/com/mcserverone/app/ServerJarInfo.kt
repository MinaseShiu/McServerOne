package com.mcserverone.app

/** Core, Minecraft version and (optional) build detected from a server JAR file name. */
internal data class ServerJarInfo(val core: String, val version: String, val build: Int?)

private val PAPER_REGEX = Regex("^paper[-_](\\d[\\w.]*?)[-_](\\d+)$", RegexOption.IGNORE_CASE)
private val VANILLA_REGEX =
    Regex("^(?:server|minecraft[-_]server)[-_.](\\d[\\w.\\-]*)$", RegexOption.IGNORE_CASE)
private val OTHER_REGEX =
    Regex("^(spigot|purpur|folia|craftbukkit)[-_](\\d[\\w.]*?)(?:[-_](\\d+))?$", RegexOption.IGNORE_CASE)

/**
 * Detects the server core and version from a JAR file name such as
 * `paper-1.21.4-232.jar` or `server-1.21.4.jar`. Returns null if the name is not recognised.
 */
internal fun parseServerJarName(fileName: String): ServerJarInfo? {
    val name = fileName.trim().removeSuffix(".jar").removeSuffix(".JAR")
    PAPER_REGEX.matchEntire(name)?.let {
        return ServerJarInfo("Paper", it.groupValues[1], it.groupValues[2].toIntOrNull())
    }
    VANILLA_REGEX.matchEntire(name)?.let {
        return ServerJarInfo("Vanilla", it.groupValues[1], null)
    }
    OTHER_REGEX.matchEntire(name)?.let {
        val core = it.groupValues[1].lowercase().replaceFirstChar { c -> c.uppercase() }
        return ServerJarInfo(core, it.groupValues[2], it.groupValues[3].toIntOrNull())
    }
    return null
}
