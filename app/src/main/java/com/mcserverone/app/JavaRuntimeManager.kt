package com.mcserverone.app

import android.content.Context
import android.os.Build
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Files
import java.nio.file.Paths
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

internal val SUPPORTED_JAVA_VERSIONS = listOf(8, 17, 21, 25)

private data class JavaRuntimeSpec(
    val major: Int,
    val url: String,
    val sha256: String
)

private val JAVA_RUNTIME_SPECS = mapOf(
    8 to JavaRuntimeSpec(
        8,
        "https://github.com/Project-crafting/openjdk-android-hostcraft/releases/download/openjdk-2026.11.01-0456/jre-8-aarch64.tar.xz",
        "2e426aa2e4e6cf245903e8c70719c9f74152affa994ff6c0eac8cbf1136750e7"
    ),
    17 to JavaRuntimeSpec(
        17,
        "https://github.com/BattlyLauncher/battly-openjdk-build/releases/download/last-release/jre17-android-arm64.tar.xz",
        "e162c860fe05ee4a4e4af7606437419879f6c748386a7b09fa77d10db6a64091"
    ),
    21 to JavaRuntimeSpec(
        21,
        "https://github.com/Unxkki/nlauncher-jre-android/releases/download/jre21-21.0.12.8-nl1/jre21-android-arm64.tar.xz",
        "60f96068aa26f8d36241de8ff82b13484ee3a4c2033bda6aa1a0008fef7ff869"
    ),
    25 to JavaRuntimeSpec(
        25,
        "https://github.com/Project-crafting/openjdk-android-hostcraft/releases/download/openjdk-2026.11.01-0456/jre-25-aarch64.tar.xz",
        "4e423dc5054e4afc7ef3fe4c64dedad78935361fecdebeef647b4ef8bbd88593"
    )
)

internal fun javaRuntimeDirectory(context: Context, major: Int = 21): File =
    File(context.filesDir, "runtimes/jre-$major")

private fun isArm64Elf(file: File): Boolean {
    if (!file.isFile || file.length() < 20L) return false
    val header = ByteArray(20)
    FileInputStream(file).use { input ->
        var offset = 0
        while (offset < header.size) {
            val count = input.read(header, offset, header.size - offset)
            if (count < 0) return false
            offset += count
        }
    }
    val elfMagic = header[0] == 0x7f.toByte() &&
        header[1] == 'E'.code.toByte() &&
        header[2] == 'L'.code.toByte() &&
        header[3] == 'F'.code.toByte()
    val is64Bit = header[4] == 2.toByte()
    val isLittleEndian = header[5] == 1.toByte()
    val machine = (header[18].toInt() and 0xff) or ((header[19].toInt() and 0xff) shl 8)
    return elfMagic && is64Bit && isLittleEndian && machine == 183
}

/**
 * Java 25 Android builds may need the NDK's shared C++ runtime.
 * Bundle the ARM64 library with MSO and install it beside the runtime libraries.
 */
private fun installBundledJavaRuntimeLibraries(context: Context, major: Int, runtime: File) {
    if (major != 25) return
    val assetPath = "java-libs/arm64-v8a/libc++_shared.so"
    val target = File(runtime, "lib/libc++_shared.so")
    if (!target.parentFile.exists() && !target.parentFile.mkdirs()) {
        throw IOException(tr(R.string.java_runtime_manager_001))
    }
    val bytes = try {
        context.assets.open(assetPath).use { it.readBytes() }
    } catch (error: Exception) {
        throw IOException(tr(R.string.java_runtime_manager_002), error)
    }
    val temp = File(target.parentFile, "libc++_shared.so.tmp")
    try {
        temp.writeBytes(bytes)
        if (!isArm64Elf(temp)) throw IOException(tr(R.string.java_runtime_manager_003))
        if (target.exists() && !target.delete()) throw IOException(tr(R.string.java_runtime_manager_004))
        if (!temp.renameTo(target)) throw IOException(tr(R.string.java_runtime_manager_005))
        target.setReadable(true, false)
    } finally {
        temp.delete()
    }
}

private fun javaMajor(version: String): Int? {
    val normalized = version.trim().trim('"')
    if (normalized.startsWith("1.8")) return 8
    return Regex("^(\\d+)").find(normalized)?.groupValues?.get(1)?.toIntOrNull()
}

private val smokeTestLock = Any()

private fun smokeTestJavaRuntime(context: Context, runtime: File, major: Int) {
    // Serialize: concurrent checks shared one output file and could read a blank/deleted log.
    synchronized(smokeTestLock) {
        try {
            smokeTestJavaRuntimeOnce(context, runtime, major)
        } catch (error: IOException) {
            if (error !is NoVersionOutputException) throw error
            Thread.sleep(300)
            smokeTestJavaRuntimeOnce(context, runtime, major)
        }
    }
}

private fun smokeTestJavaRuntimeOnce(context: Context, runtime: File, major: Int) {
    val java = File(runtime, "bin/java")
    if (!java.isFile) throw IOException(tr(R.string.java_runtime_manager_006, major))
    val output = File(context.cacheDir, "java-$major-smoke-test.log")
    output.delete()
    val command = buildList {
        add(java.absolutePath)
        // Match the Java 8 collector workaround used by the server launcher.
        if (major == 8) add("-XX:+UseG1GC")
        add("-version")
    }
    val builder = ProcessBuilder(command)
        .directory(runtime)
        .redirectErrorStream(true)
        .redirectOutput(output)
    builder.environment().apply {
        put("JAVA_HOME", runtime.absolutePath)
        put("HOME", context.filesDir.absolutePath)
        put("TMPDIR", context.cacheDir.absolutePath)
        val libraryPath = runtime.walkTopDown().maxDepth(4)
            .filter { directory ->
                directory.isDirectory && directory.listFiles()?.any { file ->
                    file.isFile && file.name.endsWith(".so")
                } == true
            }
            .map { it.absolutePath }
            .distinct()
            .joinToString(File.pathSeparator)
        put("LD_LIBRARY_PATH", libraryPath + (get("LD_LIBRARY_PATH")?.let { File.pathSeparator + it } ?: ""))
    }
    val process = try {
        builder.start()
    } catch (error: Exception) {
        output.delete()
        throw IOException(tr(R.string.java_runtime_manager_007, major, error.message ?: error.javaClass.simpleName), error)
    }
    try {
        if (!process.waitFor(20, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            throw IOException(tr(R.string.java_runtime_manager_008, major))
        }
        val log = output.takeIf { it.isFile }?.readText(Charsets.UTF_8).orEmpty().trim()
        if (process.exitValue() != 0) {
            throw IOException(tr(R.string.java_runtime_manager_009, major, process.exitValue(), log.takeLast(1600)))
        }
        if (log.isBlank()) throw NoVersionOutputException(tr(R.string.java_runtime_manager_010, major))
    } finally {
        output.delete()
    }
}

internal fun describeJavaRuntime(context: Context, major: Int): String {
    val result = runCatching { verifyInstalledJava(context, major) }
    val status = result.getOrNull() ?: result.exceptionOrNull()?.message ?: tr(R.string.java_runtime_manager_011)
    return tr(R.string.java_runtime_manager_012, major, status)
}

internal fun verifyInstalledJava(context: Context, major: Int = 21): String? {
    require(major in SUPPORTED_JAVA_VERSIONS) { tr(R.string.java_runtime_manager_013, major) }
    val runtime = javaRuntimeDirectory(context, major)
    val java = File(runtime, "bin/java")
    val release = File(runtime, "release")
    if (!java.isFile || !release.isFile) return null
    if (!isArm64Elf(java)) throw IOException(tr(R.string.java_runtime_manager_014, major))
    val versionLine = release.readLines().firstOrNull { it.startsWith("JAVA_VERSION=") }
        ?: throw IOException(tr(R.string.java_runtime_manager_015, major))
    val version = versionLine.substringAfter('=').trim().trim('"')
    if (javaMajor(version) != major) throw IOException(tr(R.string.java_runtime_manager_016, major, version))
    val vm = runtime.walkTopDown().firstOrNull { it.isFile && it.name == "libjvm.so" }
        ?: throw IOException(tr(R.string.java_runtime_manager_017, major))
    if (!isArm64Elf(vm)) throw IOException(tr(R.string.java_runtime_manager_018, major))
    smokeTestJavaRuntime(context, runtime, major)
    return tr(R.string.java_runtime_manager_019, version)
}

/**
 * Installs an Android ARM64 headless Java runtime in app-private storage.
 * The app intentionally keeps targetSdk 28 for the existing private-directory exec strategy.
 */
internal suspend fun installJavaRuntime(
    context: Context,
    major: Int,
    onProgress: (Float, String) -> Unit
) {
    if (Build.VERSION.SDK_INT < 29) {
        throw IOException(tr(R.string.java_runtime_manager_020))
    }
    val spec = JAVA_RUNTIME_SPECS[major] ?: throw IOException(tr(R.string.java_runtime_manager_021, major))
    val runtimeParent = File(context.filesDir, "runtimes")
    if (!runtimeParent.exists() && !runtimeParent.mkdirs()) throw IOException(tr(R.string.java_runtime_manager_022))

    val archive = File(runtimeParent, "java$major-runtime.tar.xz")
    val partial = File(runtimeParent, "java$major-runtime.tar.xz.part")
    val staging = File(runtimeParent, "java$major-staging")
    val installed = javaRuntimeDirectory(context, major)
    val preferences = context.getSharedPreferences("download_settings", Context.MODE_PRIVATE)
    val selectedSource = DownloadSources.effective(preferences.getString("java_download_source", "auto"), preferences)
    val mirrorSources = listOf(
        DownloadSources.tagged("GH-Proxy", true) to "https://gh-proxy.org/${spec.url}",
        DownloadSources.tagged("GH-Proxy.com", true) to "https://gh-proxy.com/${spec.url}",
        DownloadSources.tagged("ghproxy.net", true) to "https://ghproxy.net/${spec.url}"
    )
    val officialSource = DownloadSources.tagged("GitHub", false) to spec.url
    val sources = when (selectedSource) {
        DownloadSources.OFFICIAL -> listOf(officialSource)
        DownloadSources.MIRROR -> mirrorSources
        else -> mirrorSources + officialSource
    }
    val failures = mutableListOf<String>()
    var downloadedFrom: String? = null
    for ((sourceName, downloadUrl) in sources) {
        partial.delete()
        onProgress(0f, tr(R.string.java_runtime_manager_023, sourceName, major))
        val connection = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 20000
            readTimeout = 60000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "MCServerOne/0.1.2")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IOException("HTTP $code")
            val total = connection.contentLengthLong
            val digest = MessageDigest.getInstance("SHA-256")
            var downloaded = 0L
            var lastProgressBytes = 0L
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
                        if (downloaded - lastProgressBytes >= 512 * 1024 || (total > 0 && downloaded >= total)) {
                            val fraction = if (total > 0) downloaded.toFloat() / total else 0f
                            onProgress((fraction * 0.45f).coerceIn(0f, 0.45f), tr(R.string.java_runtime_manager_024, sourceName, major, (fraction * 100).toInt()))
                            lastProgressBytes = downloaded
                        }
                    }
                    output.fd.sync()
                }
            }
            if (downloaded == 0L) throw IOException(tr(R.string.java_runtime_manager_025))
            val actualHash = digest.digest().joinToString("") { "%02x".format(it) }
            if (!actualHash.equals(spec.sha256, ignoreCase = true)) {
                throw IOException(tr(R.string.java_runtime_manager_026))
            }
            if (archive.exists()) archive.delete()
            if (!partial.renameTo(archive)) throw IOException(tr(R.string.java_runtime_manager_027))
            downloadedFrom = sourceName
            break
        } catch (error: kotlinx.coroutines.CancellationException) {
            partial.delete()
            throw error
        } catch (error: Exception) {
            partial.delete()
            failures.add(tr(R.string.java_runtime_manager_028, sourceName, error.message ?: error.javaClass.simpleName))
        } finally {
            connection.disconnect()
        }
    }
    if (downloadedFrom == null) {
        throw IOException(tr(R.string.java_runtime_manager_029, major) + failures.joinToString("\n"))
    }
    onProgress(0.46f, tr(R.string.java_runtime_manager_030, downloadedFrom))

    onProgress(0.48f, tr(R.string.java_runtime_manager_031, major))
    staging.deleteRecursively()
    if (!staging.mkdirs()) throw IOException(tr(R.string.java_runtime_manager_032))
    try {
        TarArchiveInputStream(
            XZCompressorInputStream(BufferedInputStream(FileInputStream(archive)))
        ).use { tar ->
            while (true) {
                val entry = tar.nextTarEntry ?: break
                val name = entry.name.replace('\\', '/')
                if (name.isBlank() || name.startsWith("/") || name.split('/').any { it == ".." }) {
                    throw IOException(tr(R.string.java_runtime_manager_033))
                }
                val output = File(staging, name)
                val rootPath = staging.canonicalFile.toPath()
                val outputPath = output.canonicalFile.toPath()
                if (!outputPath.startsWith(rootPath)) throw IOException(tr(R.string.java_runtime_manager_034))
                when {
                    entry.isDirectory -> {
                        if (!output.exists() && !output.mkdirs()) throw IOException(tr(R.string.java_runtime_manager_035, name))
                    }
                    entry.isSymbolicLink -> {
                        val linkName = entry.linkName
                        if (File(linkName).isAbsolute) throw IOException(tr(R.string.java_runtime_manager_036))
                        val target = File(output.parentFile, linkName).canonicalFile.toPath()
                        if (!target.startsWith(rootPath)) throw IOException(tr(R.string.java_runtime_manager_037))
                        output.parentFile?.mkdirs()
                        Files.createSymbolicLink(output.toPath(), Paths.get(linkName))
                    }
                    entry.isLink -> {
                        val target = File(staging, entry.linkName).canonicalFile
                        if (!target.toPath().startsWith(rootPath) || !target.exists()) {
                            throw IOException(tr(R.string.java_runtime_manager_038))
                        }
                        output.parentFile?.mkdirs()
                        Files.createLink(output.toPath(), target.toPath())
                    }
                    entry.isFile -> {
                        output.parentFile?.mkdirs()
                        BufferedOutputStream(FileOutputStream(output)).use { stream ->
                            tar.copyTo(stream, 64 * 1024)
                        }
                    }
                    else -> throw IOException(tr(R.string.java_runtime_manager_039, name))
                }
            }
        }

        val releaseFile = staging.walkTopDown().firstOrNull { it.isFile && it.name == "release" }
            ?: throw IOException(tr(R.string.java_runtime_manager_040, major))
        val extractedRuntime = releaseFile.parentFile
            ?: throw IOException(tr(R.string.java_runtime_manager_041, major))
        val extractedJava = File(extractedRuntime, "bin/java")
        val extractedVm = extractedRuntime.walkTopDown().firstOrNull { it.isFile && it.name == "libjvm.so" }
        val versionLine = releaseFile.readLines().firstOrNull { it.startsWith("JAVA_VERSION=") }
            ?: throw IOException(tr(R.string.java_runtime_manager_042, major))
        val extractedVersion = versionLine.substringAfter('=').trim().trim('"')
        if (javaMajor(extractedVersion) != major) throw IOException(tr(R.string.java_runtime_manager_043, major, extractedVersion))
        if (!extractedJava.isFile || extractedVm == null) throw IOException(tr(R.string.java_runtime_manager_041, major))
        if (!isArm64Elf(extractedJava) || !isArm64Elf(extractedVm)) {
            throw IOException(tr(R.string.java_runtime_manager_044, major))
        }
        if (!extractedJava.canExecute() && !extractedJava.setExecutable(true, false)) {
            throw IOException(tr(R.string.java_runtime_manager_045, major))
        }

        installBundledJavaRuntimeLibraries(context, major, extractedRuntime)

        val backup = File(runtimeParent, "jre-$major-backup")
        backup.deleteRecursively()
        if (installed.exists() && !installed.renameTo(backup)) throw IOException(tr(R.string.java_runtime_manager_046, major))
        if (!extractedRuntime.renameTo(installed)) {
            if (backup.exists()) backup.renameTo(installed)
            throw IOException(tr(R.string.java_runtime_manager_047, major))
        }
        try {
            onProgress(0.92f, tr(R.string.java_runtime_manager_048, major))
            if (verifyInstalledJava(context, major) == null) throw IOException(tr(R.string.java_runtime_manager_049, major))
        } catch (error: Exception) {
            installed.deleteRecursively()
            if (backup.exists()) backup.renameTo(installed)
            throw error
        }
        backup.deleteRecursively()
        archive.delete()
        onProgress(1f, tr(R.string.java_runtime_manager_050, major))
    } catch (error: Exception) {
        staging.deleteRecursively()
        archive.delete()
        throw error
    }
}

internal suspend fun installJava21(
    context: Context,
    onProgress: (Float, String) -> Unit
) = installJavaRuntime(context, 21, onProgress)

/** JVM 自检没有输出版本信息（可重试一次）。 */
private class NoVersionOutputException(message: String) : IOException(message)


/** Removes what a cancelled or failed Java download leaves behind (partial file, archive, extraction folder); an installed runtime is untouched. */
internal fun cleanupJavaInstallLeftovers(context: Context, major: Int) {
    val runtimeParent = File(context.filesDir, "runtimes")
    runCatching { File(runtimeParent, "java$major-runtime.tar.xz.part").delete() }
    runCatching { File(runtimeParent, "java$major-runtime.tar.xz").delete() }
    runCatching { File(runtimeParent, "java$major-staging").deleteRecursively() }
}
