package com.mcserverone.app

import android.content.Context
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/**
 * Forge's bootstrap (securejarhandler) crashes with "Bad escape" when its libraries sit under a path that contains
 * non-ASCII characters, e.g. a server folder with a Chinese name. NeoForge, CatServer and Arclight are not affected.
 *
 * The workaround keeps the libraries in one ASCII-only shared folder and starts Forge from an args file that points
 * there, so the server folder itself may keep its real name. Instances that already have an ASCII folder are left
 * untouched until they once needed the shared folder (a marker file remembers that).
 */
internal const val SHARED_LIBRARIES_MARKER = ".mso-shared-libraries"
private const val SHARED_MARKER = SHARED_LIBRARIES_MARKER

internal fun isAsciiPath(path: String): Boolean = path.all { it.code in 0x20..0x7e }

/** Where shared libraries live: next to the "servers" folder when that path is plain ASCII without spaces, else in app storage. */
internal fun sharedLibrariesDirectory(context: Context, working: File): File {
    val besideServers = working.parentFile?.parentFile?.let { File(it, "libraries") }
    if (besideServers != null && isAsciiPath(besideServers.absolutePath) && ' ' !in besideServers.absolutePath) return besideServers
    return File(context.filesDir, "shared-libraries")
}

/** True when the instance has to start Forge/NeoForge through the shared libraries folder. */
internal fun needsSharedLibraries(working: File): Boolean =
    !isAsciiPath(working.absolutePath) || File(working, SHARED_MARKER).exists()

private fun moveInto(src: File, dest: File) {
    if (dest.exists()) { src.delete(); return }
    dest.parentFile?.mkdirs()
    if (src.renameTo(dest)) return
    src.copyTo(dest, overwrite = false)
    src.delete()
}

/**
 * Moves the instance's libraries into the shared folder (the small unix_args.txt files stay, so the instance still
 * counts as installed) and writes an args file that uses the shared copies. Returns the "@file" argument for java.
 */
internal fun prepareSharedLibraryLaunch(context: Context, working: File, launchTarget: String, log: (String) -> Unit): String {
    val shared = sharedLibrariesDirectory(context, working)
    val instanceLibs = File(working, "libraries")
    var moved = 0
    if (instanceLibs.isDirectory) {
        log(tr(R.string.shared_libraries_moving, shared.absolutePath))
        instanceLibs.walkTopDown().filter { it.isFile && it.name != "unix_args.txt" && it.name != "win_args.txt" }.toList().forEach { file ->
            moveInto(file, File(shared, file.relativeTo(instanceLibs).path)); moved++
        }
        instanceLibs.walkBottomUp().filter { it.isDirectory && it != instanceLibs && it.list().isNullOrEmpty() }.forEach { it.delete() }
    }
    val original = File(working, launchTarget.removePrefix("@"))
    val argsText = when {
        original.isFile -> original.readText()
        else -> File(shared, launchTarget.removePrefix("@").removePrefix("libraries/")).takeIf { it.isFile }?.readText()
            ?: throw IOException(tr(R.string.shared_libraries_missing, launchTarget))
    }
    val base = shared.absolutePath.trimEnd('/')
    var rewritten = argsText
        .replace(Regex("(?m)(?<=^|[\\s:=;\"])libraries/"), "$base/")
        .replace(Regex("(?m)(?<==)libraries(?=\\s|$)"), base)
    // Forge's bootstrap checks its libraries in "libraryDirectory" (default: ./libraries, i.e. the non-ASCII folder);
    // state it explicitly whether or not the original file did.
    rewritten = Regex("(?m)^-DlibraryDirectory=.*$").replace(rewritten, "")
    rewritten = "-DlibraryDirectory=$base\n" + rewritten
    // Forge 52+ writes only "-jar <name>-shim.jar" and lets the shim find its libraries next to itself. Put a copy of the
    // shim beside the shared "libraries" folder (the same layout as a normal server) and start that one.
    Regex("(?m)(?<=^|\\s)(?<jar>[^\\s]*-shim\\.jar)(?=\\s|$)").find(rewritten)?.let { m ->
        val shimName = m.groups["jar"]!!.value
        val source = File(shimName).takeIf { it.isAbsolute } ?: File(working, shimName)
        val parent = shared.parentFile
        if (source.isFile && parent != null) {
            val copy = File(parent, source.name)
            if (!copy.isFile || copy.length() != source.length()) source.copyTo(copy, overwrite = true)
            rewritten = rewritten.replace(shimName, copy.absolutePath)
        }
    }
    log(tr(R.string.shared_libraries_args, rewritten.lineSequence().filter { it.isNotBlank() }.take(4).joinToString(" | ").take(300)))
    val present = shared.walkTopDown().count { it.isFile && it.name.endsWith(".jar") }
    log(tr(R.string.shared_libraries_state, moved, present))
    if (present == 0) throw IOException(tr(R.string.shared_libraries_empty))
    val dir = File(context.filesDir, "server-runtime/args").apply { mkdirs() }
    val name = MessageDigest.getInstance("SHA-1").digest(working.absolutePath.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }.take(16) + ".txt"
    val out = File(dir, name)
    out.writeText(rewritten)
    runCatching { File(working, SHARED_MARKER).createNewFile() }
    return "@" + out.absolutePath
}
