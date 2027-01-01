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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeState.HomeContent(
    themeMode: String,
    themeColor: String,
    onThemeModeChange: (String) -> Unit,
    onThemeColorChange: (String) -> Unit
) {
    // Keep the process alive while cores download, and ask once per launch for unrestricted background use.
    LaunchedEffect(downloads.size) {
        if (downloads.isNotEmpty()) InstallKeepAliveService.start(context, downloads.size) else InstallKeepAliveService.stop(context)
    }
    notifPermissionLauncher = rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (android.os.Build.VERSION.SDK_INT >= 33 && !preferences.getBoolean("notif_prompt_done", false) &&
            androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            kotlinx.coroutines.delay(800)
            showNotifDialog = true
        }
    }
    if (showNotifDialog) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text(tr(R.string.notif_perm_title)) },
            text = { Text(tr(R.string.notif_perm_text)) },
            confirmButton = {
                TextButton(onClick = {
                    showNotifDialog = false
                    preferences.edit().putBoolean("notif_prompt_done", true).apply()
                    notifPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                }) { Text(tr(R.string.notif_perm_allow)) }
            },
            dismissButton = {
                TextButton(onClick = { showNotifDialog = false; preferences.edit().putBoolean("notif_prompt_done", true).apply() }) { Text(tr(R.string.notif_perm_later)) }
            }
        )
    }
    BackgroundVendorHint()
    ServerFailureDialog()
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(2500)
        while (showNotifDialog) kotlinx.coroutines.delay(500)
        if (!BackgroundAccess.isUnrestricted(context) && !preferences.getBoolean("background_prompt_never", false)) showBackgroundDialog = true
    }
    if (showBackgroundDialog) {
        AlertDialog(
            onDismissRequest = { showBackgroundDialog = false },
            title = { Text(tr(R.string.main_activity_003)) },
            text = {
                Text(
                    tr(R.string.main_activity_004) +
                        tr(R.string.main_activity_005)
                )
            },
            confirmButton = {
                TextButton(onClick = { showBackgroundDialog = false; BackgroundAccess.requestUnrestricted(context) }) { Text(tr(R.string.main_activity_006)) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { showBackgroundDialog = false; BackgroundAccess.openAppDetails(context) }) { Text(tr(R.string.main_activity_007)) }
                    TextButton(onClick = { showBackgroundDialog = false; preferences.edit().putBoolean("background_prompt_never", true).apply() }) { Text(tr(R.string.main_activity_008)) }
                }
            }
        )
    }
    // Offer the newest stable release now and then: at most once per 3 days, never while a server runs,
    // and not at all for 7 days after the user chose "mute".
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(3000)
        // Do not stack the update prompt on top of the first-launch permission prompts.
        while (showNotifDialog || showBackgroundDialog) kotlinx.coroutines.delay(500)
        val now = System.currentTimeMillis()
        val muted = now < preferences.getLong("update_snooze_until", 0L)
        val recent = now - preferences.getLong("update_last_prompt", 0L) < 3L * 24 * 3600 * 1000
        if (!muted && !recent && !ServerRuntimeState.running) checkForUpdate(silent = true)
    }
    importInstanceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val tree = selectedTreeUri
        if (uri == null) return@rememberLauncherForActivityResult
        if (tree == null) { AppSnackbar.show(tr(R.string.main_activity_300)); return@rememberLauncherForActivityResult }
        val doc = DocumentFile.fromSingleUri(context.applicationContext, uri)
        val fileName = doc?.name ?: "imported.zip"
        val size = doc?.length() ?: 0L
        val started = runWorldTask(tr(R.string.ib_task_import, fileName), "") { report ->
            val probeId = nextAvailableServerInstanceId(instanceIds.toSet())
            createServerSkeleton(context, tree, probeId, probeId, probeId)
            val serversDir = resolveServerDirectory(context, tree, probeId).parentFile ?: throw IOException(tr(R.string.server_path_resolver_004))
            runCatching { File(serversDir, probeId).deleteRecursively() }
            val tmpDir = File(serversDir.parentFile ?: serversDir, "instance-backups/.import-tmp")
            val saved = importInstanceBackup(tmpDir, fileName, { context.contentResolver.openInputStream(uri) ?: throw IOException(tr(R.string.world_screen_013)) }, size, report) { WorldTaskState.cancelRequested }
            try {
                val name = tr(R.string.ib_import_instance_name, fileName.removeSuffix(".zip").removeSuffix(".ZIP").take(40))
                val folder = restoreInstanceBackupAsNew(saved, serversDir, probeId, name, report) { WorldTaskState.cancelRequested }
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    val updated = (instanceIds + folder).distinct().sorted()
                    instanceIds = updated
                    preferences.edit().putStringSet("instance_ids", updated.toSet())
                        .putString("instance_name_$folder", name).putString("instance_folder_$folder", folder).apply()
                }
                tr(R.string.ib_restored_new, name)
            } finally { runCatching { saved.delete() } }
        }
        if (!started) AppSnackbar.show(tr(R.string.world_screen_005))
    }
    exportInstanceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri: Uri? ->
        val id = exportInstanceId
        val tree = selectedTreeUri
        if (uri != null && id.isNotEmpty()) {
            val opts = InstanceBackupOptions(exportCore, exportLogs)
            val name = preferences.getString("instance_name_$id", id) ?: id
            val started = runWorldTask(tr(R.string.instance_export_task, name), "") { report ->
                try {
                    val folder = preferences.getString("instance_folder_$id", id) ?: id
                    val root = resolveServerDirectory(context, tree ?: throw IOException(tr(R.string.main_activity_300)), folder)
                    (context.contentResolver.openOutputStream(uri) ?: throw IOException(tr(R.string.world_screen_013))).use { out ->
                        exportInstanceZip(root, opts, out, report) { WorldTaskState.cancelRequested }
                    }
                    tr(R.string.instance_export_done)
                } catch (e: Exception) {
                    runCatching { android.provider.DocumentsContract.deleteDocument(context.contentResolver, uri) }
                    throw e
                }
            }
            if (!started) AppSnackbar.show(tr(R.string.world_screen_005))
        }
    }
    LaunchedEffect(WorldTaskState.doneCounter) {
        if (WorldTaskState.doneCounter != lastTaskDone) {
            lastTaskDone = WorldTaskState.doneCounter
            if (WorldTaskState.instanceId == "") WorldTaskState.result?.let { AppSnackbar.show(it) }
        }
    }
    // One Text per console (not one per line) so selection handles line up with the selected line.
    inlineConsoleScroll = rememberScrollState()
    fullscreenConsoleScroll = rememberScrollState()
    // Keep the saved domain pointing at this device: update the DNS records each time a server starts.
    LaunchedEffect(ServerRuntimeState.running) {
        if (!ServerRuntimeState.running || !preferences.getBoolean(DDNS_AUTO_PREF, false) || !hasDdnsToken(preferences)) return@LaunchedEffect
        if (preferences.getString(DDNS_HOST_PREF, "").isNullOrBlank()) return@LaunchedEffect
        kotlinx.coroutines.delay(8000)
        val msg = withContext(kotlinx.coroutines.Dispatchers.IO) { runSavedDdnsSync(preferences, currentServerPort(context) ?: 25565) }
        AppSnackbar.show(msg)
    }
    LaunchedEffect(consoleLines.size, consoleLines.lastOrNull(), showConsoleFullscreen) {
        if (consoleLines.isNotEmpty()) {
            // Scroll the currently visible console after its new rows have been laid out.
            withFrameNanos { }
            withFrameNanos { }
            val activeState = if (showConsoleFullscreen) fullscreenConsoleScroll else inlineConsoleScroll
            activeState.scrollTo(activeState.maxValue)
        }
    }
    // Warm each instance's settings-file and core metadata cache while the app is idle.
    LaunchedEffect(selectedTreeUri, instanceIds) {
        val tree = selectedTreeUri
        if (tree != null) {
            // Prevent the periodic folder reconciler from observing a directory halfway through
            // its one-time migration and mistakenly treating the instance as deleted.
            // Only the one-time folder migration needs the "checking" lock. The orphan-installer sweep below walks every
            // server folder through SAF (slow, one query per entry) and must not keep the Start button disabled.
            try {
            // Backfill display names for instances created by older app versions. Their names
            // may still exist in preferences, so persist them before a reinstall can erase them.
            withContext(Dispatchers.IO) {
                val root = AppStorage.docRoot(context, tree)
                val servers = root?.findFile(AppStorage.appDirName)?.findFile("servers")
                instanceIds.forEach { id ->
                    runCatching {
                        val folderName = preferences.getString("instance_folder_$id", id) ?: id
                        val serverFolder = servers?.findFile(folderName) ?: return@runCatching
                        val existingName = readInstanceDisplayName(context, serverFolder)
                        if (existingName == null) {
                            val savedName = preferences.getString("instance_name_$id", id) ?: id
                            writeInstanceDisplayName(context, serverFolder, id, savedName)
                        }
                    }
                }
            }
            } finally {
                isCheckingDirectory = false
            }
            // Read every instance first so a freshly restored storage shows cores right away;
            // the slow orphan-installer sweep runs afterwards.
            instanceIds.forEach { id ->
                val folder = preferences.getString("instance_folder_$id", id) ?: id
                launch {
                    runCatching { preloadServerSettingsFiles(context, tree, folder) }
                }
                launch {
                    runCatching {
                        val metadata = withContext(Dispatchers.IO) {
                            // Roll back a core install that was cut short (app swiped away mid-download) BEFORE reading
                            // the folder, otherwise a half-written JAR is mistaken for an installed core.
                            if (downloads.isEmpty()) runCatching { recoverInterruptedCoreInstall(context, tree, id, folder) }
                            val root = AppStorage.docRoot(context, tree)
                            val server = root?.findFile(AppStorage.appDirName)?.findFile("servers")?.findFile(folder)
                            val jarNames = server?.listFiles()?.filter { it.isFile && it.name?.endsWith(".jar", true) == true && it.name?.contains("installer", true) != true }?.mapNotNull { it.name }.orEmpty()
                            val info = server?.findFile("server-info.json")?.let { file ->
                                context.contentResolver.openInputStream(file.uri)?.bufferedReader(Charsets.UTF_8)?.use { JSONObject(it.readText()) }
                            }
                            val installed = server != null && isServerCoreInstalled(server, info, jarNames)
                            val detected = if (installed) jarNames.firstNotNullOfOrNull { parseServerJarName(it) } else null
                            Triple(
                                if (installed) info?.optString("core")?.takeIf { it.isNotBlank() } ?: detected?.core else null,
                                if (installed) info?.optString("minecraftVersion")?.takeIf { it.isNotBlank() } ?: detected?.version else null,
                                if (installed) info?.optInt("build", -1)?.takeIf { it >= 0 } ?: detected?.build else null
                            ) to installed
                        }
                        preferences.edit()
                            .putBoolean("instance_has_jar_$id", metadata.second)
                            .putString("mc_core_$id", metadata.first.first)
                            .putString("mc_version_$id", metadata.first.second)
                            .putInt("mc_build_$id", metadata.first.third ?: -1)
                            .apply()
                        preloadRevision++
                    }
                }
            }
            // Scan every server folder on every app start, including folders not currently listed
            // in preferences, so orphaned installers from force-stopped downloads are removed.
            // Runs in the background; skipped while a core download is already running.
            if (downloads.isEmpty()) {
                withContext(Dispatchers.IO) {
                    runCatching { cleanupOrphanCoreInstallersOnStartup(context, tree) }
                }
                preloadRevision++
            }
        }
    }
    LaunchedEffect(Unit) {
        val savedTree = preferences.getString("selected_tree_uri", null)
        if (!savedTree.isNullOrBlank()) {
            val savedUri = Uri.parse(savedTree)
            AppStorage.apply(savedUri)
            val hasPersistedAccess = if (AppStorage.isFileTree(savedUri)) AppStorage.hasStoragePermission(context) else try {
                context.contentResolver.persistedUriPermissions.any {
                    it.uri.toString() == savedTree && (it.isReadPermission || it.isWritePermission)
                }
            } catch (_: Exception) {
                false
            }
            if (hasPersistedAccess) {
                selectedTreeUri = savedUri
                isRestoringStorage = true
                isReady = true
                status = tr(R.string.main_activity_023)
            } else {
                selectedTreeUri = null
                isReady = false
                isRestoringStorage = false
                preferences.edit().remove("selected_tree_uri").apply()
                status = tr(R.string.main_activity_024)
            }
        }
    }
    LaunchedEffect(selectedTab) {
        if (selectedTab != "instances") {
            isDeleteSelectionMode = false
            selectedDeleteIds = emptySet()
            showServerActionsMenu = false
            showBatchDeleteDialog = false
        }
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeRefreshToken++
        }
        lifecycleOwner?.lifecycle?.addObserver(observer)
        onDispose { lifecycleOwner?.lifecycle?.removeObserver(observer) }
    }
    LaunchedEffect(
        selectedTreeUri, selectedTab, resumeRefreshToken,
        instanceIds, selectedInstanceId, isCheckingDirectory, isDownloading
    ) {
        val tree = selectedTreeUri
        if (tree != null) {
            while (true) {
                val isForeground = lifecycleOwner?.lifecycle?.currentState
                    ?.isAtLeast(Lifecycle.State.STARTED) ?: true
                // While an import/backup task runs, half-written folders must not be adopted as instances
                // (cancelling used to leave them behind in the list).
                if (isForeground && !isCheckingDirectory && !isDownloading && !WorldTaskState.running) {
                    try {
                        val actualFolders = withContext(Dispatchers.IO) {
                            val root = AppStorage.docRoot(context, tree)
                                ?: return@withContext null
                            val servers = root.findFile(AppStorage.appDirName)?.findFile("servers")
                                ?: return@withContext null
                            servers.listFiles().filter { it.isDirectory }
                                .mapNotNull { it.name }.filterNot { it.startsWith(".") }.toSet()
                        }
                        if (actualFolders == null && isRestoringStorage) {
                            isRestoringStorage = false
                            isReady = true
                            status = tr(R.string.main_activity_025)
                        }
                        if (actualFolders != null) {
                            // Only folders the app does not know yet need their server-info.json read (cheap in the steady state).
                            val knownFolders = instanceIds.map { preferences.getString("instance_folder_$it", it) ?: it }.toSet()
                            val unknownFolders = actualFolders - knownFolders
                            val metas = if (unknownFolders.isEmpty()) emptyMap() else readFolderMetas(context, tree, unknownFolders)
                            val sync = reconcileInstances(
                                currentIds = instanceIds,
                                selectedId = selectedInstanceId.takeIf { it.isNotBlank() },
                                actualFolders = actualFolders,
                                folderMeta = metas
                            ) { id -> preferences.getString("instance_folder_$id", id) ?: id }

                            clearFavoriteInstances(sync.removedIds)
                            sync.removedIds.forEach { id ->
                                ServerRuntimeState.clearInstanceState(id)
                                preferences.edit().remove("instance_name_$id")
                                    .remove("instance_folder_$id").apply()
                            }
                            sync.instances.filter { it.id in sync.addedIds || it.id in sync.movedIds }.forEach { item ->
                                val name = item.displayName ?: item.folderName
                                preferences.edit().putString("instance_folder_${item.id}", item.folderName)
                                    .putString("instance_name_${item.id}", name).apply()
                                if (item.rewriteInfo || item.id in sync.movedIds) withContext(Dispatchers.IO) {
                                    runCatching {
                                        val folder = AppStorage.docRoot(context, tree)?.findFile(AppStorage.appDirName)
                                            ?.findFile("servers")?.findFile(item.folderName)
                                        if (folder != null) writeInstanceDisplayName(context, folder, item.id, name)
                                    }
                                }
                            }

                            val updatedIds = sync.instances.map { it.id }
                            val activeId = selectedInstanceId.takeIf { it in updatedIds } ?: sync.selectedId.orEmpty()
                            val activeName = if (activeId.isBlank()) "" else
                                (preferences.getString("instance_name_$activeId", activeId) ?: activeId)
                            instanceIds = updatedIds
                            if (activeId != selectedInstanceId) {
                                selectedInstanceId = activeId
                                configInstanceId = activeId
                                instanceName = activeName
                                renameInstanceDraft = activeName
                            } else if (instanceName != activeName) {
                                instanceName = activeName
                            }

                            val editor = preferences.edit().putStringSet("instance_ids", updatedIds.toSet())
                            if (activeId.isBlank()) editor.remove("selected_instance")
                            else editor.putString("selected_instance", activeId)
                            editor.apply()

                            if (sync.removedIds.isNotEmpty() || sync.addedIds.isNotEmpty()) {
                                status = buildString {
                                    append(tr(R.string.main_activity_026))
                                    if (sync.removedIds.isNotEmpty()) append(tr(R.string.main_activity_027, sync.removedIds.size))
                                    if (sync.addedIds.isNotEmpty()) append(tr(R.string.main_activity_028, sync.addedIds.size))

                                }
                            }
                            if (isRestoringStorage) {
                                isRestoringStorage = false
                                isReady = true
                            }
                            if (updatedIds.isEmpty() && selectedTab == "detail") selectedTab = "home"
                        }
                    } catch (error: Exception) {
                        if (isRestoringStorage) {
                            isRestoringStorage = false
                            isReady = true
                            status = tr(R.string.main_activity_029) + (error.message ?: tr(R.string.main_activity_030))
                        }
                    }
                }
                delay(2500)
            }
        }
    }
    LaunchedEffect(selectedTab) {
        if (selectedTab in setOf("instances", "detail", "downloads", "serverSettings", "mods", "worlds")) lastServerTab = selectedTab
    }
    LaunchedEffect(selectedTab, downloadKeys) {
        if (selectedTab != "downloads" && downloadTargetId != null && downloadTargetId !in downloads) downloadTargetId = null
    }
    LaunchedEffect(selectedTreeUri, selectedInstanceId, configInstanceId, downloadInstanceId, selectedTab, downloadKeys) {
        val dataInstanceId = when (selectedTab) {
            "detail" -> configInstanceId
            "downloads" -> downloadInstanceId
            else -> selectedInstanceId
        }
        // Never keep the previous instance's state while this instance is still being scanned: show the cached
        // answer at once so switching between an empty instance and one with a core does not wait for the SAF scan.
        if (installedVersionOwner != dataInstanceId) {
            detectedJarName = preferences.getString("instance_jar_name_$dataInstanceId", null)
        }
        if (flagsOwner != dataInstanceId) {
            hasServerFolder = cachedHasFolder(dataInstanceId)
            hasServerJar = cachedHasJar(dataInstanceId)
            flagsOwner = dataInstanceId
        }
        // Immediately switch the displayed metadata to this instance's cache; never show the
        // previous instance's version while the SAF directory scan is still running.
        installedVersionOwner = dataInstanceId
        installedVersion = preferences.getString("mc_version_$dataInstanceId", null)
        installedCore = preferences.getString("mc_core_$dataInstanceId", null)
        installedBuild = preferences.getInt("mc_build_$dataInstanceId", -1).takeIf { it >= 0 }
        // While an installer runs, the instance folder holds half-installed files (e.g. a vanilla
        // server.jar). Keep the cached core info instead of detecting "Vanilla" from them.
        if (dataInstanceId in downloads) return@LaunchedEffect
        val tree = selectedTreeUri
        if (tree == null) {
            hasServerFolder = false
            hasServerJar = false
            flagsOwner = dataInstanceId
            detectedJarName = null
            installedCore = null
            installedVersion = null
            installedBuild = null
        } else {
            val folderState = withContext(Dispatchers.IO) {
                val root = AppStorage.docRoot(context, tree)
                val appFolder = root?.findFile(AppStorage.appDirName)
                val serversFolder = appFolder?.findFile("servers")
                val folderName = preferences.getString("instance_folder_$dataInstanceId", dataInstanceId) ?: dataInstanceId
                val serverFolder = serversFolder?.findFile(folderName)
                val jarNames = serverFolder?.listFiles()
                    ?.filter {
                        it.isFile && it.name?.endsWith(".jar", ignoreCase = true) == true &&
                            it.name?.contains("installer", ignoreCase = true) != true &&
                            it.name?.contains(".backup-", ignoreCase = true) != true &&
                            it.name?.contains(".replace-temp-", ignoreCase = true) != true
                    }
                    ?.mapNotNull { it.name }
                    .orEmpty()
                val metadata = serverFolder?.findFile("server-info.json")?.let { file ->
                    try {
                        context.contentResolver.openInputStream(file.uri)?.bufferedReader(Charsets.UTF_8)?.use {
                            JSONObject(it.readText())
                        }
                    } catch (_: Exception) { null }
                }
                // Forge/NeoForge record how to start them (e.g. "@libraries/.../unix_args.txt").
                val launchTarget = metadata?.optString("launchTarget")?.takeIf { it.isNotBlank() }
                val jarName = launchTarget
                    ?: metadata?.optString("jarFile")?.takeIf { it.isNotBlank() }
                    ?: jarNames.firstOrNull { parseServerJarName(it) != null } ?: jarNames.firstOrNull()
                val coreInstalled = serverFolder != null && isServerCoreInstalled(serverFolder, metadata, jarNames)
                Pair(Triple(serverFolder != null && serverFolder.isDirectory, coreInstalled, if (coreInstalled) jarName else null), metadata)
            }
            // A SAF read for the previously opened instance may finish after a fast switch.
            // Do not let that stale result overwrite the newly selected instance's UI state.
            if (installedVersionOwner != dataInstanceId) return@LaunchedEffect
            val basicState = folderState.first
            hasServerFolder = basicState.first
            hasServerJar = basicState.second
            flagsOwner = dataInstanceId
            detectedJarName = basicState.third
            preferences.edit()
                .putBoolean("instance_has_folder_$dataInstanceId", basicState.first)
                .putBoolean("instance_has_jar_$dataInstanceId", basicState.second)
                .putString("instance_jar_name_$dataInstanceId", basicState.third)
                .apply()
            val metadata = folderState.second
            val recordedCore = if (basicState.second) metadata?.optString("core")?.takeIf { it.isNotBlank() } else null
            val recordedVersion = if (basicState.second) metadata?.optString("minecraftVersion")?.takeIf { it.isNotBlank() } else null
            val recordedBuild = if (basicState.second) metadata?.optInt("build", -1)?.takeIf { it >= 0 } else null
            val detectedInfo = basicState.third?.let { parseServerJarName(it) }
            installedCore = recordedCore ?: detectedInfo?.core
            installedVersion = recordedVersion ?: detectedInfo?.version
            installedVersionOwner = dataInstanceId
            installedBuild = recordedBuild ?: detectedInfo?.build
            preferences.edit()
                .putBoolean("instance_has_jar_$dataInstanceId", basicState.second)
                .putString("mc_core_$dataInstanceId", installedCore)
                .putString("mc_version_$dataInstanceId", installedVersion)
                .putInt("mc_build_$dataInstanceId", installedBuild ?: -1)
                .apply()
        }
    }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(1500)
        detectJavaRuntimes()
    }
    // Re-detect in the background whenever the settings page is opened.
    LaunchedEffect(selectedTab) {
        if (selectedTab == "settings") detectJavaRuntimes()
    }
    // Switching the download source asks that source again, so the list always matches what can really be downloaded.
    LaunchedEffect(core, downloadSource, globalSource) {
        isLoadingVersions = true
        versionLoadMessage = tr(R.string.main_activity_033) + when (resolvedCoreSource(core)) { "bmclapi" -> tr(R.string.main_activity_034); "official" -> tr(R.string.main_activity_035); else -> tr(R.string.main_activity_036) } + tr(R.string.main_activity_037, core)
        availableVersions = emptyList()
        paperBuilds = emptyList()
        selectedBuildId = -1
        try {
            val versions = withContext(Dispatchers.IO) {
                when (core) {
                    "Vanilla" -> getVanillaVersions(resolvedCoreSource(core))
                    "Paper" -> getPaperVersions()
                    "Fabric", "Quilt", "Forge", "NeoForge", "CatServer", "Arclight" -> ServerCoreCatalog.gameVersions(core, resolvedCoreSource(core))
                    else -> emptyList()
                }
            }
            availableVersions = versions
            selectedVersion = if (versionsLoadedFor == core && selectedVersion in versions) selectedVersion else (versions.firstOrNull { isStableMcVersion(it) } ?: versions.firstOrNull()).orEmpty()
            versionsLoadedFor = core
            versionSearch = ""; versionQuery = ""
            versionLoadMessage = if (versions.isEmpty()) {
                tr(R.string.main_activity_038, core)
            } else tr(R.string.main_activity_039, versions.size, core)
            if (core == "Arclight" && ServerCoreCatalog.arclightSiteNote.isNotBlank()) versionLoadMessage += tr(R.string.main_activity_040, ServerCoreCatalog.arclightSiteNote)
            if (versions.isEmpty()) status = versionLoadMessage
        } catch (error: Exception) {
            versionLoadMessage = tr(R.string.version_list_failed, core, error.message ?: tr(R.string.common_network_error))
            status = versionLoadMessage
        } finally {
            isLoadingVersions = false
        }
    }
    LaunchedEffect(core, selectedVersion, downloadSource, globalSource) {
        if (core == "Fabric" || core == "Quilt" || core == "Forge" || core == "NeoForge" || core == "Arclight") {
            isLoadingLoaderVersions = true
            loaderVersions = emptyList()
            selectedLoaderVersion = ""
            try {
                val versions = withContext(Dispatchers.IO) {
                    ServerCoreCatalog.loaderVersions(core, selectedVersion, resolvedCoreSource(core))
                }
                loaderVersions = versions
                selectedLoaderVersion = (versions.firstOrNull { isStableLoaderVersion(it) } ?: versions.firstOrNull()).orEmpty()
                if (versions.isEmpty()) status = tr(R.string.versions_none_for_mc, core, selectedVersion, if (core == "Forge" || core == "NeoForge" || core == "Arclight") "" else tr(R.string.loader_word))
            } catch (error: Exception) {
                status = tr(R.string.versions_fetch_failed, core, if (core == "Forge" || core == "NeoForge" || core == "Arclight") "" else tr(R.string.loader_word), error.message ?: tr(R.string.common_network_error))
            } finally {
                isLoadingLoaderVersions = false
            }
        } else {
            loaderVersions = emptyList()
            selectedLoaderVersion = ""
            isLoadingLoaderVersions = false
        }
        if (core != "Paper" || selectedVersion.isBlank()) {
            paperBuilds = emptyList()
            selectedBuildId = -1
        } else {
            isLoadingBuilds = true
            paperBuilds = emptyList()
            selectedBuildId = -1
            try {
                val builds = withContext(Dispatchers.IO) { getPaperBuilds(selectedVersion) }
                paperBuilds = builds
                selectedBuildId = builds.firstOrNull()?.id ?: -1
                if (builds.isEmpty()) status = "Paper " + selectedVersion + tr(R.string.main_activity_041)
            } catch (error: Exception) {
                status = tr(R.string.main_activity_042) + (error.message ?: tr(R.string.main_activity_043))
            } finally {
                isLoadingBuilds = false
            }
        }
    }
    folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            val plain = AppStorage.resolvePicked(context, uri)
            if (plain != null) adoptStorage(plain.first, plain.second) else adoptStorage(uri)
        }
    }
    chooseStorage = {
        // Default: the MSO folder in shared storage. Fall back to the system folder picker when the user asked
        // for it or when this device does not let us write to the storage root.
        if (!storagePickerForced && AppStorage.canWriteRoot()) adoptStorage(AppStorage.fileTreeUri(), AppStorage.MSO_DIR)
        else folderPicker.launch(null)
    }
    storagePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.all { it }) {
            chooseStorage()
        } else {
            status = tr(R.string.main_activity_052)
            AppSnackbar.show(status)
        }
    }
    openStoragePicker = { forcePicker ->
        storagePickerForced = forcePicker
        val permissions = arrayOf(
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        )
        if (permissions.all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }) {
            chooseStorage()
        } else {
            storagePermissionLauncher.launch(permissions)
        }
    }
    startCurrentServer = {
        startPending = true
        val startEpochAtClick = startEpoch[0]
        val tree = selectedTreeUri
        val cachedJarName = detectedJarName
        if (tree == null || cachedJarName.isNullOrBlank()) {
            startPending = false
            status = tr(R.string.main_activity_053)
            AppSnackbar.show(status)
        } else {
            scope.launch {
                try {
                    val requiredPermissions = listOf(
                        Manifest.permission.READ_EXTERNAL_STORAGE,
                        Manifest.permission.WRITE_EXTERNAL_STORAGE
                    )
                    if (requiredPermissions.any {
                        ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
                    }) {
                        startPending = false
                        status = tr(R.string.main_activity_054)
                        openStoragePicker(selectedTreeUri != null && !AppStorage.isFileTree(selectedTreeUri))
                        return@launch
                    }
                    val installMarkerFolder = preferences.getString("instance_folder_$selectedInstanceId", selectedInstanceId) ?: selectedInstanceId
                    if (withContext(Dispatchers.IO) { runCatching { File(resolveServerDirectory(context, tree, installMarkerFolder), CORE_INSTALL_MARKER).exists() }.getOrDefault(false) }) {
                        startPending = false
                        throw IOException(tr(R.string.main_activity_055))
                    }
                    val selectedJavaMajor = effectiveJavaMajor(preferences, selectedInstanceId, versionFor(selectedInstanceId))
                    requiredJavaMajor(versionFor(selectedInstanceId)).let { need -> if (need !in SUPPORTED_JAVA_VERSIONS) throw IOException(tr(R.string.main_activity_056, need)) }
                    val bypassJavaCheck = javaBypassOnce || preferences.getBoolean("java_ignore_incompat_$selectedInstanceId", false)
                    javaBypassOnce = false
                    if (!bypassJavaCheck && !isJavaCompatible(selectedJavaMajor, versionFor(selectedInstanceId))) {
                        startPending = false
                        javaPromptRecommended = recommendedJavaMajor(versionFor(selectedInstanceId))
                        return@launch
                    }
                    val javaCheck = withContext(Dispatchers.IO) { verifyInstalledJava(context, selectedJavaMajor) }
                    if (javaCheck == null) throw IOException(tr(R.string.main_activity_057, selectedJavaMajor))
                    val folderName = preferences.getString("instance_folder_$selectedInstanceId", selectedInstanceId) ?: selectedInstanceId
                    val directory = withContext(Dispatchers.IO) {
                        resolveServerDirectory(context, tree, folderName)
                    }
                    // Ground truth is the folder being started, not the cached UI state, which can still belong to the
                    // previously selected instance for a moment after a switch.
                    val jarName = withContext(Dispatchers.IO) { resolveLaunchTarget(directory) } ?: cachedJarName
                    val eulaFile = File(directory, "eula.txt")
                    val accepted = eulaFile.isFile && eulaFile.readLines().any {
                        it.trim().equals("eula=true", ignoreCase = true)
                    }
                    if (accepted) {
                        val runtime = javaRuntimeDirectory(context, effectiveJavaMajor(preferences, selectedInstanceId, versionFor(selectedInstanceId)))
                        val intent = Intent(context, ServerRuntimeService::class.java).apply {
                            action = ServerRuntimeService.ACTION_START
                            putExtra(ServerRuntimeService.EXTRA_JAVA, File(runtime, "bin/java").absolutePath)
                            putExtra(ServerRuntimeService.EXTRA_RUNTIME, runtime.absolutePath)
                            putExtra(ServerRuntimeService.EXTRA_WORKING, directory.absolutePath)
                            putExtra(ServerRuntimeService.EXTRA_JAR, jarName)
                            putExtra(ServerRuntimeService.EXTRA_INSTANCE_ID, selectedInstanceId)
                            putExtra(ServerRuntimeService.EXTRA_XMS, memoryArgMb(preferences.getString("jvm_xms_$selectedInstanceId", null), DEFAULT_XMS_MB))
                            putExtra(ServerRuntimeService.EXTRA_XMX, memoryArgMb(preferences.getString("jvm_xmx_$selectedInstanceId", null), DEFAULT_XMX_MB))
                            putExtra(ServerRuntimeService.EXTRA_JVM_ARGS, preferences.getString("jvm_args_$selectedInstanceId", "") ?: "")
                            putExtra(ServerRuntimeService.EXTRA_SERVER_ARGS, preferences.getString("server_args_$selectedInstanceId", "nogui") ?: "nogui")
                        }
                        if (startEpochAtClick != startEpoch[0]) {
                            // Force Close was pressed while preparing: do not start anything.
                            startPending = false
                            return@launch
                        }
                        ServerRuntimeState.markStartRequested(selectedInstanceId)
                        startPending = false
                        try {
                            ContextCompat.startForegroundService(context, intent)
                        } catch (error: Exception) {
                            ServerRuntimeState.resetToIdle(tr(R.string.main_activity_058))
                            throw error
                        }
                    } else {
                        pendingServerDirectory = directory
                        pendingServerJar = jarName
                        eulaConfirmed = false
                        showEulaDialog = true
                        startPending = false
                    }
                } catch (error: Exception) {
                    startPending = false
                    status = tr(R.string.prepare_start_failed, error.message ?: tr(R.string.instance_dir_inaccessible))
                    AppSnackbar.show(status)
                }
            }
        }
    }
    LaunchedEffect(stopPending, ServerRuntimeState.process, ServerRuntimeState.running, ServerRuntimeState.starting, ServerRuntimeState.stopping) {
        if (stopPending) {
            while (ServerRuntimeState.process?.isAlive == true ||
                ServerRuntimeState.running || ServerRuntimeState.starting || ServerRuntimeState.stopping) {
                kotlinx.coroutines.delay(120)
            }
            stopPending = false
        }
    }
    LaunchedEffect(downloadKeys) { if (downloads.isEmpty() && selectionSheet == "downloads") selectionSheet = "" }
    BackHandler(enabled = selectedTab != "home" && selectionSheet.isEmpty()) {
        selectedTab = when (selectedTab) {
            "downloads", "serverSettings", "mods", "worlds" -> "detail"
            "detail" -> "instances"
            else -> "home"
        }
    }
    // Registered after the tab handler, so it wins: first leave delete-selection mode, stay on the server page.
    BackHandler(enabled = isDeleteSelectionMode && selectedTab == "instances" && selectionSheet.isEmpty()) {
        isDeleteSelectionMode = false
        selectedDeleteIds = emptySet()
    }
    if (exportDialog) {
        AlertDialog(
            onDismissRequest = { exportDialog = false },
            title = { Text(tr(R.string.instance_export_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(tr(R.string.instance_export_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable { exportCore = !exportCore }, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        androidx.compose.material3.Checkbox(checked = exportCore, onCheckedChange = { exportCore = it })
                        Text(tr(R.string.ib_opt_core), style = MaterialTheme.typography.bodyMedium)
                    }
                    Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable { exportLogs = !exportLogs }, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        androidx.compose.material3.Checkbox(checked = exportLogs, onCheckedChange = { exportLogs = it })
                        Text(tr(R.string.ib_opt_logs), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    exportDialog = false
                    val id = exportInstanceId
                    val title = cleanBackupPart(preferences.getString("instance_name_$id", id) ?: id).ifEmpty { id }
                    val label = listOf(preferences.getString("mc_core_$id", null).orEmpty(), preferences.getString("mc_version_$id", null).orEmpty())
                        .map { cleanBackupPart(it) }.filter { it.isNotEmpty() }.joinToString("-")
                    val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US).format(java.util.Date())
                    exportInstanceLauncher.launch(title + (if (label.isNotEmpty()) "@$label" else "") + "-$stamp.zip")
                }) { Text(tr(R.string.instance_export_pick)) }
            },
            dismissButton = { TextButton(onClick = { exportDialog = false }) { Text(tr(R.string.main_activity_061)) } }
        )
    }
    javaPromptRecommended?.let { recommended ->
        val current = effectiveJavaMajor(preferences, selectedInstanceId, versionFor(selectedInstanceId))
        var dontAsk by remember(recommended, selectedInstanceId) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { javaPromptRecommended = null },
            title = { Text(tr(R.string.main_activity_059)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr(R.string.java_incompatible_prompt, versionFor(selectedInstanceId) ?: tr(R.string.common_current_version), current, recommended))
                    Row(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable { dontAsk = !dontAsk },
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                    ) {
                        androidx.compose.material3.Checkbox(checked = dontAsk, onCheckedChange = { dontAsk = it })
                        Text(tr(R.string.java_incompat_dont_ask), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    preferences.edit().remove("java_user_set_$selectedInstanceId").putInt("java_major_$selectedInstanceId", recommended).apply()
                    if (configInstanceId == selectedInstanceId) configuredJavaMajor = recommended
                    javaPromptRecommended = null
                    startCurrentServer()
                }) { Text(tr(R.string.main_activity_060)) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { javaPromptRecommended = null }) { Text(tr(R.string.main_activity_061)) }
                    TextButton(onClick = {
                        if (dontAsk) preferences.edit().putBoolean("java_ignore_incompat_$selectedInstanceId", true).apply()
                        javaBypassOnce = true
                        javaPromptRecommended = null
                        startCurrentServer()
                    }) { Text(tr(R.string.java_incompat_continue)) }
                }
            }
        )
    }
    detailPageScrollState = rememberScrollState()
    // Keep the detail page's scroll position when opening and closing nested tools.
    // Reset only when switching to a different server instance.
    LaunchedEffect(configInstanceId) {
        detailPageScrollState.scrollTo(0)
    }
    LaunchedEffect(settingsTapTrigger) {
        if (settingsAnimationRequested) {
            settingsRotation.snapTo(0f)
            settingsRotation.animateTo(360f, tween(durationMillis = 760, easing = androidx.compose.animation.core.FastOutSlowInEasing))
            settingsRotation.snapTo(0f)
            if (settingsAnimationRequested) {
                val now = SystemClock.elapsedRealtime()
                settingsAnimationCount = if (lastSettingsAnimationTime > 0L && now - lastSettingsAnimationTime <= 3000L) settingsAnimationCount + 1 else 1
                lastSettingsAnimationTime = now
                if (settingsAnimationCount >= 5) {
                    settingsAnimationCount = 0
                    lastSettingsAnimationTime = 0L
                    settingsAnimationRequested = false
                    selectedTab = "terminal"
                }
            }
        }
    }
    LaunchedEffect(Unit) { TunnelState.autoEnabled = preferences.getBoolean(TUNNEL_AUTO_PREF, false) }
    LaunchedEffect(tunnelTapTrigger) {
        if (tunnelTapTrigger > 0) {
            tunnelRotation.snapTo(0f)
            tunnelRotation.animateTo(360f, tween(durationMillis = 700, easing = androidx.compose.animation.core.FastOutSlowInEasing))
            tunnelRotation.snapTo(0f)
        }
    }
    LaunchedEffect(configInstanceId, versionFor(configInstanceId)) { reloadConfigured() }
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        snackbarHost = { AppSnackbarHost() },
        bottomBar = {
            // The hidden terminal page covers the bar by sliding it out of the window.
            val navItemColors = androidx.compose.material3.NavigationBarItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.primary,
                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                unselectedTextColor = MaterialTheme.colorScheme.onSurface,
                indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
            )
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.graphicsLayer {
                    translationY = if (selectedTab == "terminal") size.height else 0f
                }
            ) {
                    NavigationBarItem(
                        selected = selectedTab == "home",
                        onClick = { resetHiddenTerminalSequence(); selectedTab = "home"; homeTapTrigger++ },
                        colors = navItemColors,
                        icon = { HomeNavGlyph(animationTrigger = homeTapTrigger) },
                        label = { Text(tr(R.string.main_activity_062)) }
                    )
                    NavigationBarItem(
                        selected = selectedTab == "instances" || selectedTab == "detail" || selectedTab == "downloads" || selectedTab == "serverSettings" || selectedTab == "mods" || selectedTab == "worlds",
                        onClick = {
                            // Come back to the downloads page only while that instance is still installing.
                            resetHiddenTerminalSequence()
                            selectedTab = if (selectedTab !in setOf("instances", "detail", "downloads", "serverSettings", "mods", "worlds") &&
                                lastServerTab == "downloads" && downloadInstanceId in downloads) "downloads" else "instances"
                            serverTapTrigger++
                        },
                        colors = navItemColors,
                        icon = {
                            ServerNavGlyph(
                                selected = selectedTab == "instances" || selectedTab == "detail" || selectedTab == "downloads" || selectedTab == "serverSettings" || selectedTab == "mods" || selectedTab == "worlds",
                                animationTrigger = serverTapTrigger
                            )
                        },
                        label = { Text(tr(R.string.main_activity_063)) }
                    )
                    NavigationBarItem(
                        selected = selectedTab == "tunnel",
                        onClick = { resetHiddenTerminalSequence(); selectedTab = "tunnel"; tunnelTapTrigger++ },
                        colors = navItemColors,
                        icon = {
                            // The globe turns once around its vertical axis when tapped.
                            androidx.compose.material3.Icon(
                                Icons.Filled.Public,
                                contentDescription = null,
                                modifier = Modifier.graphicsLayer { rotationY = tunnelRotation.value; cameraDistance = 12f * density }
                            )
                        },
                        label = { Text(tr(R.string.main_activity_064)) }
                    )
                    NavigationBarItem(
                        selected = selectedTab == "settings",
                        onClick = {
                            settingsAnimationRequested = true
                            settingsTapTrigger++
                            selectedTab = "settings"
                        },
                        colors = navItemColors,
                        icon = {
                            androidx.compose.material3.Icon(
                                Icons.Filled.Settings,
                                contentDescription = null,
                                modifier = Modifier.graphicsLayer { rotationZ = settingsRotation.value }
                            )
                        },
                        label = { Text(tr(R.string.main_activity_065)) }
                    )
            }
        }
    ) { contentPadding ->
    val terminalFocusManager = LocalFocusManager.current
    val terminalKeyboardController = LocalSoftwareKeyboardController.current
    AnimatedContent(
        targetState = selectedTab,
        transitionSpec = {
            when {
                targetState == "terminal" ->
                    (slideInHorizontally(animationSpec = tween(460, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { fullWidth -> fullWidth } +
                        fadeIn(animationSpec = tween(320))) togetherWith fadeOut(animationSpec = tween(180))
                initialState == "terminal" ->
                    fadeIn(animationSpec = tween(180)) togetherWith
                        (slideOutHorizontally(animationSpec = tween(460, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { fullWidth -> fullWidth } +
                            fadeOut(animationSpec = tween(320)))
                // Drilling into a sub-page (create instance -> core download, detail -> settings...) slides in
                // from the right; going back slides the other way. Switching between the main tabs stays a quick fade.
                tabDepth(targetState) > tabDepth(initialState) ->
                    (slideInHorizontally(animationSpec = tween(340, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { it / 4 } +
                        fadeIn(animationSpec = tween(300))) togetherWith
                        (slideOutHorizontally(animationSpec = tween(340, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { -it / 6 } +
                            fadeOut(animationSpec = tween(200)))
                tabDepth(targetState) < tabDepth(initialState) ->
                    (slideInHorizontally(animationSpec = tween(340, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { -it / 6 } +
                        fadeIn(animationSpec = tween(300))) togetherWith
                        (slideOutHorizontally(animationSpec = tween(340, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { it / 4 } +
                            fadeOut(animationSpec = tween(200)))
                else -> fadeIn(animationSpec = tween(140)) togetherWith fadeOut(animationSpec = tween(90))
            }
        },
        label = "bottom-navigation-content"
    ) { tab ->
    CompositionLocalProvider(
        LocalTextStyle provides MaterialTheme.typography.bodyLarge.copy(
            platformStyle = PlatformTextStyle(includeFontPadding = true)
        )
    ) {
    Column(
        modifier = if (tab == "terminal") Modifier.fillMaxSize().background(Color(0xFF101820)).windowInsetsPadding(WindowInsets.safeDrawing).padding(12.dp)
            .pointerInput(tab) { detectTapGestures { terminalFocusManager.clearFocus(force = true); terminalKeyboardController?.hide() } }
        else
            Modifier.fillMaxSize().padding(
                PaddingValues(
                    start = contentPadding.calculateLeftPadding(androidx.compose.ui.unit.LayoutDirection.Ltr),
                    top = contentPadding.calculateTopPadding(),
                    end = contentPadding.calculateRightPadding(androidx.compose.ui.unit.LayoutDirection.Ltr),
                    bottom = contentPadding.calculateBottomPadding()
                )
            ).consumeWindowInsets(PaddingValues(bottom = contentPadding.calculateBottomPadding()))
                .imePadding()
                .then(if (tab == "instances" || tab == "serverSettings" || tab == "mods" || tab == "worlds" || tab == "home" || tab == "settings" || tab == "tunnel") Modifier else Modifier.verticalScroll(detailPageScrollState))
                .then(if (tab == "home") Modifier.pointerInput(tab) {
                    detectTapGestures {
                        terminalFocusManager.clearFocus(force = true)
                        terminalKeyboardController?.hide()
                    }
                } else Modifier)
                // Swipe left/right between the three top-level pages (home, server list, settings).
                .then(if (tab == "home" || tab == "instances" || tab == "tunnel" || tab == "settings") Modifier.pointerInput(tab) {
                    var total = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { total = 0f },
                        onDragCancel = { total = 0f },
                        onDragEnd = {
                            val order = listOf("home", "instances", "tunnel", "settings")
                            val index = order.indexOf(tab)
                            if (total < -140f && index < order.lastIndex) selectedTab = order[index + 1]
                            else if (total > 140f && index > 0) selectedTab = order[index - 1]
                        }
                    ) { _, amount -> total += amount }
                } else Modifier)
                // Pages whose own list scrolls end flush with the navigation bar (their scroller pads its own bottom);
                // otherwise a 16dp strip of plain background shows above the bar.
                .padding(
                    start = 18.dp, end = 18.dp, top = 16.dp,
                    bottom = if (tab == "home" || tab == "settings" || tab == "instances" || tab == "tunnel" || tab == "mods") 0.dp else 16.dp
                ),
        verticalArrangement = Arrangement.spacedBy(if (tab == "terminal") 8.dp else 16.dp)
    ) {
        if (tab == "terminal") {
            val terminalScroll = rememberScrollState()
            LaunchedEffect(terminalOutput) {
                withFrameNanos { }
                terminalScroll.scrollTo(terminalScroll.maxValue)
            }
            Surface(Modifier.weight(1f).fillMaxWidth(), color = Color.Black) {
                Column(Modifier.fillMaxSize().verticalScroll(terminalScroll).padding(12.dp)) {
                    SelectionContainer {
                        Text(terminalOutput, color = Color(0xFF39E75F), style = MaterialTheme.typography.bodySmall.copy(platformStyle = PlatformTextStyle(includeFontPadding = true)))
                    }
                }
            }
            OutlinedTextField(
                value = terminalCommand,
                onValueChange = { terminalCommand = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(tr(R.string.main_activity_066), color = Color.White) },
                enabled = !isTerminalRunning,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { executeTerminalCommand(); terminalKeyboardController?.hide() }),
                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color(0xFFF1F5F9),
                    disabledTextColor = Color(0xFF9AA7B5),
                    focusedLabelColor = Color(0xFF8ED7A4),
                    unfocusedLabelColor = Color(0xFFCBD5E1),
                    cursorColor = Color(0xFF7BE0A0),
                    focusedBorderColor = Color(0xFF7BE0A0),
                    unfocusedBorderColor = Color(0xFF64748B)
                )
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { terminalOutput = "" },
                    enabled = !isTerminalRunning,
                    colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                ) { Text(tr(R.string.main_activity_067), color = Color.White) }
                OutlinedButton(onClick = {
                    copyToClipboard(context, "MC Server One terminal", terminalOutput)
                    AppSnackbar.show(tr(R.string.main_activity_068))
                }, colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = Color.White)) { Text(tr(R.string.main_activity_069), color = Color.White) }
                Button(
                    onClick = { executeTerminalCommand() },
                    enabled = !isTerminalRunning && terminalCommand.isNotBlank(),
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF267A4A),
                        contentColor = Color.White,
                        disabledContainerColor = Color(0xFF344454),
                        disabledContentColor = Color(0xFFB7C2CE)
                    )
                ) { Text(if (isTerminalRunning) tr(R.string.main_activity_070) else tr(R.string.main_activity_071), color = Color.White) }
            }
        }
        if (tab == "tunnel") {
            TunnelScreen(
                preferences,
                instanceId = selectedInstanceId.takeIf { isReady && instanceIds.isNotEmpty() && it.isNotBlank() },
                instanceName = preferences.getString("instance_name_$selectedInstanceId", selectedInstanceId) ?: selectedInstanceId,
                onPickServer = { showInstanceSheet = true },
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
        }
        if (tab == "home") {
            Text("MC Server One", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        } else if (tab == "settings") {
            Text(tr(R.string.main_activity_065), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        if (tab == "home") {
        HomeTab(this, tab, contentPadding)
        }
        if (tab == "detail") {
        DetailTab(this)
        }
        if (tab == "mods") {
            ModManagerScreen(
                treeUri = selectedTreeUri,
                folderName = preferences.getString("instance_folder_$configInstanceId", configInstanceId) ?: configInstanceId,
                core = preferences.getString("mc_core_$configInstanceId", null).orEmpty(),
                mcVersion = preferences.getString("mc_version_$configInstanceId", null)?.takeIf { it.isNotBlank() },
                loaderVariant = preferences.getString("mc_loader_$configInstanceId", null)?.takeIf { it.isNotBlank() },
                serverRunning = ServerRuntimeState.running && ServerRuntimeState.activeInstanceId == configInstanceId,
                onBack = { selectedTab = "detail" }
            )
        }
        if (tab == "worlds") {
            WorldManagerScreen(
                treeUri = selectedTreeUri,
                folderName = preferences.getString("instance_folder_$configInstanceId", configInstanceId) ?: configInstanceId,
                instanceId = configInstanceId,
                mcVersion = preferences.getString("mc_version_$configInstanceId", null)?.takeIf { it.isNotBlank() },
                onInstanceRestored = { folder, display ->
                    // 还原出的新实例：登记到实例列表，不改变当前选中的实例。
                    val updated = (instanceIds + folder).distinct().sorted()
                    instanceIds = updated
                    preferences.edit().putStringSet("instance_ids", updated.toSet())
                        .putString("instance_name_$folder", display).putString("instance_folder_$folder", folder).apply()
                },
                onBack = { selectedTab = "detail" }
            )
        }
        if (tab == "serverSettings") {
            ServerSettingsScreen(
                treeUri = selectedTreeUri,
                folderName = preferences.getString("instance_folder_$configInstanceId", configInstanceId) ?: configInstanceId,
                instanceId = configInstanceId,
                onBack = { selectedTab = "detail" }
            )
        }
        if (tab == "instances") {
        InstancesTab(this)
        }

        CoreDownloadSection(this, tab)
        if (tab == "settings") {
        SettingsTab(this, themeMode, themeColor)
        }
        HomeDialogs(this)


    }
    }
    }
    var lastSheetKey by remember { mutableStateOf("") }
    val currentSheetKey = if (selectionSheet.isNotEmpty()) selectionSheet else lastSheetKey
    SideEffect { if (selectionSheet.isNotEmpty()) lastSheetKey = selectionSheet }
    // Java 下载源选择器叠在 Java 管理面板之上（共存），不再替换它。
    var javaSourceOpen by remember { mutableStateOf(false) }
    val renderSheet: @Composable (String, Boolean, () -> Unit) -> Unit = { sheetKey, sheetVisible, dismissSheet ->
        BottomSelectionSheet(
            visible = sheetVisible,
            subtitle = if (sheetKey == "javaManage") tr(R.string.main_activity_336) + formatSize(javaSizes.values.sum()) else if (sheetKey == "globalSource") tr(R.string.main_activity_337) else null,
            title = when (sheetKey) {
                "core" -> tr(R.string.main_activity_338)
                "version" -> tr(R.string.main_activity_217)
                "loader" -> if (core == "Forge" || core == "NeoForge") tr(R.string.main_activity_226, core) else tr(R.string.main_activity_339)
                "build" -> tr(R.string.main_activity_230)
                "java" -> tr(R.string.main_activity_141)
                "javaSource" -> tr(R.string.main_activity_340)
                "appearance" -> tr(R.string.main_activity_255)
                "language" -> tr(R.string.settings_language)
                "javaManage" -> tr(R.string.main_activity_138)
                "globalSource" -> tr(R.string.main_activity_341)
                "downloads" -> tr(R.string.main_activity_342)
                else -> tr(R.string.main_activity_234)
            },
            onDismiss = dismissSheet,
            pinnedContent = {
                when (sheetKey) {
                    "version" -> Column {
                        val kbV = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
                        OutlinedTextField(
                            value = versionSearch,
                            onValueChange = { versionSearch = it; if (it.isBlank()) versionQuery = "" },
                            label = { Text(tr(R.string.main_activity_343)) },
                            placeholder = { Text(tr(R.string.main_activity_344)) },
                            supportingText = {
                                val count = availableVersions.count { isStableMcVersion(it) || showPreVersions }
                                Text(tr(R.string.main_activity_345, count) + if (versionQuery.isNotBlank()) tr(R.string.main_activity_346, versionQuery) else "")
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { versionQuery = versionSearch.trim(); kbV?.hide() }),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)
                        )
                        Row(
                            Modifier.fillMaxWidth().clickable { showPreVersions = !showPreVersions }.padding(horizontal = 20.dp),
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                        ) {
                            androidx.compose.material3.Checkbox(checked = showPreVersions, onCheckedChange = { showPreVersions = it })
                            Text(tr(R.string.main_activity_347))
                        }
                    }
                    "loader" -> Column {
                        val kbL = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
                        OutlinedTextField(
                            value = loaderSearch,
                            onValueChange = { loaderSearch = it; if (it.isBlank()) loaderQuery = "" },
                            label = { Text(if (core == "Forge" || core == "NeoForge") tr(R.string.main_activity_348, core) else tr(R.string.main_activity_349)) },
                            placeholder = { Text(tr(R.string.main_activity_350)) },
                            supportingText = { Text(tr(R.string.main_activity_345, loaderVersions.count { showPreLoaders || isStableLoaderVersion(it) })) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { loaderQuery = loaderSearch.trim(); kbL?.hide() }),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)
                        )
                        Row(
                            Modifier.fillMaxWidth().clickable { showPreLoaders = !showPreLoaders }.padding(horizontal = 20.dp),
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                        ) {
                            androidx.compose.material3.Checkbox(checked = showPreLoaders, onCheckedChange = { showPreLoaders = it })
                            Text(tr(R.string.main_activity_351))
                        }
                    }
                    "build" -> OutlinedTextField(
                        value = buildSearch,
                        onValueChange = { buildSearch = it },
                        label = { Text(tr(R.string.main_activity_352)) },
                        placeholder = { Text(tr(R.string.main_activity_353)) },
                        supportingText = { Text(tr(R.string.main_activity_354, paperBuilds.size)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)
                    )
                }
            }
        ) {
            if (sheetKey == "appearance") {
                item {
                    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(tr(R.string.main_activity_355), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("light" to tr(R.string.main_activity_251), "dark" to tr(R.string.main_activity_252), "system" to tr(R.string.main_activity_253)).forEach { (key, label) ->
                                androidx.compose.material3.FilterChip(
                                    selected = themeMode == key,
                                    onClick = { onThemeModeChange(key) },
                                    label = { Text(label) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Text(tr(R.string.main_activity_356), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                        val swatches = listOf(
                            "blue" to Color(0xFF3569B8), "green" to Color(0xFF24B86B), "purple" to Color(0xFF7656A8),
                            "red" to Color(0xFFBA3B42), "orange" to Color(0xFFB66A22), "teal" to Color(0xFF168477)
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            swatches.forEach { (key, color) ->
                                Box(
                                    Modifier.size(46.dp).clip(androidx.compose.foundation.shape.CircleShape).background(color).clickable { onThemeColorChange(key) },
                                    contentAlignment = androidx.compose.ui.Alignment.Center
                                ) {
                                    if (themeColor == key) androidx.compose.material3.Icon(Icons.Filled.Check, contentDescription = tr(R.string.main_activity_357), tint = Color.White)
                                }
                            }
                        }
                    }
                }
            } else if (sheetKey == "language") {
                item {
                    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            AppLanguage.SYSTEM to tr(R.string.language_system),
                            AppLanguage.ZH to tr(R.string.language_zh),
                            AppLanguage.EN to tr(R.string.language_en)
                        ).forEach { (key, label) ->
                            val current = AppLanguage.saved(context) == key
                            Surface(
                                onClick = {
                                    if (!current) {
                                        AppLanguage.save(context, key)
                                        McApp.refresh()
                                        selectionSheet = ""
                                        (context as? android.app.Activity)?.recreate()
                                    }
                                },
                                color = if (current) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    if (current) androidx.compose.material3.Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text(label, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                                }
                            }
                        }
                        Text(tr(R.string.language_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else if (sheetKey == "javaManage") {
                val needMajor = versionFor(selectedInstanceId)?.takeIf { it.isNotBlank() }?.let { recommendedJavaMajor(it) }
                if (needMajor != null && javaInstalled[needMajor] != true) {
                    item {
                        Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                            Text(tr(R.string.main_activity_358, needMajor), Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
                        }
                    }
                }
                items(SUPPORTED_JAVA_VERSIONS, key = { it }) { major ->
                    val running = javaInstallProgresses.containsKey(major)
                    val installed = javaInstalled[major] == true
                    val range = when (major) { 8 -> tr(R.string.main_activity_359); 17 -> "1.17 – 1.20.4"; 21 -> "1.20.5 – 1.21.x"; else -> tr(R.string.main_activity_360) }
                    Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f), shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Surface(
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                                    color = if (installed) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = androidx.compose.ui.Alignment.Center) {
                                        Text("$major", fontWeight = FontWeight.ExtraBold, color = if (installed) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Column(Modifier.weight(1f)) {
                                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("Java $major", fontWeight = FontWeight.SemiBold)
                                        if (major == needMajor) Text(tr(R.string.main_activity_361), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    Text(
                                        range + if (installed) tr(R.string.main_activity_362, formatSize(javaSizes[major] ?: 0L)) else "",
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                when {
                                    running -> Text("${((javaInstallProgresses[major] ?: 0f) * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                                    installed -> {
                                        Text(tr(R.string.main_activity_363), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                        Box {
                                            IconButton(onClick = { javaMenuFor = major }) {
                                                androidx.compose.material3.Icon(Icons.Filled.MoreVert, contentDescription = tr(R.string.main_activity_364, major))
                                            }
                                            androidx.compose.material3.DropdownMenu(expanded = javaMenuFor == major, onDismissRequest = { javaMenuFor = null }) {
                                                androidx.compose.material3.DropdownMenuItem(
                                                    text = { Text(tr(R.string.main_activity_365)) },
                                                    enabled = Build.VERSION.SDK_INT >= 29 && !ServerRuntimeState.running,
                                                    onClick = { javaMenuFor = null; startJavaInstall(major) }
                                                )
                                                androidx.compose.material3.DropdownMenuItem(
                                                    text = { Text(tr(R.string.main_activity_176)) },
                                                    enabled = !ServerRuntimeState.running,
                                                    onClick = { javaMenuFor = null; javaDeleteTarget = major }
                                                )
                                            }
                                        }
                                    }
                                    else -> OutlinedButton(onClick = { startJavaInstall(major) }, enabled = Build.VERSION.SDK_INT >= 29) { Text(tr(R.string.main_activity_366)) }
                                }
                            }
                            if (running) {
                                LinearProgressIndicator(progress = { javaInstallProgresses[major] ?: 0f }, modifier = Modifier.fillMaxWidth())
                                Text(javaInstallMessages[major].orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else if (!installed) {
                                val msg = javaInstallMessages[major].orEmpty()
                                if (msg.startsWith(tr(R.string.java_install_failed, ""))) Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { javaSourceOpen = true },
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f), shape = MaterialTheme.shapes.medium
                        ) {
                            Row(Modifier.padding(14.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                Text(tr(R.string.main_activity_264), Modifier.weight(1f))
                                Text(
                                    DownloadSources.shortLabel(selectedJavaSource),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium
                                )
                                androidx.compose.material3.Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (Build.VERSION.SDK_INT < 29) Text(tr(R.string.main_activity_367), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        Text(tr(R.string.main_activity_368), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else if (sheetKey == "downloads") {
                items(downloads.keys.sorted(), key = { it }) { dlId ->
                    val dl = downloads[dlId]
                    Surface(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { downloadTargetId = dlId; selectedTab = "downloads"; selectionSheet = "" },
                        color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.medium
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(preferences.getString("instance_name_$dlId", dlId) ?: dlId, maxLines = 1, modifier = Modifier.weight(1f), overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                Text(if (dl == null || dl.progress < 0f) tr(R.string.main_activity_369) else "${(dl.progress * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                            }
                            if (dl == null || dl.progress < 0f) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
                            else androidx.compose.material3.LinearProgressIndicator(progress = { dl.progress }, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            } else if (sheetKey == "version") {
                    val matches = availableVersions.filter {
                        (showPreVersions || isStableMcVersion(it)) &&
                            (versionQuery.isBlank() || it.startsWith(versionQuery, ignoreCase = true))
                    }
                    if (matches.isEmpty()) {
                        item { Text(tr(R.string.main_activity_370), color = MaterialTheme.colorScheme.error) }
                    } else {
                        items(matches, key = { it }) { version ->
                            Surface(
                                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable {
                                    selectedVersion = version
                                    versionSearch = ""; versionQuery = ""
                                    selectionSheet = ""
                                },
                                color = if (selectedVersion == version) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(version)
                                    if (selectedVersion == version) androidx.compose.material3.Icon(Icons.Filled.Check, contentDescription = tr(R.string.main_activity_371))
                                }
                            }
                        }
                    }
            } else {
                    val choices = when (sheetKey) {
                        "core" -> listOf("Vanilla", "Paper", "Fabric", "Forge", "NeoForge", "Quilt", "CatServer", "Arclight")
                        "loader" -> loaderVersions.filter { (showPreLoaders || isStableLoaderVersion(it)) && (loaderQuery.isBlank() || it.contains(loaderQuery, ignoreCase = true)) }
                        "build" -> paperBuilds.filter {
                            buildSearch.isBlank() || it.id.toString().contains(buildSearch.trim(), ignoreCase = true) ||
                                it.channel.contains(buildSearch.trim(), ignoreCase = true)
                        }.map { tr(R.string.main_activity_372, it.id, it.channel) }
                        "java" -> SUPPORTED_JAVA_VERSIONS.map { major ->
                            "Java $major" + if (versionFor(configInstanceId)?.isNotBlank() == true && major == recommendedJavaMajor(versionFor(configInstanceId))) tr(R.string.main_activity_373) else ""
                        }
                        "globalSource" -> listOf(tr(R.string.main_activity_374), tr(R.string.main_activity_035), tr(R.string.main_activity_375))
                        "javaSource" -> listOf(tr(R.string.main_activity_374), tr(R.string.main_activity_035), tr(R.string.main_activity_375))
                        else -> if (core in listOf("Vanilla", "Forge", "NeoForge")) listOf(tr(R.string.main_activity_374), tr(R.string.main_activity_035), tr(R.string.main_activity_375), tr(R.string.main_activity_233)) else listOf(tr(R.string.main_activity_374), tr(R.string.main_activity_035), tr(R.string.main_activity_233))
                    }
                    if ((sheetKey == "loader" || sheetKey == "build") && choices.isEmpty()) {
                        item { Text(tr(R.string.main_activity_376), color = MaterialTheme.colorScheme.error) }
                    }
                    fun isCurrentSource(choice: String): Boolean = when (sheetKey) {
                        "source" -> sourceKeyOf(choice) == downloadSource
                        "javaSource" -> sourceKeyOf(choice) == DownloadSources.normalize(selectedJavaSource)
                        "globalSource" -> sourceKeyOf(choice) == globalSource
                        else -> false
                    }
                    items(choices) { choice ->
                        val disabled = false
                        Surface(
                            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(enabled = !disabled) {
                                when (sheetKey) {
                                    "core" -> core = choice
                                    "javaSource" -> {
                                        selectedJavaSource = sourceKeyOf(choice)
                                        preferences.edit().putString("java_download_source", selectedJavaSource).apply()
                                    }
                                    "globalSource" -> {
                                        globalSource = sourceKeyOf(choice)
                                        // Broadcast: every download page switches to the global choice (their own picks can still differ later).
                                        downloadSource = globalSource
                                        selectedJavaSource = globalSource
                                        preferences.edit()
                                            .putString(DownloadSources.GLOBAL_PREF, globalSource)
                                            .putString("source", globalSource)
                                            .putString("java_download_source", globalSource)
                                            .putString("mod_source", globalSource)
                                            .apply()
                                        AppSnackbar.show(tr(R.string.main_activity_377) + DownloadSources.shortLabel(globalSource))
                                    }
                                    "java" -> Regex("Java (\\d+)").find(choice)?.groupValues?.get(1)?.toIntOrNull()?.let { major ->
                                        configuredJavaMajor = major
                                        preferences.edit().putInt("java_major_$configInstanceId", major).putBoolean("java_user_set_$configInstanceId", true).remove("java_ignore_incompat_$configInstanceId").apply()
                                    }
                                    "loader" -> selectedLoaderVersion = choice
                                    "build" -> selectedBuildId = Regex("Build (\\d+)").find(choice)?.groupValues?.get(1)?.toIntOrNull() ?: -1
                                    "source" -> {
                                        downloadSource = sourceKeyOf(choice)
                                        preferences.edit().putString("source", downloadSource).apply()
                                    }
                                }
                                dismissSheet()
                            },
                            color = if (isCurrentSource(choice)) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (sheetKey == "core") {
                                    CoreIcon(choice, size = 36)
                                }
                                if (isCurrentSource(choice)) {
                                    androidx.compose.material3.Icon(Icons.Filled.Check, contentDescription = tr(R.string.main_activity_378), tint = MaterialTheme.colorScheme.primary)
                                }
                                if (sheetKey == "core") {
                                    val coreDescription = when (choice) {
                                        "Vanilla" -> tr(R.string.main_activity_379)
                                        "Paper" -> tr(R.string.main_activity_380)
                                        "Fabric" -> tr(R.string.main_activity_381)
                                        "Forge" -> tr(R.string.main_activity_382)
                                        "NeoForge" -> tr(R.string.main_activity_383)
                                        "Quilt" -> tr(R.string.main_activity_384)
                                        "CatServer" -> tr(R.string.main_activity_385)
                                        "Arclight" -> tr(R.string.main_activity_386)
                                        else -> ""
                                    }
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            choice,
                                            color = if (disabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            coreDescription,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else if (sheetKey in listOf("source", "javaSource", "globalSource")) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(choice, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)
                                        val note = when (sourceKeyOf(choice)) {
                                            "official" -> tr(R.string.main_activity_387)
                                            "mirror" -> tr(R.string.main_activity_388)
                                            "custom" -> tr(R.string.main_activity_389)
                                            else -> if (sheetKey == "globalSource") tr(R.string.main_activity_390) else tr(R.string.main_activity_391)
                                        }
                                        Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                } else {
                                    Text(
                                        choice,
                                        modifier = Modifier.weight(1f),
                                        color = if (disabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
            }
        }
    }
    renderSheet(currentSheetKey, selectionSheet.isNotEmpty()) { selectionSheet = "" }
    renderSheet("javaSource", javaSourceOpen) { javaSourceOpen = false }
    if (showConsoleFullscreen) {
        Dialog(onDismissRequest = { showConsoleFullscreen = false }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = Color(0xFF121314),
                shape = MaterialTheme.shapes.large
            ) {
                Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(tr(R.string.main_activity_392), color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(if (ServerRuntimeState.running) tr(R.string.main_activity_393) else tr(R.string.main_activity_394), color = Color(0xFF9BAFC2), style = MaterialTheme.typography.bodySmall)
                        }
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = {
                            copyToClipboard(context, "MC Server One logs", consoleLines.joinToString("\n"))
                            AppSnackbar.show(tr(R.string.main_activity_068))
                        }) { Text(tr(R.string.main_activity_105)) }
                        TextButton(onClick = { ServerRuntimeState.clearLogs() }) { Text(tr(R.string.main_activity_106)) }
                        IconButton(onClick = { showConsoleFullscreen = false }) {
                            androidx.compose.material3.Icon(Icons.Filled.Close, contentDescription = tr(R.string.main_activity_395), tint = Color.White)
                        }
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        color = Color(0xFF121314),
                        shape = MaterialTheme.shapes.large,
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2E3033))
                    ) {
                        SelectionContainer {
                            Text(
                                consoleLines.joinToString("\n"),
                                modifier = Modifier.fillMaxSize().verticalScroll(fullscreenConsoleScroll).padding(12.dp),
                                style = MaterialTheme.typography.bodySmall.copy(platformStyle = PlatformTextStyle(includeFontPadding = true)),
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                color = Color(0xFF39E75F)
                            )
                        }
                    }
                    ConsoleCommandInputBar(
                        value = consoleCommand,
                        onValueChange = { consoleCommand = it },
                        enabled = ServerRuntimeState.running,
                        onSend = { sendConsoleCommand() },
                        fullscreen = true
                    )
                }
            }
        }
    }
    run {
        BottomSelectionSheet(
            visible = showInstanceSheet,
            title = tr(R.string.main_activity_170),
            subtitle = tr(R.string.main_activity_396),
            onDismiss = { showInstanceSheet = false }
        ) {
                if (instanceIds.isEmpty()) {
                    item { Text(tr(R.string.main_activity_397), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                items(instanceIds.sortedByDescending { (ServerRuntimeState.running || ServerRuntimeState.starting) && ServerRuntimeState.activeInstanceId == it }, key = { it }) { id ->
                    val displayName = preferences.getString("instance_name_$id", id) ?: id
                    val sheetCore = preferences.getString("mc_core_$id", null)
                    val sheetVersion = preferences.getString("mc_version_$id", null)
                    val sheetBuild = preferences.getInt("mc_build_$id", -1)
                    val sheetVersionLabel = buildList {
                        sheetCore?.takeIf { it.isNotBlank() }?.let { add(it) }
                        sheetVersion?.takeIf { it.isNotBlank() }?.let { add("Minecraft $it") }
                        if (sheetCore == "Paper" && sheetBuild >= 0) add("Build $sheetBuild")
                    }.joinToString(" · ").ifBlank { tr(R.string.main_activity_074) }
                    val isSelected = id == (ServerRuntimeState.activeInstanceId ?: selectedInstanceId)
                    Surface(
                        modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).clickable {
                            if (id != (ServerRuntimeState.activeInstanceId ?: selectedInstanceId) && (ServerRuntimeState.running || ServerRuntimeState.starting)) {
                                pendingInstanceId = id
                                showRunningSwitchDialog = true
                            } else {
                                selectedInstanceId = id
                                configInstanceId = id
                                instanceName = displayName
                                renameInstanceDraft = displayName
                                // Switch the visible metadata in the same frame as the instance selection.
                                installedVersionOwner = id
                                installedVersion = preferences.getString("mc_version_$id", null)
                                installedCore = preferences.getString("mc_core_$id", null)
                                installedBuild = preferences.getInt("mc_build_$id", -1).takeIf { it >= 0 }
                                preferences.edit().putString("selected_instance", id).apply()
                            }
                            showInstanceSheet = false
                        },
                        shape = MaterialTheme.shapes.large,
                        color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.Start,
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                        ) {
                            CoreIcon(sheetCore, size = 36)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(sheetVersionLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(id, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (isSelected) androidx.compose.material3.Icon(Icons.Filled.Check, contentDescription = tr(R.string.main_activity_398), tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
        }
    }
}
}
