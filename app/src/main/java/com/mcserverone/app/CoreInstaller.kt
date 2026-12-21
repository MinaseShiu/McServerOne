package com.mcserverone.app

import android.content.Context
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Full installer output is kept next to the instance so a failed install can always be inspected. */
internal const val INSTALLER_LOG_NAME = "mc-server-one-installer.log"

private fun startInstallerLog(directory: File, header: String): File? = try {
    File(directory, INSTALLER_LOG_NAME).also { it.writeText(header + "\n", Charsets.UTF_8) }
} catch (_: Exception) { null }

private fun File?.appendInstallerLine(line: String) {
    try { this?.appendText(line + "\n", Charsets.UTF_8) } catch (_: Exception) { }
}

/** The Forge/NeoForge installer writes the real exception to installer.log / <installer>.log, not to stdout. */
private fun installerOwnLogTail(directory: File, installerName: String, maxChars: Int = 3500): String {
    val candidates = listOf(File(directory, "installer.log"), File(directory, "$installerName.log"))
    val file = candidates.filter { it.isFile }.maxByOrNull { it.lastModified() } ?: return ""
    val text = try { file.readText(Charsets.UTF_8) } catch (_: Exception) { return "" }
    val interesting = text.lines().filter {
        it.contains("Exception") || it.contains("Error") || it.contains("error") || it.contains("Caused by") ||
            it.contains("Failed") || it.contains("failed") || it.trimStart().startsWith("at ").not() && it.contains("problem")
    }.joinToString("\n")
    val body = if (interesting.isNotBlank()) interesting else text
    return "\n--- ${file.name} ---\n" + body.takeLast(maxChars)
}

/** Short-lived, CPU-bound installer JVM: C1-only JIT warms up faster, and Serial GC avoids GC threads on phones. */
private fun installerJvmFlags(javaMajor: Int): Array<String> =
    if (javaMajor >= 17) arrayOf("-XX:TieredStopAtLevel=1", "-XX:+UseSerialGC", "-Xshare:auto")
    else arrayOf("-XX:TieredStopAtLevel=1")

private fun acquireInstallerWakeLock(context: Context): android.os.PowerManager.WakeLock? = try {
    (context.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager)
        .newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "mcserverone:installer")
        .apply { acquire(35L * 60 * 1000) }
} catch (_: Exception) { null }

/**
 * Runs the official Forge / NeoForge installer (`java -jar installer.jar --installServer`) inside the
 * instance directory and returns the launch target to store for the instance:
 *  - "@libraries/.../unix_args.txt" for modern Forge/NeoForge (started with `java @args`), or
 *  - the name of the generated `forge-*.jar` for legacy versions (started with `java -jar`).
 */
internal fun runLoaderInstaller(
    context: Context,
    directory: File,
    installerName: String,
    javaMajor: Int,
    onLine: (String) -> Unit
): String {
    if (verifyInstalledJava(context, javaMajor) == null) throw IOException(tr(R.string.core_installer_001, javaMajor))
    val runtime = javaRuntimeDirectory(context, javaMajor)
    val temp = File(context.filesDir, "server-runtime/tmp").apply { mkdirs() }
    val home = File(context.filesDir, "server-runtime/home").apply { mkdirs() }
    val builder = ProcessBuilder(
        File(runtime, "bin/java").absolutePath,
        "-Xmx1G",
        *installerJvmFlags(javaMajor),
        "-Djava.io.tmpdir=${temp.absolutePath}",
        "-Duser.home=${home.absolutePath}",
        "-Djava.awt.headless=true",
        *UTF8_JVM_FLAGS,
        "-jar", installerName,
        "--installServer"
    ).directory(directory).redirectErrorStream(true)
    configureJavaEnvironment(context, builder.environment(), runtime, home, temp, isJava8Runtime(runtime)) { }
    val log = startInstallerLog(directory, tr(R.string.core_installer_002) + builder.command().joinToString(" ") + tr(R.string.core_installer_003) + directory.absolutePath)
    val wakeLock = acquireInstallerWakeLock(context)
    val process = try { builder.start() } catch (error: Exception) {
        wakeLock?.release()
        throw IOException(tr(R.string.core_installer_004, error.message ?: error.javaClass.simpleName), error)
    }
    val watchdog = Thread {
        try {
            if (!process.waitFor(30, TimeUnit.MINUTES)) process.destroyForcibly()
        } catch (_: InterruptedException) {
        }
    }.apply { isDaemon = true; start() }
    val tail = StringBuilder()
    val startedNanos = System.nanoTime()
    try {
        process.inputStream.bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.forEach { line ->
                log.appendInstallerLine("[+" + (System.nanoTime() - startedNanos) / 100_000_000 / 10.0 + "s] " + line)
                tail.append(line).append('\n'); if (tail.length > 3000) tail.delete(0, tail.length - 3000)
                onLine(line)
            }
        }
        val exit = process.waitFor()
        log.appendInstallerLine(tr(R.string.core_installer_005, exit))
        if (exit != 0) throw IOException(installerNetworkHint(tail.toString() + installerOwnLogTail(directory, installerName)) + tr(R.string.core_installer_006, exit) + tail.toString().ifBlank { tr(R.string.core_installer_007) } + installerOwnLogTail(directory, installerName) + tr(R.string.core_installer_008, INSTALLER_LOG_NAME))
    } finally {
        watchdog.interrupt()
        process.destroy()
        wakeLock?.release()
    }
    return findLaunchTarget(directory)
        ?: throw IOException(tr(R.string.core_installer_009, directory.absolutePath) + tail.toString().ifBlank { tr(R.string.core_installer_007) } + tr(R.string.core_installer_008, INSTALLER_LOG_NAME))
}


/**
 * Runs the official Quilt installer in CLI mode. Quilt Installer 0.15.x requires Java 17,
 * even when the installed Minecraft server itself will later use an older Java runtime.
 * It creates quilt-server-launch.jar, server.jar and the libraries directory in the instance.
 */
internal fun runQuiltInstaller(
    context: Context,
    directory: File,
    installerName: String,
    minecraftVersion: String,
    loaderVersion: String,
    onLine: (String) -> Unit
): String {
    if (verifyInstalledJava(context, 17) == null) {
        throw IOException(tr(R.string.core_installer_010))
    }
    val runtime = javaRuntimeDirectory(context, 17)
    val temp = File(context.filesDir, "server-runtime/tmp").apply { mkdirs() }
    val home = File(context.filesDir, "server-runtime/home").apply { mkdirs() }
    val builder = ProcessBuilder(
        File(runtime, "bin/java").absolutePath,
        "-Xmx1G",
        *installerJvmFlags(17),
        "-Djava.io.tmpdir=${temp.absolutePath}",
        "-Duser.home=${home.absolutePath}",
        "-Djava.awt.headless=true",
        *UTF8_JVM_FLAGS,
        "-jar", installerName,
        "install", "server", minecraftVersion, loaderVersion,
        "--download-server", "--install-dir=."
    ).directory(directory).redirectErrorStream(true)
    configureJavaEnvironment(context, builder.environment(), runtime, home, temp, isJava8Runtime(runtime)) { }
    val log = startInstallerLog(directory, tr(R.string.core_installer_002) + builder.command().joinToString(" ") + tr(R.string.core_installer_003) + directory.absolutePath)
    val wakeLock = acquireInstallerWakeLock(context)
    val process = try { builder.start() } catch (error: Exception) {
        wakeLock?.release()
        throw IOException(tr(R.string.core_installer_011, error.message ?: error.javaClass.simpleName), error)
    }
    val watchdog = Thread {
        try {
            if (!process.waitFor(30, TimeUnit.MINUTES)) process.destroyForcibly()
        } catch (_: InterruptedException) {
        }
    }.apply { isDaemon = true; start() }
    val tail = StringBuilder()
    val startedNanos = System.nanoTime()
    try {
        process.inputStream.bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.forEach { line ->
                log.appendInstallerLine("[+" + (System.nanoTime() - startedNanos) / 100_000_000 / 10.0 + "s] " + line)
                tail.append(line).append('\n'); if (tail.length > 3000) tail.delete(0, tail.length - 3000)
                onLine(line)
            }
        }
        val exit = process.waitFor()
        log.appendInstallerLine(tr(R.string.core_installer_005, exit))
        if (exit != 0) throw IOException(installerNetworkHint(tail.toString()) + tr(R.string.core_installer_012, exit) + tail.toString().ifBlank { tr(R.string.core_installer_007) } + tr(R.string.core_installer_008, INSTALLER_LOG_NAME))
    } finally {
        wakeLock?.release()
        watchdog.interrupt()
        process.destroy()
    }
    val launcher = File(directory, "quilt-server-launch.jar")
    val vanillaServer = File(directory, "server.jar")
    val libraries = File(directory, "libraries")
    if (!launcher.isFile || !vanillaServer.isFile || !libraries.isDirectory) {
        throw IOException(tr(R.string.core_installer_013, directory.absolutePath) +
            listOf(launcher to "quilt-server-launch.jar", vanillaServer to "server.jar", libraries to "libraries/")
                .filter { (f, _) -> !(f.isFile || f.isDirectory) }.joinToString { it.second } +
            tr(R.string.core_installer_014) + tail.toString().ifBlank { tr(R.string.core_installer_007) } + tr(R.string.core_installer_008, INSTALLER_LOG_NAME))
    }
    return launcher.name
}

internal fun findLaunchTarget(directory: File): String? {
    val libraries = File(directory, "libraries")
    for (group in listOf("net/neoforged/neoforge", "net/neoforged/forge", "net/minecraftforge/forge")) {
        val versions = File(libraries, group).listFiles { f -> f.isDirectory }?.sortedByDescending { it.name }.orEmpty()
        for (versionDir in versions) {
            if (File(versionDir, "unix_args.txt").isFile) return "@libraries/$group/${versionDir.name}/unix_args.txt"
        }
    }
    return directory.listFiles { f ->
        f.isFile && f.name.startsWith("forge-") && f.name.endsWith(".jar") && !f.name.contains("installer")
    }?.maxByOrNull { it.lastModified() }?.name
}


/**
 * Forge/Quilt installers download from Mojang and Forge hosts on their own, outside this app's download-source setting.
 * When their log shows a refused or failed connection, say so up front instead of leaving it buried in a stack trace.
 */
internal fun installerNetworkHint(log: String): String {
    val networkFailure = listOf("Connection refused", "UnknownHostException", "Failed to establish connection", "Connection timed out", "SSLHandshakeException")
        .any { log.contains(it, ignoreCase = true) }
    if (!networkFailure) return ""
    val fakeIp = Regex("""\b198\.1[89]\.\d+\.\d+\b""").containsMatchIn(log)
    return buildString {
        append(tr(R.string.core_installer_015))
        if (fakeIp) append(tr(R.string.core_installer_016))
        append(tr(R.string.core_installer_017))
    }
}
