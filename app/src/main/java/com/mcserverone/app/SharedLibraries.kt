package com.mcserverone.app

import android.content.Context
import java.io.File
import java.io.IOException
import org.json.JSONArray
import org.json.JSONObject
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
/** The loader's own launch description (a copy of the installer's version.json), kept in the instance at install time. */
internal const val FORGE_VERSION_JSON = ".mso-forge-version.json"

/**
 * Forge 52+ servers only ship "-jar <shim>", and that shim looks for ./libraries itself, which cannot be redirected.
 * A client launcher (FCL) never uses the shim: it reads the loader's version.json and starts the real main class with
 * -DlibraryDirectory. The same is done here for the server, with the launch target switched to the server one.
 * Returns the argument lines, or null when the json cannot be understood.
 */
internal fun argsFromVersionJson(json: String, libraryDirectory: String, extraLibraries: List<String> = emptyList()): List<String>? = runCatching {
    val root = JSONObject(json)
    val mainClass = root.optString("mainClass").takeIf { it.isNotBlank() } ?: return null
    val args = root.optJSONObject("arguments") ?: return null
    val versionName = root.optString("id")
    fun flatten(array: JSONArray?): List<String> = buildList {
        if (array == null) return@buildList
        for (i in 0 until array.length()) {
            when (val item = array.get(i)) {
                is String -> add(item)
                is JSONObject -> {
                    val rules = item.optJSONArray("rules")
                    val allowed = rules == null || (0 until rules.length()).map { rules.getJSONObject(it) }.let { list ->
                        var ok = false
                        list.forEach { r ->
                            val os = r.optJSONObject("os")?.optString("name").orEmpty()
                            val applies = (os.isEmpty() || os == "linux") && r.optJSONObject("features") == null
                            if (applies) ok = r.optString("action") == "allow"
                        }
                        ok
                    }
                    if (allowed) {
                        when (val v = item.opt("value")) {
                            is String -> add(v)
                            is JSONArray -> for (j in 0 until v.length()) add(v.getString(j))
                        }
                    }
                }
            }
        }
    }
    fun fill(token: String) = token
        .replace("\${library_directory}", libraryDirectory)
        .replace("\${classpath_separator}", ":")
        .replace("\${version_name}", versionName)
    val jvm = mutableListOf<String>()
    val raw = flatten(args.optJSONArray("jvm"))
    var i = 0
    while (i < raw.size) {
        val t = fill(raw[i])
        when {
            raw[i] == "-cp" || raw[i] == "-classpath" -> i++ // the loader sets up its own module path
            t.contains("\${") -> {} // client-only placeholder (natives folder, launcher name...): drop just this option
            else -> jvm += t
        }
        i++
    }
    // Forge 52+ is started by the classpath of its "libraries" list (ForgeBootstrap then builds its own module layers).
    // Keep what exists in the shared folder: client-only entries (LWJGL natives...) simply are not there.
    val classpath = linkedSetOf<String>()
    var forgeVersion: String? = null
    root.optJSONArray("libraries")?.let { libs ->
        for (k in 0 until libs.length()) {
            val lib = libs.optJSONObject(k) ?: continue
            val name = lib.optString("name")
            val parts = name.split(":")
            val rel = lib.optJSONObject("downloads")?.optJSONObject("artifact")?.optString("path")?.takeIf { it.isNotBlank() }
                ?: if (parts.size >= 3) {
                    val file = parts[1] + "-" + parts[2] + (if (parts.size >= 4) "-" + parts[3] else "") + ".jar"
                    parts[0].replace('.', '/') + "/" + parts[1] + "/" + parts[2] + "/" + file
                } else null
            // The shim's own server list is authoritative; the client json also holds client-only libraries (e.g. nimbus-jose-jwt on 1.21.5)
            // whose modules do not exist in the trimmed Android runtime, so it is only a fallback.
            if (extraLibraries.isEmpty() && rel != null && File(libraryDirectory, rel).isFile) classpath += File(libraryDirectory, rel).path
            if (parts.size >= 3 && parts[0] == "net.minecraftforge" && parts[1] == "forge") forgeVersion = parts[2]
        }
    }
    // Libraries the loader inherits from vanilla (jopt-simple...) are not in its json; the server shim lists them all.
    extraLibraries.forEach { rel -> File(libraryDirectory, rel).takeIf { it.isFile }?.let { classpath += it.path } }
    forgeVersion?.let { v ->
        listOf("server", "universal").forEach { c ->
            File(libraryDirectory, "net/minecraftforge/forge/$v/forge-$v-$c.jar").takeIf { it.isFile }?.let { classpath += it.path }
        }
    }
    // nimbus-jose-jwt (Forge 1.21.5+) requires the module jdk.crypto.cryptoki, which the trimmed Android runtime does not have,
    // and module resolution then fails before Forge starts. Leave it off the class path.
    classpath.removeAll { File(it).name.startsWith("nimbus-jose-jwt") }
    if (classpath.isEmpty()) return null
    jvm += listOf("-cp", classpath.joinToString(":"))
    if (jvm.none { it.startsWith("-DlibraryDirectory=") }) jvm += "-DlibraryDirectory=$libraryDirectory"
    val game = flatten(args.optJSONArray("game")).map { fill(it).replace("forgeclient", "forgeserver").replace("forge_client", "forge_server") }
        .filter { !it.contains("\${") }
    jvm + mainClass + game
}.getOrNull()

/** Library paths (relative to "libraries") that the instance's Forge shim jar says a server needs. */
private fun shimLibraryList(working: File): List<String> {
    val shim = working.listFiles { f -> f.isFile && f.name.endsWith("-shim.jar") }?.firstOrNull() ?: return emptyList()
    java.util.zip.ZipFile(shim).use { zip ->
        val entry = zip.entries().asSequence().firstOrNull { it.name.endsWith(".list") } ?: return emptyList()
        val text = zip.getInputStream(entry).bufferedReader().readText()
        return Regex("[A-Za-z0-9_.+\\-]+(?:/[A-Za-z0-9_.+\\-]+)+\\.jar").findAll(text).map { it.value.removePrefix("libraries/") }.distinct().toList()
    }
}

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
    // Forge 52+: do not use the shim at all when the loader's version.json is available (see argsFromVersionJson).
    if (Regex("-shim\\.jar").containsMatchIn(rewritten)) {
        val jsonFile = File(working, FORGE_VERSION_JSON)
        val shimLibraries = runCatching { shimLibraryList(working) }.getOrDefault(emptyList())
        val generated = if (jsonFile.isFile) argsFromVersionJson(jsonFile.readText(), base, shimLibraries) else null
        if (generated != null) {
            val extra = Regex("(?m)^-D(?!libraryDirectory)\\S+$").findAll(rewritten).map { it.value }.toList()
            rewritten = (extra + generated).joinToString("\n") + "\n"
            log(tr(R.string.shared_libraries_direct))
        } else log(tr(R.string.shared_libraries_no_json))
    }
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
