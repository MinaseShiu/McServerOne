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
internal fun HomeState.HomeTab(col: ColumnScope, tab: String, contentPadding: PaddingValues) {
    with(col) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                Card(
                    modifier = Modifier.weight(2.5f).clip(MaterialTheme.shapes.large).clickable(enabled = isReady && instanceIds.isNotEmpty()) { showInstanceSheet = true },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = MaterialTheme.shapes.large
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Start
                    ) {
                        CoreIcon(installedCore, size = 32)
                        Spacer(Modifier.width(10.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                if (!isReady) tr(R.string.main_activity_072) else if (instanceIds.isEmpty()) tr(R.string.main_activity_073)
                                else preferences.getString("instance_name_$selectedInstanceId", selectedInstanceId) ?: selectedInstanceId,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            if (isReady && selectedInstanceId.isNotBlank() && selectedInstanceId in instanceIds) {
                                val currentCore = preferences.getString("mc_core_$selectedInstanceId", null)
                                val currentVersion = preferences.getString("mc_version_$selectedInstanceId", null)
                                val currentBuild = preferences.getInt("mc_build_$selectedInstanceId", -1)
                                val versionLabel = buildList {
                                    currentCore?.takeIf { it.isNotBlank() }?.let { add(it) }
                                    currentVersion?.takeIf { it.isNotBlank() }?.let { add(it) }
                                    if (currentCore == "Paper" && currentBuild >= 0) add("Build $currentBuild")
                                }.joinToString(" · ").ifBlank { tr(R.string.main_activity_074) }
                                Text(
                                    versionLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                        Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                val selectedIsActive = ServerRuntimeState.activeInstanceId == selectedInstanceId
                val selectedStatus = when {
                    selectedIsActive && ServerRuntimeState.isStarting -> tr(R.string.main_activity_075)
                    selectedIsActive && ServerRuntimeState.isOnline -> tr(R.string.main_activity_076)
                    else -> tr(R.string.main_activity_077)
                }
                val selectedStatusColor = when {
                    selectedIsActive && ServerRuntimeState.isStarting -> Color(0xFF9AA0A6)
                    selectedIsActive && ServerRuntimeState.isOnline -> Color(0xFF20C96B)
                    else -> Color(0xFFE34B4B)
                }
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End
                ) {
                    // "启动中" breathes (dot scale + glow + text alpha) until the server is online.
                    val breathing = selectedIsActive && ServerRuntimeState.isStarting
                    val breath by androidx.compose.animation.core.rememberInfiniteTransition(label = "status-breath").animateFloat(
                        initialValue = 0f, targetValue = 1f,
                        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                            animation = androidx.compose.animation.core.tween(1100, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
                        ),
                        label = "status-breath-value"
                    )
                    val phase = if (breathing) breath else 0f
                    Box(modifier = Modifier.size(18.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
                        if (breathing) {
                            Box(
                                Modifier.size(9.dp).graphicsLayer { scaleX = 1f + 0.9f * phase; scaleY = 1f + 0.9f * phase; alpha = 0.5f * (1f - phase) }
                                    .background(selectedStatusColor, CircleShape)
                            )
                        }
                        androidx.compose.material3.Surface(
                            modifier = Modifier.size(9.dp).graphicsLayer { alpha = if (breathing) 0.55f + 0.45f * (1f - phase) else 1f },
                            shape = CircleShape,
                            color = selectedStatusColor
                        ) {}
                    }
                    Text(
                        selectedStatus,
                        modifier = Modifier.padding(start = 2.dp).graphicsLayer { alpha = if (breathing) 0.6f + 0.4f * (1f - phase) else 1f },
                        color = selectedStatusColor,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
            // Only for the server selected on the home page, and only while that one is installing.
            if (selectedInstanceId in downloads) {
                // Fixed height, one line per text and no installer log lines: nothing here changes size.
                val names = preferences.getString("instance_name_$selectedInstanceId", selectedInstanceId) ?: selectedInstanceId
                val values = listOfNotNull(downloads[selectedInstanceId]?.progress)
                val determinate = values.isNotEmpty() && values.all { it >= 0f }
                Card(
                    modifier = Modifier.fillMaxWidth().height(84.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalArrangement = Arrangement.Center) {
                        Text(
                            tr(R.string.main_activity_079, 1, names),
                            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(8.dp))
                        if (determinate) LinearProgressIndicator(progress = { values.average().toFloat() }, modifier = Modifier.fillMaxWidth())
                        else LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Chosen during composition, so a switch shows the new instance's cached state in the same frame
                    // instead of the previous instance's until the directory scan returns.
                    val homeFlagsFresh = flagsOwner == selectedInstanceId
                    val homeHasFolder = if (homeFlagsFresh) hasServerFolder else cachedHasFolder(selectedInstanceId)
                    val homeHasJar = if (homeFlagsFresh) hasServerJar else cachedHasJar(selectedInstanceId)
                    when {
                        !isReady -> {
                            Text(tr(R.string.main_activity_080), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text(tr(R.string.main_activity_081), color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Button(onClick = { openStoragePicker(false) }, modifier = Modifier.fillMaxWidth()) {
                                Text(tr(R.string.main_activity_082))
                            }
                        }
                        instanceIds.isEmpty() -> {
                            Text(tr(R.string.main_activity_083), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text(tr(R.string.main_activity_084), color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Button(onClick = { selectedTab = "instances" }, modifier = Modifier.fillMaxWidth()) { Text(tr(R.string.main_activity_085)) }
                        }
                        !homeHasFolder -> {
                            Text(tr(R.string.main_activity_086), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text(tr(R.string.main_activity_087), color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Button(onClick = { selectedTab = "instances" }, modifier = Modifier.fillMaxWidth()) {
                                Text(tr(R.string.main_activity_088))
                            }
                        }
                        !homeHasJar -> {
                            Text(tr(R.string.main_activity_089), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text(tr(R.string.main_activity_090), color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Button(onClick = { downloadTargetId = null; selectedTab = "downloads" }, modifier = Modifier.fillMaxWidth()) {
                                Text(tr(R.string.main_activity_091))
                            }
                        }
                        else -> {
                            val statusText = runtimeStatusFor(selectedInstanceId)
                            val statusIsError = listOf(tr(R.string.main_activity_092), tr(R.string.main_activity_093), tr(R.string.main_activity_094), tr(R.string.main_activity_095)).any { statusText.contains(it) } ||
                                (statusText.contains(tr(R.string.server_runtime_service_037, "").trimEnd(')', '）')) && statusText != tr(R.string.server_runtime_service_037, 0))
                            val runtimeBelongsToSelectedInstance = ServerRuntimeState.activeInstanceId == selectedInstanceId
                            val serverOnline = runtimeBelongsToSelectedInstance && ServerRuntimeState.isOnline
                            val serverStarting = runtimeBelongsToSelectedInstance &&
                                (ServerRuntimeState.starting || (ServerRuntimeState.running && !ServerRuntimeState.ready))
                            val serverBusy = runtimeBelongsToSelectedInstance &&
                                (ServerRuntimeState.running || ServerRuntimeState.starting || ServerRuntimeState.process?.isAlive == true)
                            var restartPending by remember { mutableStateOf(false) }
                            LaunchedEffect(restartPending) {
                                if (restartPending) {
                                    while (ServerRuntimeState.process?.isAlive == true ||
                                        ServerRuntimeState.running || ServerRuntimeState.starting || ServerRuntimeState.stopping) {
                                        kotlinx.coroutines.delay(120)
                                    }
                                    startCurrentServer()
                                    kotlinx.coroutines.delay(150)
                                    while ((startPending || ServerRuntimeState.isStarting) && !ServerRuntimeState.isOnline) kotlinx.coroutines.delay(150)
                                    restartPending = false
                                }
                            }
                            val stoppingForSelectedInstance = runtimeBelongsToSelectedInstance && ServerRuntimeState.stopping
                            val effectiveStopPending = stopPending || stoppingForSelectedInstance
                            val startStopLabel = when {
                                ServerRuntimeState.killing && runtimeBelongsToSelectedInstance -> tr(R.string.main_activity_096)
                                effectiveStopPending -> tr(R.string.main_activity_097)
                                restartPending -> ""
                                serverOnline -> tr(R.string.main_activity_098)
                                startPending || serverStarting || (serverBusy && !serverOnline) -> tr(R.string.main_activity_075)
                                else -> tr(R.string.main_activity_099)
                            }
                            val startStopBusy = (ServerRuntimeState.killing && runtimeBelongsToSelectedInstance) || effectiveStopPending ||
                                (!restartPending && !serverOnline && (startPending || serverStarting || serverBusy))
                            val showForceClose = serverBusy || startPending || restartPending || effectiveStopPending
                            val showRestart = (serverOnline && !effectiveStopPending) || restartPending
                            Row(
                                modifier = Modifier.fillMaxWidth().animateContentSize(
                                    tween(320, easing = androidx.compose.animation.core.FastOutSlowInEasing)
                                ),
                                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                            ) {
                                Text(tr(R.string.main_activity_100), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 1, softWrap = false, modifier = Modifier.weight(1f))
                                // Startup/shutdown escape hatch stays immediately to the left of the main control.
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = showForceClose,
                                    enter = androidx.compose.animation.fadeIn(tween(240, easing = androidx.compose.animation.core.FastOutSlowInEasing)) +
                                        androidx.compose.animation.expandHorizontally(tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing), expandFrom = androidx.compose.ui.Alignment.End),
                                    exit = androidx.compose.animation.fadeOut(tween(160)) +
                                        androidx.compose.animation.shrinkHorizontally(tween(220, easing = androidx.compose.animation.core.FastOutSlowInEasing), shrinkTowards = androidx.compose.ui.Alignment.End)
                                ) {
                                    Box(Modifier.padding(start = 6.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            // Cancel any UI-side pending/restart flow as soon as force-close is requested.
                                            startEpoch[0]++
                                            startPending = false
                                            stopPending = false
                                            restartPending = false
                                            context.startService(Intent(context, ServerRuntimeService::class.java).setAction(ServerRuntimeService.ACTION_KILL))
                                        },
                                        enabled = showForceClose && !(ServerRuntimeState.killing && runtimeBelongsToSelectedInstance),
                                        modifier = Modifier.height(34.dp),
                                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                                    ) { Text(if (ServerRuntimeState.killing && runtimeBelongsToSelectedInstance) tr(R.string.main_activity_101) else tr(R.string.main_activity_102), style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false) }
                                    }
                                }
                                // Main start/stop control remains the rightmost control except during restart.
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = !restartPending,
                                    enter = androidx.compose.animation.fadeIn(tween(220, easing = androidx.compose.animation.core.FastOutSlowInEasing)) +
                                        androidx.compose.animation.expandHorizontally(tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing), expandFrom = androidx.compose.ui.Alignment.End),
                                    exit = androidx.compose.animation.fadeOut(tween(140)) +
                                        androidx.compose.animation.shrinkHorizontally(tween(220, easing = androidx.compose.animation.core.FastOutSlowInEasing), shrinkTowards = androidx.compose.ui.Alignment.End)
                                ) {
                                    Box(Modifier.padding(start = 6.dp)) {
                                    val buttonColor by androidx.compose.animation.animateColorAsState(
                                        when {
                                            startStopBusy -> MaterialTheme.colorScheme.outlineVariant
                                            serverOnline || effectiveStopPending -> MaterialTheme.colorScheme.error
                                            else -> Color(0xFF2E9E5B)
                                        },
                                        animationSpec = tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                                        label = "start-stop-color"
                                    )
                                    Button(
                                        onClick = {
                                            when {
                                                serverOnline && !effectiveStopPending && !restartPending -> {
                                                    stopPending = true
                                                    restartPending = false
                                                    context.startService(Intent(context, ServerRuntimeService::class.java).setAction(ServerRuntimeService.ACTION_STOP))
                                                }
                                                !serverBusy && !startPending && !effectiveStopPending && !restartPending -> startCurrentServer()
                                            }
                                        },
                                        enabled = when {
                                            effectiveStopPending || restartPending || startPending || serverStarting -> false
                                            serverOnline -> true
                                            serverBusy -> false
                                            else -> !homeDownloadBusy && !isCheckingDirectory
                                        },
                                        modifier = Modifier.height(34.dp),
                                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                            containerColor = buttonColor,
                                            contentColor = if (serverOnline || effectiveStopPending) MaterialTheme.colorScheme.onError else Color.White,
                                            disabledContainerColor = if (startStopBusy) buttonColor else buttonColor.copy(alpha = 0.55f),
                                            disabledContentColor = if (startStopBusy) MaterialTheme.colorScheme.onSurfaceVariant
                                                else if (serverOnline || effectiveStopPending) MaterialTheme.colorScheme.onError.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.8f)
                                        )
                                    ) {
                                        androidx.compose.animation.AnimatedContent(
                                            targetState = startStopLabel,
                                            transitionSpec = {
                                                (androidx.compose.animation.fadeIn(tween(240, easing = androidx.compose.animation.core.FastOutSlowInEasing)) +
                                                    androidx.compose.animation.slideInVertically(tween(280, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { it / 3 }) togetherWith
                                                    (androidx.compose.animation.fadeOut(tween(160)) +
                                                        androidx.compose.animation.slideOutVertically(tween(180)) { -it / 4 })
                                            },
                                            label = "start-stop-state"
                                        ) { label ->
                                            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                androidx.compose.material3.Icon(
                                                    if (label == tr(R.string.main_activity_099)) Icons.Filled.PlayArrow else Icons.Filled.Stop,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
                                            }
                                        }
                                    }
                                    }
                                }
                                // Restart slides in from the right only after startup has completed.
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = showRestart,
                                    enter = androidx.compose.animation.fadeIn(tween(240, easing = androidx.compose.animation.core.FastOutSlowInEasing)) +
                                        androidx.compose.animation.slideInHorizontally(tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { it / 2 } +
                                        androidx.compose.animation.expandHorizontally(tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing), expandFrom = androidx.compose.ui.Alignment.End),
                                    exit = androidx.compose.animation.fadeOut(tween(160)) +
                                        androidx.compose.animation.slideOutHorizontally(tween(220, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { it / 3 } +
                                        androidx.compose.animation.shrinkHorizontally(tween(220, easing = androidx.compose.animation.core.FastOutSlowInEasing), shrinkTowards = androidx.compose.ui.Alignment.End)
                                ) {
                                    Box(Modifier.padding(start = 6.dp)) {
                                    val restartSpin = remember { androidx.compose.animation.core.Animatable(0f) }
                                    LaunchedEffect(restartPending) {
                                        if (restartPending) {
                                            while (true) {
                                                restartSpin.snapTo(0f)
                                                restartSpin.animateTo(360f, tween(850, easing = androidx.compose.animation.core.LinearEasing))
                                            }
                                        } else restartSpin.snapTo(0f)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            if (!restartPending && serverOnline && !effectiveStopPending) {
                                                restartPending = true
                                                stopPending = false
                                                context.startService(Intent(context, ServerRuntimeService::class.java).setAction(ServerRuntimeService.ACTION_STOP))
                                            }
                                        },
                                        enabled = serverOnline && !restartPending && !effectiveStopPending,
                                        modifier = Modifier.height(34.dp),
                                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                                    ) {
                                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            androidx.compose.material3.Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = restartSpin.value })
                                            Text(if (restartPending) tr(R.string.main_activity_103) else tr(R.string.main_activity_104), style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
                                        }
                                    }
                                    }
                                }
                            }
                            if (statusIsError) {
                                Text(statusText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            }
                            val consoleNestedScrollGuard = remember {
                                object : NestedScrollConnection {
                                    override fun onPostScroll(
                                        consumed: Offset,
                                        available: Offset,
                                        source: NestedScrollSource
                                    ): Offset {
                                        // Keep unconsumed console swipe gestures inside the log area;
                                        // do not let an ancestor page/container move at the list edge.
                                        return Offset(0f, available.y)
                                    }
                                }
                            }
                            Surface(
                                modifier = Modifier.fillMaxWidth().height(220.dp)
                                    .nestedScroll(consoleNestedScrollGuard),
                                color = Color(0xFF121314),
                                shape = MaterialTheme.shapes.large,
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2E3033))
                            ) {
                                Box(Modifier.fillMaxSize()) {
                                    // Same structure as the fullscreen log (which selects correctly):
                                    // SelectionContainer directly wraps the scrolling Text, bar is an overlay.
                                    SelectionContainer {
                                        Text(
                                            consoleLines.joinToString("\n"),
                                            modifier = Modifier.fillMaxSize().verticalScroll(inlineConsoleScroll)
                                                .padding(start = 10.dp, end = 10.dp, top = 42.dp, bottom = 10.dp),
                                            style = MaterialTheme.typography.bodySmall.copy(platformStyle = PlatformTextStyle(includeFontPadding = true)),
                                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                            color = Color(0xFF8FE3A0)
                                        )
                                    }
                                    Row(
                                        Modifier.fillMaxWidth().height(32.dp).align(androidx.compose.ui.Alignment.TopStart).background(Color(0x55808080)).padding(horizontal = 4.dp),
                                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        TextButton(
                                            onClick = {
                                                copyToClipboard(context, "MC Server One logs", consoleLines.joinToString("\n"))
                                                AppSnackbar.show(tr(R.string.main_activity_068))
                                            },
                                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                            modifier = Modifier.height(30.dp)
                                        ) { Text(tr(R.string.main_activity_105), style = MaterialTheme.typography.labelLarge, color = Color(0xFFDDE6F0)) }
                                        TextButton(
                                            onClick = { ServerRuntimeState.clearLogs() },
                                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                            modifier = Modifier.height(30.dp)
                                        ) { Text(tr(R.string.main_activity_106), style = MaterialTheme.typography.labelLarge, color = Color(0xFFDDE6F0)) }
                                        IconButton(onClick = { showConsoleFullscreen = true }, modifier = Modifier.size(30.dp)) {
                                            Text("⛶", style = MaterialTheme.typography.titleMedium, color = Color(0xFFDDE6F0))
                                        }
                                    }
                                }
                            }
                            ConsoleCommandInputBar(
                                value = consoleCommand,
                                onValueChange = { consoleCommand = it },
                                enabled = ServerRuntimeState.running,
                                onSend = { sendConsoleCommand() }
                            )
                            // Always-visible live figures: process CPU, phone RAM in use / total, server uptime.
                            var sysMemText by remember { mutableStateOf("--") }
                            LaunchedEffect(Unit) {
                                val am = context.getSystemService(android.app.ActivityManager::class.java)
                                while (true) {
                                    val info = android.app.ActivityManager.MemoryInfo()
                                    am?.getMemoryInfo(info)
                                    if (info.totalMem > 0) {
                                        val gb = 1024.0 * 1024.0 * 1024.0
                                        sysMemText = "%.1f/%.1f GB".format((info.totalMem - info.availMem) / gb, info.totalMem / gb)
                                    }
                                    kotlinx.coroutines.delay(2000)
                                }
                            }
                            var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
                            LaunchedEffect(ServerRuntimeState.startedAtMs) {
                                while (ServerRuntimeState.startedAtMs > 0L) { nowMs = System.currentTimeMillis(); kotlinx.coroutines.delay(1000) }
                            }
                            val activeHere = ServerRuntimeState.activeInstanceId == selectedInstanceId && ServerRuntimeState.running && ServerRuntimeState.startedAtMs > 0L
                            val uptimeSeconds = if (activeHere) ((nowMs - ServerRuntimeState.startedAtMs) / 1000).coerceAtLeast(0) else -1L
                            val cpuText = if (activeHere) "%.0f%%".format(ServerRuntimeState.cpuPercent) else "--"
                            val uptimeText = if (uptimeSeconds >= 0) "%02d:%02d:%02d".format(uptimeSeconds / 3600, (uptimeSeconds % 3600) / 60, uptimeSeconds % 60) else "--:--:--"
                            Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)) {
                                Column(Modifier.fillMaxWidth().animateContentSize()) {
                                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                    listOf(
                                        Triple(Icons.Outlined.Memory, cpuText, 0.8f),
                                        Triple(RamIcon, sysMemText, 1.5f),
                                        Triple(Icons.Outlined.Alarm, uptimeText, 1.2f)
                                    ).forEach { (icon, text, weight) ->
                                        Row(Modifier.weight(weight), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                            androidx.compose.material3.Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                            Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                                var playersExpanded by remember { mutableStateOf(false) }
                                val playersHere = activeHere && ServerRuntimeState.isOnline
                                val playerNames = if (playersHere) ServerRuntimeState.players else emptyList()
                                val playerCountText = if (!playersHere) "-/-" else
                                    "${playerNames.size}/" + (ServerRuntimeState.maxPlayers.takeIf { it > 0 }?.toString() ?: "?")
                                if (TunnelState.autoEnabled) {
                                    androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    val ownsRuntime = ServerRuntimeState.activeInstanceId == selectedInstanceId
                                    val serverReady = ownsRuntime && ServerRuntimeState.isOnline && !ServerRuntimeState.stopping
                                    val tunnelAddress = if (serverReady) TunnelState.addresses.firstOrNull() else null
                                    val tunnelProblem = if (serverReady) TunnelState.problem else null
                                    Row(
                                        Modifier.fillMaxWidth().clickable(enabled = tunnelAddress != null) {
                                            copyToClipboard(context, "address", tunnelAddress.orEmpty())
                                            AppSnackbar.show(tr(R.string.main_activity_107))
                                        }.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        androidx.compose.material3.Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(18.dp), tint = if (tunnelProblem != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                                        Text(
                                            when {
                                                ownsRuntime && ServerRuntimeState.stopping -> tr(R.string.main_activity_108)
                                                ownsRuntime && (ServerRuntimeState.starting || (ServerRuntimeState.running && !ServerRuntimeState.ready)) -> tr(R.string.main_activity_109)
                                                !serverReady -> tr(R.string.main_activity_110)
                                                tunnelAddress != null -> tr(R.string.main_activity_111, tunnelAddress) + if (TunnelState.warning != null) tr(R.string.main_activity_112) else ""
                                                tunnelProblem != null -> tr(R.string.main_activity_113)
                                                TunnelState.running -> tr(R.string.main_activity_114) + TunnelState.status
                                                else -> tr(R.string.main_activity_115)
                                            },
                                            style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                            color = if (tunnelProblem != null && tunnelAddress == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                        )
                                        if (tunnelAddress != null) androidx.compose.material3.Icon(Icons.Filled.ContentCopy, contentDescription = tr(R.string.main_activity_116), modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                Row(
                                    Modifier.fillMaxWidth().clickable(enabled = playerNames.isNotEmpty()) { playersExpanded = !playersExpanded }
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    androidx.compose.material3.Icon(Icons.Outlined.Group, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                    Text(tr(R.string.main_activity_117), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                    Text(playerCountText, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                    if (playerNames.isNotEmpty()) {
                                        androidx.compose.material3.Icon(
                                            Icons.Filled.KeyboardArrowDown, contentDescription = if (playersExpanded) tr(R.string.main_activity_118) else tr(R.string.main_activity_119),
                                            modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = if (playersExpanded) 180f else 0f },
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                var managedPlayer by remember { mutableStateOf<String?>(null) }
                                if (playersExpanded && playerNames.isNotEmpty()) {
                                    Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, bottom = 6.dp)) {
                                        playerNames.forEach { name ->
                                            Row(
                                                Modifier.fillMaxWidth().clickable { managedPlayer = name }.padding(start = 23.dp, top = 2.dp, bottom = 2.dp),
                                                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                                            ) {
                                                Text(name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1)
                                                TextButton(onClick = { managedPlayer = name }) { Text(tr(R.string.main_activity_120)) }
                                            }
                                        }
                                    }
                                }
                                managedPlayer?.let { target ->
                                    PlayerManageDialog(
                                        name = target,
                                        canSend = ServerRuntimeState.isOnline && PLAYER_NAME_PATTERN.matches(target),
                                        onSend = { command ->
                                            context.startService(Intent(context, ServerRuntimeService::class.java)
                                                .setAction(ServerRuntimeService.ACTION_INPUT)
                                                .putExtra(ServerRuntimeService.EXTRA_COMMAND, command))
                                        },
                                        onDismiss = { managedPlayer = null }
                                    )
                                }
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    configInstanceId = selectedInstanceId
                                    selectedTab = "detail"
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(tr(R.string.main_activity_121))
                            }
                        }
                    }
                }
            }
                Spacer(Modifier.height(8.dp))
                Text("MC Server One · Android Edition · $appVersionLabel", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
    }
}
