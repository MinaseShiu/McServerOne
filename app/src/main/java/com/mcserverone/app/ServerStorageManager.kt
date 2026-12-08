package com.mcserverone.app

import android.content.Context
import androidx.documentfile.provider.DocumentFile
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest

/**
 * App-private working directory for one server instance.
 *
 * SAF remains the user's portable import/export/backup location. Import never deletes or renames
 * anything in the SAF source tree.
 */
internal fun internalServerDirectory(context: Context, instanceId: String): File {
    validateInstanceId(instanceId)
    return File(File(context.filesDir, "servers"), instanceId)
}

private fun validateInstanceId(instanceId: String) {
    if (!instanceId.matches(Regex("[A-Za-z0-9._-]{1,80}")) ||
        instanceId == "." || instanceId == ".."
    ) {
        throw IOException("实例编号包含不安全字符")
    }
}

/**
 * Copies a complete SAF instance into app-private storage.
 *
 * The copy is staged in a sibling directory. Each file is hashed while copying and hashed again
 * after writing. The final directory only appears after the complete tree has been verified.
 * Existing internal data is never overwritten.
 */
@Throws(IOException::class)
internal fun importSafInstanceToInternal(
    context: Context,
    source: DocumentFile,
    instanceId: String
): File {
    validateInstanceId(instanceId)
    if (!source.isDirectory || !source.canRead()) {
        throw IOException("无法读取原实例文件夹")
    }

    val serversRoot = File(context.filesDir, "servers")
    if (!serversRoot.exists() && !serversRoot.mkdirs()) {
        throw IOException("无法创建应用内部服务器目录")
    }
    val canonicalRoot = serversRoot.canonicalFile
    val destination = internalServerDirectory(context, instanceId)
    if (!destination.canonicalFile.toPath().startsWith(canonicalRoot.toPath())) {
        throw IOException("实例目录超出应用内部存储范围")
    }
    if (destination.exists()) {
        throw IOException("应用内部已存在该实例数据；为防止覆盖，已取消导入")
    }

    val staging = File(serversRoot, ".$instanceId.importing")
    if (staging.exists() && !staging.deleteRecursively()) {
        throw IOException("无法清理上次未完成的导入临时目录")
    }
    if (!staging.mkdirs()) throw IOException("无法创建实例导入临时目录")

    try {
        copyDirectory(context, source, staging)
        if (!staging.renameTo(destination)) {
            throw IOException("数据已复制并校验，但无法切换为正式内部实例目录")
        }
        return destination
    } catch (error: Exception) {
        staging.deleteRecursively()
        if (error is IOException) throw error
        throw IOException("导入实例失败：${error.message ?: "未知存储错误"}", error)
    }
}

private fun copyDirectory(context: Context, source: DocumentFile, destination: File) {
    val children = source.listFiles()
    val seenNames = HashSet<String>()
    for (child in children) {
        val name = child.name ?: throw IOException("发现没有文件名的项目，已停止导入")
        if (name.isBlank() || name == "." || name == ".." ||
            name.contains("/") || name.contains("\\\\") ||
            name.any { it.code < 32 }
        ) {
            throw IOException("原实例中包含不安全的文件名：$name")
        }
        if (!seenNames.add(name)) throw IOException("原实例中存在重名项目：$name")

        val output = File(destination, name)
        if (!output.canonicalFile.toPath().startsWith(destination.canonicalFile.toPath())) {
            throw IOException("文件路径超出实例目录：$name")
        }
        when {
            child.isDirectory -> {
                if (!output.mkdir()) throw IOException("无法创建目录：$name")
                copyDirectory(context, child, output)
            }
            child.isFile -> copyFile(context, child, output)
            else -> throw IOException("不支持导入的存储项目：$name")
        }
    }
}

private fun copyFile(context: Context, source: DocumentFile, destination: File) {
    val sourceDigest = MessageDigest.getInstance("SHA-256")
    var copiedBytes = 0L
    val input = context.contentResolver.openInputStream(source.uri)
        ?: throw IOException("无法读取文件：${source.name}")
    try {
        input.use { stream ->
            FileOutputStream(destination).use { output ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val count = stream.read(buffer)
                    if (count < 0) break
                    if (count == 0) continue
                    output.write(buffer, 0, count)
                    sourceDigest.update(buffer, 0, count)
                    copiedBytes += count
                }
                output.fd.sync()
            }
        }
    } catch (error: Exception) {
        destination.delete()
        throw error
    }

    if (destination.length() != copiedBytes) {
        destination.delete()
        throw IOException("文件大小校验失败：${source.name}")
    }

    val destinationDigest = MessageDigest.getInstance("SHA-256")
    FileInputStream(destination).use { stream ->
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val count = stream.read(buffer)
            if (count < 0) break
            if (count == 0) continue
            destinationDigest.update(buffer, 0, count)
        }
    }
    if (!sourceDigest.digest().contentEquals(destinationDigest.digest())) {
        destination.delete()
        throw IOException("SHA-256 校验失败：${source.name}")
    }
}
