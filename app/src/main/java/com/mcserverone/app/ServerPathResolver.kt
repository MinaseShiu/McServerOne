package com.mcserverone.app

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import java.io.File
import java.io.IOException

internal const val SERVER_APP_DIRECTORY_NAME = "MCServerOne"
private const val LEGACY_SERVER_APP_DIRECTORY_NAME = "MC Server One"

/**
 * Finds the current app data directory and migrates the legacy spaced name when possible.
 * If a storage provider refuses the rename, keep reading the existing directory rather than
 * making the user's server instances appear to be missing.
 */
internal fun findServerAppDirectory(root: DocumentFile?): DocumentFile? {
    root ?: return null
    root.findFile(SERVER_APP_DIRECTORY_NAME)?.let { return it }
    val legacy = root.findFile(LEGACY_SERVER_APP_DIRECTORY_NAME) ?: return null
    return if (legacy.renameTo(SERVER_APP_DIRECTORY_NAME)) {
        root.findFile(SERVER_APP_DIRECTORY_NAME) ?: legacy
    } else {
        legacy
    }
}

internal fun resolveServerDirectory(
    context: Context,
    treeUri: Uri,
    folderName: String
): File {
    val documentId = try {
        DocumentsContract.getTreeDocumentId(treeUri)
    } catch (error: Exception) {
        throw IOException(tr(R.string.server_path_resolver_001), error)
    }
    val parts = documentId.split(":", limit = 2)
    if (parts.size != 2 || !parts[0].equals("primary", ignoreCase = true)) {
        throw IOException(tr(R.string.server_path_resolver_002))
    }
    val externalRoot = Environment.getExternalStorageDirectory().canonicalFile
    val selectedRoot = File(externalRoot, parts[1]).canonicalFile
    if (!selectedRoot.toPath().startsWith(externalRoot.toPath())) {
        throw IOException(tr(R.string.server_path_resolver_003))
    }
    val appDirectoryName = findServerAppDirectory(DocumentFile.fromTreeUri(context, treeUri))?.name
        ?: SERVER_APP_DIRECTORY_NAME
    val serverDirectory = File(selectedRoot, "$appDirectoryName/servers/$folderName").canonicalFile
    if (!serverDirectory.toPath().startsWith(selectedRoot.toPath())) {
        throw IOException(tr(R.string.server_path_resolver_004))
    }
    if (!serverDirectory.isDirectory) throw IOException(tr(R.string.server_path_resolver_005))
    return serverDirectory
}
