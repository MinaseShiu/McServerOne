package com.mcserverone.app

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.Deflater
import java.util.zip.GZIPInputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

// The server runs from a real directory on shared storage (see resolveServerDirectory), so worlds and
// backups are handled with plain java.io.File. That is far faster than going through SAF for the
// thousands of small files a world can contain, and it lets the server service back up by itself.

internal data class WorldInfo(
    val folder: String,
    val extraDirs: List<String>,
    val displayName: String,
    val lastPlayed: Long?,
    val version: String?,
    val seed: String?
) {
    val dirs: List<String> get() = listOf(folder) + extraDirs
}

/** kind: "manual", "auto" or "prerestore". */
internal data class BackupInfo(val name: String, val size: Long, val modified: Long, val worldName: String?, val kind: String, val core: String? = null)

internal object Nbt {
    fun readRoot(input: InputStream): Map<String, Any?> {
        val d = DataInputStream(BufferedInputStream(input))
        if (d.readUnsignedByte() != 10) throw IOException(tr(R.string.world_manager_001))
        d.readUTF()
        return readCompound(d, 0)
    }

    private fun readCompound(d: DataInputStream, depth: Int): Map<String, Any?> {
        if (depth > 32) throw IOException(tr(R.string.world_manager_002))
        val map = HashMap<String, Any?>()
        while (true) {
            val type = d.readUnsignedByte()
            if (type == 0) break
            val name = d.readUTF()
            map[name] = readPayload(d, type, depth + 1)
        }
        return map
    }

    private fun readPayload(d: DataInputStream, type: Int, depth: Int): Any? = when (type) {
        1 -> d.readByte().toInt()
        2 -> d.readShort().toInt()
        3 -> d.readInt()
        4 -> d.readLong()
        5 -> d.readFloat()
        6 -> d.readDouble()
        7 -> { skip(d, d.readInt().toLong()); null }
        8 -> d.readUTF()
        9 -> {
            val elementType = d.readUnsignedByte()
            val count = d.readInt()
            val list = ArrayList<Any?>()
            for (i in 0 until count) list.add(readPayload(d, elementType, depth + 1))
            list
        }
        10 -> readCompound(d, depth)
        11 -> { skip(d, d.readInt() * 4L); null }
        12 -> { skip(d, d.readInt() * 8L); null }
        else -> throw IOException(tr(R.string.world_manager_003, type))
    }

    private fun skip(d: DataInputStream, count: Long) {
        var left = count
        while (left > 0) {
            val skipped = d.skipBytes(minOf(left, Int.MAX_VALUE.toLong()).toInt())
            if (skipped <= 0) { d.readByte(); left-- } else left -= skipped
        }
    }
}

private fun parseLevelDat(levelDat: File): Map<*, *>? = runCatching {
    FileInputStream(levelDat).use { Nbt.readRoot(GZIPInputStream(it)) }["Data"] as? Map<*, *>
}.getOrNull()

internal fun listWorlds(root: File): List<WorldInfo> {
    val dirs = root.listFiles { f -> f.isDirectory }?.toList().orEmpty()
    val names = dirs.map { it.name }.toSet()
    return dirs.mapNotNull { dir ->
        val level = File(dir, "level.dat").takeIf { it.isFile } ?: return@mapNotNull null
        val data = parseLevelDat(level)
        val gen = data?.get("WorldGenSettings") as? Map<*, *>
        val seed = readWorldSeed(root, dir.name)
        WorldInfo(
            folder = dir.name,
            extraDirs = listOf("${dir.name}_nether", "${dir.name}_the_end").filter { it in names },
            displayName = (data?.get("LevelName") as? String)?.takeIf { it.isNotBlank() } ?: dir.name,
            lastPlayed = (data?.get("LastPlayed") as? Number)?.toLong(),
            version = (data?.get("Version") as? Map<*, *>)?.get("Name") as? String,
            seed = seed
        )
    }.sortedByDescending { it.lastPlayed ?: 0L }
}

/**
 * The seed lives in level.dat for older worlds; newer versions moved the world generation settings into
 * `data/minecraft/world_gen_settings.dat`, so both places are checked.
 */
internal fun readWorldSeed(root: File, level: String): String? {
    val worldDir = File(root, level)
    val data = parseLevelDat(File(worldDir, "level.dat"))
    val gen = data?.get("WorldGenSettings") as? Map<*, *>
    ((data?.get("RandomSeed") ?: gen?.get("seed")) as? Number)?.let { return it.toLong().toString() }
    for (relative in listOf("data/minecraft/world_gen_settings.dat", "data/world_gen_settings.dat")) {
        val file = File(worldDir, relative).takeIf { it.isFile } ?: continue
        val rootTag = runCatching { FileInputStream(file).use { Nbt.readRoot(GZIPInputStream(it)) } }.getOrNull() ?: continue
        val inner = rootTag["data"] as? Map<*, *>
        ((inner?.get("seed") ?: rootTag["seed"]) as? Number)?.let { return it.toLong().toString() }
    }
    return null
}

internal fun readActiveLevelName(root: File): String {
    val props = File(root, "server.properties").takeIf { it.isFile } ?: return "world"
    return runCatching { readProperty(props.readText(), "level-name") }.getOrNull()?.ifBlank { null } ?: "world"
}

// <世界名>[@核心-版本][-prerestore|auto]-<时间>.zip ；@ 之后的核心/版本只用于识别，旧文件名没有这一段。
private val BACKUP_NAME = Regex("^(.*?)(?:@([^@]+?))?(?:-(prerestore|auto))?-(\\d{8}-\\d{6})\\.zip$")

/** 世界备份放在 MC Server One/world-backups/<实例文件夹>/，与实例目录分开，删除实例不会连带删除。 */
internal fun backupsDirectory(root: File): File =
    File(root.parentFile?.parentFile ?: root.parentFile ?: root, "world-backups/${root.name}")

/** 早期版本把世界备份放在实例目录的 backups/ 里；把它们挪到新位置（失败的留在原处）。 */
internal fun migrateLegacyWorldBackups(root: File) {
    val legacy = File(root, "backups")
    val files = legacy.listFiles { f -> f.isFile && f.name.endsWith(".zip", true) }.orEmpty()
    if (files.isEmpty()) return
    val dir = backupsDirectory(root)
    if (!dir.isDirectory && !dir.mkdirs()) return
    for (f in files) {
        var target = File(dir, f.name)
        var n = 2
        while (target.exists()) target = File(dir, f.name.removeSuffix(".zip") + "-$n.zip").also { n++ }
        if (!f.renameTo(target)) {
            runCatching { f.copyTo(target, overwrite = false); f.delete() }.onFailure { runCatching { target.delete() } }
        }
    }
    if (legacy.listFiles().isNullOrEmpty()) legacy.delete()
}

/** 备份文件名里的“核心-版本”段，如 Paper-1.21.4；未知时返回 null。 */
internal fun backupCoreLabel(root: File): String? {
    val info = runCatching { org.json.JSONObject(File(root, "server-info.json").readText()) }.getOrNull() ?: return null
    val core = cleanBackupPart(info.optString("core"))
    val version = cleanBackupPart(info.optString("minecraftVersion"))
    return listOf(core, version).filter { it.isNotEmpty() }.joinToString("-").ifEmpty { null }
}

internal fun backupInstanceTitle(root: File): String {
    val info = runCatching { org.json.JSONObject(File(root, "server-info.json").readText()) }.getOrNull()
    return cleanBackupPart(info?.optString("displayName").orEmpty()).ifEmpty { root.name }
}

internal fun cleanBackupPart(raw: String): String =
    raw.replace(Regex("[^\\p{L}\\p{N}._-]"), "_").trim('_', '.', '-').take(40)

internal fun listBackups(root: File): List<BackupInfo> {
    runCatching { migrateLegacyWorldBackups(root) }
    val files = backupsDirectory(root).listFiles { f -> f.isFile && f.name.endsWith(".zip", true) }.orEmpty()
    return files.map {
        val m = BACKUP_NAME.matchEntire(it.name)
        BackupInfo(it.name, it.length(), it.lastModified(), m?.groupValues?.get(1), m?.groupValues?.get(3)?.ifEmpty { null } ?: "manual", m?.groupValues?.get(2)?.ifEmpty { null }?.replace('-', ' '))
    }.sortedByDescending { it.modified }
}

internal fun dirsSize(root: File, dirs: List<String>): Long =
    dirs.sumOf { d -> File(root, d).walkTopDown().filter { it.isFile }.sumOf { it.length() } }

// ---------------------------------------------------------------------------------------------
// Background task state (survives leaving the page)
// ---------------------------------------------------------------------------------------------

internal object WorldTaskState {
    var running by mutableStateOf(false)
    var title by mutableStateOf("")
    var detail by mutableStateOf("")
    var progress by mutableStateOf(-1f)
    var result by mutableStateOf<String?>(null)
    var instanceId by mutableStateOf<String?>(null)
    var doneCounter by mutableStateOf(0)
    @Volatile var cancelRequested = false
}

private val worldScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

/** Runs one world task at a time. [block] returns the success message. */
internal fun runWorldTask(title: String, instanceId: String, block: suspend (report: (Float, String) -> Unit) -> String): Boolean {
    if (WorldTaskState.running) return false
    WorldTaskState.running = true
    WorldTaskState.title = title
    WorldTaskState.detail = tr(R.string.world_manager_004)
    WorldTaskState.progress = -1f
    WorldTaskState.result = null
    WorldTaskState.instanceId = instanceId
    WorldTaskState.cancelRequested = false
    worldScope.launch {
        val message = try {
            block { p, d -> WorldTaskState.progress = p; WorldTaskState.detail = d }
        } catch (e: CancellationException) {
            tr(R.string.world_download_002)
        } catch (e: Exception) {
            tr(R.string.world_manager_005) + (e.message ?: e.javaClass.simpleName)
        }
        WorldTaskState.result = message
        WorldTaskState.running = false
        WorldTaskState.doneCounter++
    }
    return true
}

// ---------------------------------------------------------------------------------------------
// Zip: create
// ---------------------------------------------------------------------------------------------

private class FileEntry(val file: File, val path: String)

internal fun zipDirsTo(
    root: File,
    dirs: List<String>,
    output: OutputStream,
    report: (Float, String) -> Unit,
    cancelled: () -> Boolean
) {
    report(-1f, tr(R.string.world_manager_006))
    val files = ArrayList<FileEntry>()
    for (d in dirs) {
        val dir = File(root, d).takeIf { it.isDirectory } ?: continue
        for (f in dir.walkTopDown()) {
            if (cancelled()) throw CancellationException(tr(R.string.world_download_002))
            if (f.isFile && f.name != "session.lock") {
                files.add(FileEntry(f, "$d/" + f.relativeTo(dir).path.replace(File.separatorChar, '/')))
            }
        }
    }
    if (files.isEmpty()) throw IOException(tr(R.string.world_manager_007))
    val total = files.sumOf { it.file.length() }.coerceAtLeast(1L)
    var done = 0L
    var lastReport = 0L
    val buffer = ByteArray(128 * 1024)
    ZipOutputStream(BufferedOutputStream(output, 128 * 1024)).use { zip ->
        zip.setLevel(Deflater.BEST_SPEED)
        files.forEachIndexed { index, entry ->
            if (cancelled()) throw CancellationException(tr(R.string.world_download_002))
            val input = try { FileInputStream(entry.file) } catch (_: IOException) { return@forEachIndexed }
            input.use { stream ->
                zip.putNextEntry(ZipEntry(entry.path))
                while (true) {
                    val n = stream.read(buffer)
                    if (n < 0) break
                    zip.write(buffer, 0, n)
                    done += n
                }
                zip.closeEntry()
            }
            val now = System.currentTimeMillis()
            if (now - lastReport > 200 || index == files.lastIndex) {
                lastReport = now
                report((done.toFloat() / total).coerceIn(0f, 1f), "${index + 1}/${files.size} · ${entry.file.name}")
            }
        }
    }
}

private fun timestamp(): String = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())

/** Zips [dirs] into world-backups/<instance>/<name>[@core-version][-tag]-<time>.zip and returns the file name. */
internal fun createBackup(
    root: File,
    name: String,
    dirs: List<String>,
    tag: String? = null,
    report: (Float, String) -> Unit,
    cancelled: () -> Boolean
): String {
    val dir = backupsDirectory(root)
    if (!dir.isDirectory && !dir.mkdirs()) throw IOException(tr(R.string.world_manager_008))
    val target = File(dir, name + (backupCoreLabel(root)?.let { "@$it" } ?: "") + (tag?.let { "-$it" } ?: "") + "-" + timestamp() + ".zip")
    try {
        FileOutputStream(target).use { zipDirsTo(root, dirs, it, report, cancelled) }
    } catch (e: Exception) {
        runCatching { target.delete() }
        throw e
    }
    return target.name
}

// ---------------------------------------------------------------------------------------------
// Zip: extract (import / restore)
// ---------------------------------------------------------------------------------------------

private class CountingInputStream(input: InputStream) : FilterInputStream(input) {
    var count = 0L
    override fun read(): Int = super.read().also { if (it >= 0) count++ }
    override fun read(b: ByteArray, off: Int, len: Int): Int = super.read(b, off, len).also { if (it > 0) count += it }
    override fun skip(n: Long): Long = super.skip(n).also { if (it > 0) count += it }
}

private fun safeEntryName(raw: String): String? {
    val name = raw.replace('\\', '/').trimStart('/')
    if (name.isEmpty()) return null
    if (name.split('/').any { it == ".." }) return null
    return name
}

internal fun sanitizeFolderName(raw: String): String {
    val cleaned = raw.replace(Regex("[^\\p{L}\\p{N}._ -]"), "_").trim().trim('.')
    return cleaned.ifEmpty { "world" }
}

private data class SourceWorld(val prefix: String, val base: String)

/** Every level.dat in the zip marks a world root. */
private fun planWorlds(openZip: () -> InputStream, fallbackBase: String): List<SourceWorld> {
    val names = LinkedHashSet<String>()
    ZipInputStream(BufferedInputStream(openZip())).use { z ->
        while (true) {
            val e = z.nextEntry ?: break
            safeEntryName(e.name)?.let { names.add(it) }
        }
    }
    val prefixes = names.filter { it == "level.dat" || it.endsWith("/level.dat") }
        .map { it.removeSuffix("level.dat") }
        .sortedBy { it.length }
    val accepted = ArrayList<String>()
    for (p in prefixes) {
        if (accepted.any { a -> a.isEmpty() || p.startsWith(a) }) continue
        accepted.add(p)
    }
    return accepted.map { p -> SourceWorld(p, if (p.isEmpty()) fallbackBase else p.trimEnd('/').substringAfterLast('/')) }
}

private fun uniqueBase(root: File, base: String, taken: Set<String>): String {
    val existing = root.list()?.toSet().orEmpty() + taken
    fun free(b: String) = b !in existing && "${b}_nether" !in existing && "${b}_the_end" !in existing
    if (free(base)) return base
    var i = 2
    while (!free("$base-$i")) i++
    return "$base-$i"
}

/**
 * Extracts every world found in a zip into [root].
 * With [overwrite] a world that already exists is first backed up (tag "prerestore") and removed;
 * otherwise the imported world gets a free name. [targetBase] renames the first world (used to replace
 * the active world with a differently named one). Returns the folder names that were written.
 */
internal fun extractWorlds(
    root: File,
    openZip: () -> InputStream,
    zipSize: Long,
    fallbackBase: String,
    overwrite: Boolean,
    report: (Float, String) -> Unit,
    targetBase: String? = null,
    cancelled: () -> Boolean
): List<String> {
    report(-1f, tr(R.string.world_manager_009))
    val worlds = planWorlds(openZip, sanitizeFolderName(fallbackBase))
    if (worlds.isEmpty()) throw IOException(tr(R.string.world_manager_010))

    val rules = ArrayList<Pair<String, String>>()
    val written = ArrayList<String>()
    val taken = HashSet<String>()
    for ((index, w) in worlds.withIndex()) {
        val base = if (index == 0 && targetBase != null) targetBase else sanitizeFolderName(w.base)
        val dest = if (overwrite) base else uniqueBase(root, base, taken)
        taken.add(dest); taken.add("${dest}_nether"); taken.add("${dest}_the_end")
        if (overwrite) {
            val existing = listOf(dest, "${dest}_nether", "${dest}_the_end").filter { File(root, it).isDirectory }
            if (existing.isNotEmpty()) {
                report(-1f, tr(R.string.world_manager_011, dest))
                createBackup(root, dest, existing, "prerestore", report, cancelled)
                existing.forEach { File(root, it).deleteRecursively() }
            }
        }
        written.add(dest)
        rules.add(w.prefix to "$dest/")
        if (w.prefix.isNotEmpty()) {
            val stem = w.prefix.trimEnd('/')
            rules.add("${stem}_nether/" to "${dest}_nether/")
            rules.add("${stem}_the_end/" to "${dest}_the_end/")
        }
    }
    val ordered = rules.sortedByDescending { it.first.length }
    val canonicalRoot = root.canonicalFile

    val buffer = ByteArray(128 * 1024)
    try {
        val counting = CountingInputStream(BufferedInputStream(openZip(), 128 * 1024))
        val total = zipSize.coerceAtLeast(1L)
        var lastReport = 0L
        ZipInputStream(counting).use { z ->
            var count = 0
            while (true) {
                if (cancelled()) throw CancellationException(tr(R.string.world_download_002))
                val entry = z.nextEntry ?: break
                val name = safeEntryName(entry.name) ?: continue
                val rule = ordered.firstOrNull { name.startsWith(it.first) } ?: continue
                val dest = rule.second + name.removePrefix(rule.first)
                val target = File(root, dest)
                if (!target.canonicalFile.toPath().startsWith(canonicalRoot.toPath())) continue
                if (entry.isDirectory) { target.mkdirs(); continue }
                if (target.name == "session.lock") continue
                target.parentFile?.mkdirs()
                FileOutputStream(target).use { out ->
                    while (true) {
                        val n = z.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                    }
                }
                count++
                val now = System.currentTimeMillis()
                if (now - lastReport > 200) {
                    lastReport = now
                    report((counting.count.toFloat() / total).coerceIn(0f, 1f), tr(R.string.world_manager_012, count, target.name))
                }
            }
        }
    } catch (e: Exception) {
        if (!overwrite) written.forEach { base ->
            listOf(base, "${base}_nether", "${base}_the_end").forEach { runCatching { File(root, it).deleteRecursively() } }
        }
        throw e
    }
    return written
}

internal fun deleteWorldDirs(root: File, dirs: List<String>) {
    dirs.forEach { n -> File(root, n).let { if (it.exists() && !it.deleteRecursively()) throw IOException(tr(R.string.world_manager_013, n)) } }
}

/** Points the server at [name] (level-name in server.properties). Creates the file if it is missing. */
internal fun setActiveWorld(root: File, name: String) {
    val props = File(root, "server.properties")
    if (!props.isFile) props.writeText("level-name=$name\n")
    else props.writeText(setProperty(props.readText(), "level-name", name))
}

internal fun sendServerCommand(context: Context, command: String) {
    context.startService(
        android.content.Intent(context, ServerRuntimeService::class.java)
            .setAction(ServerRuntimeService.ACTION_INPUT)
            .putExtra(ServerRuntimeService.EXTRA_COMMAND, command)
    )
}

internal fun formatBytes(bytes: Long): String = when {
    bytes >= 1L shl 30 -> "%.2f GB".format(bytes / (1024.0 * 1024.0 * 1024.0))
    bytes >= 1L shl 20 -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
    bytes >= 1L shl 10 -> "%.0f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}

internal fun formatDateTime(millis: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(millis))

// ---------------------------------------------------------------------------------------------
// Automatic backups
// ---------------------------------------------------------------------------------------------

internal data class AutoBackupSettings(
    val enabled: Boolean,
    val onStart: Boolean,
    val onStop: Boolean,
    val intervalMinutes: Int,
    val keep: Int
)

internal fun autoBackupSettings(prefs: SharedPreferences, instanceId: String) = AutoBackupSettings(
    enabled = prefs.getBoolean("world_auto_enabled_$instanceId", false),
    onStart = prefs.getBoolean("world_auto_on_start_$instanceId", true),
    onStop = prefs.getBoolean("world_auto_on_stop_$instanceId", false),
    intervalMinutes = prefs.getInt("world_auto_interval_$instanceId", 0),
    keep = prefs.getInt("world_auto_keep_$instanceId", 5).coerceIn(1, 50)
)

/**
 * Backs up the active world as "<world>-auto-<time>.zip" and prunes older automatic backups of the same
 * world beyond [keep]. Manual and pre-restore backups are never pruned. Returns the file name, or null
 * when there is no world yet.
 */
internal const val SKIPPED_UNCHANGED = "\u0000unchanged"

internal fun runAutoBackup(root: File, keep: Int, report: (Float, String) -> Unit, cancelled: () -> Boolean): String? {
    val level = readActiveLevelName(root)
    if (!File(root, "$level/level.dat").isFile) return null
    val dirs = listOf(level, "${level}_nether", "${level}_the_end").filter { File(root, it).isDirectory }
    val lastAuto = listBackups(root).filter { it.worldName == level }.maxOfOrNull { it.modified }
    if (lastAuto != null) {
        val newest = dirs.maxOf { d -> File(root, d).walkTopDown().filter { it.isFile }.maxOfOrNull { it.lastModified() } ?: 0L }
        if (newest <= lastAuto) return SKIPPED_UNCHANGED
    }
    val name = createBackup(root, level, dirs, "auto", report, cancelled)
    listBackups(root).filter { it.kind == "auto" && it.worldName == level }
        .sortedByDescending { it.modified }
        .drop(keep)
        .forEach { runCatching { File(backupsDirectory(root), it.name).delete() } }
    return name
}

/** 世界备份压缩包里必须有 level.dat。 */
internal fun isWorldBackupZip(file: File): Boolean = runCatching {
    java.util.zip.ZipFile(file).use { z -> z.entries().asSequence().any { it.name.endsWith("level.dat") } }
}.getOrDefault(false)
