package com.mcserverone.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.Settings
import java.io.File
import java.io.IOException

internal fun hasAllFilesAccess(): Boolean =
    Build.VERSION.SDK_INT >= 30 && Environment.isExternalStorageManager()

internal fun allFilesAccessSettingsIntent(context: Context): Intent {
    return if (Build.VERSION.SDK_INT >= 30) {
        Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
            data = Uri.parse("package:${context.packageName}")
        }
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
    }
}

/**
 * Resolve a SAF tree selected on the primary shared-storage volume to its real filesystem path.
 * Android's all-files access permission is required because the JVM uses ordinary File APIs.
 * Secondary/removable volumes are rejected until their mount mapping is explicitly supported.
 */
internal fun resolvePrimarySharedTreePath(treeUri: Uri, appendSegments: List<String> = emptyList()): File {
    if (Build.VERSION.SDK_INT >= 30 && !Environment.isExternalStorageManager()) {
        throw IOException("尚未授予“所有文件访问权限”")
    }
    val documentId = try {
        DocumentsContract.getTreeDocumentId(treeUri)
    } catch (error: Exception) {
        throw IOException("无法解析所选外部文件夹", error)
    }
    if (!documentId.startsWith("primary:")) {
        throw IOException("目前仅支持手机主共享存储（内部存储）；SD 卡等其他存储卷暂不支持直接运行")
    }
    val relative = documentId.substringAfter("primary:")
    val root = Environment.getExternalStorageDirectory().canonicalFile
    var target = if (relative.isBlank()) root else File(root, relative).canonicalFile
    if (!target.toPath().startsWith(root.toPath())) {
        throw IOException("所选目录超出共享存储范围")
    }
    for (segment in appendSegments) {
        if (segment.isBlank() || segment == "." || segment == ".." ||
            segment.contains("/") || segment.contains("\\")) {
            throw IOException("实例目录包含不安全的路径")
        }
        target = File(target, segment).canonicalFile
        if (!target.toPath().startsWith(root.toPath())) {
            throw IOException("实例目录超出共享存储范围")
        }
    }
    if (!target.exists() || !target.isDirectory) {
        throw IOException("外部服务器目录不存在：${target.absolutePath}")
    }
    return target
}

internal fun resolveInstanceServerDirectory(
    context: Context,
    instanceId: String,
    defaultStorageTree: Uri,
    preferences: android.content.SharedPreferences
): File {
    val customUri = preferences.getString("instance_workspace_uri_$instanceId", null)?.let(Uri::parse)
    if (customUri != null) {
        return resolvePrimarySharedTreePath(customUri)
    }
    val folderName = preferences.getString("instance_folder_$instanceId", instanceId) ?: instanceId
    return resolvePrimarySharedTreePath(
        defaultStorageTree,
        listOf("MC Server One", "servers", folderName)
    )
}
