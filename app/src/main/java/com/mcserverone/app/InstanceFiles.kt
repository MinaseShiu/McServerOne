package com.mcserverone.app

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.SideEffect
import kotlin.math.roundToInt
import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.os.SystemClock
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.material3.DropdownMenu
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import com.mcserverone.app.ui.BottomSelectionSheet
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.io.File
import java.util.concurrent.TimeUnit
import java.net.HttpURLConnection
import java.net.URL

@Throws(IOException::class)
internal fun createServerSkeleton(context: Context, treeUri: Uri, instanceId: String, displayName: String, folderName: String = instanceId) {
    val root = AppStorage.docRoot(context, treeUri) ?: throw IOException(tr(R.string.main_activity_044))
    val appFolder = getOrCreateDirectory(root, AppStorage.appDirName).also { AppStorage.ensureNoMedia() }
    val serversFolder = getOrCreateDirectory(appFolder, "servers")
    val serverFolder = getOrCreateDirectory(serversFolder, folderName)
    listOf("plugins", "mods", "logs", "world", "config").forEach { getOrCreateDirectory(serverFolder, it) }
    writeTextFile(context, serverFolder, "eula.txt",
        tr(R.string.main_activity_431))
    writeTextFile(context, serverFolder, "server.properties",
        "motd=MC Server One\nserver-port=25565\nmax-players=20\nonline-mode=true\n")
    writeInstanceDisplayName(context, serverFolder, instanceId, displayName)
}

/** Reads server-info.json of the given server folders (IO thread work; missing/broken files give empty metadata). */
internal suspend fun readFolderMetas(context: Context, treeUri: Uri, folders: Collection<String>): Map<String, FolderMeta> =
    withContext(Dispatchers.IO) {
        val servers = AppStorage.docRoot(context, treeUri)?.findFile(AppStorage.appDirName)?.findFile("servers")
            ?: return@withContext emptyMap()
        folders.associateWith { name ->
            runCatching {
                val file = servers.findFile(name)?.findFile("server-info.json") ?: return@runCatching FolderMeta(null, null)
                context.contentResolver.openInputStream(file.uri)?.bufferedReader(Charsets.UTF_8)?.use {
                    val json = JSONObject(it.readText())
                    FolderMeta(
                        json.optString("instanceId").trim().takeIf(String::isNotEmpty),
                        json.optString("displayName").trim().takeIf(String::isNotEmpty)
                    )
                } ?: FolderMeta(null, null)
            }.getOrDefault(FolderMeta(null, null))
        }
    }

internal fun readInstanceDisplayName(context: Context, serverFolder: DocumentFile): String? {
    val file = serverFolder.findFile("server-info.json") ?: return null
    return runCatching {
        context.contentResolver.openInputStream(file.uri)?.bufferedReader(Charsets.UTF_8)?.use {
            JSONObject(it.readText()).optString("displayName").trim().takeIf(String::isNotEmpty)
        }
    }.getOrNull()
}

@Throws(IOException::class)
internal fun writeInstanceDisplayName(context: Context, serverFolder: DocumentFile, instanceId: String, displayName: String) {
    val metadata = serverFolder.findFile("server-info.json")?.let { file ->
        runCatching {
            context.contentResolver.openInputStream(file.uri)?.bufferedReader(Charsets.UTF_8)?.use {
                JSONObject(it.readText())
            }
        }.getOrNull()
    } ?: JSONObject()
    metadata.put("schemaVersion", maxOf(1, metadata.optInt("schemaVersion", 1)))
    metadata.put("instanceId", instanceId)
    metadata.put("displayName", displayName)
    writeServerInfo(context, serverFolder, metadata.toString(2))
}

/**
 * Forge cannot boot from a folder with non-ASCII characters on its own; since its libraries are started from a shared
 * ASCII folder (SharedLibraries.kt) any name is allowed. Set to true to bring the old "Forge names must be ASCII" rule back.
 */
internal const val FORGE_REQUIRES_ASCII = false

internal fun isAsciiName(value: String): Boolean = value.all { it.code in 32..126 }

/** Folder name for a display name, or null when it is unusable for this core (Forge needs ASCII). */
internal fun instanceFolderFor(display: String, core: String?): String? {
    val folder = display.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").trim().trim('.').take(64).trim().trim('.')
    if (folder.isEmpty()) return null
    if (FORGE_REQUIRES_ASCII && core.equals("Forge", true) && !isAsciiName(folder)) return null
    return folder
}

internal fun uniqueInstanceName(base: String, taken: Collection<String>): String {
    if (taken.none { it.equals(base, true) }) return base
    var n = 2
    while (taken.any { it.equals("$base $n", true) }) n++
    return "$base $n"
}

/** Renames the instance's folder to match its display name and records both. Runs on the IO dispatcher. */
@Throws(IOException::class)
internal fun applyInstanceName(
    context: Context, tree: Uri, preferences: android.content.SharedPreferences, id: String, display: String,
    coreOverride: String? = null
) {
    val core = coreOverride ?: preferences.getString("mc_core_$id", null)
    val folder = instanceFolderFor(display, core) ?: throw IOException(tr(R.string.forge_name_ascii_only))
    val oldFolder = preferences.getString("instance_folder_$id", id) ?: id
    if (folder != oldFolder) renameServerInstance(context, tree, id, oldFolder, folder)
    val root = AppStorage.docRoot(context, tree) ?: throw IOException(tr(R.string.main_activity_044))
    val serverFolder = root.findFile(AppStorage.appDirName)?.findFile("servers")?.findFile(folder)
        ?: throw IOException(tr(R.string.main_activity_312, folder))
    writeInstanceDisplayName(context, serverFolder, id, display)
    preferences.edit().putString("instance_name_$id", display).putString("instance_folder_$id", folder)
        .remove("instance_autoname_$id").apply()
}

/** Undoes [applyInstanceName]: the previous display name and folder (and the "named automatically" mark) come back. */
internal fun restoreInstanceName(
    context: Context, tree: Uri, preferences: android.content.SharedPreferences, id: String,
    name: String, folder: String, wasAuto: Boolean
) {
    val current = preferences.getString("instance_folder_$id", id) ?: id
    if (current != folder) renameServerInstance(context, tree, id, current, folder)
    val root = AppStorage.docRoot(context, tree)
    root?.findFile(AppStorage.appDirName)?.findFile("servers")?.findFile(folder)?.let { writeInstanceDisplayName(context, it, id, name) }
    val edit = preferences.edit().putString("instance_name_$id", name).putString("instance_folder_$id", folder)
    if (wasAuto) edit.putBoolean("instance_autoname_$id", true)
    edit.apply()
}

internal fun renameServerInstance(context: Context, treeUri: Uri, instanceId: String, oldFolderName: String, newFolderName: String) {
    val root = AppStorage.docRoot(context, treeUri) ?: throw IOException(tr(R.string.main_activity_044))
    val appFolder = root.findFile(AppStorage.appDirName) ?: throw IOException(tr(R.string.main_activity_432))
    val serversFolder = appFolder.findFile("servers") ?: throw IOException(tr(R.string.main_activity_433))
    if (oldFolderName == newFolderName) return
    val oldFolder = serversFolder.findFile(oldFolderName)
    if (oldFolder == null) {
        if (serversFolder.findFile(newFolderName) != null) return
        throw IOException(tr(R.string.main_activity_434) + oldFolderName)
    }
    if (serversFolder.findFile(newFolderName) != null) throw IOException(tr(R.string.main_activity_435) + newFolderName)
    if (!oldFolder.renameTo(newFolderName)) throw IOException(tr(R.string.main_activity_436))
}

internal fun deleteServerInstance(context: Context, treeUri: Uri, instanceId: String) {
    val root = AppStorage.docRoot(context, treeUri) ?: throw IOException(tr(R.string.main_activity_044))
    val appFolder = root.findFile(AppStorage.appDirName) ?: return
    val serversFolder = appFolder.findFile("servers") ?: return
    val preferences = context.getSharedPreferences("download_settings", Context.MODE_PRIVATE)
    val folderName = preferences.getString("instance_folder_$instanceId", instanceId) ?: instanceId
    val instanceFolder = serversFolder.findFile(folderName) ?: return
    if (!instanceFolder.delete()) throw IOException(tr(R.string.main_activity_437))
}

@Throws(IOException::class)
internal fun writeServerInfo(context: Context, parent: DocumentFile, content: String) {
    val existing = parent.findFile("server-info.json")
    val target = existing ?: AppStorage.createFileIn(parent, "application/json", "server-info.json")
        ?: throw IOException(tr(R.string.main_activity_438))
    try {
        context.contentResolver.openOutputStream(target.uri, "wt")?.use { output ->
            output.write(content.toByteArray(Charsets.UTF_8))
            output.flush()
        } ?: throw IOException(tr(R.string.main_activity_439))
    } catch (error: Exception) {
        throw IOException(tr(R.string.server_downloaded_but_meta_failed, error.message ?: tr(R.string.common_storage_error)), error)
    }
}

internal fun getOrCreateDirectory(parent: DocumentFile, name: String): DocumentFile {
    val existing = parent.findFile(name)
    if (existing != null && existing.isDirectory) return existing
    return parent.createDirectory(name) ?: throw IOException(tr(R.string.main_activity_440, name))
}

@Throws(IOException::class)
internal fun writeTextFile(context: Context, parent: DocumentFile, name: String, content: String) {
    // Some SAF providers append ".txt" to text/plain files. Detect both forms.
    val existing = parent.listFiles().firstOrNull {
        it.isFile && (it.name.equals(name, ignoreCase = true) ||
            it.name.equals("$name.txt", ignoreCase = true))
    }
    if (existing != null) return
    // application/octet-stream prevents providers from silently appending ".txt".
    val file = AppStorage.createFileIn(parent, "application/octet-stream", name)
        ?: throw IOException(tr(R.string.main_activity_441, name))
    context.contentResolver.openOutputStream(file.uri, "wt")?.use {
        it.write(content.toByteArray(Charsets.UTF_8))
    } ?: throw IOException(tr(R.string.main_activity_442, name))
}
