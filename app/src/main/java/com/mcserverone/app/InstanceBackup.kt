package com.mcserverone.app

import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * 实例备份：把整个服务器实例目录（世界、模组/插件、配置，可选核心与日志）打成一个 zip。
 * 备份文件放在 `MC Server One/instance-backups/<实例文件夹>/`，不在实例目录里，这样删除实例不会连备份一起删掉。
 */
internal data class InstanceBackupOptions(val includeCore: Boolean = false, val includeLogs: Boolean = false)

internal data class InstanceBackupInfo(val name: String, val size: Long, val modified: Long, val kind: String, val core: String? = null)

private const val MANIFEST = ".mcserverone-instance-backup.json"
private val CORE_DIRS = setOf("libraries", "versions", ".fabric", ".paper-remapped")
private val LOG_DIRS = setOf("logs", "crash-reports", "cache", ".cache", "debug")
private val INSTANCE_BACKUP_NAME = Regex("^(.*?)(?:@([^@]+?))?(?:-(predelete|prerestore))?-(\\d{8}-\\d{6})\\.zip$")

internal fun instanceBackupsDirectory(serverRoot: File): File =
    File(serverRoot.parentFile?.parentFile ?: serverRoot.parentFile ?: serverRoot, "instance-backups/${serverRoot.name}")

internal fun instanceBackupTitle(fileName: String): String =
    INSTANCE_BACKUP_NAME.matchEntire(fileName)?.groupValues?.get(1)?.ifEmpty { null } ?: fileName.removeSuffix(".zip")

internal fun listInstanceBackups(serverRoot: File): List<InstanceBackupInfo> =
    instanceBackupsDirectory(serverRoot).listFiles { f -> f.isFile && f.name.endsWith(".zip", true) }.orEmpty().map {
        val m = INSTANCE_BACKUP_NAME.matchEntire(it.name)
        InstanceBackupInfo(it.name, it.length(), it.lastModified(), m?.groupValues?.get(3)?.ifEmpty { null } ?: "manual", m?.groupValues?.get(2)?.ifEmpty { null }?.replace('-', ' '))
    }.sortedByDescending { it.modified }

private fun isCorePath(first: String, isFile: Boolean) =
    first in CORE_DIRS || (isFile && first.endsWith(".jar", true))

private fun isLogPath(first: String, isFile: Boolean) =
    first in LOG_DIRS || (isFile && (first.endsWith(".log", true) || first.startsWith("hs_err_pid")))

/** 需要打包的文件（路径相对实例根目录，使用 /）。 */
private fun collectFiles(root: File, options: InstanceBackupOptions, cancelled: () -> Boolean): List<Pair<File, String>> {
    val result = ArrayList<Pair<File, String>>()
    for (top in root.listFiles().orEmpty()) {
        val name = top.name
        if (name == "backups") continue // 旧版世界备份目录（已迁到 world-backups），不打包
        if (!options.includeCore && isCorePath(name, top.isFile)) continue
        if (!options.includeLogs && isLogPath(name, top.isFile)) continue
        if (top.isFile) {
            if (name != "session.lock") result.add(top to name)
        } else {
            for (f in top.walkTopDown()) {
                if (cancelled()) throw CancellationException(tr(R.string.world_download_002))
                if (f.isFile && f.name != "session.lock") result.add(f to f.relativeTo(root).path.replace(File.separatorChar, '/'))
            }
        }
    }
    return result
}

internal fun estimateInstanceBackupSize(root: File, options: InstanceBackupOptions): Long =
    collectFiles(root, options) { false }.sumOf { it.first.length() }

private fun stamp(): String = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())

/** 创建实例备份，返回文件名。[tag] 为 predelete / prerestore 或 null（手动）。 */
internal fun createInstanceBackup(
    root: File,
    options: InstanceBackupOptions,
    tag: String?,
    report: (Float, String) -> Unit,
    cancelled: () -> Boolean
): String {
    report(-1f, tr(R.string.world_manager_006))
    val files = collectFiles(root, options, cancelled)
    if (files.isEmpty()) throw IOException(tr(R.string.world_manager_007))
    val total = files.sumOf { it.first.length() }
    val dir = instanceBackupsDirectory(root)
    if (!dir.isDirectory && !dir.mkdirs()) throw IOException(tr(R.string.instance_backup_dir_failed))
    if (dir.usableSpace < total / 2 + 50L * 1024 * 1024) throw IOException(tr(R.string.instance_backup_no_space))
    val target = File(dir, backupInstanceTitle(root) + (backupCoreLabel(root)?.let { "@$it" } ?: "") + (tag?.let { "-$it" } ?: "") + "-" + stamp() + ".zip")
    try {
        FileOutputStream(target).use { out -> writeInstanceZip(root, options, files, total, out, report, cancelled) }
    } catch (e: Exception) {
        runCatching { target.delete() }
        throw e
    }
    return target.name
}

private fun writeInstanceZip(
    root: File,
    options: InstanceBackupOptions,
    files: List<Pair<File, String>>,
    total: Long,
    out: java.io.OutputStream,
    report: (Float, String) -> Unit,
    cancelled: () -> Boolean
) {
            ZipOutputStream(BufferedOutputStream(out, 128 * 1024)).use { zip ->
                zip.setLevel(Deflater.BEST_SPEED)
                zip.putNextEntry(ZipEntry(MANIFEST))
                zip.write(
                    JSONObject().put("schema", 1).put("folder", root.name).put("includeCore", options.includeCore)
                        .put("includeLogs", options.includeLogs).put("created", System.currentTimeMillis())
                        .put("core", backupCoreLabel(root) ?: "").toString().toByteArray()
                )
                zip.closeEntry()
                val buffer = ByteArray(128 * 1024)
                var done = 0L
                var lastReport = 0L
                files.forEachIndexed { index, (file, path) ->
                    if (cancelled()) throw CancellationException(tr(R.string.world_download_002))
                    val input = try { FileInputStream(file) } catch (_: IOException) { return@forEachIndexed }
                    input.use { stream ->
                        zip.putNextEntry(ZipEntry(path))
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
                        report((done.toFloat() / total.coerceAtLeast(1)).coerceIn(0f, 1f), "${index + 1}/${files.size} · ${file.name}")
                    }
                }
            }
        
}

/** 把整个实例打成 ZIP 直接写到 [output]（导出实例，不在备份目录里留副本）。 */
internal fun exportInstanceZip(root: File, options: InstanceBackupOptions, output: java.io.OutputStream, report: (Float, String) -> Unit, cancelled: () -> Boolean) {
    report(-1f, tr(R.string.world_manager_006))
    val files = collectFiles(root, options, cancelled)
    if (files.isEmpty()) throw IOException(tr(R.string.world_manager_007))
    writeInstanceZip(root, options, files, files.sumOf { it.first.length() }, output, report, cancelled)
}

internal fun instanceExportFileName(root: File): String =
    backupInstanceTitle(root) + (backupCoreLabel(root)?.let { "@$it" } ?: "") + "-" + stamp() + ".zip"

private fun safeName(raw: String): String? {
    val name = raw.replace('\\', '/').trimStart('/')
    if (name.isEmpty() || name.split('/').any { it == ".." }) return null
    return name
}

/** 把备份解压到 [target]（目录会被创建）。不处理删除，调用方负责事先清理。 */
private fun extractInstanceBackup(zipFile: File, target: File, report: (Float, String) -> Unit, cancelled: () -> Boolean) {
    ZipFile(zipFile).use { zip ->
        val entries = zip.entries().asSequence().filter { !it.isDirectory && it.name != MANIFEST }.toList()
        val total = entries.sumOf { it.size.coerceAtLeast(0) }.coerceAtLeast(1)
        if ((target.parentFile ?: target).usableSpace < total + 50L * 1024 * 1024) throw IOException(tr(R.string.instance_backup_no_space))
        if (!target.isDirectory && !target.mkdirs()) throw IOException(tr(R.string.instance_backup_dir_failed))
        val canonicalTarget = target.canonicalFile
        var done = 0L
        var lastReport = 0L
        val buffer = ByteArray(128 * 1024)
        entries.forEachIndexed { index, entry ->
            if (cancelled()) throw CancellationException(tr(R.string.world_download_002))
            val name = safeName(entry.name) ?: return@forEachIndexed
            val out = File(target, name).canonicalFile
            if (!out.path.startsWith(canonicalTarget.path + File.separator)) return@forEachIndexed
            out.parentFile?.mkdirs()
            zip.getInputStream(entry).use { input ->
                FileOutputStream(out).use { output ->
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        done += n
                    }
                }
            }
            val now = System.currentTimeMillis()
            if (now - lastReport > 200 || index == entries.lastIndex) {
                lastReport = now
                report((done.toFloat() / total).coerceIn(0f, 1f), "${index + 1}/${entries.size} · ${out.name}")
            }
        }
    }
}

private fun readManifest(zipFile: File): JSONObject? = runCatching {
    ZipFile(zipFile).use { zip ->
        zip.getEntry(MANIFEST)?.let { JSONObject(zip.getInputStream(it).bufferedReader().readText()) }
    }
}.getOrNull()

/** 把外部的实例备份 ZIP 复制进指定目录（校验清单文件），返回保存后的文件。 */
internal fun importInstanceBackup(
    dir: File,
    originalName: String,
    open: () -> java.io.InputStream,
    size: Long,
    report: (Float, String) -> Unit,
    invalidMessage: String = tr(R.string.ib_import_invalid),
    validate: (File) -> Boolean = { readManifest(it) != null },
    cancelled: () -> Boolean
): File {
    if (!dir.isDirectory && !dir.mkdirs()) throw IOException(tr(R.string.instance_backup_dir_failed))
    if (size > 0 && dir.usableSpace < size + 50L * 1024 * 1024) throw IOException(tr(R.string.instance_backup_no_space))
    val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
    val clean = originalName.substringAfterLast('/').replace(Regex("[^\\p{L}\\p{N} ._-]"), "_").ifBlank { "imported.zip" }
    var base = if (INSTANCE_BACKUP_NAME.matches(clean)) clean else clean.removeSuffix(".zip").removeSuffix(".ZIP").take(60) + "-$stamp.zip"
    var out = File(dir, base)
    var n = 2
    while (out.exists()) { out = File(dir, base.removeSuffix(".zip") .let { "$it-$n.zip" }.also { n++ }) }
    val tmp = File(dir, out.name + ".part")
    try {
        var done = 0L
        var last = 0L
        open().use { input ->
            FileOutputStream(tmp).use { output ->
                val buffer = ByteArray(128 * 1024)
                while (true) {
                    if (cancelled()) throw CancellationException(tr(R.string.world_download_002))
                    val r = input.read(buffer)
                    if (r < 0) break
                    output.write(buffer, 0, r)
                    done += r
                    val now = System.currentTimeMillis()
                    if (now - last > 200) { last = now; report(if (size > 0) (done.toFloat() / size).coerceIn(0f, 1f) else -1f, formatBytes(done)) }
                }
            }
        }
        if (!validate(tmp)) throw IOException(invalidMessage)
        if (!tmp.renameTo(out)) throw IOException(tr(R.string.instance_backup_dir_failed))
    } catch (e: Exception) {
        runCatching { tmp.delete() }
        throw e
    }
    return out
}

/** 还原为一个全新的实例文件夹，返回新文件夹名（同时也是新实例 ID）。 */
internal fun restoreInstanceBackupAsNew(
    zipFile: File,
    serversDir: File,
    baseName: String,
    displayName: String,
    report: (Float, String) -> Unit,
    cancelled: () -> Boolean
): String {
    var folder = "$baseName-restore"
    var n = 2
    while (File(serversDir, folder).exists()) folder = "$baseName-restore$n".also { n++ }
    val target = File(serversDir, folder)
    try {
        extractInstanceBackup(zipFile, target, report, cancelled)
        val infoFile = File(target, "server-info.json")
        val info = runCatching { JSONObject(infoFile.readText()) }.getOrNull() ?: JSONObject()
        info.put("schemaVersion", maxOf(1, info.optInt("schemaVersion", 1)))
        info.put("instanceId", folder)
        info.put("displayName", displayName)
        infoFile.writeText(info.toString(2))
    } catch (e: Exception) {
        runCatching { target.deleteRecursively() }
        throw e
    }
    return folder
}

/** 覆盖还原：保留 backups 目录；备份里不含核心/日志时，相应的现有文件原样保留。 */
internal fun restoreInstanceBackupOverwrite(
    zipFile: File,
    root: File,
    report: (Float, String) -> Unit,
    cancelled: () -> Boolean
) {
    val manifest = readManifest(zipFile)
    val keepCore = manifest != null && !manifest.optBoolean("includeCore", true)
    val keepLogs = manifest != null && !manifest.optBoolean("includeLogs", false)
    report(-1f, tr(R.string.instance_backup_cleaning))
    for (top in root.listFiles().orEmpty()) {
        val name = top.name
        if (name == "backups") continue
        if (keepCore && isCorePath(name, top.isFile)) continue
        if (keepLogs && isLogPath(name, top.isFile)) continue
        if (!top.deleteRecursively()) throw IOException(tr(R.string.world_manager_013, name))
    }
    extractInstanceBackup(zipFile, root, report, cancelled)
}
