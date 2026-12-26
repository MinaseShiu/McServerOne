package com.mcserverone.app

import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.documentfile.provider.DocumentFile
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

private enum class IbConfirm { RESTORE_NEW, RESTORE_OVERWRITE, DELETE }

/** “实例备份”标签页：立即备份 + 备份列表（还原为新实例 / 覆盖原实例 / 导出 / 删除）。 */
@Composable
internal fun InstanceBackupTab(
    instanceId: String,
    backups: List<InstanceBackupInfo>,
    busy: Boolean,
    locked: Boolean,
    online: Boolean,
    rootOrThrow: () -> File,
    onInstanceRestored: (folder: String, displayName: String) -> Unit
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val prefs = remember { appContext.getSharedPreferences("download_settings", android.content.Context.MODE_PRIVATE) }
    val displayName = prefs.getString("instance_name_$instanceId", instanceId) ?: instanceId
    var includeCore by remember { mutableStateOf(false) }
    var includeLogs by remember { mutableStateOf(false) }
    var estimate by remember { mutableStateOf<Long?>(null) }
    var free by remember { mutableStateOf(0L) }
    var target by remember { mutableStateOf<InstanceBackupInfo?>(null) }
    var confirm by remember { mutableStateOf<IbConfirm?>(null) }
    var pendingExport by remember { mutableStateOf<InstanceBackupInfo?>(null) }
    val options = InstanceBackupOptions(includeCore, includeLogs)

    LaunchedEffect(includeCore, includeLogs, WorldTaskState.doneCounter) {
        estimate = null
        withContext(Dispatchers.IO) {
            runCatching {
                val r = rootOrThrow()
                free = r.usableSpace
                estimate = estimateInstanceBackupSize(r, options)
            }
        }
    }

    fun startBackup() {
        val started = runWorldTask(tr(R.string.ib_task_backup, displayName), instanceId) { report ->
            val r = rootOrThrow()
            if (online) {
                report(-1f, tr(R.string.world_screen_003))
                sendServerCommand(appContext, "save-off")
                sendServerCommand(appContext, "save-all flush")
                delay(4000)
            }
            try {
                tr(R.string.ib_task_done, createInstanceBackup(r, options, null, report) { WorldTaskState.cancelRequested })
            } finally {
                if (online) sendServerCommand(appContext, "save-on")
            }
        }
        if (!started) AppSnackbar.show(tr(R.string.world_screen_005))
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        val b = pendingExport
        pendingExport = null
        if (uri != null && b != null) {
            runWorldTask(tr(R.string.world_screen_006, b.name), instanceId) { report ->
                val src = File(instanceBackupsDirectory(rootOrThrow()), b.name).takeIf { it.isFile } ?: throw IOException(tr(R.string.world_screen_009))
                report(-1f, tr(R.string.world_screen_010))
                src.inputStream().use { input ->
                    appContext.contentResolver.openOutputStream(uri)?.use { output -> input.copyTo(output) }
                        ?: throw IOException(tr(R.string.world_screen_007))
                }
                tr(R.string.world_screen_011, b.name)
            }
        }
    }

    var importAsNew by remember { mutableStateOf(false) }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val asNew = importAsNew
        if (uri != null) {
            val doc = DocumentFile.fromSingleUri(appContext, uri)
            val fileName = doc?.name ?: "imported.zip"
            val size = doc?.length() ?: 0L
            runWorldTask(tr(R.string.ib_task_import, fileName), instanceId) { report ->
                val r = rootOrThrow()
                val saved = importInstanceBackup(r, fileName, { appContext.contentResolver.openInputStream(uri) ?: throw IOException(tr(R.string.world_screen_013)) }, size, report) { WorldTaskState.cancelRequested }
                if (asNew) {
                    val name = fileName.removeSuffix(".zip").removeSuffix(".ZIP").take(40) + tr(R.string.ib_restore_suffix)
                    val folder = restoreInstanceBackupAsNew(saved, r.parentFile ?: throw IOException(tr(R.string.server_path_resolver_004)), r.name, name, report) { WorldTaskState.cancelRequested }
                    Handler(Looper.getMainLooper()).post { onInstanceRestored(folder, name) }
                    tr(R.string.ib_restored_new, name)
                } else tr(R.string.ib_import_done, saved.name)
            }
        }
    }

    val t = target
    if (confirm != null && t != null) {
        val c = confirm
        val (title, text) = when (c) {
            IbConfirm.RESTORE_NEW -> tr(R.string.ib_restore_new_title) to tr(R.string.ib_restore_new_text, t.name)
            IbConfirm.RESTORE_OVERWRITE -> tr(R.string.ib_restore_overwrite_title) to
                (tr(R.string.ib_restore_overwrite_text, t.name) + if (locked) "\n\n" + tr(R.string.ib_restore_overwrite_locked) else "")
            else -> tr(R.string.ib_delete_title) to tr(R.string.ib_delete_text, t.name)
        }
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(title) },
            text = { Text(text) },
            confirmButton = {
                TextButton(
                    enabled = !(c == IbConfirm.RESTORE_OVERWRITE && locked),
                    onClick = {
                        confirm = null
                        when (c) {
                            IbConfirm.RESTORE_NEW -> runWorldTask(tr(R.string.ib_task_restore, t.name), instanceId) { report ->
                                val r = rootOrThrow()
                                val zip = File(instanceBackupsDirectory(r), t.name).takeIf { it.isFile } ?: throw IOException(tr(R.string.world_screen_009))
                                val name = displayName + tr(R.string.ib_restore_suffix)
                                val folder = restoreInstanceBackupAsNew(zip, r.parentFile ?: throw IOException(tr(R.string.server_path_resolver_004)), r.name, name, report) { WorldTaskState.cancelRequested }
                                Handler(Looper.getMainLooper()).post { onInstanceRestored(folder, name) }
                                tr(R.string.ib_restored_new, name)
                            }
                            IbConfirm.RESTORE_OVERWRITE -> runWorldTask(tr(R.string.ib_task_restore, t.name), instanceId) { report ->
                                val r = rootOrThrow()
                                val zip = File(instanceBackupsDirectory(r), t.name).takeIf { it.isFile } ?: throw IOException(tr(R.string.world_screen_009))
                                // 覆盖前先把当前状态完整备份一份（含核心，不含日志）。
                                createInstanceBackup(r, InstanceBackupOptions(includeCore = true), "prerestore", report) { WorldTaskState.cancelRequested }
                                restoreInstanceBackupOverwrite(zip, r, report) { WorldTaskState.cancelRequested }
                                tr(R.string.ib_restored_overwrite)
                            }
                            else -> runWorldTask(tr(R.string.ib_delete_title), instanceId) { _ ->
                                val f = File(instanceBackupsDirectory(rootOrThrow()), t.name)
                                if (!f.isFile || !f.delete()) throw IOException(tr(R.string.world_screen_034))
                                tr(R.string.world_screen_025, t.name)
                            }
                        }
                    }
                ) {
                    Text(
                        if (c == IbConfirm.DELETE) tr(R.string.mod_screens_054) else tr(R.string.simple_server_settings_058),
                        color = if (c == IbConfirm.DELETE) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text(tr(R.string.mod_screens_066)) } }
        )
    }

    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(tr(R.string.ib_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(tr(R.string.ib_always_included), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = includeCore, onCheckedChange = { includeCore = it })
                        Text(tr(R.string.ib_opt_core), style = MaterialTheme.typography.bodyMedium)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = includeLogs, onCheckedChange = { includeLogs = it })
                        Text(tr(R.string.ib_opt_logs), style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(
                        estimate?.let { tr(R.string.ib_estimate, formatBytes(it), formatBytes(free)) } ?: tr(R.string.ib_estimating),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (online) Text(tr(R.string.ib_live_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
                    Button(onClick = { startBackup() }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(tr(R.string.ib_start)) }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { importAsNew = false; importLauncher.launch(arrayOf("application/zip", "application/octet-stream", "application/x-zip-compressed")) }, enabled = !busy, modifier = Modifier.weight(1f)) {
                    Text(tr(R.string.ib_import), maxLines = 1, softWrap = false)
                }
                OutlinedButton(onClick = { importAsNew = true; importLauncher.launch(arrayOf("application/zip", "application/octet-stream", "application/x-zip-compressed")) }, enabled = !busy, modifier = Modifier.weight(1f)) {
                    Text(tr(R.string.ib_import_new), maxLines = 1, softWrap = false)
                }
            }
        }
        if (backups.isEmpty()) item {
            Text(tr(R.string.ib_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(backups, key = { it.name }) { b ->
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(b.name, fontWeight = FontWeight.SemiBold, maxLines = 2)
                    Text(
                        formatDateTime(b.modified) + " · " + formatBytes(b.size) +
                            when (b.kind) { "predelete" -> tr(R.string.ib_kind_predelete); "prerestore" -> tr(R.string.ib_kind_prerestore); else -> "" },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(onClick = { target = b; confirm = IbConfirm.RESTORE_NEW }, enabled = !busy, modifier = Modifier.weight(1f)) {
                            Text(tr(R.string.ib_restore_new), maxLines = 1)
                        }
                        OutlinedButton(onClick = { target = b; confirm = IbConfirm.RESTORE_OVERWRITE }, enabled = !busy && !locked, modifier = Modifier.weight(1f)) {
                            Text(tr(R.string.ib_restore_overwrite), maxLines = 1)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { pendingExport = b; exportLauncher.launch(b.name) }, enabled = !busy, modifier = Modifier.weight(1f)) {
                            Text(tr(R.string.world_screen_050), maxLines = 1)
                        }
                        OutlinedButton(onClick = { target = b; confirm = IbConfirm.DELETE }, enabled = !busy, modifier = Modifier.weight(1f)) {
                            Text(tr(R.string.mod_screens_054), color = if (!busy) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f))
                        }
                    }
                }
            }
        }
    }
}
