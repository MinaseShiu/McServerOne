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
    val externalRoot = Environment.getExternalStorageDirectory().canonicalFile
    val selectedRoot = if (AppStorage.isFileTree(treeUri)) {
        // MSO mode: the saved location is the shared-storage root itself.
        File(treeUri.path ?: throw IOException(tr(R.string.server_path_resolver_001))).canonicalFile
    } else {
        val documentId = try {
            DocumentsContract.getTreeDocumentId(treeUri)
        } catch (error: Exception) {
            throw IOException(tr(R.string.server_path_resolver_001), error)
        }
        val parts = documentId.split(":", limit = 2)
        if (parts.size != 2 || !parts[0].equals("primary", ignoreCase = true)) {
            throw IOException(tr(R.string.server_path_resolver_002))
        }
        File(externalRoot, parts[1]).canonicalFile
    }
    if (!selectedRoot.toPath().startsWith(externalRoot.toPath())) {
        throw IOException(tr(R.string.server_path_resolver_003))
    }
    val serverDirectory = File(selectedRoot, "${AppStorage.appDirName}/servers/$folderName").canonicalFile
    if (!serverDirectory.toPath().startsWith(selectedRoot.toPath())) {
        throw IOException(tr(R.string.server_path_resolver_004))
    }
    if (!serverDirectory.isDirectory) throw IOException(tr(R.string.server_path_resolver_005))
    return serverDirectory
}
