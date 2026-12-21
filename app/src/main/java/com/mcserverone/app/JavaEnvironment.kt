package com.mcserverone.app

import android.content.Context
import java.io.File
import java.io.IOException

/** Environment shared by every Java process the app starts (server and Forge/NeoForge installers). */
/**
 * Android's C locale makes the JVM decode file paths as ASCII, so a folder with Chinese characters turns into
 * "????" and Forge/NeoForge (which resolve every library from @unix_args.txt) cannot find their files.
 * Force UTF-8 for file names and console output, like the client launchers do.
 */
internal val UTF8_JVM_FLAGS = arrayOf("-Dfile.encoding=UTF-8", "-Dsun.jnu.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8")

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
    env["LANG"] = "C.UTF-8"
    env["LC_ALL"] = "C.UTF-8"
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
            log(tr(R.string.java_environment_001))
        } else {
            log(tr(R.string.java_environment_002))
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
    log(tr(R.string.java_environment_003) + (error.message ?: error.javaClass.simpleName))
    null
}
