package com.mcserverone.app

import android.content.Context
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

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
    val runtimeStatus = runCatching { verifyInstalledJava(context, javaMajor) }.getOrNull()
    if (runtimeStatus == null) throw IOException("Java $javaMajor Android ARM64 运行环境尚未准备完成；请重试核心安装。")
    val runtime = javaRuntimeDirectory(context, javaMajor)
    val installerFile = File(directory, installerName).canonicalFile
    if (!installerFile.isFile || installerFile.length() <= 0L) {
        throw IOException("安装器文件不存在或为空：$installerName")
    }
    val temp = File(context.filesDir, "server-runtime/tmp").apply { mkdirs() }
    val home = File(context.filesDir, "server-runtime/home").apply { mkdirs() }
    val builder = ProcessBuilder(
        File(runtime, "bin/java").absolutePath,
        "-Xmx1G",
        "-Djava.io.tmpdir=${temp.absolutePath}",
        "-Duser.home=${home.absolutePath}",
        "-Djava.awt.headless=true",
        "-jar", installerFile.absolutePath,
        "--installServer"
    ).directory(directory).redirectErrorStream(true)
    configureJavaEnvironment(context, builder.environment(), runtime, home, temp, isJava8Runtime(runtime)) { }
    val process = try {
        builder.start()
    } catch (error: Exception) {
        throw IOException("无法启动 $installerName：${error.message ?: error.javaClass.simpleName}", error)
    }
    val timedOut = java.util.concurrent.atomic.AtomicBoolean(false)
    val outputTail = StringBuilder()
    val watchdog = Thread {
        try {
            if (!process.waitFor(30, TimeUnit.MINUTES)) {
                timedOut.set(true)
                process.destroyForcibly()
            }
        } catch (_: InterruptedException) {
        }
    }.apply { isDaemon = true; start() }
    val heartbeatStopped = java.util.concurrent.atomic.AtomicBoolean(false)
    val heartbeat = Thread {
        var elapsedSeconds = 15
        while (!heartbeatStopped.get()) {
            try { Thread.sleep(15000) } catch (_: InterruptedException) { break }
            if (!heartbeatStopped.get()) {
                onLine("安装器仍在运行约 ${elapsedSeconds} 秒；正在下载或处理服务端依赖，当前没有新的安装器日志。")
                elapsedSeconds += 15
            }
        }
    }.apply { isDaemon = true; start() }
    try {
        process.inputStream.bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.forEach { line ->
                synchronized(outputTail) {
                    outputTail.append(line).append('\n')
                    if (outputTail.length > 12000) outputTail.delete(0, outputTail.length - 12000)
                }
                onLine(line)
            }
        }
        val exit = process.waitFor()
        if (timedOut.get()) throw IOException("安装器运行超过 30 分钟，已终止。最后输出：${outputTail.toString().takeLast(2500)}")
        if (exit != 0) throw IOException("安装器退出码 $exit。最后输出：${outputTail.toString().takeLast(2500).ifBlank { "安装器没有输出错误信息" }}")
    } finally {
        heartbeatStopped.set(true)
        heartbeat.interrupt()
        watchdog.interrupt()
        process.destroy()
    }
    return findLaunchTarget(directory)
        ?: throw IOException("安装器退出成功，但没有找到可启动文件。安装器最后输出：${outputTail.toString().takeLast(2500)}")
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
        throw IOException("Quilt 官方安装器需要 Java 17。请先在设置中安装 Java 17；服务器运行时仍可按 Minecraft 版本选择其他 Java。")
    }
    val runtime = javaRuntimeDirectory(context, 17)
    val temp = File(context.filesDir, "server-runtime/tmp").apply { mkdirs() }
    val home = File(context.filesDir, "server-runtime/home").apply { mkdirs() }
    val builder = ProcessBuilder(
        File(runtime, "bin/java").absolutePath,
        "-Xmx1G",
        "-Djava.io.tmpdir=${temp.absolutePath}",
        "-Duser.home=${home.absolutePath}",
        "-Djava.awt.headless=true",
        "-jar", installerName,
        "install", "server", minecraftVersion, loaderVersion,
        "--download-server", "--install-dir=."
    ).directory(directory).redirectErrorStream(true)
    configureJavaEnvironment(context, builder.environment(), runtime, home, temp, isJava8Runtime(runtime)) { }
    val process = builder.start()
    val timedOut = java.util.concurrent.atomic.AtomicBoolean(false)
    val heartbeatStopped = java.util.concurrent.atomic.AtomicBoolean(false)
    val watchdog = Thread {
        try {
            if (!process.waitFor(30, TimeUnit.MINUTES)) { timedOut.set(true); process.destroyForcibly() }
        } catch (_: InterruptedException) {
        }
    }.apply { isDaemon = true; start() }
    val heartbeat = Thread {
        var elapsedSeconds = 15
        while (!heartbeatStopped.get()) {
            try { Thread.sleep(15000) } catch (_: InterruptedException) { break }
            if (!heartbeatStopped.get()) {
                onLine("Quilt 安装器仍在运行约 ${elapsedSeconds} 秒；正在下载服务端或 libraries 依赖。")
                elapsedSeconds += 15
            }
        }
    }.apply { isDaemon = true; start() }
    try {
        process.inputStream.bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.forEach { onLine(it) }
        }
        val exit = process.waitFor()
        if (timedOut.get()) throw IOException("Quilt 安装器运行超过 30 分钟，已终止。")
        if (exit != 0) throw IOException("Quilt 安装器退出码 $exit")
    } finally {
        heartbeatStopped.set(true)
        heartbeat.interrupt()
        watchdog.interrupt()
        process.destroy()
    }
    val launcher = File(directory, "quilt-server-launch.jar")
    val vanillaServer = File(directory, "server.jar")
    val libraries = File(directory, "libraries")
    if (!launcher.isFile || !vanillaServer.isFile || !libraries.isDirectory) {
        throw IOException("Quilt 安装器未生成完整服务端文件，请检查网络和安装器日志")
    }
    return launcher.name
}

internal fun findLaunchTarget(directory: File): String? {
    val libraries = File(directory, "libraries")
    for (group in listOf("net/neoforged/neoforge", "net/minecraftforge/forge")) {
        val versions = File(libraries, group).listFiles { f -> f.isDirectory }?.sortedByDescending { it.name }.orEmpty()
        for (versionDir in versions) {
            if (File(versionDir, "unix_args.txt").isFile) return "@libraries/$group/${versionDir.name}/unix_args.txt"
        }
    }
    return directory.listFiles { f ->
        f.isFile && f.name.startsWith("forge-") && f.name.endsWith(".jar") && !f.name.contains("installer")
    }?.maxByOrNull { it.lastModified() }?.name
}
