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

internal data class ServerDownload(
    val url: String,
    val fileName: String,
    val versionLabel: String,
    val checksum: String = "",
    val checksumAlgorithm: String = ""
)

internal data class PaperBuild(
    val id: Int,
    val channel: String,
    val url: String,
    val fileName: String,
    val sha256: String
)

internal const val DEFAULT_XMS_MB = 1024
internal const val DEFAULT_XMX_MB = 2048

/** Stored values may be legacy "1G"/"512M" strings; the UI always shows plain megabytes. */
internal fun memoryMbDigits(stored: String?, defaultMb: Int): String = (stored?.let { parseMemoryMb(it) } ?: defaultMb).toString()
internal fun memoryArgMb(stored: String?, defaultMb: Int): String = memoryMbDigits(stored, defaultMb) + "M"

internal data class InstallProgress(val progress: Float, val message: String, val version: String? = null)

internal suspend fun downloadSelectedServer(
    context: Context,
    treeUri: Uri,
    instanceId: String,
    selectedCore: String,
    version: String,
    buildId: Int,
    loaderVersion: String,
    requestedSource: String,
    customTemplate: String,
    onProgress: suspend (Float, String) -> Unit
): String {
    // "Auto" ranks the sources by the real speed of this very file; the others are kept as fallbacks if the first one fails.
    val sources: List<String> = if (requestedSource == "auto") {
        onProgress(0f, tr(R.string.main_activity_399))
        val ranked = withContext(Dispatchers.IO) { ServerCoreCatalog.rankSources(selectedCore, version, loaderVersion) }
        onProgress(0f, tr(R.string.main_activity_400, ranked.first().label))
        ranked.map { it.source }
    } else listOf(requestedSource)
    var source = sources.first()
    val infoFor: (String) -> ServerDownload = { source ->
        when (selectedCore) {
            "Vanilla" -> getVanillaDownload(version, source, customTemplate)
            "Paper" -> getPaperDownload(version, buildId, source, customTemplate)
            "Fabric" -> {
                val artifact = ServerCoreCatalog.serverArtifact(selectedCore, version, loaderVersion)
                ServerDownload(
                    if (source == "custom") applyCustomTemplate(customTemplate, artifact.fileName, version, loaderVersion) else artifact.url, artifact.fileName,
                    "$selectedCore $version loader ${artifact.loaderVersion}"
                )
            }
            "Quilt" -> {
                val artifact = ServerCoreCatalog.installerArtifact(selectedCore, loaderVersion, "official")
                val custom = source == "custom"
                ServerDownload(
                    if (custom) applyCustomTemplate(customTemplate, artifact.fileName, version, loaderVersion) else artifact.url, artifact.fileName,
                    "Quilt $version loader $loaderVersion · Installer " + artifact.fileName.removePrefix("quilt-installer-").removeSuffix(".jar"),
                    if (custom) "" else artifact.checksum, if (custom) "" else artifact.checksumAlgorithm
                )
            }
            "Arclight" -> {
                val artifact = ServerCoreCatalog.serverArtifact(selectedCore, version, loaderVersion)
                ServerDownload(
                    if (source == "custom") applyCustomTemplate(customTemplate, artifact.fileName, version, loaderVersion) else artifact.url,
                    artifact.fileName, tr(R.string.main_activity_401, version, loaderVersion)
                )
            }
            "CatServer" -> {
                val artifact = ServerCoreCatalog.catServerArtifact(version)
                ServerDownload(
                    if (source == "custom") applyCustomTemplate(customTemplate, artifact.fileName, version, "") else artifact.url,
                    artifact.fileName, "CatServer Minecraft $version"
                )
            }
            "Forge", "NeoForge" -> {
                val artifact = ServerCoreCatalog.installerArtifact(selectedCore, loaderVersion, source)
                val url = if (source == "custom") applyCustomTemplate(customTemplate, artifact.fileName, version, loaderVersion) else artifact.url
                ServerDownload(url, artifact.fileName, tr(R.string.main_activity_402, selectedCore, version, loaderVersion))
            }
            else -> throw IOException(tr(R.string.main_activity_403, selectedCore))
        }
    }
    var info = withContext(Dispatchers.IO) { infoFor(source) }
    val sourceTag = when (source) { "bmclapi" -> tr(R.string.main_activity_404); "custom" -> tr(R.string.main_activity_405); "official" -> tr(R.string.main_activity_406); else -> "" }
    onProgress(0f, tr(R.string.main_activity_407) + info.versionLabel + tr(R.string.main_activity_408) + sourceTag + "……")
    val root = AppStorage.docRoot(context, treeUri) ?: throw IOException(tr(R.string.main_activity_044))
    val appFolder = getOrCreateDirectory(root, AppStorage.appDirName).also { AppStorage.ensureNoMedia() }
    val serversFolder = getOrCreateDirectory(appFolder, "servers")
    val preferences = context.getSharedPreferences("download_settings", Context.MODE_PRIVATE)
    val folderName = preferences.getString("instance_folder_$instanceId", instanceId) ?: instanceId
    val serverFolder = getOrCreateDirectory(serversFolder, folderName)
    // Remove files left by a force-stopped install before deciding whether a core exists.
    withContext(Dispatchers.IO) { recoverInterruptedCoreInstall(context, treeUri, instanceId, folderName) }
    val existingJars = serverFolder.listFiles().filter {
        it.isFile && it.name?.endsWith(".jar", ignoreCase = true) == true &&
            it.name?.contains("installer", ignoreCase = true) != true
    }
    if (existingJars.isNotEmpty()) {
        throw IOException(tr(R.string.main_activity_409))
    }
    val backups = mutableListOf<Pair<String, String>>()
    // Core replacement is disabled: each instance keeps one core type.
    // Persist a recovery marker before any network write or installer execution. Android may kill
    // the process without running finally blocks; the next app start will roll this install back.
    writeCoreInstallMarker(context, serverFolder, selectedCore, version, info.fileName, backups)
    var launchTarget: String? = null
    val installStartedAt = System.currentTimeMillis()
    try {
        var downloadError: Exception? = null
        for ((index, candidate) in sources.withIndex()) {
            try {
                if (index > 0) info = withContext(Dispatchers.IO) { infoFor(candidate) }
                source = candidate
                downloadFileToDocument(context, serverFolder, info, onProgress) { instanceId in InstallerProcesses.cancelled }
                downloadError = null
                break
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (error: Exception) {
                downloadError = error
                if (index == sources.lastIndex) break
                // A failed attempt removes its own partial file; carry on with the next source.
                onProgress(0f, tr(R.string.download_source_fallback, DownloadSources.shortLabel(if (candidate == "bmclapi") DownloadSources.MIRROR else DownloadSources.OFFICIAL), error.message ?: error.javaClass.simpleName))
            }
        }
        downloadError?.let { throw it }
        if (selectedCore == "Quilt") {
            onProgress(-1f, tr(R.string.main_activity_410))
            launchTarget = withContext(Dispatchers.IO) {
                InstallerProcesses.owner.set(instanceId)
                try {
                    val directory = resolveServerDirectory(context, treeUri, folderName)
                    runQuiltInstaller(context, directory, info.fileName, version, loaderVersion) { line ->
                        if (line.isNotBlank()) kotlinx.coroutines.runBlocking { onProgress(-1f, tr(R.string.main_activity_411, (System.currentTimeMillis() - installStartedAt) / 1000) + line.take(120)) }
                    }
                } finally {
                    InstallerProcesses.owner.remove()
                    removeInstallerFiles(context, treeUri, folderName, serverFolder, info.fileName)
                }
            }
        } else if (selectedCore == "Forge" || selectedCore == "NeoForge") {
            onProgress(-1f, tr(R.string.main_activity_412, selectedCore))
            launchTarget = withContext(Dispatchers.IO) {
                InstallerProcesses.owner.set(instanceId)
                try {
                    val directory = resolveServerDirectory(context, treeUri, folderName)
                    runLoaderInstaller(context, directory, info.fileName, recommendedJavaMajor(version)) { line ->
                        if (line.isNotBlank()) kotlinx.coroutines.runBlocking { onProgress(-1f, tr(R.string.main_activity_413, (System.currentTimeMillis() - installStartedAt) / 1000) + line.take(120)) }
                    }
                } finally {
                    InstallerProcesses.owner.remove()
                    removeInstallerFiles(context, treeUri, folderName, serverFolder, info.fileName)
                }
            }
        }
        val visibleNames = withContext(Dispatchers.IO) { serverFolder.listFiles().mapNotNull { it.name } }
        val target0 = launchTarget
        if (target0 != null) {
            val rootEntry = if (target0.startsWith("@")) target0.removePrefix("@").substringBefore('/') else target0
            if (rootEntry !in visibleNames) {
                throw IOException(tr(R.string.main_activity_414, rootEntry) + visibleNames.joinToString().take(400))
            }
        }
        writeCoreInstallMarker(
            context, serverFolder, selectedCore, version, info.fileName, backups,
            artifactsReady = true, launchTarget = launchTarget ?: info.fileName
        )
        val metadata = JSONObject().apply {
            put("schemaVersion", 1)
            put("instanceId", instanceId)
            put("displayName", preferences.getString("instance_name_$instanceId", instanceId) ?: instanceId)
            put("core", selectedCore)
            put("minecraftVersion", version)
            if (selectedCore == "Paper") put("build", buildId)
            if (selectedCore !in listOf("Vanilla", "Paper", "CatServer")) put("loaderVersion", loaderVersion)
            val target = launchTarget
            if (target != null) put("launchTarget", target)
            put("jarFile", target ?: info.fileName)
            put("downloadedAt", System.currentTimeMillis())
            put("source", source)
            put("checksumAlgorithm", info.checksumAlgorithm)
            put("checksum", info.checksum)
        }
        writeServerInfo(context, serverFolder, metadata.toString(2))
        serverFolder.findFile(CORE_INSTALL_MARKER)?.delete()
    } catch (error: Exception) {
        // Roll back immediately on ordinary errors; the same routine also handles force-stop recovery.
        recoverInterruptedCoreInstall(context, treeUri, instanceId, folderName)
        throw error
    }
    return (launchTarget ?: info.fileName) + tr(R.string.main_activity_302) + info.versionLabel + tr(R.string.main_activity_415)
}

/** The installer is only needed once; delete it (and its side logs) so it is never mistaken for the server core. */
internal fun removeInstallerFiles(context: Context, treeUri: Uri, folderName: String, serverFolder: DocumentFile, installerName: String) {
    try {
        val directory = resolveServerDirectory(context, treeUri, folderName)
        File(directory, installerName).delete()
        File(directory, "$installerName.log").delete()
    } catch (_: Exception) { }
    // Fall back to the storage provider if the direct delete did not work.
    serverFolder.findFile(installerName)?.delete()
    serverFolder.findFile("$installerName.log")?.delete()
}

/**
 * Runs once when the saved storage location becomes available at app startup.
 * It deliberately scans all instance directories, not just IDs currently cached in preferences.
 */
internal fun cleanupOrphanCoreInstallersOnStartup(context: Context, treeUri: Uri) {
    val root = AppStorage.docRoot(context, treeUri) ?: return
    val serversFolder = root.findFile(AppStorage.appDirName)?.findFile("servers") ?: return
    val preferences = context.getSharedPreferences("download_settings", Context.MODE_PRIVATE)
    val knownIds = preferences.getStringSet("instance_ids", emptySet()).orEmpty()
    val folderToId = knownIds.associate { id ->
        (preferences.getString("instance_folder_$id", id) ?: id) to id
    }
    serversFolder.listFiles()
        .filter { it.isDirectory }
        .forEach { folder ->
            val folderName = folder.name ?: return@forEach
            val instanceId = folderToId[folderName] ?: folderName
            runCatching {
                recoverInterruptedCoreInstall(context, treeUri, instanceId, folderName)
            }
        }
}

/**
 * Delete incomplete core-install output while preserving the files and data folders
 * created for an instance, plus backup copies that may be restored after a failed install.
 */
internal fun removeIncompleteCoreArtifacts(serverFolder: DocumentFile) {
    val preservedRootFiles = setOf("eula.txt", "server.properties")
    val preservedRootDirectories = setOf("mods", "plugins", "logs", "world", "config")
    serverFolder.listFiles().forEach { entry ->
        val name = entry.name ?: return@forEach
        if (entry.isDirectory && name in preservedRootDirectories) return@forEach
        if (entry.isFile && name in preservedRootFiles) return@forEach
        if (entry.isFile && (name.contains(".backup-") || name.contains(".replace-temp-"))) return@forEach
        deleteDocumentTree(entry)
    }
}

internal fun deleteDocumentTree(entry: DocumentFile) {
    if (entry.isDirectory) entry.listFiles().forEach { child -> deleteDocumentTree(child) }
    runCatching { entry.delete() }
}

internal const val CORE_INSTALL_MARKER = ".mcserverone-installing.json"

internal fun documentFileAtRelativePath(parent: DocumentFile, rawPath: String): DocumentFile? {
    val cleanPath = rawPath.removePrefix("@").trimStart('/')
    if (cleanPath.isBlank()) return null
    var current = parent
    for (segment in cleanPath.split('/').filter { it.isNotBlank() }) {
        current = current.findFile(segment) ?: return null
    }
    return current
}

internal fun isServerCoreInstalled(
    serverFolder: DocumentFile,
    metadata: JSONObject?,
    jarNames: List<String>
): Boolean {
    val launchTarget = metadata?.optString("launchTarget")?.takeIf { it.isNotBlank() }
    if (launchTarget != null) return documentFileAtRelativePath(serverFolder, launchTarget)?.isFile == true
    val jarFile = metadata?.optString("jarFile")?.takeIf { it.isNotBlank() }
    if (jarFile != null) return documentFileAtRelativePath(serverFolder, jarFile)?.isFile == true
    return jarNames.any { name ->
        !name.contains("installer", ignoreCase = true) &&
            !name.contains(".backup-", ignoreCase = true) &&
            !name.contains(".replace-temp-", ignoreCase = true) &&
            serverFolder.findFile(name)?.isFile == true
    }
}

internal fun writeCoreInstallMarker(
    context: Context,
    serverFolder: DocumentFile,
    core: String,
    version: String,
    installerOrJarName: String,
    backups: List<Pair<String, String>>,
    artifactsReady: Boolean = false,
    launchTarget: String? = null
) {
    val marker = JSONObject().apply {
        put("core", core)
        put("version", version)
        put("downloadFile", installerOrJarName)
        put("artifactsReady", artifactsReady)
        if (!launchTarget.isNullOrBlank()) put("launchTarget", launchTarget)
        put("backups", org.json.JSONArray().apply {
            backups.forEach { (backup, original) ->
                put(JSONObject().put("backup", backup).put("original", original))
            }
        })
    }
    val file = serverFolder.findFile(CORE_INSTALL_MARKER)
        ?: AppStorage.createFileIn(serverFolder, "application/json", CORE_INSTALL_MARKER)
        ?: throw IOException(tr(R.string.main_activity_416))
    context.contentResolver.openOutputStream(file.uri, "wt")?.use { output ->
        output.write(marker.toString().toByteArray(Charsets.UTF_8))
        output.flush()
    } ?: throw IOException(tr(R.string.main_activity_417))
}

/**
 * Repairs an install interrupted by force-stop, process death or an ordinary exception.
 * Only files created by the in-progress install are removed; old core JARs are restored from
 * the recorded backup names whenever possible.
 */
internal fun recoverInterruptedCoreInstall(
    context: Context,
    treeUri: Uri,
    instanceId: String,
    folderName: String
) {
    val root = AppStorage.docRoot(context, treeUri) ?: return
    val serverFolder = root.findFile(AppStorage.appDirName)
        ?.findFile("servers")
        ?.findFile(folderName) ?: return
    val markerFile = serverFolder.findFile(CORE_INSTALL_MARKER)
    val marker = markerFile?.let {
        runCatching {
            context.contentResolver.openInputStream(it.uri)?.bufferedReader(Charsets.UTF_8)?.use { reader ->
                JSONObject(reader.readText())
            }
        }.getOrNull()
    }
    val hadInterruptedMarker = marker != null
    val backupPairs = mutableListOf<Pair<String, String>>()
    marker?.optJSONArray("backups")?.let { array ->
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val backup = item.optString("backup")
            val original = item.optString("original")
            if (backup.isNotBlank() && original.isNotBlank()) backupPairs += backup to original
        }
    }
    val filesBeforeRecovery = serverFolder.listFiles()
    val jarsBeforeRecovery = filesBeforeRecovery.filter {
        it.isFile && it.name?.endsWith(".jar", ignoreCase = true) == true &&
            it.name?.contains("installer", ignoreCase = true) != true
    }.mapNotNull { it.name }
    val metadataBeforeRecovery = serverFolder.findFile("server-info.json")?.let { file ->
        runCatching {
            context.contentResolver.openInputStream(file.uri)?.bufferedReader(Charsets.UTF_8)?.use { JSONObject(it.readText()) }
        }.getOrNull()
    }
    // A server-info file is the normal commit point. The explicit marker stage also covers a
    // process death after all artifacts were verified but while server-info.json was being written.
    val markerTarget = marker?.optString("launchTarget")?.takeIf { it.isNotBlank() }
    val markerArtifactsReady = marker?.optBoolean("artifactsReady", false) == true &&
        markerTarget != null && documentFileAtRelativePath(serverFolder, markerTarget)?.isFile == true
    val metadataCommit = metadataBeforeRecovery != null &&
        isServerCoreInstalled(serverFolder, metadataBeforeRecovery, jarsBeforeRecovery)
    val installWasCommitted = hadInterruptedMarker && (markerArtifactsReady || metadataCommit)
    if (markerArtifactsReady && !metadataCommit) {
        val recoveredMetadata = JSONObject().apply {
            put("schemaVersion", 1)
            put("core", marker?.optString("core").orEmpty())
            put("minecraftVersion", marker?.optString("version").orEmpty())
            put("launchTarget", markerTarget)
            put("jarFile", markerTarget)
            put("downloadedAt", System.currentTimeMillis())
        }
        runCatching { writeServerInfo(context, serverFolder, recoveredMetadata.toString(2)) }
    }
    if (hadInterruptedMarker && !installWasCommitted) {
        // Remove shim JARs, libraries, scripts and every other artifact created by the
        // interrupted installer; preserve the instance skeleton and user data directories.
        removeIncompleteCoreArtifacts(serverFolder)
    } else if (installWasCommitted) {
        // The new core is complete; only discard temporary rollback copies, keeping requested backups.
        filesBeforeRecovery.filter { it.name?.contains(".replace-temp-") == true }.forEach { it.delete() }
    }
    // Also recover backups if the process died between renaming the old JAR and writing the marker.
    serverFolder.listFiles().forEach { file ->
        val name = file.name ?: return@forEach
        val separator = when {
            name.contains(".replace-temp-") -> ".replace-temp-"
            name.contains(".backup-") -> ".backup-"
            else -> null
        } ?: return@forEach
        val original = name.substringBefore(separator)
        if (original.isBlank()) return@forEach
        val explicitlyRecorded = backupPairs.any { it.first == name && it.second == original }
        if (installWasCommitted) {
            if (separator == ".replace-temp-") file.delete()
        } else if (explicitlyRecorded || serverFolder.findFile(original) == null) {
            if (serverFolder.findFile(original) == null) file.renameTo(original)
            else if (separator == ".replace-temp-") file.delete()
        }
    }
    // Installer JARs and installer logs are never runnable cores. A shim JAR, however,
    // can be a required part of a successfully installed modern Forge/NeoForge server.
    // Incomplete marked installs are already fully cleaned above; never delete shims from
    // an instance without a confirmed incomplete-install marker.
    serverFolder.listFiles().filter {
        val name = it.name.orEmpty()
        it.isFile && ((name.endsWith(".jar", true) && name.contains("installer", true)) ||
            name.endsWith(".jar.log", true) || name.endsWith(".installer.log", true))
    }.forEach { runCatching { it.delete() } }
    markerFile?.delete()

    val remainingJars = serverFolder.listFiles().filter {
        it.isFile && it.name?.endsWith(".jar", true) == true &&
            it.name?.contains("installer", true) != true &&
            it.name?.contains(".backup-", true) != true &&
            it.name?.contains(".replace-temp-", true) != true
    }.mapNotNull { it.name }
    val infoFile = serverFolder.findFile("server-info.json")
    val metadata = infoFile?.let {
        runCatching {
            context.contentResolver.openInputStream(it.uri)?.bufferedReader(Charsets.UTF_8)?.use { reader ->
                JSONObject(reader.readText())
            }
        }.getOrNull()
    }
    val installed = isServerCoreInstalled(serverFolder, metadata, remainingJars)
    if (!installed) infoFile?.delete()
    val detected = if (installed) remainingJars.firstNotNullOfOrNull { parseServerJarName(it) } else null
    val prefs = context.getSharedPreferences("download_settings", Context.MODE_PRIVATE)
    prefs.edit()
        .putBoolean("instance_has_jar_$instanceId", installed)
        .putString("mc_core_$instanceId", if (installed) metadata?.optString("core")?.takeIf { it.isNotBlank() } ?: detected?.core else null)
        .putString("mc_version_$instanceId", if (installed) metadata?.optString("minecraftVersion")?.takeIf { it.isNotBlank() } ?: detected?.version else null)
        .putInt("mc_build_$instanceId", if (installed) metadata?.optInt("build", -1)?.takeIf { it >= 0 } ?: detected?.build ?: -1 else -1)
        .putString("instance_jar_name_$instanceId", if (installed) metadata?.optString("launchTarget")?.takeIf { it.isNotBlank() } ?: remainingJars.firstOrNull() else null)
        .apply()
}

internal fun vanillaManifestText(source: String): String {
    val official = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"
    val mirror = "https://bmclapi2.bangbang93.com/mc/game/version_manifest_v2.json"
    return when (source) {
        "bmclapi" -> httpGet(mirror)
        "official" -> httpGet(official)
        else -> try { httpGet(official) } catch (_: Exception) { httpGet(mirror) }
    }
}

internal fun getVanillaVersions(source: String = "auto"): List<String> {
    val manifest = JSONObject(vanillaManifestText(source))
    val versions = manifest.getJSONArray("versions")
    val result = mutableListOf<String>()
    for (i in 0 until versions.length()) {
        val item = versions.getJSONObject(i)
        if (item.optString("type") in listOf("release", "snapshot")) result.add(item.getString("id"))
    }
    return result
}

internal fun getPaperVersions(): List<String> {
    val project = JSONObject(httpGet("https://fill.papermc.io/v3/projects/paper"))
    val versionGroups = project.getJSONObject("versions")
    val result = mutableListOf<String>()
    val groups = versionGroups.keys()
    while (groups.hasNext()) {
        val group = versionGroups.getJSONArray(groups.next())
        for (i in 0 until group.length()) result.add(group.getString(i))
    }
    return result.distinct()
}

internal fun getPaperBuilds(version: String): List<PaperBuild> {
    val builds = org.json.JSONArray(
        httpGet("https://fill.papermc.io/v3/projects/paper/versions/" + version + "/builds")
    )
    val result = mutableListOf<PaperBuild>()
    for (i in 0 until builds.length()) {
        val item = builds.getJSONObject(i)
        if (item.optString("channel") != "STABLE") continue
        val download = item.optJSONObject("downloads")?.optJSONObject("server:default") ?: continue
        val url = download.optString("url")
        val name = download.optString("name")
        if (url.isBlank() || name.isBlank()) continue
        val checksums = download.optJSONObject("checksums")
        result.add(
            PaperBuild(
                id = item.optInt("id", -1),
                channel = item.optString("channel", "STABLE"),
                url = url,
                fileName = name,
                sha256 = checksums?.optString("sha256").orEmpty()
            )
        )
    }
    return result
}

internal fun getVanillaDownload(version: String, source: String, customTemplate: String): ServerDownload {
    val fileName = "server-" + version + ".jar"
    if (source == "bmclapi") {
        // The mirror serves the jar directly; Mojang's metadata is only used for the checksum when reachable.
        val sha1 = runCatching {
            val manifest = JSONObject(vanillaManifestText("bmclapi")).getJSONArray("versions")
            val url = (0 until manifest.length()).map { manifest.getJSONObject(it) }.first { it.getString("id") == version }.getString("url")
            JSONObject(httpGet(url)).getJSONObject("downloads").getJSONObject("server").optString("sha1")
        }.getOrDefault("")
        return ServerDownload("https://bmclapi2.bangbang93.com/version/$version/server", fileName, "Vanilla $version", sha1, if (sha1.isBlank()) "" else "SHA-1")
    }
    val manifest = JSONObject(vanillaManifestText(source))
    val versions = manifest.getJSONArray("versions")
    var versionUrl: String? = null
    for (i in 0 until versions.length()) {
        val item = versions.getJSONObject(i)
        if (item.getString("id") == version) {
            versionUrl = item.getString("url")
            break
        }
    }
    val metadataUrl = versionUrl ?: throw IOException(tr(R.string.main_activity_418) + version)
    val metadata = JSONObject(httpGet(metadataUrl))
    val server = metadata.getJSONObject("downloads").getJSONObject("server")
    val officialUrl = server.getString("url")
    val resolvedUrl = when (source) {
        "custom" -> applyCustomTemplate(customTemplate, fileName, version, "")
        else -> officialUrl
    }
    return ServerDownload(
        resolvedUrl, fileName, "Vanilla " + version,
        server.optString("sha1"), "SHA-1"
    )
}

internal fun getPaperDownload(
    version: String,
    buildId: Int,
    source: String,
    customTemplate: String
): ServerDownload {
    val build = getPaperBuilds(version).firstOrNull { it.id == buildId }
        ?: throw IOException(tr(R.string.main_activity_419) + version + tr(R.string.main_activity_420) + buildId)
    val url = if (source == "custom") {
        applyCustomTemplate(customTemplate, build.fileName, version, build.id.toString())
    } else {
        build.url
    }
    return ServerDownload(
        url, build.fileName, "Paper " + version + " build " + build.id,
        build.sha256, "SHA-256"
    )
}

internal fun applyCustomTemplate(template: String, fileName: String, version: String, build: String): String {
    if (!template.startsWith("https://", ignoreCase = true)) {
        throw IOException(tr(R.string.main_activity_421))
    }
    if (!template.contains("{file}")) {
        throw IOException(tr(R.string.main_activity_422))
    }
    return template
        .replace("{file}", fileName)
        .replace("{version}", version)
        .replace("{build}", build)
}

internal fun httpGet(address: String): String = httpGetText(address, connectMs = 15000, readMs = 20000)

internal suspend fun downloadFileToDocument(
    context: Context,
    parent: DocumentFile,
    info: ServerDownload,
    onProgress: suspend (Float, String) -> Unit,
    cancelled: () -> Boolean = { false }
) {
    withContext(Dispatchers.IO) {
        if (parent.findFile(info.fileName) != null) throw IOException(tr(R.string.main_activity_423, info.fileName))
        val target = AppStorage.createFileIn(parent, "application/java-archive", info.fileName)
            ?: throw IOException(tr(R.string.main_activity_424))
        val connection = (URL(info.url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 20000
            readTimeout = 30000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "MCServerOne/0.4 (https://github.com/MinaseShiu/McServerOne)")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IOException(tr(R.string.main_activity_425) + code)
            val total = connection.contentLengthLong
            var downloaded = 0L
            val digest = if (info.checksum.isNotBlank()) {
                java.security.MessageDigest.getInstance(
                    if (info.checksumAlgorithm == "SHA-256") "SHA-256" else "SHA-1"
                )
            } else null
            context.contentResolver.openOutputStream(target.uri, "w")?.use { output ->
                connection.inputStream.use { input ->
                    val buffer = ByteArray(64 * 1024)
                    var count: Int
                    while (input.read(buffer).also { count = it } >= 0) {
                        if (cancelled()) throw kotlinx.coroutines.CancellationException(tr(R.string.download_cancelled))
                        if (count == 0) continue
                        output.write(buffer, 0, count)
                        digest?.update(buffer, 0, count)
                        downloaded += count
                        if (total > 0L) {
                            val value = (downloaded.toFloat() / total).coerceIn(0f, 1f)
                            onProgress(value, tr(R.string.main_activity_426) + info.fileName + "……")
                        }
                    }
                    output.flush()
                }
            } ?: throw IOException(tr(R.string.main_activity_427))
            if (downloaded == 0L) throw IOException(tr(R.string.main_activity_428))
            if (digest != null) {
                val actual = digest.digest().joinToString("") { "%02x".format(it) }
                if (!actual.equals(info.checksum, ignoreCase = true)) {
                    throw IOException(tr(R.string.main_activity_429) + info.checksumAlgorithm + tr(R.string.main_activity_430))
                }
            }
        } catch (error: Exception) {
            target.delete()
            throw error
        } finally {
            connection.disconnect()
        }
    }
}
