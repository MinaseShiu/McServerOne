package com.mcserverone.app

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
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

// ---------------------------------------------------------------------------------------------
// World model
// ---------------------------------------------------------------------------------------------

/** One logical world: the main folder plus its Bukkit-style `_nether` / `_the_end` siblings. */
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

internal data class BackupInfo(val name: String, val size: Long, val modified: Long, val worldName: String?)

/** Minimal NBT reader, enough for level.dat. Large arrays are skipped, not loaded. */
internal object Nbt {
    fun readRoot(input: InputStream): Map<String, Any?> {
        val d = DataInputStream(BufferedInputStream(input))
        if (d.readUnsignedByte() != 10) throw IOException("不是有效的 NBT 文件")
        d.readUTF()
        return readCompound(d, 0)
    }

    private fun readCompound(d: DataInputStream, depth: Int): Map<String, Any?> {
        if (depth > 32) throw IOException("NBT 层级过深")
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
        else -> throw IOException("未知的 NBT 标签 $type")
    }

    private fun skip(d: DataInputStream, count: Long) {
        var left = count
        while (left > 0) {
            val skipped = d.skipBytes(minOf(left, Int.MAX_VALUE.toLong()).toInt())
            if (skipped <= 0) { d.readByte(); left-- } else left -= skipped
        }
    }
}

private fun parseLevelDat(context: Context, levelDat: DocumentFile): Map<*, *>? = runCatching {
    context.contentResolver.openInputStream(levelDat.uri)?.use { Nbt.readRoot(GZIPInputStream(it)) }?.get("Data") as? Map<*, *>
}.getOrNull()

internal fun listWorlds(context: Context, root: DocumentFile): List<WorldInfo> {
    val dirs = root.listFiles().filter { it.isDirectory }
    val names = dirs.mapNotNull { it.name }.toSet()
    return dirs.mapNotNull { dir ->
        val name = dir.name ?: return@mapNotNull null
        val level = dir.findFile("level.dat") ?: return@mapNotNull null
        val data = parseLevelDat(context, level)
        val gen = data?.get("WorldGenSettings") as? Map<*, *>
        val seed = ((data?.get("RandomSeed") ?: gen?.get("seed")) as? Number)?.toLong()?.toString()
        WorldInfo(
            folder = name,
            extraDirs = listOf("${name}_nether", "${name}_the_end").filter { it in names },
            displayName = (data?.get("LevelName") as? String)?.takeIf { it.isNotBlank() } ?: name,
            lastPlayed = (data?.get("LastPlayed") as? Number)?.toLong(),
            version = (data?.get("Version") as? Map<*, *>)?.get("Name") as? String,
            seed = seed
        )
    }.sortedByDescending { it.lastPlayed ?: 0L }
}

internal fun readActiveLevelName(context: Context, root: DocumentFile): String {
    val props = root.findFile("server.properties") ?: return "world"
    return runCatching { readProperty(readDocumentText(context, props), "level-name") }.getOrNull()?.ifBlank { null } ?: "world"
}

internal fun listBackups(root: DocumentFile): List<BackupInfo> {
    val dir = root.findFile("backups")?.takeIf { it.isDirectory } ?: return emptyList()
    return dir.listFiles().filter { it.isFile && (it.name ?: "").endsWith(".zip", true) }.map {
        val n = it.name.orEmpty()
        BackupInfo(n, it.length(), it.lastModified(), BACKUP_NAME.matchEntire(n)?.groupValues?.get(1))
    }.sortedByDescending { it.modified }
}

private val BACKUP_NAME = Regex("^(.*?)(?:-prerestore)?-(\\d{8}-\\d{6})\\.zip$")

internal fun dirsSize(root: DocumentFile, dirs: List<String>): Long {
    var total = 0L
    fun walk(d: DocumentFile) {
        for (c in d.listFiles()) if (c.isDirectory) walk(c) else total += c.length()
    }
    dirs.forEach { n -> root.findFile(n)?.takeIf { it.isDirectory }?.let { walk(it) } }
    return total
}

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
    WorldTaskState.detail = "准备中…"
    WorldTaskState.progress = -1f
    WorldTaskState.result = null
    WorldTaskState.instanceId = instanceId
    WorldTaskState.cancelRequested = false
    worldScope.launch {
        val message = try {
            block { p, d -> WorldTaskState.progress = p; WorldTaskState.detail = d }
        } catch (e: CancellationException) {
            "已取消"
        } catch (e: Exception) {
            "失败：" + (e.message ?: e.javaClass.simpleName)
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

private class FileEntry(val doc: DocumentFile, val path: String, val size: Long)

private fun collectFiles(dir: DocumentFile, prefix: String, out: MutableList<FileEntry>, cancelled: () -> Boolean) {
    for (child in dir.listFiles()) {
        if (cancelled()) throw CancellationException("已取消")
        val name = child.name ?: continue
        if (child.isDirectory) collectFiles(child, "$prefix$name/", out, cancelled)
        else if (name != "session.lock") out.add(FileEntry(child, "$prefix$name", child.length()))
    }
}

internal fun zipDirsTo(
    context: Context,
    root: DocumentFile,
    dirs: List<String>,
    output: OutputStream,
    report: (Float, String) -> Unit,
    cancelled: () -> Boolean
) {
    report(-1f, "正在统计文件…")
    val files = ArrayList<FileEntry>()
    for (d in dirs) {
        val dir = root.findFile(d)?.takeIf { it.isDirectory } ?: continue
        collectFiles(dir, "$d/", files, cancelled)
    }
    if (files.isEmpty()) throw IOException("没有找到可备份的文件")
    val total = files.sumOf { it.size }.coerceAtLeast(1L)
    var done = 0L
    val buffer = ByteArray(64 * 1024)
    ZipOutputStream(BufferedOutputStream(output, 64 * 1024)).use { zip ->
        zip.setLevel(Deflater.BEST_SPEED)
        files.forEachIndexed { index, file ->
            if (cancelled()) throw CancellationException("已取消")
            val input = context.contentResolver.openInputStream(file.doc.uri) ?: return@forEachIndexed
            input.use { stream ->
                zip.putNextEntry(ZipEntry(file.path))
                while (true) {
                    val n = stream.read(buffer)
                    if (n < 0) break
                    zip.write(buffer, 0, n)
                    done += n
                }
                zip.closeEntry()
            }
            report((done.toFloat() / total).coerceIn(0f, 1f), "${index + 1}/${files.size} · ${file.path.substringAfterLast('/')}")
        }
    }
}

private fun backupsDirectory(root: DocumentFile): DocumentFile =
    root.findFile("backups")?.takeIf { it.isDirectory } ?: root.createDirectory("backups") ?: throw IOException("无法创建 backups 目录")

private fun timestamp(): String = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())

/** Zips [dirs] into backups/<name>-<time>.zip and returns the file name. */
internal fun createBackup(
    context: Context,
    root: DocumentFile,
    name: String,
    dirs: List<String>,
    tag: String? = null,
    report: (Float, String) -> Unit,
    cancelled: () -> Boolean
): String {
    val dir = backupsDirectory(root)
    val fileName = name + (tag?.let { "-$it" } ?: "") + "-" + timestamp() + ".zip"
    val target = dir.createFile("application/zip", fileName) ?: throw IOException("无法创建备份文件")
    try {
        val out = context.contentResolver.openOutputStream(target.uri) ?: throw IOException("无法写入备份文件")
        zipDirsTo(context, root, dirs, out, report, cancelled)
    } catch (e: Exception) {
        runCatching { target.delete() }
        throw e
    }
    return target.name ?: fileName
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

/** Finds world folders inside a zip: every level.dat marks a world root. */
private fun planWorlds(context: Context, zip: Uri, fallbackBase: String): Pair<List<SourceWorld>, Set<String>> {
    val names = LinkedHashSet<String>()
    context.contentResolver.openInputStream(zip)?.use { raw ->
        ZipInputStream(BufferedInputStream(raw)).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                safeEntryName(e.name)?.let { names.add(it) }
            }
        }
    } ?: throw IOException("无法读取压缩包")
    val prefixes = names.filter { it == "level.dat" || it.endsWith("/level.dat") }
        .map { it.removeSuffix("level.dat") }
        .sortedBy { it.length }
    val accepted = ArrayList<String>()
    for (p in prefixes) {
        if (accepted.any { a -> a.isEmpty() || p.startsWith(a) }) continue
        accepted.add(p)
    }
    val worlds = accepted.map { p ->
        SourceWorld(p, if (p.isEmpty()) fallbackBase else p.trimEnd('/').substringAfterLast('/'))
    }
    return worlds to names
}

private fun uniqueBase(root: DocumentFile, base: String, taken: Set<String>): String {
    val existing = root.listFiles().mapNotNull { it.name }.toSet() + taken
    fun free(b: String) = b !in existing && "${b}_nether" !in existing && "${b}_the_end" !in existing
    if (free(base)) return base
    var i = 2
    while (!free("$base-$i")) i++
    return "$base-$i"
}

/**
 * Extracts every world found in [zip] into [root].
 * With [overwrite] a world that already exists is first backed up (tag "prerestore") and removed;
 * otherwise the imported world gets a free name.
 * Returns the folder names that were written.
 */
internal fun extractWorlds(
    context: Context,
    root: DocumentFile,
    zip: Uri,
    fallbackBase: String,
    overwrite: Boolean,
    report: (Float, String) -> Unit,
    targetBase: String? = null,
    cancelled: () -> Boolean
): List<String> {
    report(-1f, "正在分析压缩包…")
    val (worlds, _) = planWorlds(context, zip, sanitizeFolderName(fallbackBase))
    if (worlds.isEmpty()) throw IOException("压缩包里没有找到世界（缺少 level.dat）")

    // (source prefix -> destination prefix) rules, longest source first.
    val rules = ArrayList<Pair<String, String>>()
    val written = ArrayList<String>()
    val taken = HashSet<String>()
    for ((index, w) in worlds.withIndex()) {
        val base = if (index == 0 && targetBase != null) targetBase else sanitizeFolderName(w.base)
        val dest = if (overwrite) base else uniqueBase(root, base, taken)
        taken.add(dest); taken.add("${dest}_nether"); taken.add("${dest}_the_end")
        if (overwrite) {
            val existing = listOf(dest, "${dest}_nether", "${dest}_the_end").filter { root.findFile(it)?.isDirectory == true }
            if (existing.isNotEmpty()) {
                report(-1f, "还原前先备份当前的 $dest …")
                createBackup(context, root, dest, existing, "prerestore", report, cancelled)
                existing.forEach { root.findFile(it)?.delete() }
            }
        }
        written.add(dest)
        rules.add(w.prefix to "$dest/")
        if (w.prefix.isNotEmpty()) {
            val stem = w.prefix.trimEnd('/')
            rules.add("${stem}_nether/" to "${dest}_nether/")
            rules.add("${stem}_the_end/" to "${dest}_the_end/")
        } else {
            // zip root is the world itself: nothing to map for siblings
        }
    }
    val ordered = rules.sortedByDescending { it.first.length }

    val totalBytes = DocumentFile.fromSingleUri(context, zip)?.length()?.coerceAtLeast(1L) ?: 1L
    val dirCache = HashMap<String, DocumentFile>()
    fun ensureDir(rel: String): DocumentFile {
        if (rel.isEmpty()) return root
        dirCache[rel]?.let { return it }
        val parent = ensureDir(rel.substringBeforeLast('/', ""))
        val name = rel.substringAfterLast('/')
        val dir = parent.findFile(name)?.takeIf { it.isDirectory } ?: parent.createDirectory(name)
            ?: throw IOException("无法创建目录 $rel")
        dirCache[rel] = dir
        return dir
    }

    val buffer = ByteArray(64 * 1024)
    try {
        val raw = context.contentResolver.openInputStream(zip) ?: throw IOException("无法读取压缩包")
        val counting = CountingInputStream(BufferedInputStream(raw, 64 * 1024))
        ZipInputStream(counting).use { z ->
            var count = 0
            while (true) {
                if (cancelled()) throw CancellationException("已取消")
                val entry = z.nextEntry ?: break
                val name = safeEntryName(entry.name) ?: continue
                val rule = ordered.firstOrNull { name.startsWith(it.first) } ?: continue
                val dest = rule.second + name.removePrefix(rule.first)
                if (entry.isDirectory) {
                    ensureDir(dest.trimEnd('/'))
                    continue
                }
                if (dest.substringAfterLast('/') == "session.lock") continue
                val parent = ensureDir(dest.substringBeforeLast('/', ""))
                val file = parent.createFile("application/octet-stream", dest.substringAfterLast('/'))
                    ?: throw IOException("无法创建文件 $dest")
                context.contentResolver.openOutputStream(file.uri)?.use { out ->
                    while (true) {
                        val n = z.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                    }
                } ?: throw IOException("无法写入文件 $dest")
                count++
                report((counting.count.toFloat() / totalBytes).coerceIn(0f, 1f), "已写入 $count 个文件 · ${dest.substringAfterLast('/')}")
            }
        }
    } catch (e: Exception) {
        if (!overwrite) written.forEach { base ->
            listOf(base, "${base}_nether", "${base}_the_end").forEach { runCatching { root.findFile(it)?.delete() } }
        }
        throw e
    }
    return written
}

internal fun deleteWorldDirs(root: DocumentFile, dirs: List<String>) {
    dirs.forEach { n -> root.findFile(n)?.let { if (!it.delete()) throw IOException("无法删除 $n") } }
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

/** Points the server at [name] (level-name in server.properties). Creates the file if it is missing. */
internal fun setActiveWorld(context: Context, root: DocumentFile, name: String) {
    val props = root.findFile("server.properties")
    if (props == null) {
        val created = root.createFile("application/octet-stream", "server.properties") ?: throw IOException("无法创建 server.properties")
        writeDocumentText(context, created, "level-name=$name\n")
    } else {
        writeDocumentText(context, props, setProperty(readDocumentText(context, props), "level-name", name))
    }
}
