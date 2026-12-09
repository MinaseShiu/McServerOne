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
    if (verifyInstalledJava(context, javaMajor) == null) throw IOException("请先在设置中安装 Java $javaMajor（安装器需要它）")
    val runtime = javaRuntimeDirectory(context, javaMajor)
    val temp = File(context.filesDir, "server-runtime/tmp").apply { mkdirs() }
    val home = File(context.filesDir, "server-runtime/home").apply { mkdirs() }
    val builder = ProcessBuilder(
        File(runtime, "bin/java").absolutePath,
        "-Xmx1G",
        "-Djava.io.tmpdir=${temp.absolutePath}",
        "-Duser.home=${home.absolutePath}",
        "-Djava.awt.headless=true",
        "-jar", installerName,
        "--installServer"
    ).directory(directory).redirectErrorStream(true)
    configureJavaEnvironment(context, builder.environment(), runtime, home, temp, isJava8Runtime(runtime)) { }
    val process = builder.start()
    val watchdog = Thread {
        try {
            if (!process.waitFor(30, TimeUnit.MINUTES)) process.destroyForcibly()
        } catch (_: InterruptedException) {
        }
    }.apply { isDaemon = true; start() }
    try {
        process.inputStream.bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.forEach { onLine(it) }
        }
        val exit = process.waitFor()
        if (exit != 0) throw IOException("安装器退出码 $exit，详见实例目录中的 $installerName.log")
    } finally {
        watchdog.interrupt()
        process.destroy()
    }
    return findLaunchTarget(directory)
        ?: throw IOException("安装器已结束，但没有找到可启动的文件（unix_args.txt 或 forge-*.jar）")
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
    val watchdog = Thread {
        try {
            if (!process.waitFor(30, TimeUnit.MINUTES)) process.destroyForcibly()
        } catch (_: InterruptedException) {
        }
    }.apply { isDaemon = true; start() }
    try {
        process.inputStream.bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.forEach { onLine(it) }
        }
        val exit = process.waitFor()
        if (exit != 0) throw IOException("Quilt 安装器退出码 $exit")
    } finally {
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
