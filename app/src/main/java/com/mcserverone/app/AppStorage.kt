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

    private const val DIR_PREF = "storage_app_dir"

    /** The folder a file:// location was opened at (the storage root by default, or any folder picked in settings). */
    @Volatile
    private var fileRoot: File? = null

    /**
     * [dirName] is the app directory inside a file:// location. It is remembered, so later launches (which call
     * this without it) keep using the same folder: MSO by default, but also "MC Server One" when that is what
     * the user already has there.
     */
    fun apply(tree: Uri?, dirName: String? = null) {
        val prefs = McApp.appContext?.getSharedPreferences("download_settings", Context.MODE_PRIVATE)
        if (dirName != null) prefs?.edit()?.putString(DIR_PREF, dirName)?.apply()
        fileRoot = if (isFileTree(tree)) tree?.path?.let { File(it) } else null
        appDirName = if (isFileTree(tree)) (dirName ?: prefs?.getString(DIR_PREF, null) ?: MSO_DIR) else LEGACY_DIR
    }

    /**
     * A folder picked with the system picker on the phone's own storage is turned into a plain file:// location,
     * so the same layout is found again however it was chosen:
     * - picking an app folder itself (MSO or MC Server One) means "the folder that contains it";
     * - picking any other folder keeps its existing MSO / MC Server One folder, or gets a new MSO folder.
     * Returns null (keep the picked SAF tree as is) for SD cards, or when storage access was not granted.
     */
    fun resolvePicked(context: Context, uri: Uri): Pair<Uri, String>? {
        if (isFileTree(uri) || !hasStoragePermission(context)) return null
        val id = runCatching { android.provider.DocumentsContract.getTreeDocumentId(uri) }.getOrNull() ?: return null
        val parts = id.split(":", limit = 2)
        if (parts.size != 2 || !parts[0].equals("primary", ignoreCase = true)) return null
        val root = externalRoot().canonicalFile
        val picked = File(root, parts[1]).canonicalFile
        if (!picked.toPath().startsWith(root.toPath()) || !picked.isDirectory) return null
        val isAppDir = picked != root && (picked.name.equals(MSO_DIR, true) || picked.name == LEGACY_DIR)
        val base = if (isAppDir) picked.parentFile ?: return null else picked
        val dirName = when {
            isAppDir -> picked.name
            File(base, MSO_DIR).isDirectory -> MSO_DIR
            File(base, LEGACY_DIR).isDirectory -> LEGACY_DIR
            else -> MSO_DIR
        }
        if (!base.canWrite()) return null
        return Uri.fromFile(base) to dirName
    }

    /**
     * file:// URIs cannot be handed to other apps (Android refuses with "exposed beyond app"). The same folder is
     * addressed to file managers as a document URI of the system storage provider instead.
     */
    fun shareableUri(uri: Uri): Uri {
        if (uri.scheme != "file") return uri
        val rel = runCatching {
            File(uri.path ?: return uri).canonicalFile.relativeTo(externalRoot().canonicalFile).path
        }.getOrNull() ?: return uri
        if (rel.startsWith("..")) return uri
        return android.provider.DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:$rel")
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
            val dir = File(fileRoot ?: externalRoot(), MSO_DIR).apply { mkdirs() }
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
