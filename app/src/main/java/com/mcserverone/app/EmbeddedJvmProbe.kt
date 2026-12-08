package com.mcserverone.app

import android.content.Context
import android.os.Build
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Starts the packaged native launcher as a separate process. Android apps already
 * run on ART, so HotSpot must never be created inside the app's ART process.
 */
internal fun probeEmbeddedJvm(context: Context): String {
    if (Build.VERSION.SDK_INT < 29) {
        throw IOException("内部 Java 21 JVM 要求 Android 10 或更新版本")
    }

    val runtime = javaRuntimeDirectory(context)
    if (verifyInstalledJava(context) == null) {
        throw IOException("请先下载安装 Java 21 运行环境")
    }

    val launcher = File(context.applicationInfo.nativeLibraryDir, "libjvm_launcher.so")
    if (!launcher.isFile || !launcher.canExecute()) {
        throw IOException("未找到可执行的 JVM 启动器，请重新安装应用")
    }

    val tempDir = File(context.cacheDir, "jvm-tmp").apply {
        if (!exists() && !mkdirs()) throw IOException("无法创建 JVM 临时目录")
    }
    val userHome = File(context.filesDir, "jvm-home").apply {
        if (!exists() && !mkdirs()) throw IOException("无法创建 JVM 用户目录")
    }
    val outputFile = File(context.cacheDir, "jvm-probe.log")
    outputFile.delete()

    val process = try {
        ProcessBuilder(
            launcher.absolutePath,
            runtime.absolutePath,
            tempDir.absolutePath,
            userHome.absolutePath
        ).redirectErrorStream(true).redirectOutput(outputFile).start()
    } catch (error: Exception) {
        throw IOException("无法启动独立 JVM 进程：${error.message ?: "系统拒绝执行启动器"}", error)
    }

    val finished = try {
        process.waitFor(90, TimeUnit.SECONDS)
    } catch (error: InterruptedException) {
        process.destroyForcibly()
        Thread.currentThread().interrupt()
        throw IOException("JVM 启动测试被中断", error)
    }
    if (!finished) {
        process.destroyForcibly()
        process.waitFor(5, TimeUnit.SECONDS)
        throw IOException("JVM 启动超时（90 秒）")
    }

    val output = if (outputFile.isFile) outputFile.readText().trim() else ""
    if (process.exitValue() != 0) {
        throw IOException(output.ifBlank { "JVM 启动器退出，代码：${process.exitValue()}" })
    }
    if (!output.startsWith("JVM_READY|")) {
        throw IOException(output.ifBlank { "JVM 未返回启动成功标记" })
    }

    val fields = output.split("|", limit = 3)
    if (fields.size != 3) throw IOException("JVM 返回了无法识别的结果：$output")
    return "HotSpot JVM 启动成功：Java ${fields[1]}（${fields[2]}）"
}
