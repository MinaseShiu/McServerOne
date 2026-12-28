package com.mcserverone.app

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Surface
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

private enum class WorldConfirm { DELETE_WORLD, RESTORE, DELETE_BACKUP, IMPORT_CHOICE }

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun WorldManagerScreen(
    treeUri: Uri?,
    folderName: String,
    instanceId: String,
    mcVersion: String? = null,
    onInstanceRestored: (folder: String, displayName: String) -> Unit = { _, _ -> },
    onBack: () -> Unit
) {
    var page by remember { mutableStateOf("main") }
    var openedWorld by remember { mutableStateOf<WorldProject?>(null) }
    // One handler for the whole download flow: detail -> list -> main.
    BackHandler(enabled = page == "download") {
        if (openedWorld != null) openedWorld = null else page = "main"
    }
    if (page == "download") {
        WorldDownloadScreen(treeUri, folderName, instanceId, mcVersion, openedWorld, { openedWorld = it }, onBack = { page = "main" })
        return
    }
    val context = LocalContext.current
    val appContext = context.applicationContext
    var tab by remember { mutableStateOf(0) }
    var worlds by remember { mutableStateOf<List<WorldInfo>>(emptyList()) }
    var backups by remember { mutableStateOf<List<BackupInfo>>(emptyList()) }
    var instanceBackups by remember { mutableStateOf<List<InstanceBackupInfo>>(emptyList()) }
    var sizes by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    var activeLevel by remember { mutableStateOf("world") }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf<WorldConfirm?>(null) }
    var targetWorld by remember { mutableStateOf<WorldInfo?>(null) }
    var targetBackup by remember { mutableStateOf<BackupInfo?>(null) }
    var pendingExportWorld by remember { mutableStateOf<WorldInfo?>(null) }
    var pendingExportBackup by remember { mutableStateOf<BackupInfo?>(null) }
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    val selectedBackups = remember { androidx.compose.runtime.mutableStateListOf<String>() }
    var confirmBatchDelete by remember { mutableStateOf(false) }
    BackHandler(enabled = selectedBackups.isNotEmpty() && page != "download") { selectedBackups.clear() }

    val locked = isServerInstanceLocked(instanceId)
    val online = ServerRuntimeState.isOnline && ServerRuntimeState.activeInstanceId == instanceId
    val busy = WorldTaskState.running

    fun rootOrThrow(): File {
        val uri = treeUri ?: throw IOException(tr(R.string.mod_screens_006))
        return resolveServerDirectory(appContext, uri, folderName)
    }

    LaunchedEffect(treeUri, folderName, WorldTaskState.doneCounter) {
        if (treeUri == null) { error = tr(R.string.mod_screens_006); loading = false; return@LaunchedEffect }
        try {
            val r = withContext(Dispatchers.IO) { resolveServerDirectory(appContext, treeUri, folderName) }
            val ws = withContext(Dispatchers.IO) { listWorlds(r) }
            worlds = ws
            activeLevel = withContext(Dispatchers.IO) { readActiveLevelName(r) }
            backups = withContext(Dispatchers.IO) { listBackups(r) }
            instanceBackups = withContext(Dispatchers.IO) { listInstanceBackups(r) }
            error = null
            loading = false
            // Sizes are slow over SAF, so they fill in one world at a time.
            for (w in ws) {
                val size = withContext(Dispatchers.IO) { dirsSize(r, w.dirs) }
                sizes = sizes + (w.folder to size)
            }
        } catch (e: Exception) {
            error = e.message ?: tr(R.string.world_screen_001)
            loading = false
        }
    }

    fun backupWorld(w: WorldInfo) {
        val started = runWorldTask(tr(R.string.world_screen_002, w.folder), instanceId) { report ->
            val r = rootOrThrow()
            val live = online && w.folder == activeLevel
            if (live) {
                report(-1f, tr(R.string.world_screen_003))
                sendServerCommand(appContext, "save-off")
                sendServerCommand(appContext, "save-all flush")
                delay(4000)
            }
            try {
                val name = createBackup(r, w.folder, w.dirs, null, report) { WorldTaskState.cancelRequested }
                tr(R.string.world_screen_004, name)
            } finally {
                if (live) sendServerCommand(appContext, "save-on")
            }
        }
        if (!started) AppSnackbar.show(tr(R.string.world_screen_005))
    }

    val exportWorldLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        val w = pendingExportWorld
        pendingExportWorld = null
        if (uri != null && w != null) {
            runWorldTask(tr(R.string.world_screen_006, w.folder), instanceId) { report ->
                val r = rootOrThrow()
                val out = appContext.contentResolver.openOutputStream(uri) ?: throw IOException(tr(R.string.world_screen_007))
                zipDirsTo(r, w.dirs, out, report) { WorldTaskState.cancelRequested }
                tr(R.string.world_screen_008, w.folder)
            }
        }
    }
    val exportBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        val b = pendingExportBackup
        pendingExportBackup = null
        if (uri != null && b != null) {
            runWorldTask(tr(R.string.world_screen_006, b.name), instanceId) { report ->
                val r = rootOrThrow()
                val src = File(backupsDirectory(r), b.name).takeIf { it.isFile } ?: throw IOException(tr(R.string.world_screen_009))
                report(-1f, tr(R.string.world_screen_010))
                src.inputStream().use { input ->
                    appContext.contentResolver.openOutputStream(uri)?.use { output -> input.copyTo(output) }
                        ?: throw IOException(tr(R.string.world_screen_007))
                }
                tr(R.string.world_screen_011, b.name)
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { pendingImportUri = uri; confirm = WorldConfirm.IMPORT_CHOICE }
    }

    fun startImport(uri: Uri, mode: String) {
        val doc = DocumentFile.fromSingleUri(appContext, uri)
        val displayName = (doc?.name ?: "imported-world").removeSuffix(".zip").removeSuffix(".ZIP")
        val size = doc?.length() ?: 1L
        launchImportTask(tr(R.string.world_screen_012), instanceId, { rootOrThrow() }, mode) { _ ->
            ImportSource({ appContext.contentResolver.openInputStream(uri) ?: throw IOException(tr(R.string.world_screen_013)) }, size, displayName)
        }
    }

    // ---- confirmations
    val importUri = pendingImportUri
    if (confirm == WorldConfirm.IMPORT_CHOICE && importUri != null) {
        AlertDialog(
            onDismissRequest = { confirm = null; pendingImportUri = null },
            title = { Text(tr(R.string.world_screen_014)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(tr(R.string.world_screen_015, activeLevel))
                    Text(tr(R.string.world_screen_016), style = MaterialTheme.typography.bodySmall)
                    Text(tr(R.string.world_screen_017, activeLevel), style = MaterialTheme.typography.bodySmall)
                    Text(tr(R.string.world_screen_018), style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = { confirm = null; pendingImportUri = null; startImport(importUri, "switch") }) { Text(tr(R.string.world_screen_019)) }
                    TextButton(onClick = { confirm = null; pendingImportUri = null; startImport(importUri, "replace") }) { Text(tr(R.string.world_screen_020)) }
                    TextButton(onClick = { confirm = null; pendingImportUri = null; startImport(importUri, "only") }) { Text(tr(R.string.world_screen_021)) }
                }
            },
            dismissButton = { TextButton(onClick = { confirm = null; pendingImportUri = null }) { Text(tr(R.string.mod_screens_066)) } }
        )
    }
    val cw = targetWorld
    val cb = targetBackup
    if (confirm == WorldConfirm.DELETE_WORLD && cw != null) {
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(tr(R.string.world_screen_022)) },
            text = { Text(tr(R.string.world_screen_023, cw.folder)) },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    runWorldTask(tr(R.string.world_screen_024, cw.folder), instanceId) { _ ->
                        deleteWorldDirs(rootOrThrow(), cw.dirs)
                        tr(R.string.world_screen_025, cw.folder)
                    }
                }) { Text(tr(R.string.mod_screens_054), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text(tr(R.string.mod_screens_066)) } }
        )
    }
    if (confirm == WorldConfirm.RESTORE && cb != null) {
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(tr(R.string.world_screen_026)) },
            text = { Text(tr(R.string.world_screen_027, cb.name)) },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    runWorldTask(tr(R.string.world_screen_028, cb.name), instanceId) { report ->
                        val r = rootOrThrow()
                        val src = File(backupsDirectory(r), cb.name).takeIf { it.isFile } ?: throw IOException(tr(R.string.world_screen_009))
                        val written = extractWorlds(r, { src.inputStream() }, src.length(), cb.worldName ?: "world", true, report) { WorldTaskState.cancelRequested }
                        tr(R.string.world_screen_029) + written.joinToString(tr(R.string.server_runtime_service_029))
                    }
                }) { Text(tr(R.string.simple_server_settings_046)) }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text(tr(R.string.mod_screens_066)) } }
        )
    }
    if (confirmBatchDelete) {
        val names = selectedBackups.toList()
        AlertDialog(
            onDismissRequest = { confirmBatchDelete = false },
            title = { Text(tr(R.string.world_screen_030)) },
            text = { Text(tr(R.string.world_screen_031, names.size)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmBatchDelete = false
                    selectedBackups.clear()
                    runWorldTask(tr(R.string.world_screen_030), instanceId) { _ ->
                        val dir = backupsDirectory(rootOrThrow())
                        var n = 0
                        names.forEach { if (File(dir, it).delete()) n++ }
                        tr(R.string.world_screen_032, n)
                    }
                }) { Text(tr(R.string.mod_screens_054), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmBatchDelete = false }) { Text(tr(R.string.mod_screens_066)) } }
        )
    }
    if (confirm == WorldConfirm.DELETE_BACKUP && cb != null) {
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(tr(R.string.world_screen_030)) },
            text = { Text(tr(R.string.world_screen_033, cb.name)) },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    runWorldTask(tr(R.string.world_screen_030), instanceId) { _ ->
                        val f = File(backupsDirectory(rootOrThrow()), cb.name)
                        if (!f.isFile || !f.delete()) throw IOException(tr(R.string.world_screen_034))
                        tr(R.string.world_screen_025, cb.name)
                    }
                }) { Text(tr(R.string.mod_screens_054), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text(tr(R.string.mod_screens_066)) } }
        )
    }

    var backupKind by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(0) }
    val importBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val doc = androidx.documentfile.provider.DocumentFile.fromSingleUri(appContext, uri)
            val fileName = doc?.name ?: "imported.zip"
            val size = doc?.length() ?: 0L
            runWorldTask(tr(R.string.ib_task_import, fileName), instanceId) { report ->
                val saved = importInstanceBackup(
                    backupsDirectory(rootOrThrow()), fileName,
                    { appContext.contentResolver.openInputStream(uri) ?: throw IOException(tr(R.string.world_screen_013)) },
                    size, report, tr(R.string.world_backup_import_invalid), { isWorldBackupZip(it) }
                ) { WorldTaskState.cancelRequested }
                tr(R.string.ib_import_done, saved.name)
            }
        }
    }

    Column(
        Modifier.fillMaxSize().pointerInput(Unit) {
            var total = 0f
            detectHorizontalDragGestures(
                onDragStart = { total = 0f },
                onDragCancel = { total = 0f },
                onDragEnd = { if (total < -120f) tab = minOf(tab + 1, 2) else if (total > 120f) tab = maxOf(tab - 1, 0) }
            ) { _, amount -> total += amount }
        },
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(tr(R.string.world_screen_035), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            BackIconButton(onClick = onBack)
        }

        WorldTaskCard(instanceId)

        androidx.compose.material3.ScrollableTabRow(selectedTabIndex = tab, edgePadding = 0.dp) {
            Tab(selected = tab == 0, onClick = { tab = 0; selectedBackups.clear() }, text = { Text(tr(R.string.world_screen_036, worlds.size)) })
            Tab(selected = tab == 1, onClick = { tab = 1; selectedBackups.clear() }, text = { Text(tr(R.string.tab_backups, backups.size + instanceBackups.size), maxLines = 1, softWrap = false) })
            Tab(selected = tab == 2, onClick = { tab = 2; selectedBackups.clear() }, text = { Text(tr(R.string.tab_backup_settings), maxLines = 1, softWrap = false) })
        }

        if (loading) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else if (error != null) {
            Text(error.orEmpty(), color = MaterialTheme.colorScheme.error)
        } else {
          AnimatedContent(
            targetState = tab,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = {
                val dir = if (targetState > initialState) 1 else -1
                (slideInHorizontally(tween(260)) { it * dir } + fadeIn(tween(260))) togetherWith
                    (slideOutHorizontally(tween(260)) { -it * dir } + fadeOut(tween(160)))
            },
            label = "world-tab"
          ) { currentTab ->
           if (currentTab == 0) {
            LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Button(onClick = { page = "download" }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(tr(R.string.world_screen_037)) }
                }
                item {
                    OutlinedButton(
                        onClick = { importLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) },
                        enabled = !busy && !locked, modifier = Modifier.fillMaxWidth()
                    ) { Text(tr(R.string.world_screen_038)) }
                }
                if (worlds.isEmpty()) item {
                    Text(tr(R.string.world_screen_039), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                items(worlds.sortedByDescending { it.folder == activeLevel }, key = { it.folder }) { w ->
                    Card(Modifier.fillMaxWidth().animateItem().animateContentSize(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(w.folder, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                if (w.folder == activeLevel) Text(tr(R.string.world_screen_040), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                            }
                            val info = buildList {
                                w.version?.let { add(tr(R.string.world_screen_041, it)) }
                                w.lastPlayed?.let { add(tr(R.string.world_screen_042, formatDateTime(it))) }
                                add(tr(R.string.world_screen_043) + (sizes[w.folder]?.let { formatBytes(it) } ?: tr(R.string.world_screen_044)))
                            }
                            Text(info.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (w.seed != null) Text(tr(R.string.world_screen_045, w.seed), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (w.extraDirs.isNotEmpty()) Text(tr(R.string.world_screen_046) + w.dirs.joinToString(tr(R.string.server_runtime_service_029)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (w.folder != activeLevel) {
                                Button(
                                    onClick = {
                                        // Instant, so it skips the global task state (which would grey out every button for a blink).
                                        scope.launch {
                                            val ok = runCatching { withContext(Dispatchers.IO) { setActiveWorld(rootOrThrow(), w.folder) } }
                                            if (ok.isSuccess) {
                                                activeLevel = w.folder
                                                AppSnackbar.show(tr(R.string.world_screen_047, w.folder))
                                            } else AppSnackbar.show(tr(R.string.world_screen_048, ok.exceptionOrNull()?.message))
                                        }
                                    },
                                    enabled = !busy && !locked, modifier = Modifier.fillMaxWidth()
                                ) { Text(tr(R.string.world_screen_019)) }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(onClick = { backupWorld(w) }, enabled = !busy, modifier = Modifier.weight(1f)) { Text(tr(R.string.world_screen_049)) }
                                OutlinedButton(onClick = { pendingExportWorld = w; exportWorldLauncher.launch("${w.folder}.zip") }, enabled = !busy, modifier = Modifier.weight(1f)) { Text(tr(R.string.world_screen_050)) }
                                OutlinedButton(onClick = { targetWorld = w; confirm = WorldConfirm.DELETE_WORLD }, enabled = !busy && !locked, modifier = Modifier.weight(1f)) {
                                    Text(tr(R.string.mod_screens_054), color = if (!busy && !locked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f))
                                }
                            }
                        }
                    }
                }
            }
        } else if (currentTab == 1) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            BackupKindSwitch(backupKind, listOf(tr(R.string.backup_kind_world, backups.size), tr(R.string.backup_kind_instance, instanceBackups.size))) { backupKind = it; selectedBackups.clear() }
            if (backupKind == 0) Column(Modifier.weight(1f).fillMaxWidth()) {
            androidx.compose.animation.AnimatedVisibility(visible = selectedBackups.isNotEmpty()) {
                Column {
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.IconButton(onClick = { selectedBackups.clear() }) {
                                androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.Close, contentDescription = tr(R.string.mod_screens_050))
                            }
                            Text(tr(R.string.mod_screens_051, selectedBackups.size), Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                            TextButton(onClick = {
                                if (selectedBackups.size == backups.size) selectedBackups.clear()
                                else { selectedBackups.clear(); selectedBackups.addAll(backups.map { it.name }) }
                            }) { Text(tr(R.string.mod_screens_052)) }
                            androidx.compose.material3.IconButton(onClick = { confirmBatchDelete = true }, enabled = !busy) {
                                androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.Delete, contentDescription = tr(R.string.mod_screens_054), tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                    androidx.compose.foundation.layout.Spacer(Modifier.height(10.dp))
                }
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { AutoBackupCard(instanceId) }
                item {
                    BackupCountRow(backups.size, backups.sumOf { it.size }, !busy) {
                        importBackupLauncher.launch(arrayOf("application/zip", "application/octet-stream", "application/x-zip-compressed"))
                    }
                }
                if (backups.isEmpty()) item {
                    Text(tr(R.string.world_screen_051), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                items(backups, key = { it.name }) { b ->
                    val picked = b.name in selectedBackups
                    val inSelect = selectedBackups.isNotEmpty()
                    BackupItemCard(
                        title = b.worldName ?: b.name,
                        core = b.core,
                        size = b.size,
                        meta = formatDateTime(b.modified) +
                            when (b.kind) { "auto" -> tr(R.string.world_screen_052); "prerestore" -> tr(R.string.world_screen_053); else -> "" },
                        selected = picked,
                        onClick = { if (inSelect) { if (picked) selectedBackups.remove(b.name) else selectedBackups.add(b.name) } },
                        onLongClick = { if (!busy && !picked) selectedBackups.add(b.name) },
                        showMenu = !inSelect
                    ) { close ->
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text(tr(R.string.simple_server_settings_046)) }, enabled = !busy && !locked,
                            onClick = { close(); targetBackup = b; confirm = WorldConfirm.RESTORE })
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text(tr(R.string.world_screen_050)) }, enabled = !busy,
                            onClick = { close(); pendingExportBackup = b; exportBackupLauncher.launch(b.name) })
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text(tr(R.string.mod_screens_054), color = MaterialTheme.colorScheme.error) }, enabled = !busy,
                            onClick = { close(); targetBackup = b; confirm = WorldConfirm.DELETE_BACKUP })
                    }
                }
            }
            }
            else Box(Modifier.weight(1f).fillMaxWidth()) { InstanceBackupTab(
                instanceId = instanceId,
                backups = instanceBackups,
                busy = busy,
                locked = locked,
                online = online,
                rootOrThrow = { rootOrThrow() },
                onInstanceRestored = onInstanceRestored
            ) }
            }
        } else {
            BackupSettingsTab(instanceId) { rootOrThrow() }
        }
          }
        }
    }
}

@Composable
private fun AutoBackupCard(instanceId: String) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("download_settings", android.content.Context.MODE_PRIVATE) }
    var settings by remember { mutableStateOf(autoBackupSettings(prefs, instanceId)) }
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(tr(R.string.world_screen_054), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(tr(R.string.world_screen_055), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            androidx.compose.material3.Switch(checked = settings.enabled, onCheckedChange = { prefs.edit().putBoolean("world_auto_enabled_$instanceId", it).apply(); settings = autoBackupSettings(prefs, instanceId) })
        }
    }
}

/** “设置”标签：自动备份的各项选项 + 备份存放位置。 */
@Composable
private fun BackupSettingsTab(instanceId: String, rootOrThrow: () -> File) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("download_settings", android.content.Context.MODE_PRIVATE) }
    var settings by remember { mutableStateOf(autoBackupSettings(prefs, instanceId)) }
    fun refresh() { settings = autoBackupSettings(prefs, instanceId) }
    val on = settings.enabled
    var worldPath by remember { mutableStateOf<String?>(null) }
    var instancePath by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(instanceId) {
        withContext(Dispatchers.IO) {
            runCatching { val r = rootOrThrow(); worldPath = backupsDirectory(r).absolutePath; instancePath = instanceBackupsDirectory(r).absolutePath }
        }
    }
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tr(R.string.world_screen_056), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (!on) Text(tr(R.string.backup_settings_off_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
                    AutoToggle(tr(R.string.world_screen_057), settings.onStart, on) { prefs.edit().putBoolean("world_auto_on_start_$instanceId", it).apply(); refresh() }
                    AutoToggle(tr(R.string.world_screen_058), settings.onStop, on) { prefs.edit().putBoolean("world_auto_on_stop_$instanceId", it).apply(); refresh() }
                    Text(tr(R.string.world_screen_059), fontWeight = FontWeight.SemiBold)
                    ChoiceRow(
                        listOf(0 to tr(R.string.tunnel_screen_079), 30 to tr(R.string.world_screen_060), 60 to tr(R.string.world_screen_061), 180 to tr(R.string.world_screen_062), 360 to tr(R.string.world_screen_063)),
                        settings.intervalMinutes, on
                    ) { prefs.edit().putInt("world_auto_interval_$instanceId", it).apply(); refresh() }
                    Text(tr(R.string.world_screen_064), fontWeight = FontWeight.SemiBold)
                    ChoiceRow(listOf(3 to "3", 5 to "5", 10 to "10", 20 to "20"), settings.keep, on) {
                        prefs.edit().putInt("world_auto_keep_$instanceId", it).apply(); refresh()
                    }
                    Text(tr(R.string.world_screen_065), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr(R.string.backup_location_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(tr(R.string.backup_location_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    listOf(tr(R.string.backup_location_world) to worldPath, tr(R.string.backup_location_instance) to instancePath).forEach { (label, path) ->
                        if (path != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(label, fontWeight = FontWeight.SemiBold)
                                    Text(path, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                TextButton(onClick = {
                                    val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                    cm.setPrimaryClip(android.content.ClipData.newPlainText("path", path))
                                    AppSnackbar.show(tr(R.string.backup_location_copied))
                                }) { Text(tr(R.string.backup_location_copy)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AutoToggle(title: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
        androidx.compose.material3.Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ChoiceRow(options: List<Pair<Int, String>>, selected: Int, enabled: Boolean = true, onSelect: (Int) -> Unit) {
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { (value, label) ->
            androidx.compose.material3.FilterChip(selected = selected == value, onClick = { onSelect(value) }, enabled = enabled, label = { Text(label) })
        }
    }
}
