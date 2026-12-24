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
private fun runLoaderInstallerIn(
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
    InstallerProcesses.register(process)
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
        InstallerProcesses.unregister(process)
        wakeLock?.release()
    }
    return findLaunchTarget(directory)
        ?: throw IOException(tr(R.string.core_installer_009, directory.absolutePath) + tail.toString().ifBlank { tr(R.string.core_installer_007) } + tr(R.string.core_installer_008, INSTALLER_LOG_NAME))
}


/**
 * Installer processes of running core installs, so a cancelled install can stop its Java process. The owner is the instance id,
 * set on the thread that runs the installer; [cancelled] holds the instances whose install the user cancelled.
 */
internal object InstallerProcesses {
    val owner = ThreadLocal<String?>()
    val cancelled: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()
    private val active = java.util.concurrent.ConcurrentHashMap<String, MutableSet<Process>>()
    fun register(process: Process) {
        owner.get()?.let { active.computeIfAbsent(it) { java.util.concurrent.ConcurrentHashMap.newKeySet() }.add(process) }
    }
    fun unregister(process: Process) { owner.get()?.let { active[it]?.remove(process) } }
    fun killFor(id: String) { active[id]?.forEach { runCatching { it.destroyForcibly() } } }
}

/**
 * Forge / NeoForge installer entry point. Modern versions (Java 17+, started through an args file) install in a
 * private ASCII staging folder whose "libraries" is a link to the shared libraries folder, so the libraries land
 * in one place for every instance (like FCL) and the instance folder only gets the small files it needs.
 * Older Forge (java -jar) keeps its libraries in the instance, so it installs there as before.
 */
internal fun runLoaderInstaller(
    context: Context,
    directory: File,
    installerName: String,
    javaMajor: Int,
    onLine: (String) -> Unit
): String {
    // Forge and NeoForge (Java 17+, started through an args file) share one libraries folder; old jar-started Forge installs in place.
    if (javaMajor < 17) return runLoaderInstallerIn(context, directory, installerName, javaMajor, onLine)
    val shared = sharedLibrariesDirectory(context, directory).apply { mkdirs() }
    val staging = File(context.filesDir, "server-runtime/install-staging").also { it.deleteRecursively(); it.mkdirs() }
    try {
        val linked = runCatching {
            java.nio.file.Files.createSymbolicLink(File(staging, "libraries").toPath(), shared.toPath()); true
        }.getOrDefault(false)
        File(directory, installerName).copyTo(File(staging, installerName), overwrite = true)
        // The loader's version.json (main class, module path, JVM options) is what lets Forge 52+ start without its shim.
        runCatching {
            java.util.zip.ZipFile(File(directory, installerName)).use { zip ->
                zip.getEntry("version.json")?.let { e -> zip.getInputStream(e).use { it.copyTo(File(directory, FORGE_VERSION_JSON).outputStream()) } }
            }
        }
        val target = try {
            runLoaderInstallerIn(context, staging, installerName, javaMajor, onLine)
        } finally {
            runCatching { File(staging, INSTALLER_LOG_NAME).takeIf { it.isFile }?.copyTo(File(directory, INSTALLER_LOG_NAME), overwrite = true) }
        }
        if (!target.startsWith("@")) throw IOException(tr(R.string.shared_libraries_not_args, target))
        if (!linked) {
            // No link support: move what the installer wrote into the shared folder instead.
            val local = File(staging, "libraries")
            local.walkTopDown().filter { it.isFile && it.name != "unix_args.txt" && it.name != "win_args.txt" }.toList().forEach { f ->
                val dest = File(shared, f.relativeTo(local).path)
                if (dest.exists()) f.delete() else { dest.parentFile?.mkdirs(); if (!f.renameTo(dest)) { f.copyTo(dest); f.delete() } }
            }
        }
        // Everything except the libraries and the installer itself goes into the instance (user_jvm_args.txt, run scripts...).
        staging.listFiles()?.filter { it.name != "libraries" && it.name != installerName && it.name != INSTALLER_LOG_NAME }?.forEach { f ->
            f.copyRecursively(File(directory, f.name), overwrite = true)
        }
        // The launch args file stays in the instance too, so the instance is recognised as installed.
        val rel = target.removePrefix("@")
        File(staging, rel).copyTo(File(directory, rel).also { it.parentFile?.mkdirs() }, overwrite = true)
        runCatching { File(directory, SHARED_LIBRARIES_MARKER).createNewFile() }
        return target
    } finally {
        // Delete the link itself first so the shared libraries are never touched.
        File(staging, "libraries").let { if (java.nio.file.Files.isSymbolicLink(it.toPath())) it.delete() }
        staging.deleteRecursively()
    }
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
    InstallerProcesses.register(process)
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
        InstallerProcesses.unregister(process)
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
