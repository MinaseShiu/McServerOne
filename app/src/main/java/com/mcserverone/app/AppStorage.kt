package com.mcserverone.app

import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.core.content.ContextCompat
import androidx.documentfile.provider.DocumentFile
import java.io.File

/**
 * Where the app keeps its data. New installs use a plain folder, /storage/emulated/0/MSO, reached through
 * file:// "tree" URIs (DocumentFile.fromFile), so no folder picker is needed. Installs that already picked a
 * folder with the system picker keep working unchanged under their old "MC Server One" directory.
 */
internal object AppStorage {
    const val MSO_DIR = "MSO"
    const val LEGACY_DIR = "MC Server One"

    @Volatile
    var appDirName: String = LEGACY_DIR
        private set

    fun externalRoot(): File = Environment.getExternalStorageDirectory()

    fun fileTreeUri(): Uri = Uri.fromFile(externalRoot())

    fun isFileTree(uri: Uri?): Boolean = uri?.scheme == "file"

    /** Chooses the app directory name that matches the saved storage location. Call before any storage access. */
    fun init(context: Context) {
        val saved = context.getSharedPreferences("download_settings", Context.MODE_PRIVATE).getString("selected_tree_uri", null)
        apply(saved?.let { Uri.parse(it) })
    }

    fun apply(tree: Uri?) {
        appDirName = if (isFileTree(tree)) MSO_DIR else LEGACY_DIR
    }

    fun hasStoragePermission(context: Context): Boolean = listOf(
        android.Manifest.permission.READ_EXTERNAL_STORAGE,
        android.Manifest.permission.WRITE_EXTERNAL_STORAGE
    ).all { ContextCompat.checkSelfPermission(context, it) == android.content.pm.PackageManager.PERMISSION_GRANTED }

    /** True when this process can really create files in the shared storage root (permission alone is not proof). */
    fun canWriteRoot(): Boolean = runCatching {
        val probe = File(externalRoot(), ".mso_write_probe")
        val ok = probe.exists() || probe.createNewFile()
        probe.delete()
        ok
    }.getOrDefault(false)

    /** Root document for a saved storage location: a real folder for file:// URIs, a SAF tree otherwise. */
    fun docRoot(context: Context, uri: Uri): DocumentFile? =
        if (isFileTree(uri)) uri.path?.let { DocumentFile.fromFile(File(it)) } else DocumentFile.fromTreeUri(context, uri)

    /** Keeps media scanners out of the app folder. Only needed (and only done) for the MSO directory. */
    fun ensureNoMedia() {
        if (appDirName != MSO_DIR) return
        runCatching {
            val dir = File(externalRoot(), MSO_DIR).apply { mkdirs() }
            File(dir, ".nomedia").let { if (!it.exists()) it.createNewFile() }
        }
    }

    /**
     * DocumentFile.createFile for plain folders appends an extension derived from the MIME type
     * ("server-info.json" would become "server-info.json.json"), so create the file directly.
     */
    fun createFileIn(parent: DocumentFile, mimeType: String, name: String): DocumentFile? {
        if (parent.uri.scheme != "file") return parent.createFile(mimeType, name)
        return runCatching {
            val dir = parent.uri.path?.let { File(it) } ?: return null
            val file = File(dir, name)
            if (!file.exists() && !file.createNewFile()) return null
            DocumentFile.fromFile(file)
        }.getOrNull()
    }
}
