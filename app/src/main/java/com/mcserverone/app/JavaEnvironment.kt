package com.mcserverone.app

import android.content.Context
import java.io.File
import java.io.IOException

/** Environment shared by every Java process the app starts (server and Forge/NeoForge installers). */
internal fun configureJavaEnvironment(
    context: Context,
    env: MutableMap<String, String>,
    runtime: File,
    home: File,
    temp: File,
    isJava8: Boolean,
    log: (String) -> Unit
) {
    env["JAVA_HOME"] = runtime.absolutePath
    env["HOME"] = home.absolutePath
    env["TMPDIR"] = temp.absolutePath
    val libraryPath = runtime.walkTopDown().maxDepth(4)
        .filter { directory ->
            directory.isDirectory && directory.listFiles()?.any { file ->
                file.isFile && file.name.endsWith(".so")
            } == true
        }
        .map { it.absolutePath }
        .distinct()
        .joinToString(File.pathSeparator)
    env["LD_LIBRARY_PATH"] = libraryPath + (env["LD_LIBRARY_PATH"]?.let { File.pathSeparator + it } ?: "")
    run {
        // Android's tagged heap pointers get truncated by the JVM (HotSpot 8, and Java 17 during
        // network/installer work) and libc aborts in free(); the preloaded shim switches heap
        // tagging off inside the JVM process before it allocates anything.
        val shim = installHeapTagShim(context, log)
        if (shim != null) {
            env["LD_PRELOAD"] = shim.absolutePath + (env["LD_PRELOAD"]?.let { " $it" } ?: "")
            log("[MC Server One] 已为 Java 运行环境预加载 libnotag.so（关闭堆指针标记）")
        } else {
            log("[MC Server One] 警告：无法准备 libnotag.so，Java 可能崩溃")
        }
    }
}

internal fun isJava8Runtime(runtime: File): Boolean =
    runtime.name == "jre-8" ||
        File(runtime, "release").let { it.isFile && it.readText().contains("JAVA_VERSION=\"1.8") }

private fun installHeapTagShim(context: Context, log: (String) -> Unit): File? = try {
    val target = File(context.filesDir, "native/libnotag.so")
    target.parentFile?.mkdirs()
    context.assets.open("native/libnotag.so").use { input ->
        val bytes = input.readBytes()
        if (!target.isFile || target.length() != bytes.size.toLong()) {
            val tmp = File(target.parentFile, "libnotag.so.tmp")
            tmp.writeBytes(bytes)
            if (!tmp.renameTo(target)) { tmp.delete(); throw IOException("rename failed") }
        }
    }
    target.setReadable(true, false)
    target.setExecutable(true, false)
    target
} catch (error: Exception) {
    log("[MC Server One] libnotag.so 准备失败：" + (error.message ?: error.javaClass.simpleName))
    null
}
