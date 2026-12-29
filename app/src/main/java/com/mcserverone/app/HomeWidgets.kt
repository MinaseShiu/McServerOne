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

@Composable
internal fun DetailInfoRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f).padding(start = 16.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
    }
}

@Composable
internal fun DetailFeatureRow(title: String, description: String, status: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(status, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp))
    }
}


internal fun coreIconUrlFor(core: String?): String? = when (core?.lowercase()?.replace("-", "")?.replace("_", "")) {
    "vanilla" -> "https://avatars.githubusercontent.com/u/1162641?v=4"
    "paper" -> "https://avatars.githubusercontent.com/u/7608950?v=4"
    "purpur" -> "https://avatars.githubusercontent.com/u/94729614?v=4"
    "spigot" -> "https://avatars.githubusercontent.com/u/4350249?v=4"
    "bukkit" -> "https://avatars.githubusercontent.com/u/544609?v=4"
    "fabric" -> "https://avatars.githubusercontent.com/u/21025855?v=4"
    "forge" -> "https://avatars.githubusercontent.com/u/1390178?v=4"
    "neoforge" -> "https://avatars.githubusercontent.com/u/138629134?v=4"
    "quilt" -> "https://avatars.githubusercontent.com/u/78571508?v=4"
    else -> null
}

internal fun coreIconAssetFor(core: String?): String? {
    val assetName = core
        ?.lowercase()
        ?.filter { it.isLetterOrDigit() }
        ?.takeIf { it.isNotBlank() }
        ?: return null
    // Any matching PNG bundled in assets/core-icons is supported, including custom cores.
    return "file:///android_asset/core-icons/$assetName.png"
}

@Composable
internal fun CoreIcon(core: String?, size: Int) {
    // Bundled copy first (instant); the remote avatar is only a fallback if the asset is missing.
    val assetUrl = coreIconAssetFor(core)
    val remoteUrl = coreIconUrlFor(core)
    var assetFailed by remember(assetUrl) { mutableStateOf(false) }
    var remoteFailed by remember(remoteUrl) { mutableStateOf(false) }
    val model = if (assetUrl != null && !assetFailed) assetUrl else if (remoteUrl != null && !remoteFailed) remoteUrl else null
    if (model != null) {
        AsyncImage(
            model = model,
            contentDescription = core?.let { tr(R.string.main_activity_443, it) },
            modifier = Modifier.size(size.dp).then(
                if (core?.equals("quilt", ignoreCase = true) == true) Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape((size * 0.22f).dp)) else Modifier
            ),
            onError = { if (model == assetUrl) assetFailed = true else remoteFailed = true }
        )
    } else {
        Text(core?.take(1)?.uppercase() ?: "◇", modifier = Modifier.size(size.dp), style = MaterialTheme.typography.titleLarge)
    }
}

 
@Composable
internal fun HomeNavGlyph(animationTrigger: Int) {
    val scale = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(animationTrigger) {
        if (animationTrigger > 0) {
            scale.animateTo(1.14f, tween(220, easing = androidx.compose.animation.core.FastOutSlowInEasing))
            scale.animateTo(1f, tween(360, easing = androidx.compose.animation.core.FastOutSlowInEasing))
        }
    }
    androidx.compose.material3.Icon(
        Icons.Filled.Home,
        contentDescription = null,
        modifier = Modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value }
    )
}

@Composable
internal fun ServerNavGlyph(selected: Boolean, animationTrigger: Int) {
    val color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    val topX = remember { androidx.compose.animation.core.Animatable(0f) }
    val bottomX = remember { androidx.compose.animation.core.Animatable(0f) }
    val travel = with(androidx.compose.ui.platform.LocalDensity.current) { 12.dp.toPx() }
    LaunchedEffect(animationTrigger) {
        if (animationTrigger > 0) {
            // Slide apart from the resting icon first, then come back together.
            kotlinx.coroutines.coroutineScope {
                launch {
                    topX.animateTo(-travel, tween(200, easing = androidx.compose.animation.core.FastOutSlowInEasing))
                    topX.animateTo(0f, tween(640, easing = androidx.compose.animation.core.FastOutSlowInEasing))
                }
                launch {
                    bottomX.animateTo(travel, tween(200, easing = androidx.compose.animation.core.FastOutSlowInEasing))
                    bottomX.animateTo(0f, tween(640, easing = androidx.compose.animation.core.FastOutSlowInEasing))
                }
            }
        }
    }
    Column(
        modifier = Modifier.size(24.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp, androidx.compose.ui.Alignment.CenterVertically)
    ) {
        listOf(topX.value, bottomX.value).forEach { offset ->
            Row(
                modifier = Modifier.fillMaxWidth().height(8.dp).graphicsLayer { translationX = offset },
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.weight(1f).height(8.dp)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(2.dp))
                        .background(color.copy(alpha = 0.18f))
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 3.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(Modifier.size(3.dp).clip(CircleShape).background(color))
                        Box(Modifier.fillMaxWidth(0.62f).height(2.dp).clip(CircleShape).background(color.copy(alpha = 0.8f)))
                    }
                }
            }
        }
    }
    }


@Composable
internal fun ConsoleCommandInputBar(
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    onSend: () -> Unit,
    fullscreen: Boolean = false
) {
    var quickMenuExpanded by remember { mutableStateOf(false) }
    val quickCommands = listOf(
        "list" to tr(R.string.main_activity_444),
        "help" to tr(R.string.main_activity_445),
        "save-all" to tr(R.string.main_activity_446),
        "time query daytime" to tr(R.string.main_activity_447),
        "weather clear" to tr(R.string.main_activity_448)
    )
    val borderColor = if (fullscreen) Color(0xFF526477) else MaterialTheme.colorScheme.outlineVariant
    val focusedBorderColor = if (fullscreen) Color(0xFF65C987) else MaterialTheme.colorScheme.primary

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
    ) {
        val kbC = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
        Box(modifier = Modifier.weight(1f).height(56.dp)) {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSend(); kbC?.hide() }),
                modifier = Modifier.fillMaxSize(),
                singleLine = true,
                textStyle = LocalTextStyle.current.copy(textAlign = androidx.compose.ui.text.style.TextAlign.Start),
                placeholder = { Text(if (enabled) tr(R.string.main_activity_449) else tr(R.string.main_activity_450)) },
                enabled = enabled,
                shape = MaterialTheme.shapes.large,
                trailingIcon = {
                    androidx.compose.material3.IconButton(
                        onClick = { quickMenuExpanded = true },
                        enabled = enabled
                    ) {
                        androidx.compose.material3.Icon(
                            imageVector = Icons.Filled.Menu,
                            contentDescription = tr(R.string.main_activity_451),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                },
                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = focusedBorderColor,
                    unfocusedBorderColor = borderColor,
                    focusedTextColor = if (fullscreen) Color.White else MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = if (fullscreen) Color.White else MaterialTheme.colorScheme.onSurface
                )
            )
            androidx.compose.material3.DropdownMenu(
                expanded = quickMenuExpanded,
                onDismissRequest = { quickMenuExpanded = false }
            ) {
                quickCommands.forEach { (command, description) ->
                    androidx.compose.material3.DropdownMenuItem(
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(command, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        },
                        onClick = { onValueChange(command); quickMenuExpanded = false },
                        enabled = enabled
                    )
                }
            }
        }
        Button(
            onClick = onSend,
            enabled = enabled && value.isNotBlank(),
            modifier = Modifier.weight(0.34f).height(56.dp),
            shape = MaterialTheme.shapes.large,
            colors = if (fullscreen) androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Color(0xFF248A52)) else androidx.compose.material3.ButtonDefaults.buttonColors(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 0.dp)
        ) {
            androidx.compose.material3.Icon(
                imageVector = Icons.Filled.Send,
                contentDescription = tr(R.string.main_activity_452),
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

/** Reads what to launch straight from an instance folder: server-info.json first, then the jar files present. */
internal fun resolveLaunchTarget(directory: File): String? {
    val info = File(directory, "server-info.json")
    if (info.isFile) {
        runCatching { JSONObject(info.readText()) }.getOrNull()?.let { metadata ->
            metadata.optString("launchTarget").takeIf { it.isNotBlank() }?.let { return it }
            metadata.optString("jarFile").takeIf { it.isNotBlank() && File(directory, it).isFile }?.let { return it }
        }
    }
    val jars = directory.listFiles()?.filter {
        it.isFile && it.name.endsWith(".jar", ignoreCase = true) &&
            !it.name.contains("installer", ignoreCase = true) &&
            !it.name.contains(".backup-", ignoreCase = true) &&
            !it.name.contains(".replace-temp-", ignoreCase = true)
    }?.map { it.name }.orEmpty()
    return jars.firstOrNull { parseServerJarName(it) != null } ?: jars.firstOrNull()
}

internal val PLAYER_NAME_PATTERN = Regex("[A-Za-z0-9_.]{1,32}")

@Composable
internal fun PlayerManageDialog(name: String, canSend: Boolean, onSend: (String) -> Unit, onDismiss: () -> Unit) {
    var reason by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf<String?>(null) }
    val cleanReason = reason.replace(Regex("[\\r\\n]+"), " ").trim().take(100)
    fun run(command: String) { onSend(command); onDismiss() }
    if (confirm != null) {
        val (title, message, command) = when (confirm) {
            "ban" -> Triple(tr(R.string.main_activity_453, name), tr(R.string.main_activity_454), "ban $name" + if (cleanReason.isNotEmpty()) " $cleanReason" else "")
            else -> Triple(tr(R.string.main_activity_455, name), tr(R.string.main_activity_456), "deop $name")
        }
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(title) },
            text = { Text(message) },
            confirmButton = { Button(onClick = { run(command) }) { Text(tr(R.string.main_activity_060)) } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text(tr(R.string.main_activity_395)) } }
        )
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr(R.string.main_activity_457, name)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!canSend) Text(tr(R.string.main_activity_458), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = reason, onValueChange = { reason = it },
                    label = { Text(tr(R.string.main_activity_459)) }, singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(enabled = canSend, modifier = Modifier.weight(1f), onClick = { run("kick $name" + if (cleanReason.isNotEmpty()) " $cleanReason" else "") }) { Text(tr(R.string.main_activity_460)) }
                    OutlinedButton(
                        enabled = canSend, modifier = Modifier.weight(1f),
                        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        onClick = { confirm = "ban" }
                    ) { Text(tr(R.string.main_activity_461)) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(enabled = canSend, modifier = Modifier.weight(1f), onClick = { run("op $name") }) { Text(tr(R.string.main_activity_462)) }
                    OutlinedButton(enabled = canSend, modifier = Modifier.weight(1f), onClick = { confirm = "deop" }) { Text(tr(R.string.main_activity_463)) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(enabled = canSend, modifier = Modifier.weight(1f), onClick = { run("whitelist add $name") }) { Text(tr(R.string.main_activity_464)) }
                    OutlinedButton(enabled = canSend, modifier = Modifier.weight(1f), onClick = { run("whitelist remove $name") }) { Text(tr(R.string.main_activity_465)) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr(R.string.main_activity_197)) } }
    )
}

/** Navigation depth used to pick the page transition: main tabs, instance detail, then its sub-pages. */
internal fun tabDepth(tab: String): Int = when (tab) {
    "detail" -> 1
    "downloads", "serverSettings", "mods", "worlds" -> 2
    else -> 0
}


/** Release versions look like 1.21 or 1.21.4; anything else (snapshots, -pre, -rc, 24w14a) is a test build. */
internal fun isStableMcVersion(version: String): Boolean = Regex("^\\d+\\.\\d+(\\.\\d+)?$").matches(version)

internal fun isStableLoaderVersion(version: String): Boolean =
    !Regex("(alpha|beta|rc|pre|snapshot|dev|nightly)", RegexOption.IGNORE_CASE).containsMatchIn(version)

/** Maps a picker label ("自动（推荐）", "官方", "镜像", "自定义下载地址模板") to its stored key. */
internal fun sourceKeyOf(choice: String): String = when {
    choice.startsWith(tr(R.string.download_sources_001)) -> DownloadSources.OFFICIAL
    choice.startsWith(tr(R.string.download_sources_002)) -> DownloadSources.MIRROR
    choice == tr(R.string.main_activity_233) -> "custom"
    else -> DownloadSources.AUTO
}

internal fun formatSize(bytes: Long): String = when {
    bytes >= 1L shl 30 -> String.format(java.util.Locale.US, "%.1f GB", bytes / (1024.0 * 1024 * 1024))
    bytes >= 1L shl 20 -> "${bytes / (1024 * 1024)} MB"
    bytes > 0 -> "${maxOf(1L, bytes / 1024)} KB"
    else -> "0 MB"
}

@Composable
internal fun SettingsLabel(text: String) {
    Text(
        text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 6.dp, top = 10.dp, bottom = 2.dp)
    )
}

@Composable
internal fun SettingsGroup(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) { Column(content = content) }
}

/** One row of the settings list: icon, title + grey caption, and either a value with a chevron or a custom trailing control. */
@Composable
internal fun SettingsItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String?,
    value: String?,
    onClick: (() -> Unit)?,
    valueDot: Color? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        Modifier.fillMaxWidth().let { if (onClick != null) it.clickable(onClick = onClick) else it }.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f), modifier = Modifier.size(34.dp)) {
            Box(contentAlignment = androidx.compose.ui.Alignment.Center) {
                androidx.compose.material3.Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (!subtitle.isNullOrBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (trailing != null) trailing()
        else if (value != null || onClick != null) {
            if (valueDot != null) Box(Modifier.size(14.dp).clip(androidx.compose.foundation.shape.CircleShape).background(valueDot))
            if (value != null) Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
            if (onClick != null) androidx.compose.material3.Icon(
                Icons.Filled.ChevronRight, contentDescription = null,
                modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}


/** A 40dp round icon button: the ripple is always a circle, so equal spacing between buttons looks equal. */
@Composable
internal fun CircleIconButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    content: @Composable () -> Unit
) {
    Box(
        Modifier.size(40.dp).clip(androidx.compose.foundation.shape.CircleShape)
            .clickable(enabled = enabled, role = androidx.compose.ui.semantics.Role.Button, onClick = onClick),
        contentAlignment = androidx.compose.ui.Alignment.Center
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides (if (enabled) contentColor else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f))
        ) { content() }
    }
}
