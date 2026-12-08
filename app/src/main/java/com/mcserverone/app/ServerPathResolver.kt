package com.mcserverone.app

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import java.io.File
import java.io.IOException

internal fun resolveServerDirectory(
    context: Context,
    treeUri: Uri,
    folderName: String
): File {
    val documentId = try {
        DocumentsContract.getTreeDocumentId(treeUri)
    } catch (error: Exception) {
        throw IOException("无法识别所选存储目录", error)
    }
    val parts = documentId.split(":", limit = 2)
    if (parts.size != 2 || !parts[0].equals("primary", ignoreCase = true)) {
        throw IOException("目前仅支持手机内部共享存储，请选择内部存储中的文件夹")
    }
    val externalRoot = Environment.getExternalStorageDirectory().canonicalFile
    val selectedRoot = File(externalRoot, parts[1]).canonicalFile
    if (!selectedRoot.toPath().startsWith(externalRoot.toPath())) {
        throw IOException("所选目录超出手机共享存储范围")
    }
    val serverDirectory = File(selectedRoot, "MC Server One/servers/$folderName").canonicalFile
    if (!serverDirectory.toPath().startsWith(selectedRoot.toPath())) {
        throw IOException("服务器目录路径无效")
    }
    if (!serverDirectory.isDirectory) throw IOException("服务器实例目录不存在")
    return serverDirectory
}
