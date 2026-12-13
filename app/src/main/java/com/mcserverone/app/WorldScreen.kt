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
        val uri = treeUri ?: throw IOException("请先选择服务器存储位置")
        return resolveServerDirectory(appContext, uri, folderName)
    }

    LaunchedEffect(treeUri, folderName, WorldTaskState.doneCounter) {
        if (treeUri == null) { error = "请先选择服务器存储位置"; loading = false; return@LaunchedEffect }
        try {
            val r = withContext(Dispatchers.IO) { resolveServerDirectory(appContext, treeUri, folderName) }
            val ws = withContext(Dispatchers.IO) { listWorlds(r) }
            worlds = ws
            activeLevel = withContext(Dispatchers.IO) { readActiveLevelName(r) }
            backups = withContext(Dispatchers.IO) { listBackups(r) }
            error = null
            loading = false
            // Sizes are slow over SAF, so they fill in one world at a time.
            for (w in ws) {
                val size = withContext(Dispatchers.IO) { dirsSize(r, w.dirs) }
                sizes = sizes + (w.folder to size)
            }
        } catch (e: Exception) {
            error = e.message ?: "读取世界失败"
            loading = false
        }
    }

    fun backupWorld(w: WorldInfo) {
        val started = runWorldTask("备份 ${w.folder}", instanceId) { report ->
            val r = rootOrThrow()
            val live = online && w.folder == activeLevel
            if (live) {
                report(-1f, "正在让服务器保存世界…")
                sendServerCommand(appContext, "save-off")
                sendServerCommand(appContext, "save-all flush")
                delay(4000)
            }
            try {
                val name = createBackup(r, w.folder, w.dirs, null, report) { WorldTaskState.cancelRequested }
                "已备份：backups/$name"
            } finally {
                if (live) sendServerCommand(appContext, "save-on")
            }
        }
        if (!started) AppSnackbar.show("已有任务正在进行")
    }

    val exportWorldLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        val w = pendingExportWorld
        pendingExportWorld = null
        if (uri != null && w != null) {
            runWorldTask("导出 ${w.folder}", instanceId) { report ->
                val r = rootOrThrow()
                val out = appContext.contentResolver.openOutputStream(uri) ?: throw IOException("无法写入目标文件")
                zipDirsTo(r, w.dirs, out, report) { WorldTaskState.cancelRequested }
                "已导出 ${w.folder}.zip"
            }
        }
    }
    val exportBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        val b = pendingExportBackup
        pendingExportBackup = null
        if (uri != null && b != null) {
            runWorldTask("导出 ${b.name}", instanceId) { report ->
                val r = rootOrThrow()
                val src = File(backupsDirectory(r), b.name).takeIf { it.isFile } ?: throw IOException("备份文件不存在")
                report(-1f, "正在复制…")
                src.inputStream().use { input ->
                    appContext.contentResolver.openOutputStream(uri)?.use { output -> input.copyTo(output) }
                        ?: throw IOException("无法写入目标文件")
                }
                "已导出 ${b.name}"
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
        launchImportTask("导入世界", instanceId, { rootOrThrow() }, mode) { _ ->
            ImportSource({ appContext.contentResolver.openInputStream(uri) ?: throw IOException("无法读取压缩包") }, size, displayName)
        }
    }

    // ---- confirmations
    val importUri = pendingImportUri
    if (confirm == WorldConfirm.IMPORT_CHOICE && importUri != null) {
        AlertDialog(
            onDismissRequest = { confirm = null; pendingImportUri = null },
            title = { Text("导入后怎么处理？") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("服务器同一时间只会使用一个世界（当前：$activeLevel）。")
                    Text("• 设为当前世界：与现有世界共存，导入后服务器改用它。", style = MaterialTheme.typography.bodySmall)
                    Text("• 替换当前世界：用它覆盖“$activeLevel”，覆盖前自动备份。", style = MaterialTheme.typography.bodySmall)
                    Text("• 仅导入：只放进服务器，不切换。", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = { confirm = null; pendingImportUri = null; startImport(importUri, "switch") }) { Text("设为当前世界") }
                    TextButton(onClick = { confirm = null; pendingImportUri = null; startImport(importUri, "replace") }) { Text("替换当前世界") }
                    TextButton(onClick = { confirm = null; pendingImportUri = null; startImport(importUri, "only") }) { Text("仅导入") }
                }
            },
            dismissButton = { TextButton(onClick = { confirm = null; pendingImportUri = null }) { Text("取消") } }
        )
    }
    val cw = targetWorld
    val cb = targetBackup
    if (confirm == WorldConfirm.DELETE_WORLD && cw != null) {
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("删除世界") },
            text = { Text("将永久删除世界“${cw.folder}”及其下界、末地文件夹，无法恢复。建议先备份。确定删除吗？") },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    runWorldTask("删除 ${cw.folder}", instanceId) { _ ->
                        deleteWorldDirs(rootOrThrow(), cw.dirs)
                        "已删除 ${cw.folder}"
                    }
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("取消") } }
        )
    }
    if (confirm == WorldConfirm.RESTORE && cb != null) {
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("还原备份") },
            text = { Text("将用“${cb.name}”覆盖同名世界。覆盖前会先把当前世界自动备份一份（带 prerestore 标记），确定继续吗？") },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    runWorldTask("还原 ${cb.name}", instanceId) { report ->
                        val r = rootOrThrow()
                        val src = File(backupsDirectory(r), cb.name).takeIf { it.isFile } ?: throw IOException("备份文件不存在")
                        val written = extractWorlds(r, { src.inputStream() }, src.length(), cb.worldName ?: "world", true, report) { WorldTaskState.cancelRequested }
                        "已还原：" + written.joinToString("、")
                    }
                }) { Text("还原") }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("取消") } }
        )
    }
    if (confirmBatchDelete) {
        val names = selectedBackups.toList()
        AlertDialog(
            onDismissRequest = { confirmBatchDelete = false },
            title = { Text("删除备份") },
            text = { Text("确定删除选中的 ${names.size} 个备份吗？此操作无法撤销。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmBatchDelete = false
                    selectedBackups.clear()
                    runWorldTask("删除备份", instanceId) { _ ->
                        val dir = backupsDirectory(rootOrThrow())
                        var n = 0
                        names.forEach { if (File(dir, it).delete()) n++ }
                        "已删除 $n 个备份"
                    }
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmBatchDelete = false }) { Text("取消") } }
        )
    }
    if (confirm == WorldConfirm.DELETE_BACKUP && cb != null) {
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("删除备份") },
            text = { Text("确定删除备份“${cb.name}”吗？") },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    runWorldTask("删除备份", instanceId) { _ ->
                        val f = File(backupsDirectory(rootOrThrow()), cb.name)
                        if (!f.isFile || !f.delete()) throw IOException("无法删除备份")
                        "已删除 ${cb.name}"
                    }
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("取消") } }
        )
    }

    Column(
        Modifier.fillMaxSize().pointerInput(Unit) {
            var total = 0f
            detectHorizontalDragGestures(
                onDragStart = { total = 0f },
                onDragCancel = { total = 0f },
                onDragEnd = { if (total < -120f) tab = 1 else if (total > 120f) tab = 0 }
            ) { _, amount -> total += amount }
        },
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("世界与备份", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            TextButton(onClick = onBack) { Text("返回") }
        }

        WorldTaskCard(instanceId)

        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0; selectedBackups.clear() }, text = { Text("世界 ${worlds.size}") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("备份 ${backups.size}") })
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
                    Button(onClick = { page = "download" }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("下载世界（CurseForge）") }
                }
                item {
                    OutlinedButton(
                        onClick = { importLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) },
                        enabled = !busy && !locked, modifier = Modifier.fillMaxWidth()
                    ) { Text("导入世界（zip 压缩包）") }
                }
                if (worlds.isEmpty()) item {
                    Text("还没有世界。启动一次服务器会自动生成，或者导入一个存档。", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                items(worlds.sortedByDescending { it.folder == activeLevel }, key = { it.folder }) { w ->
                    Card(Modifier.fillMaxWidth().animateItem().animateContentSize(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(w.folder, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                if (w.folder == activeLevel) Text("当前世界", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                            }
                            val info = buildList {
                                w.version?.let { add("版本 $it") }
                                w.lastPlayed?.let { add("最后游玩 ${formatDateTime(it)}") }
                                add("大小 " + (sizes[w.folder]?.let { formatBytes(it) } ?: "计算中…"))
                            }
                            Text(info.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (w.seed != null) Text("种子 ${w.seed}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (w.extraDirs.isNotEmpty()) Text("包含：" + w.dirs.joinToString("、"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (w.folder != activeLevel) {
                                Button(
                                    onClick = {
                                        // Instant, so it skips the global task state (which would grey out every button for a blink).
                                        scope.launch {
                                            val ok = runCatching { withContext(Dispatchers.IO) { setActiveWorld(rootOrThrow(), w.folder) } }
                                            if (ok.isSuccess) {
                                                activeLevel = w.folder
                                                AppSnackbar.show("已将当前世界设为 ${w.folder}，下次启动生效")
                                            } else AppSnackbar.show("切换失败：${ok.exceptionOrNull()?.message}")
                                        }
                                    },
                                    enabled = !busy && !locked, modifier = Modifier.fillMaxWidth()
                                ) { Text("设为当前世界") }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(onClick = { backupWorld(w) }, enabled = !busy, modifier = Modifier.weight(1f)) { Text("备份") }
                                OutlinedButton(onClick = { pendingExportWorld = w; exportWorldLauncher.launch("${w.folder}.zip") }, enabled = !busy, modifier = Modifier.weight(1f)) { Text("导出") }
                                OutlinedButton(onClick = { targetWorld = w; confirm = WorldConfirm.DELETE_WORLD }, enabled = !busy && !locked, modifier = Modifier.weight(1f)) {
                                    Text("删除", color = if (!busy && !locked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f))
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
            androidx.compose.animation.AnimatedVisibility(visible = selectedBackups.isNotEmpty()) {
                Column {
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.IconButton(onClick = { selectedBackups.clear() }) {
                                androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.Close, contentDescription = "退出")
                            }
                            Text("已选择 ${selectedBackups.size} 项", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                            TextButton(onClick = {
                                if (selectedBackups.size == backups.size) selectedBackups.clear()
                                else { selectedBackups.clear(); selectedBackups.addAll(backups.map { it.name }) }
                            }) { Text("全选") }
                            androidx.compose.material3.IconButton(onClick = { confirmBatchDelete = true }, enabled = !busy) {
                                androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.Delete, contentDescription = "删除", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                    androidx.compose.foundation.layout.Spacer(Modifier.height(10.dp))
                }
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { AutoBackupCard(instanceId) }
                if (backups.isEmpty()) item {
                    Text("还没有备份。在“世界”里点备份即可，备份文件保存在实例目录的 backups 文件夹。", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                items(backups, key = { it.name }) { b ->
                    val picked = b.name in selectedBackups
                    val inSelect = selectedBackups.isNotEmpty()
                    Card(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).combinedClickable(
                            onClick = { if (inSelect) { if (picked) selectedBackups.remove(b.name) else selectedBackups.add(b.name) } },
                            onLongClick = { if (!busy && !picked) selectedBackups.add(b.name) }
                        ),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = if (picked)
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f).compositeOver(MaterialTheme.colorScheme.surfaceContainerLow)
                            else MaterialTheme.colorScheme.surfaceContainerLow)
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(b.name, fontWeight = FontWeight.SemiBold, maxLines = 2)
                            Text(
                                formatDateTime(b.modified) + " · " + formatBytes(b.size) +
                                    when (b.kind) { "auto" -> " · 自动备份"; "prerestore" -> " · 还原前备份"; else -> "" },
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (!inSelect) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(onClick = { targetBackup = b; confirm = WorldConfirm.RESTORE }, enabled = !busy && !locked, modifier = Modifier.weight(1f)) { Text("还原") }
                                OutlinedButton(onClick = { pendingExportBackup = b; exportBackupLauncher.launch(b.name) }, enabled = !busy, modifier = Modifier.weight(1f)) { Text("导出") }
                                OutlinedButton(onClick = { targetBackup = b; confirm = WorldConfirm.DELETE_BACKUP }, enabled = !busy, modifier = Modifier.weight(1f)) {
                                    Text("删除", color = if (!busy) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f))
                                }
                            }
                        }
                    }
                }
            }
            }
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
    var expanded by remember { mutableStateOf(false) }
    fun refresh() { settings = autoBackupSettings(prefs, instanceId) }
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("自动备份", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("自动备份当前世界，只保留最近几份，不会动手动备份。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                androidx.compose.material3.Switch(checked = settings.enabled, onCheckedChange = { prefs.edit().putBoolean("world_auto_enabled_$instanceId", it).apply(); refresh() })
            }
            androidx.compose.animation.AnimatedVisibility(visible = settings.enabled) {
              Column {
                Row(
                    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { expanded = !expanded }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("自动备份选项", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    androidx.compose.material3.Icon(
                        Icons.Filled.KeyboardArrowDown, contentDescription = null,
                        modifier = Modifier.graphicsLayer { rotationZ = if (expanded) 180f else 0f }
                    )
                }
                androidx.compose.animation.AnimatedVisibility(visible = expanded) {
                Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AutoToggle("每次启动前备份", settings.onStart) { prefs.edit().putBoolean("world_auto_on_start_$instanceId", it).apply(); refresh() }
                    AutoToggle("关服后备份", settings.onStop) { prefs.edit().putBoolean("world_auto_on_stop_$instanceId", it).apply(); refresh() }
                    Text("运行中定时备份", fontWeight = FontWeight.SemiBold)
                    ChoiceRow(
                        listOf(0 to "关闭", 30 to "30 分钟", 60 to "1 小时", 180 to "3 小时", 360 to "6 小时"),
                        settings.intervalMinutes
                    ) { prefs.edit().putInt("world_auto_interval_$instanceId", it).apply(); refresh() }
                    Text("保留最近几份自动备份", fontWeight = FontWeight.SemiBold)
                    ChoiceRow(listOf(3 to "3", 5 to "5", 10 to "10", 20 to "20"), settings.keep) {
                        prefs.edit().putInt("world_auto_keep_$instanceId", it).apply(); refresh()
                    }
                    Text("定时备份在服务器在线时进行，会先让服务器保存世界，期间可能短暂卡顿。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
                }
              }
        }
    }
}

@Composable
private fun AutoToggle(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
        androidx.compose.material3.Switch(checked = checked, onCheckedChange = onChange)
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ChoiceRow(options: List<Pair<Int, String>>, selected: Int, onSelect: (Int) -> Unit) {
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { (value, label) ->
            androidx.compose.material3.FilterChip(selected = selected == value, onClick = { onSelect(value) }, label = { Text(label) })
        }
    }
}
