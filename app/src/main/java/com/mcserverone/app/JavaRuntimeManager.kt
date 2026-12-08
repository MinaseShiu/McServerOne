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

internal const val ANDROID_JAVA_VERSION = 21
private const val JAVA_RUNTIME_URL =
    "https://github.com/Unxkki/nlauncher-jre-android/releases/download/jre21-21.0.12.8-nl1/jre21-android-arm64.tar.xz"
private const val JAVA_RUNTIME_SHA256 =
    "60f96068aa26f8d36241de8ff82b13484ee3a4c2033bda6aa1a0008fef7ff869"

internal fun javaRuntimeDirectory(context: Context): File =
    File(context.filesDir, "runtimes/jre-21")

internal fun detectInstalledJava(context: Context): String? {
    val java = File(javaRuntimeDirectory(context), "bin/java")
    val vm = File(javaRuntimeDirectory(context), "lib/server/libjvm.so")
    return if (java.isFile && vm.isFile) "Java 21（Android ARM64）" else null
}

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

internal fun verifyInstalledJava(context: Context): String? {
    val runtime = javaRuntimeDirectory(context)
    val java = File(runtime, "bin/java")
    val vm = File(runtime, "lib/server/libjvm.so")
    val release = File(runtime, "release")
    if (!java.isFile || !vm.isFile || !release.isFile) return null
    if (!isArm64Elf(java) || !isArm64Elf(vm)) {
        throw IOException("Java 文件不是有效的 Android ARM64 ELF 程序")
    }
    val versionLine = release.readLines().firstOrNull { it.startsWith("JAVA_VERSION=") }
        ?: throw IOException("Java 运行环境缺少版本信息")
    val version = versionLine.substringAfter('=').trim().trim('"')
    if (!version.startsWith("21.")) throw IOException("检测到不支持的 Java 版本：$version")
    return "Java $version（Android ARM64，文件完整性检查通过）"
}

/**
 * Downloads and installs the runtime only. Android 10+ restricts executing binaries from app data
 * directories, so this stage verifies the ELF files without launching bin/java. The later server
 * engine must integrate the JVM using an Android-compatible native/in-process approach.
 */
internal suspend fun installJava21(
    context: Context,
    onProgress: (Float, String) -> Unit
) {
    if (Build.VERSION.SDK_INT < 29) {
        throw IOException("此 Java 21 运行环境要求 Android 10 或更新版本")
    }

    val runtimeParent = File(context.filesDir, "runtimes")
    if (!runtimeParent.exists() && !runtimeParent.mkdirs()) {
        throw IOException("无法创建 Java 运行环境目录")
    }

    val archive = File(runtimeParent, "java21-runtime.tar.xz")
    val partial = File(runtimeParent, "java21-runtime.tar.xz.part")
    val staging = File(runtimeParent, "java21-staging")
    val installed = javaRuntimeDirectory(context)

    partial.delete()
    onProgress(0f, "正在下载 Java 21 运行环境（约 25 MB）")
    val connection = (URL(JAVA_RUNTIME_URL).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 20000
        readTimeout = 45000
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", "MCServerOne/0.5")
    }
    try {
        val code = connection.responseCode
        if (code !in 200..299) throw IOException("Java 下载服务器返回 HTTP ${code}")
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
                        onProgress((fraction * 0.45f).coerceIn(0f, 0.45f),
                            "正在下载 Java 21：${(fraction * 100).toInt()}%")
                        lastProgressBytes = downloaded
                    }
                }
                output.fd.sync()
            }
        }
        if (downloaded == 0L) throw IOException("Java 运行环境下载文件为空")
        val actualHash = digest.digest().joinToString("") { "%02x".format(it) }
        if (!actualHash.equals(JAVA_RUNTIME_SHA256, ignoreCase = true)) {
            throw IOException("Java 运行环境 SHA-256 校验失败，已拒绝安装")
        }
        if (archive.exists()) archive.delete()
        if (!partial.renameTo(archive)) throw IOException("无法保存 Java 安装包")
    } catch (error: Exception) {
        partial.delete()
        throw error
    } finally {
        connection.disconnect()
    }

    onProgress(0.48f, "下载完成，正在解压并校验 Java 21")
    staging.deleteRecursively()
    if (!staging.mkdirs()) throw IOException("无法创建 Java 解压目录")

    try {
        TarArchiveInputStream(
            XZCompressorInputStream(BufferedInputStream(FileInputStream(archive)))
        ).use { tar ->
            while (true) {
                val entry = tar.nextTarEntry ?: break
                val name = entry.name.replace('\\', '/')
                if (name.isBlank() || name.startsWith("/") || name.split('/').any { it == ".." }) {
                    throw IOException("Java 压缩包包含不安全的文件路径")
                }
                val output = File(staging, name)
                val rootPath = staging.canonicalFile.toPath()
                val outputPath = output.canonicalFile.toPath()
                if (!outputPath.startsWith(rootPath)) {
                    throw IOException("Java 压缩包文件超出安装目录")
                }

                when {
                    entry.isDirectory -> {
                        if (!output.exists() && !output.mkdirs()) {
                            throw IOException("无法创建 Java 目录：${name}")
                        }
                    }
                    entry.isSymbolicLink -> {
                        val linkName = entry.linkName
                        if (File(linkName).isAbsolute) throw IOException("Java 压缩包包含绝对符号链接")
                        val target = File(output.parentFile, linkName).canonicalFile.toPath()
                        if (!target.startsWith(rootPath)) throw IOException("Java 符号链接超出安装目录")
                        output.parentFile?.mkdirs()
                        Files.createSymbolicLink(output.toPath(), Paths.get(linkName))
                    }
                    entry.isLink -> {
                        val target = File(staging, entry.linkName).canonicalFile
                        if (!target.toPath().startsWith(rootPath) || !target.exists()) {
                            throw IOException("Java 压缩包包含无效硬链接")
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
                    else -> throw IOException("Java 压缩包包含不支持的文件类型：${name}")
                }
            }
        }

        val extractedRuntime = File(staging, "jre-21")
        val java = File(extractedRuntime, "bin/java")
        val vm = File(extractedRuntime, "lib/server/libjvm.so")
        if (!java.isFile || !vm.isFile) {
            throw IOException("Java 安装包结构不完整，缺少 JVM 文件")
        }
        if (!java.canExecute() && !java.setExecutable(true, false)) {
            throw IOException("无法设置 Java 启动文件权限")
        }

        val backup = File(runtimeParent, "jre-21-backup")
        backup.deleteRecursively()
        if (installed.exists() && !installed.renameTo(backup)) {
            throw IOException("无法备份现有 Java 运行环境")
        }
        if (!extractedRuntime.renameTo(installed)) {
            if (backup.exists()) backup.renameTo(installed)
            throw IOException("无法将 Java 运行环境安装到应用目录")
        }

        onProgress(0.92f, "正在检查 Java 21 的版本和 ARM64 文件结构")
        try {
            if (verifyInstalledJava(context) == null) {
                throw IOException("Java 21 安装后未检测到完整运行环境")
            }
        } catch (error: Exception) {
            installed.deleteRecursively()
            if (backup.exists()) backup.renameTo(installed)
            throw error
        }

        backup.deleteRecursively()
        archive.delete()
        onProgress(1f, "Java 21 已安装，ARM64 文件完整性检查通过")
    } catch (error: Exception) {
        staging.deleteRecursively()
        archive.delete()
        throw error
    }
}
