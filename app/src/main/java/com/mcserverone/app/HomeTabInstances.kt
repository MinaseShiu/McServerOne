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
internal fun HomeState.InstancesTab(col: ColumnScope) {
    with(col) {
          Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(tr(R.string.main_activity_063), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(tr(R.string.main_activity_168), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    IconButton(
                        onClick = { importInstanceLauncher.launch(arrayOf("application/zip", "application/octet-stream", "application/x-zip-compressed")) },
                        enabled = isReady && !isCheckingDirectory && !homeDownloadBusy && !WorldTaskState.running
                    ) {
                        androidx.compose.material3.Icon(Icons.Filled.FileUpload, contentDescription = tr(R.string.ib_import_instance))
                    }
                    IconButton(
                        onClick = { newInstanceName = ""; createInstanceDialog = true },
                        enabled = isReady && !isCheckingDirectory && !homeDownloadBusy
                    ) {
                        androidx.compose.material3.Icon(Icons.Filled.Add, contentDescription = tr(R.string.main_activity_169))
                    }
                    IconButton(
                        onClick = { if (isDeleteSelectionMode) { isDeleteSelectionMode = false; selectedDeleteIds = emptySet() } else { isDeleteSelectionMode = true; selectedDeleteIds = emptySet() } },
                        enabled = isReady && !isCheckingDirectory && !homeDownloadBusy && instanceIds.isNotEmpty()
                    ) {
                        androidx.compose.material3.Icon(Icons.Filled.Menu, contentDescription = tr(R.string.main_activity_170), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (!isReady) {
                OutlinedButton(
                    onClick = { openStoragePicker(false) },
                    enabled = !isCheckingDirectory && !homeDownloadBusy,
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
                ) { Text(tr(R.string.main_activity_171)) }
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = isDeleteSelectionMode,
                enter = androidx.compose.animation.expandVertically(tween(240)) + androidx.compose.animation.fadeIn(tween(240)),
                exit = androidx.compose.animation.shrinkVertically(tween(200)) + androidx.compose.animation.fadeOut(tween(160))
            ) {
                Box(Modifier.padding(top = 16.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        androidx.compose.material3.IconButton(onClick = { isDeleteSelectionMode = false; selectedDeleteIds = emptySet() }) {
                            androidx.compose.material3.Icon(Icons.Filled.Close, contentDescription = tr(R.string.main_activity_172))
                        }
                        Text(tr(R.string.main_activity_173, selectedDeleteIds.size), fontWeight = FontWeight.SemiBold)
                    }
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CircleIconButton(
                            onClick = {
                                val allFav = selectedDeleteIds.all { it in favoriteIds }
                                favoriteIds = if (allFav) favoriteIds - selectedDeleteIds else favoriteIds + selectedDeleteIds
                                preferences.edit().putStringSet("favorite_instances", favoriteIds).apply()
                                isDeleteSelectionMode = false
                                selectedDeleteIds = emptySet()
                            },
                            enabled = selectedDeleteIds.isNotEmpty()
                        ) {
                            androidx.compose.material3.Icon(
                                Icons.Filled.Star, contentDescription = tr(R.string.main_activity_174),
                                tint = if (selectedDeleteIds.isNotEmpty()) Color(0xFFFFC107) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                            )
                        }
                        CircleIconButton(
                            onClick = {
                                val targetId = selectedDeleteIds.singleOrNull()
                                if (targetId != null) {
                                    renameTargetInstanceId = targetId
                                    renameInstanceDraft = preferences.getString("instance_name_$targetId", targetId) ?: targetId
                                    showRenameInstanceDialog = true
                                }
                            },
                            enabled = selectedDeleteIds.size == 1 && !isCheckingDirectory
                        ) { androidx.compose.material3.Icon(Icons.Filled.Edit, contentDescription = tr(R.string.main_activity_175)) }
                        CircleIconButton(
                            onClick = {
                                val tree = selectedTreeUri
                                val targets = selectedDeleteIds.toList()
                                if (tree == null) AppSnackbar.show(tr(R.string.main_activity_324))
                                else {
                                    isCheckingDirectory = true
                                    AppSnackbar.show(tr(R.string.ib_quick_backing_up, targets.size))
                                    scope.launch {
                                        var done = 0
                                        var failure: String? = null
                                        withContext(Dispatchers.IO) {
                                            targets.forEach { id ->
                                                if (failure != null) return@forEach
                                                val folder = preferences.getString("instance_folder_$id", id) ?: id
                                                try {
                                                    createInstanceBackup(resolveServerDirectory(context, tree, folder), InstanceBackupOptions(), null, { _, _ -> }) { false }
                                                    done++
                                                } catch (e: IOException) {
                                                    if (e.message != tr(R.string.world_manager_007)) failure = e.message ?: tr(R.string.common_storage_error)
                                                } catch (e: Exception) { failure = e.message ?: tr(R.string.common_storage_error) }
                                            }
                                        }
                                        isCheckingDirectory = false
                                        AppSnackbar.show(failure?.let { tr(R.string.ib_quick_backup_failed, it) } ?: tr(R.string.ib_quick_backup_done, done))
                                        isDeleteSelectionMode = false
                                        selectedDeleteIds = emptySet()
                                    }
                                }
                            },
                            enabled = selectedDeleteIds.isNotEmpty() && !isCheckingDirectory
                        ) { androidx.compose.material3.Icon(Icons.Filled.Backup, contentDescription = tr(R.string.ib_quick_backup)) }
                        CircleIconButton(
                            onClick = { showBatchDeleteDialog = true },
                            enabled = selectedDeleteIds.isNotEmpty(),
                            contentColor = MaterialTheme.colorScheme.error
                        ) { androidx.compose.material3.Icon(Icons.Filled.Delete, contentDescription = tr(R.string.main_activity_176)) }
                    }
                }
                }
            }
          }
            // Running downloads: one selector-style card; the sheet lists the instances, tapping one opens its page.
            if (downloads.isNotEmpty()) {
                val dlValues = downloads.values.map { it.progress }
                val dlDeterminate = dlValues.all { it >= 0f }
                Surface(
                    onClick = { selectionSheet = "downloads" },
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Column {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                        ) {
                            Text(
                                tr(R.string.main_activity_177) + downloads.keys.sorted().joinToString(tr(R.string.main_activity_078)) { preferences.getString("instance_name_$it", it) ?: it },
                                modifier = Modifier.weight(1f), maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                            androidx.compose.material3.Icon(Icons.Filled.KeyboardArrowDown, contentDescription = tr(R.string.main_activity_178))
                        }
                        if (dlDeterminate) androidx.compose.material3.LinearProgressIndicator(progress = { dlValues.average().toFloat().coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                        else androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                }
            }
            // Only the instance cards scroll; the header, refresh and delete bar stay fixed.
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
            if (instanceIds.isEmpty()) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (isReady) tr(R.string.main_activity_179) else tr(R.string.main_activity_180), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(if (isReady) tr(R.string.main_activity_181) else tr(R.string.main_activity_182), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                instanceIds.sortedWith(compareByDescending<String> { (ServerRuntimeState.running || ServerRuntimeState.starting) && ServerRuntimeState.activeInstanceId == it }.thenByDescending { it in favoriteIds }).forEach { id ->
                    val displayName = preferences.getString("instance_name_$id", id) ?: id
                    val instanceCore = preferences.getString("mc_core_$id", null)
                    val instanceVersion = preferences.getString("mc_version_$id", null)
                    val instanceBuild = preferences.getInt("mc_build_$id", -1)
                    val instanceVersionLabel = buildList {
                        instanceCore?.takeIf { it.isNotBlank() }?.let { add(it) }
                        instanceVersion?.takeIf { it.isNotBlank() }?.let { add("Minecraft $it") }
                        if (instanceCore == "Paper" && instanceBuild >= 0) add("Build $instanceBuild")
                    }.joinToString(" · ").ifBlank { tr(R.string.main_activity_074) }
                    Card(
                        modifier = Modifier.fillMaxWidth().combinedClickable(
                            onClick = {
                                if (isDeleteSelectionMode) {
                                    selectedDeleteIds = if (id in selectedDeleteIds) selectedDeleteIds - id else selectedDeleteIds + id
                                } else {
                                    configInstanceId = id
                                    installedVersionOwner = id
                                    installedVersion = preferences.getString("mc_version_$id", null)
                                    installedCore = preferences.getString("mc_core_$id", null)
                                    installedBuild = preferences.getInt("mc_build_$id", -1).takeIf { it >= 0 }
                                    hasServerFolder = true
                                    renameInstanceDraft = displayName
                                    selectedTab = "detail"
                                }
                            },
                            onLongClick = {
                                if (!isDeleteSelectionMode) {
                                    isDeleteSelectionMode = true
                                    selectedDeleteIds = setOf(id)
                                } else {
                                    selectedDeleteIds = selectedDeleteIds + id
                                }
                            }
                        ),
                        colors = CardDefaults.cardColors(containerColor = if (id in selectedDeleteIds && isDeleteSelectionMode) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            CoreIcon(instanceCore, size = 36)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                    Text(displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f, fill = false))
                                    if (id in favoriteIds) androidx.compose.material3.Icon(Icons.Filled.Star, contentDescription = tr(R.string.main_activity_183), tint = Color(0xFFFFC107), modifier = Modifier.padding(start = 6.dp).size(16.dp))
                                }
                                Text(instanceVersionLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(tr(R.string.main_activity_184), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                val isActuallyRunning = id == ServerRuntimeState.activeInstanceId && (ServerRuntimeState.running || ServerRuntimeState.starting)
                                Text(if (isActuallyRunning) tr(R.string.main_activity_185) else tr(R.string.main_activity_186), style = MaterialTheme.typography.labelMedium, color = if (isActuallyRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (isDeleteSelectionMode) {
                                Checkbox(checked = id in selectedDeleteIds, onCheckedChange = { checked ->
                                    selectedDeleteIds = if (checked) selectedDeleteIds + id else selectedDeleteIds - id
                                })
                            } else {
                                Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            }
    }
}
