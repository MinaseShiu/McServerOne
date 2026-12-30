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
internal fun HomeState.SettingsTab(col: ColumnScope, themeMode: String, themeColor: String) {
    with(col) {
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {

            val themeColorOptions = listOf(
                "blue" to (tr(R.string.main_activity_245) to Color(0xFF3569B8)),
                "green" to (tr(R.string.main_activity_246) to Color(0xFF24B86B)),
                "purple" to (tr(R.string.main_activity_247) to Color(0xFF7656A8)),
                "red" to (tr(R.string.main_activity_248) to Color(0xFFBA3B42)),
                "orange" to (tr(R.string.main_activity_249) to Color(0xFFB66A22)),
                "teal" to (tr(R.string.main_activity_250) to Color(0xFF168477))
            )
            val themeColorInfo = themeColorOptions.firstOrNull { it.first == themeColor }?.second ?: themeColorOptions.first().second
            val themeModeLabel = mapOf("light" to tr(R.string.main_activity_251), "dark" to tr(R.string.main_activity_252), "system" to tr(R.string.main_activity_253))[themeMode] ?: tr(R.string.main_activity_251)
            val powerManager = remember { context.getSystemService(android.os.PowerManager::class.java) }
            var overlayOn by remember { mutableStateOf(preferences.getBoolean(KeepAliveOverlay.PREF, false)) }
            var overlayGranted by remember { mutableStateOf(KeepAliveOverlay.canDraw(context)) }
            // The switch only turns on once the permission really exists; this remembers that the user asked for it
            // and is in the system settings page granting it.
            var overlayPending by remember { mutableStateOf(false) }
            // The permission is granted on another screen; poll while this page is showing.
            LaunchedEffect(Unit) {
                while (true) {
                    overlayGranted = KeepAliveOverlay.canDraw(context)
                    if (overlayPending && overlayGranted) {
                        overlayPending = false; overlayOn = true
                        preferences.edit().putBoolean(KeepAliveOverlay.PREF, true).apply()
                    }
                    if (overlayOn && !overlayGranted) {
                        // Permission was withdrawn in system settings: the feature is not actually active.
                        overlayOn = false
                        preferences.edit().putBoolean(KeepAliveOverlay.PREF, false).apply()
                        KeepAliveOverlay.hide(context)
                    }
                    if (overlayOn && overlayGranted && ServerRuntimeState.isOnline) KeepAliveOverlay.show(context)
                    kotlinx.coroutines.delay(1000)
                }
            }
            val unrestricted = BackgroundAccess.isUnrestricted(context)
            val installedJava = SUPPORTED_JAVA_VERSIONS.filter { javaInstalled[it] == true }
            val icons = Icons.Filled

            SettingsLabel(tr(R.string.main_activity_254))
            SettingsGroup {
                SettingsItem(icons.Palette, tr(R.string.main_activity_255), null, themeModeLabel, { selectionSheet = "appearance" }, valueDot = themeColorInfo.second)
                SettingsItem(
                    icons.Language, tr(R.string.settings_language), null,
                    when (AppLanguage.saved(context)) {
                        AppLanguage.ZH -> tr(R.string.language_zh)
                        AppLanguage.EN -> tr(R.string.language_en)
                        else -> tr(R.string.language_system)
                    },
                    { selectionSheet = "language" }
                )
            }
            SettingsLabel(tr(R.string.main_activity_256))
            SettingsGroup {
                SettingsItem(icons.Folder, tr(R.string.main_activity_257), if (isReady) tr(R.string.main_activity_258) else tr(R.string.main_activity_259), if (isReady) tr(R.string.main_activity_260) else tr(R.string.main_activity_261), { openStoragePicker(true) })
                SettingsItem(
                    icons.LocalCafe, tr(R.string.main_activity_138),
                    if (installedJava.isEmpty()) tr(R.string.main_activity_262) else tr(R.string.main_activity_263) + installedJava.joinToString(" · ") { "Java $it" },
                    tr(R.string.main_activity_120), { selectionSheet = "javaManage" }
                )
                SettingsItem(
                    icons.Download, tr(R.string.main_activity_264), tr(R.string.main_activity_265),
                    DownloadSources.shortLabel(globalSource), { selectionSheet = "globalSource" }
                )
            }
            SettingsLabel(tr(R.string.main_activity_266))
            SettingsGroup {
                SettingsItem(
                    icons.BatteryChargingFull, tr(R.string.main_activity_267),
                    (if (unrestricted) tr(R.string.main_activity_268) else tr(R.string.main_activity_269)) +
                        if (powerManager?.isPowerSaveMode == true) tr(R.string.main_activity_270) else "",
                    if (unrestricted) null else tr(R.string.main_activity_271),
                    if (unrestricted) null else ({ BackgroundAccess.requestUnrestricted(context) })
                )
                SettingsItem(
                    icons.PictureInPictureAlt, tr(R.string.main_activity_272),
                    tr(R.string.main_activity_273) +
                        if (overlayPending && !overlayGranted) tr(R.string.main_activity_274) else "",
                    null, null,
                    trailing = {
                        androidx.compose.material3.Switch(checked = overlayOn, onCheckedChange = { on ->
                            if (!on) {
                                overlayPending = false
                                overlayOn = false
                                preferences.edit().putBoolean(KeepAliveOverlay.PREF, false).apply()
                                KeepAliveOverlay.hide(context)
                                // Android does not let an app revoke this permission itself; take the user to the page where it can be switched off.
                                if (KeepAliveOverlay.canDraw(context)) {
                                    AppSnackbar.show(tr(R.string.overlay_revoke_hint))
                                    KeepAliveOverlay.openPermissionSettings(context)
                                }
                            } else if (KeepAliveOverlay.canDraw(context)) {
                                overlayOn = true
                                preferences.edit().putBoolean(KeepAliveOverlay.PREF, true).apply()
                                if (ServerRuntimeState.isOnline) KeepAliveOverlay.show(context)
                            } else {
                                // No permission yet: stay off, send the user to grant it; the switch turns on by itself afterwards.
                                overlayPending = true
                                KeepAliveOverlay.openPermissionSettings(context)
                            }
                        })
                    }
                )
            }
            SettingsLabel(tr(R.string.main_activity_275))
            SettingsGroup {
                SettingsItem(icons.Info, "MC Server One", tr(R.string.main_activity_276, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE), null, null)
                SettingsItem(
                    icons.SystemUpdate, tr(R.string.main_activity_277),
                    updateNote.ifBlank { tr(R.string.main_activity_278) },
                    if (updateChecking) tr(R.string.main_activity_279) else tr(R.string.main_activity_280),
                    { if (updateInfo != null) updateDialog = true else checkForUpdate() }
                )
                SettingsItem(icons.Link, tr(R.string.main_activity_281), "github.com/MinaseShiu/McServerOne", null, {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/MinaseShiu/McServerOne")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                })
            }
                Spacer(Modifier.height(8.dp))
                Text("MC Server One · Android Edition · $appVersionLabel", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
    }
}
