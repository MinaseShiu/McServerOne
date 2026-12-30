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
import androidx.compose.foundation.layout.ColumnScope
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
internal fun HomeState.HomeDialogs(col: ColumnScope) {
    with(col) {
        val pendingUpdate = updateInfo
        if (updateDialog && pendingUpdate != null) {
            AlertDialog(
                onDismissRequest = { if (updateProgress == null) updateDialog = false },
                title = { Text(tr(R.string.main_activity_012, pendingUpdate.tag)) },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(tr(R.string.main_activity_282, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (pendingUpdate.notes.isNotBlank()) {
                            Text(
                                pendingUpdate.notes.replace(Regex("(?m)^#+\\s*"), "").replace("**", "").take(1200),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        updateProgress?.let { value ->
                            LinearProgressIndicator(progress = { value }, modifier = Modifier.fillMaxWidth())
                        }
                        if (updateProgress != null || updateFile != null) {
                            Text(updateProgressText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        updateError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                        if (pendingUpdate.apkUrl == null) {
                            Text(tr(R.string.main_activity_283), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        TextButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(pendingUpdate.pageUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }) {
                            Text(tr(R.string.main_activity_284), maxLines = 1, softWrap = false)
                        }
                    }
                },
                confirmButton = {
                    val ready = updateFile
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    TextButton(enabled = updateProgress == null, onClick = {
                        preferences.edit().putLong("update_snooze_until", System.currentTimeMillis() + 7L * 24 * 3600 * 1000).apply()
                        updateDialog = false
                        AppSnackbar.show(tr(R.string.update_snoozed))
                    }) { Text(tr(R.string.update_snooze_short), maxLines = 1, softWrap = false) }
                    TextButton(enabled = updateProgress == null, onClick = { updateDialog = false }) { Text(tr(R.string.main_activity_292), maxLines = 1, softWrap = false) }
                    Button(
                        enabled = updateProgress == null && pendingUpdate.apkUrl != null,
                        onClick = {
                            if (ready != null) {
                                if (ServerRuntimeState.running) {
                                    updateError = tr(R.string.main_activity_285)
                                } else {
                                    updateError = null
                                    runCatching { UpdateManager.install(context, ready) }
                                        .onSuccess { opened -> if (!opened) updateProgressText = tr(R.string.main_activity_286) }
                                        .onFailure { updateError = tr(R.string.main_activity_287, it.message) }
                                }
                            } else startUpdateDownload()
                        }
                    ) {
                        Text(
                            when {
                                updateProgress != null -> tr(R.string.main_activity_288, ((updateProgress ?: 0f) * 100).toInt())
                                ready != null -> tr(R.string.main_activity_289)
                                updateError != null -> tr(R.string.main_activity_290)
                                else -> tr(R.string.main_activity_291)
                            }
                        )
                    }
                    }
                },
            )
        }
        javaDeleteTarget?.let { major ->
            AlertDialog(
                onDismissRequest = { javaDeleteTarget = null },
                title = { Text(tr(R.string.main_activity_293, major)) },
                text = { Text(tr(R.string.main_activity_294, major, formatSize(javaSizes[major] ?: 0L))) },
                confirmButton = {
                    Button(onClick = {
                        javaDeleteTarget = null
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) { javaRuntimeDirectory(context, major).deleteRecursively() }
                            javaInstallMessages[major] = tr(R.string.main_activity_262)
                            AppSnackbar.show(if (ok) tr(R.string.main_activity_295, major) else tr(R.string.main_activity_296, major))
                            detectJavaRuntimes()
                        }
                    }) { Text(tr(R.string.main_activity_176)) }
                },
                dismissButton = { TextButton(onClick = { javaDeleteTarget = null }) { Text(tr(R.string.main_activity_061)) } }
            )
        }
        // Creating an instance no longer asks for a name: it gets a placeholder and is named
        // "<core>-<version>" when its core is installed. It can be renamed at any time afterwards.
        if (createInstanceDialog) {
            LaunchedEffect(Unit) {
                // Clearing the flag removes this block from the composition and cancels this effect, so the
                // real work runs in the screen-level scope instead.
                createInstanceDialog = false
                scope.launch {
                val tree = selectedTreeUri
                if (tree == null) { AppSnackbar.show(tr(R.string.main_activity_300)); return@launch }
                val newId = nextAvailableServerInstanceId(instanceIds.toSet())
                val takenNames = instanceIds.map { preferences.getString("instance_name_$it", it) ?: it }
                val cleanName = uniqueInstanceName(tr(R.string.new_instance_default_name), takenNames)
                isCheckingDirectory = true
                try {
                    withContext(Dispatchers.IO) { createServerSkeleton(context, tree, newId, cleanName, newId) }
                    val updated = (instanceIds + newId).sorted()
                    instanceIds = updated
                    // Instance numbers may be reused after deletion; do not inherit stale favorites.
                    clearFavoriteInstances(listOf(newId))
                    // A running/starting server keeps the home selection; the new instance is
                    // only the target of the downloads page.
                    val serverBusy = ServerRuntimeState.running || ServerRuntimeState.starting
                    if (!serverBusy) {
                        selectedInstanceId = newId
                        instanceName = cleanName
                        renameInstanceDraft = cleanName
                    }
                    downloadTargetId = newId
                    configInstanceId = newId
                    installedVersionOwner = newId
                    installedVersion = null
                    installedCore = null
                    installedBuild = null
                    detectedJarName = null
                    preferences.edit().putStringSet("instance_ids", updated.toSet()).putString("instance_name_$newId", cleanName)
                        .putString("instance_folder_$newId", newId).putBoolean("instance_autoname_$newId", true).apply()
                    if (!serverBusy) preferences.edit().putString("selected_instance", newId).apply()
                    status = tr(R.string.main_activity_301) + cleanName + tr(R.string.main_activity_302) + newId + tr(R.string.main_activity_303)
                    hasServerFolder = true
                    selectedTab = "downloads"
                    hasServerJar = false
                    AppSnackbar.show(tr(R.string.main_activity_304) + cleanName)
                } catch (error: Exception) { status = tr(R.string.main_activity_305) + (error.message ?: tr(R.string.main_activity_030)); AppSnackbar.show(status) }
                finally { isCheckingDirectory = false }
                }
            }
        }

        if (showRenameInstanceDialog) {
            // Errors are shown inside the dialog: a snackbar would sit behind the scrim and the keyboard.
            var renameError by remember(renameTargetInstanceId) { mutableStateOf<String?>(null) }
            AlertDialog(
                onDismissRequest = { showRenameInstanceDialog = false; renameTargetInstanceId = null },
                title = { Text(tr(R.string.main_activity_307)) },
                text = {
                    OutlinedTextField(
                        value = renameInstanceDraft,
                        onValueChange = { renameInstanceDraft = it; renameError = null },
                        isError = renameError != null,
                        label = { Text(tr(R.string.main_activity_308)) },
                        supportingText = { Text(renameError ?: tr(R.string.main_activity_309)) },
                        singleLine = true
                    )
                },
                confirmButton = {
                    Button(onClick = {
                        val targetId = renameTargetInstanceId
                        val cleanName = renameInstanceDraft.trim()
                        when {
                            targetId == null || targetId !in instanceIds ->
                                renameError = tr(R.string.main_activity_310)
                            cleanName.isBlank() || cleanName == "." || cleanName == ".." || cleanName.contains("/") || cleanName.contains("\\") ->
                                renameError = tr(R.string.main_activity_298)
                            instanceIds.any { it != targetId && (preferences.getString("instance_name_$it", it) ?: it).equals(cleanName, true) } ->
                                renameError = tr(R.string.main_activity_299)
                            instanceFolderFor(cleanName, preferences.getString("mc_core_$targetId", null)) == null ->
                                renameError = tr(R.string.forge_name_ascii_only)
                            else -> {
                                scope.launch {
                                    isCheckingDirectory = true
                                    try {
                                        if (ServerRuntimeState.activeInstanceId == targetId &&
                                            (ServerRuntimeState.running || ServerRuntimeState.starting || ServerRuntimeState.stopping)) {
                                            throw IOException(tr(R.string.rename_while_running))
                                        }
                                        withContext(Dispatchers.IO) {
                                            val tree = selectedTreeUri ?: throw IOException(tr(R.string.main_activity_311))
                                            applyInstanceName(context, tree, preferences, targetId!!, cleanName)
                                        }
                                        if (selectedInstanceId == targetId) instanceName = cleanName
                                        if (configInstanceId == targetId) renameInstanceDraft = cleanName
                                        status = tr(R.string.main_activity_313, cleanName)
                                        AppSnackbar.show(status)
                                        showRenameInstanceDialog = false
                                        renameTargetInstanceId = null
                                        // Renaming ends the selection mode.
                                        isDeleteSelectionMode = false
                                        selectedDeleteIds = emptySet()
                                    } catch (error: Exception) {
                                        status = tr(R.string.main_activity_314) + (error.message ?: tr(R.string.main_activity_315))
                                        renameError = error.message ?: tr(R.string.main_activity_315)
                                    } finally {
                                        isCheckingDirectory = false
                                    }
                                }
                            }
                        }
                    }) { Text(tr(R.string.main_activity_316)) }
                },
                dismissButton = {
                    OutlinedButton(onClick = { showRenameInstanceDialog = false; renameTargetInstanceId = null }) { Text(tr(R.string.main_activity_061)) }
                }
            )
        }

        if (showRunningSwitchDialog) {
            AlertDialog(
                onDismissRequest = { showRunningSwitchDialog = false; pendingInstanceId = null },
                title = { Text(tr(R.string.main_activity_317)) },
                text = { Text(tr(R.string.main_activity_318)) },
                confirmButton = {
                    Button(
                        onClick = {
                            val targetId = pendingInstanceId
                            showRunningSwitchDialog = false
                            if (targetId != null) {
                                scope.launch {
                                    context.startService(Intent(context, ServerRuntimeService::class.java).setAction(ServerRuntimeService.ACTION_STOP))
                                    var waited = 0
                                    while ((ServerRuntimeState.running || ServerRuntimeState.starting || ServerRuntimeState.process?.isAlive == true) && waited < 300) {
                                        delay(100)
                                        waited++
                                    }
                                    if (ServerRuntimeState.process?.isAlive == true || ServerRuntimeState.running || ServerRuntimeState.starting) {
                                        AppSnackbar.show(tr(R.string.main_activity_319))
                                    } else {
                                        val displayName = preferences.getString("instance_name_$targetId", targetId) ?: targetId
                                        selectedInstanceId = targetId
                                        configInstanceId = targetId
                                        instanceName = displayName
                                        renameInstanceDraft = displayName
                                        preferences.edit().putString("selected_instance", targetId).apply()
                                        ServerRuntimeState.clearLogs()
                                        ServerRuntimeState.statusInstanceId = targetId
                                        ServerRuntimeState.setStatus(R.string.main_activity_320, displayName)
                                    }
                                    pendingInstanceId = null
                                }
                            }
                        }
                    ) { Text(tr(R.string.main_activity_321)) }
                },
                dismissButton = {
                    TextButton(onClick = { showRunningSwitchDialog = false; pendingInstanceId = null }) { Text(tr(R.string.main_activity_061)) }
                }
            )
        }
        if (showBatchDeleteDialog) {
            AlertDialog(
                onDismissRequest = { showBatchDeleteDialog = false },
                title = { Text(tr(R.string.main_activity_322)) },
                text = {
                    Column {
                        Text(tr(R.string.main_activity_323, selectedDeleteIds.size))
                        Row(
                            Modifier.fillMaxWidth().clickable { backupBeforeDelete = !backupBeforeDelete }.padding(top = 8.dp),
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                        ) {
                            androidx.compose.material3.Checkbox(checked = backupBeforeDelete, onCheckedChange = { backupBeforeDelete = it })
                            Text(tr(R.string.ib_backup_before_delete), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showBatchDeleteDialog = false
                            val tree = selectedTreeUri
                            val targets = selectedDeleteIds.toList()
                            if (tree == null) {
                                AppSnackbar.show(tr(R.string.main_activity_324))
                            } else if ((ServerRuntimeState.activeInstanceId ?: selectedInstanceId) in selectedDeleteIds && (ServerRuntimeState.running || ServerRuntimeState.starting)) {
                                AppSnackbar.show(tr(R.string.main_activity_325))
                            } else {
                                isDeletingInstances = true
                                scope.launch {
                                    isCheckingDirectory = true
                                    try {
                                        if (backupBeforeDelete) {
                                            // 删除前先把每个实例备份到 instance-backups（不含核心和日志）；备份失败就取消删除。
                                            try {
                                                withContext(Dispatchers.IO) {
                                                    targets.forEach { id ->
                                                        val folder = preferences.getString("instance_folder_$id", id) ?: id
                                                        val name = preferences.getString("instance_name_$id", id) ?: id
                                                        status = tr(R.string.ib_backing_up_before_delete, name)
                                                        val root = resolveServerDirectory(context, tree, folder)
                                                        try {
                                                            createInstanceBackup(root, InstanceBackupOptions(), "predelete", { _, _ -> }) { false }
                                                        } catch (e: IOException) {
                                                            // 空实例（还没有任何文件）无需备份。
                                                            if (e.message != tr(R.string.world_manager_007)) throw e
                                                        }
                                                    }
                                                }
                                            } catch (error: Exception) {
                                                status = tr(R.string.ib_backup_before_delete_failed, error.message ?: tr(R.string.common_storage_error))
                                                AppSnackbar.show(status)
                                                return@launch
                                            }
                                        }
                                        withContext(Dispatchers.IO) { targets.forEach { id -> deleteServerInstance(context, tree, id) } }
                                        clearFavoriteInstances(targets)
                                        val remaining = instanceIds.filterNot { it in targets }
                                        val nextId = if (selectedInstanceId in targets) remaining.firstOrNull().orEmpty() else selectedInstanceId
                                        targets.forEach { id ->
                                            ServerRuntimeState.clearInstanceState(id)
                                            preferences.edit().remove("instance_name_$id").remove("instance_folder_$id").apply()
                                        }
                                        instanceIds = remaining
                                        selectedInstanceId = nextId
                                        if (configInstanceId in targets) configInstanceId = nextId
                                        instanceName = if (nextId.isBlank()) "" else (preferences.getString("instance_name_$nextId", nextId) ?: nextId)
                                        renameInstanceDraft = instanceName
                                        val editor = preferences.edit().putStringSet("instance_ids", remaining.toSet())
                                        if (nextId.isBlank()) editor.remove("selected_instance") else editor.putString("selected_instance", nextId)
                                        editor.apply()
                                        selectedDeleteIds = emptySet()
                                        isDeleteSelectionMode = false
                                        status = tr(R.string.main_activity_326, targets.size)
                                        AppSnackbar.show(status)
                                    } catch (error: Exception) {
                                        status = tr(R.string.batch_delete_failed, error.message ?: tr(R.string.common_storage_error))
                                        AppSnackbar.show(status)
                                    } finally {
                                        isCheckingDirectory = false
                                        isDeletingInstances = false
                                    }
                                }
                            }
                        },
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) { Text(tr(R.string.main_activity_327)) }
                },
                dismissButton = { OutlinedButton(onClick = { showBatchDeleteDialog = false }) { Text(tr(R.string.main_activity_061)) } }
            )
        }
        if (deleteInstanceDialog) {
            AlertDialog(
                onDismissRequest = { deleteInstanceDialog = false },
                title = { Text(tr(R.string.main_activity_328)) },
                text = { Text(tr(R.string.main_activity_329) + selectedInstanceId + tr(R.string.main_activity_330)) },
                confirmButton = { Button(onClick = {
                    deleteInstanceDialog = false
                    val tree = selectedTreeUri
                    if (tree == null) AppSnackbar.show(tr(R.string.main_activity_324)) else {
                        isDeletingInstances = true
                        scope.launch {
                            isCheckingDirectory = true
                        try {
                            withContext(Dispatchers.IO) { deleteServerInstance(context, tree, selectedInstanceId) }
                            val removedId = selectedInstanceId
                            clearFavoriteInstances(listOf(removedId))
                            ServerRuntimeState.clearInstanceState(removedId)
                            val oldIndex = instanceIds.indexOf(removedId)
                            val remaining = instanceIds.filterNot { it == removedId }
                            val nextId = remaining.getOrNull(oldIndex - 1) ?: remaining.firstOrNull().orEmpty()
                            instanceIds = remaining
                            selectedInstanceId = nextId
                            if (configInstanceId == removedId) configInstanceId = nextId
                            instanceName = if (nextId.isBlank()) "" else
                                (preferences.getString("instance_name_$nextId", nextId) ?: nextId)
                            renameInstanceDraft = instanceName
                            val editor = preferences.edit().putStringSet("instance_ids", remaining.toSet())
                                .remove("instance_name_$removedId").remove("instance_folder_$removedId")
                            if (nextId.isBlank()) editor.remove("selected_instance") else editor.putString("selected_instance", nextId)
                            editor.apply()
                            status = tr(R.string.main_activity_301) + removedId + tr(R.string.main_activity_331)
                            AppSnackbar.show(tr(R.string.main_activity_332))
                        } catch (error: Exception) { status = tr(R.string.main_activity_333) + (error.message ?: tr(R.string.main_activity_030)); AppSnackbar.show(status) }
                            finally {
                                isCheckingDirectory = false
                                isDeletingInstances = false
                            }
                        }
                    }
                }) { Text(tr(R.string.main_activity_327)) } },
                dismissButton = { OutlinedButton(onClick = { deleteInstanceDialog = false }) { Text(tr(R.string.main_activity_061)) } }
            )
        }
        if (WorldTaskState.running && WorldTaskState.instanceId == "") {
            Dialog(
                onDismissRequest = {},
                properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
            ) {
                Surface(
                    modifier = Modifier.width(300.dp),
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 22.dp),
                        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(WorldTaskState.title, fontWeight = FontWeight.SemiBold, maxLines = 2)
                        if (WorldTaskState.progress < 0f) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
                        else androidx.compose.material3.LinearProgressIndicator(progress = { WorldTaskState.progress }, modifier = Modifier.fillMaxWidth())
                        Text(
                            WorldTaskState.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        OutlinedButton(onClick = { WorldTaskState.cancelRequested = true }) { Text(tr(R.string.world_download_008)) }
                    }
                }
            }
        }
        if (isDeletingInstances) {
            Dialog(
                onDismissRequest = {},
                properties = DialogProperties(
                    dismissOnBackPress = false,
                    dismissOnClickOutside = false
                )
            ) {
                Surface(
                    modifier = Modifier.width(280.dp),
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 22.dp),
                        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        androidx.compose.material3.CircularProgressIndicator(
                            modifier = Modifier.size(32.dp),
                            strokeWidth = 3.dp
                        )
                        Text(tr(R.string.main_activity_334), fontWeight = FontWeight.SemiBold)
                        Text(
                            tr(R.string.main_activity_335),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
