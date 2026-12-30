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
internal fun HomeState.DetailTab(col: ColumnScope) {
    with(col) {
            // Detail UI is bound directly to this instance's own persisted metadata.
            // SAF directory inspection runs asynchronously and must not show the previous instance's state.
            val detailCore = preferences.getString("mc_core_$configInstanceId", null)
            val detailVersion = preferences.getString("mc_version_$configInstanceId", null)
            val detailBuild = preferences.getInt("mc_build_$configInstanceId", -1).takeIf { it >= 0 }
            val detailHasFolder = preferences.getBoolean("instance_has_folder_$configInstanceId", false) || configInstanceId in instanceIds
            val detailHasJar = preferences.getBoolean("instance_has_jar_$configInstanceId", false)
            val detailJarName = preferences.getString("instance_jar_name_$configInstanceId", null)
            val javaBasisVersion = versionFor(configInstanceId)
            val detailRecommendedJava = if (javaBasisVersion.isNullOrBlank()) null else recommendedJavaMajor(javaBasisVersion)
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text(
                            preferences.getString("instance_name_$configInstanceId", configInstanceId) ?: configInstanceId,
                            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        androidx.compose.material3.IconButton(
                            onClick = {
                                renameTargetInstanceId = configInstanceId
                                renameInstanceDraft = preferences.getString("instance_name_$configInstanceId", configInstanceId) ?: configInstanceId
                                showRenameInstanceDialog = true
                            },
                            enabled = !isCheckingDirectory,
                            modifier = Modifier.size(32.dp)
                        ) { androidx.compose.material3.Icon(Icons.Filled.Edit, contentDescription = tr(R.string.main_activity_122), modifier = Modifier.size(18.dp)) }
                    }
                    Text(
                        if (detailHasJar) tr(R.string.main_activity_123) else if (detailHasFolder) tr(R.string.main_activity_124) else tr(R.string.main_activity_086),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    DetailInfoRow(tr(R.string.main_activity_125), configInstanceId)
                    DetailInfoRow(tr(R.string.main_activity_126), if (detailHasJar) detailCore ?: tr(R.string.main_activity_127) else tr(R.string.main_activity_128))
                    DetailInfoRow(tr(R.string.main_activity_129), if (detailHasJar) detailVersion ?: tr(R.string.main_activity_127) else tr(R.string.main_activity_128))
                    if (detailBuild != null) DetailInfoRow("Paper Build", detailBuild.toString())
                    DetailInfoRow(tr(R.string.main_activity_130), preferences.getString("instance_folder_$configInstanceId", configInstanceId) ?: configInstanceId)
                    DetailInfoRow(tr(R.string.main_activity_131), runtimeStatusFor(configInstanceId))
                    OutlinedButton(onClick = { if (detailHasJar) { selectedTab = "serverSettings" } else { downloadTargetId = configInstanceId; selectedTab = "downloads" } }, modifier = Modifier.fillMaxWidth(), enabled = isReady && instanceIds.isNotEmpty() && (detailHasJar || configInstanceId !in downloads)) { Text(if (detailHasJar) tr(R.string.main_activity_132) else tr(R.string.main_activity_133)) }
                    if (detailHasJar) OutlinedButton(
                        onClick = { selectedTab = "worlds" },
                        enabled = isReady && hasServerFolder && configInstanceId !in downloads,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(tr(R.string.main_activity_134)) }
                    if (detailHasJar && coreSupportsMods(preferences.getString("mc_core_$configInstanceId", null))) {
                        OutlinedButton(
                            onClick = { selectedTab = "mods" },
                            enabled = isReady && hasServerFolder && configInstanceId !in downloads,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(tr(R.string.main_activity_135)) }
                    }
                }
            }
            if (detailHasJar) {
            val launchLocked = ServerRuntimeState.activeInstanceId == configInstanceId &&
                (ServerRuntimeState.running || ServerRuntimeState.starting || ServerRuntimeState.stopping || ServerRuntimeState.process?.isAlive == true)
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp).graphicsLayer { alpha = if (launchLocked) 0.5f else 1f }, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                            androidx.compose.material3.Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.padding(9.dp), tint = MaterialTheme.colorScheme.primary)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(tr(R.string.main_activity_136), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(if (launchLocked) tr(R.string.launch_locked_hint) else tr(R.string.main_activity_137), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).clickable(enabled = detailHasJar && !launchLocked) { selectionSheet = "java" },
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(tr(R.string.main_activity_138), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (detailHasJar) {
                                    Text("Java $configuredJavaMajor" + if (detailRecommendedJava != null && configuredJavaMajor == detailRecommendedJava) tr(R.string.main_activity_139) else "", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                } else {
                                    Text(tr(R.string.main_activity_140), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (detailHasJar) androidx.compose.material3.Icon(Icons.Filled.KeyboardArrowDown, contentDescription = tr(R.string.main_activity_141))
                        }
                    }
                    Text(if (detailRecommendedJava == null) tr(R.string.main_activity_142) else tr(R.string.main_activity_143, javaBasisVersion, detailRecommendedJava), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val totalMemMb = remember {
                        val mi = android.app.ActivityManager.MemoryInfo()
                        (context.getSystemService(android.content.Context.ACTIVITY_SERVICE) as android.app.ActivityManager).getMemoryInfo(mi)
                        (mi.totalMem / 1048576L).toInt()
                    }
                    val maxSliderMb = ((totalMemMb * 3 / 4) / 256 * 256).coerceAtLeast(1024)
                    val xmxNow = configuredXmx.toIntOrNull() ?: DEFAULT_XMX_MB
                    fun persistMemory() {
                        val xmx = configuredXmx.toIntOrNull() ?: return
                        var xms = configuredXms.toIntOrNull() ?: DEFAULT_XMS_MB
                        if (xms > xmx) { xms = xmx; configuredXms = xms.toString() }
                        preferences.edit().putString("jvm_xmx_$configInstanceId", "${xmx}M").putString("jvm_xms_$configInstanceId", "${xms}M").apply()
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Text(tr(R.string.main_activity_144), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            Text(tr(R.string.main_activity_145).format(xmxNow, xmxNow / 1024f), fontWeight = FontWeight.SemiBold)
                        }
                        androidx.compose.material3.Slider(
                            enabled = !launchLocked,
                            value = xmxNow.coerceIn(512, maxSliderMb).toFloat(),
                            onValueChange = { configuredXmx = ((it / 256f).roundToInt() * 256).toString() },
                            onValueChangeFinished = { persistMemory() },
                            valueRange = 512f..maxSliderMb.toFloat(),
                            steps = (maxSliderMb - 512) / 256 - 1
                        )
                        Text(tr(R.string.main_activity_146).format(totalMemMb / 1024f, maxSliderMb / 1024f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    var launchAdvanced by remember(configInstanceId) { mutableStateOf(false) }
                    Column {
                    Row(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { launchAdvanced = !launchAdvanced }.padding(vertical = 6.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                    ) {
                        Text(tr(R.string.main_activity_147), fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        androidx.compose.material3.Icon(
                            Icons.Filled.KeyboardArrowDown, contentDescription = null,
                            modifier = Modifier.graphicsLayer { rotationZ = if (launchAdvanced) 180f else 0f }
                        )
                    }
                    androidx.compose.animation.AnimatedVisibility(visible = launchAdvanced) {
                        Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                enabled = !launchLocked,
                                value = configuredXms,
                                onValueChange = { raw ->
                                    val digits = raw.filter { it.isDigit() }.take(6)
                                    configuredXms = digits
                                    if (digits.isNotEmpty()) preferences.edit().putString("jvm_xms_$configInstanceId", digits + "M").apply()
                                },
                                label = { Text(tr(R.string.main_activity_148)) }, singleLine = true,
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large
                            )
                            val xmsValue = configuredXms.toIntOrNull()
                            if (xmsValue == null) {
                                Text(tr(R.string.main_activity_149), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            } else if (xmsValue > xmxNow) {
                                Text(tr(R.string.main_activity_150), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            }
                            OutlinedTextField(enabled = !launchLocked, value = configuredJvmArgs, onValueChange = { configuredJvmArgs = it; preferences.edit().putString("jvm_args_$configInstanceId", it).apply() }, label = { Text(tr(R.string.main_activity_151)) }, placeholder = { Text(tr(R.string.main_activity_152)) }, minLines = 2, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large)
                            OutlinedTextField(enabled = !launchLocked, value = configuredServerArgs, onValueChange = { configuredServerArgs = it; preferences.edit().putString("server_args_$configInstanceId", it).apply() }, label = { Text(tr(R.string.main_activity_153)) }, placeholder = { Text(tr(R.string.main_activity_154)) }, minLines = 2, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large)
                            Surface(modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.medium) {
                                Text(tr(R.string.main_activity_155, configuredXms, configuredXmx), modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            OutlinedButton(onClick = {
                                configuredJavaMajor = recommendedJavaMajor(versionFor(configInstanceId))
                                configuredXms = DEFAULT_XMS_MB.toString(); configuredXmx = DEFAULT_XMX_MB.toString(); configuredJvmArgs = ""; configuredServerArgs = "nogui"
                                preferences.edit().remove("java_user_set_$configInstanceId").putInt("java_major_$configInstanceId", configuredJavaMajor).putString("jvm_xms_$configInstanceId", configuredXms).putString("jvm_xmx_$configInstanceId", configuredXmx).putString("jvm_args_$configInstanceId", "").putString("server_args_$configInstanceId", "nogui").apply()
                            }, enabled = !launchLocked, modifier = Modifier.fillMaxWidth()) { Text(tr(R.string.main_activity_156)) }
                        }
                    }
                    }
                }
            }
            }
            if (detailHasJar) Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tr(R.string.main_activity_157), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    val modCore = preferences.getString("mc_core_$configInstanceId", null)
                    fun openDirectory(title: String, path: List<String>) {
                        val folderName = preferences.getString("instance_folder_$configInstanceId", configInstanceId) ?: configInstanceId
                        openServerDirectory(context, selectedTreeUri, folderName, path, title)
                    }
                    OutlinedButton(
                        onClick = { openDirectory(tr(R.string.main_activity_158), emptyList()) },
                        enabled = isReady && hasServerFolder,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(tr(R.string.main_activity_159)) }
                    OutlinedButton(
                        onClick = { openDirectory(tr(R.string.main_activity_160), listOf("world")) },
                        enabled = isReady && hasServerFolder,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(tr(R.string.main_activity_161)) }
                    if (modCore in setOf("Paper", "CatServer", "Arclight")) {
                        OutlinedButton(
                            onClick = { openDirectory(tr(R.string.main_activity_162), listOf("plugins")) },
                            enabled = isReady && hasServerFolder,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(tr(R.string.main_activity_163)) }
                    }
                    if (coreSupportsMods(modCore)) {
                        OutlinedButton(
                            onClick = { openDirectory(tr(R.string.main_activity_164), listOf("mods")) },
                            enabled = isReady && hasServerFolder,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(tr(R.string.main_activity_165)) }
                    }
                    OutlinedButton(
                        onClick = { exportInstanceId = configInstanceId; exportDialog = true },
                        enabled = isReady && hasServerFolder && !WorldTaskState.running,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(tr(R.string.instance_export_button)) }
                    Text(tr(R.string.main_activity_166), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            OutlinedButton(onClick = { selectedTab = "instances" }, modifier = Modifier.fillMaxWidth()) { Text(tr(R.string.main_activity_167)) }
    }
}
