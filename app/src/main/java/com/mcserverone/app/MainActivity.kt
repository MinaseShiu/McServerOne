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

private fun requiredJavaMajor(version: String?): Int {
    if (version.isNullOrBlank()) return 21
    val m = Regex("^(\\d+)\\.(\\d+)(?:\\.(\\d+))?").find(version) ?: return 21
    val major = m.groupValues[1].toIntOrNull() ?: return 21
    val minor = m.groupValues[2].toIntOrNull() ?: return 21
    val patch = m.groupValues[3].toIntOrNull() ?: 0
    if (major >= 26) return 25
    // Forge 1.21.11 ships classes built for Java 25 (class file version 69), so Java 21 cannot even load its main class.
    if (major == 1 && minor == 21 && patch >= 11) return 25
    if (major == 1 && minor >= 20 && (minor > 20 || patch >= 5)) return 21
    if (major == 1 && minor >= 17) return 17
    return 8
}

/** Java the app picks for a Minecraft version: 8 up to 1.16.5, 17 for 1.17-1.20.4, 21 from 1.20.5. */
private fun recommendedJavaMajor(version: String?): Int = requiredJavaMajor(version)

/** Legacy versions (<= 1.16.5) need Java 8; newer ones need at least the recommended Java. */
private fun isJavaCompatible(selected: Int, version: String?): Boolean {
    val recommended = recommendedJavaMajor(version)
    return if (recommended == 8) selected == 8 else selected >= recommended
}

/** Follows the recommended Java unless the user picked one explicitly for this instance. */
private fun effectiveJavaMajor(prefs: android.content.SharedPreferences, instanceId: String, version: String?): Int {
    val recommended = recommendedJavaMajor(version)
    return if (prefs.getBoolean("java_user_set_$instanceId", false)) prefs.getInt("java_major_$instanceId", recommended) else recommended
}

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguage.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // A fresh app entry starts a new visible console session; this only clears the in-memory UI buffer,
        // never the server's on-disk logs or the running Java process.
        if (savedInstanceState == null) ServerRuntimeState.clearLogs()
        // Edge-to-edge: draw behind the system bars and into the display cutout; Scaffold, the cutout padding and
        // the IME padding below keep content clear of them.
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 28) {
            window.attributes = window.attributes.also {
                it.layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        setContent {
            val preferences = remember { getSharedPreferences("download_settings", Context.MODE_PRIVATE) }
            var themeMode by remember { mutableStateOf(preferences.getString("theme_mode", "light") ?: "light") }
            var themeColor by remember { mutableStateOf(preferences.getString("theme_color", "blue") ?: "blue") }
            val systemDark = isSystemInDarkTheme()
            val useDarkTheme = when (themeMode) {
                "light" -> false
                "system" -> systemDark
                else -> true
            }
            val accent = when (themeColor) {
                "blue" -> Color(0xFF2196F3)
                "green" -> Color(0xFF24B86B)
                "purple" -> Color(0xFF7656A8)
                "red" -> Color(0xFFBA3B42)
                "orange" -> Color(0xFFB66A22)
                "teal" -> Color(0xFF168477)
                else -> Color(0xFF2196F3)
            }
            // Neutral grey surfaces: the accent only marks actions and selected states, it never tints backgrounds.
            val scheme = if (useDarkTheme) {
                val base = Color(0xFF121214)
                darkColorScheme(
                    primary = accent, secondary = accent, tertiary = accent,
                    background = base, surface = base,
                    surfaceContainerLowest = Color(0xFF0E0E10), surfaceContainerLow = Color(0xFF1A1A1C),
                    surfaceContainer = Color(0xFF1E1E21), surfaceContainerHigh = Color(0xFF28282B),
                    surfaceContainerHighest = Color(0xFF333336), surfaceVariant = Color(0xFF2C2C30),
                    surfaceBright = Color(0xFF38383B), surfaceDim = base,
                    onBackground = Color(0xFFE4E4E6), onSurface = Color(0xFFE4E4E6), onSurfaceVariant = Color(0xFFA8A9AD),
                    outline = Color(0xFF78797D), outlineVariant = Color(0xFF3F4044),
                    primaryContainer = androidx.compose.ui.graphics.lerp(Color(0xFF28282B), accent, 0.22f),
                    onPrimaryContainer = Color(0xFFF1F1F3),
                    secondaryContainer = androidx.compose.ui.graphics.lerp(Color(0xFF28282B), accent, 0.22f),
                    onSecondaryContainer = Color(0xFFF1F1F3),
                    tertiaryContainer = Color(0xFF333336), onTertiaryContainer = Color(0xFFE4E4E6)
                )
            } else {
                val base = Color(0xFFF4F4F5)
                lightColorScheme(
                    primary = accent, secondary = accent, tertiary = accent,
                    background = base, surface = base,
                    surfaceContainerLowest = base, surfaceContainerLow = Color(0xFFEDEDEF),
                    surfaceContainer = Color(0xFFE8E8EA), surfaceContainerHigh = Color(0xFFE2E2E4),
                    surfaceContainerHighest = Color(0xFFDCDCDF), surfaceVariant = Color(0xFFE3E3E6),
                    surfaceBright = base, surfaceDim = Color(0xFFD9D9DC),
                    onBackground = Color(0xFF1C1C1E), onSurface = Color(0xFF1C1C1E), onSurfaceVariant = Color(0xFF5F6063),
                    outline = Color(0xFF8A8B8F), outlineVariant = Color(0xFFCFD0D3),
                    primaryContainer = androidx.compose.ui.graphics.lerp(Color(0xFFE8E8EA), accent, 0.20f),
                    onPrimaryContainer = Color(0xFF1C1C1E),
                    secondaryContainer = androidx.compose.ui.graphics.lerp(Color(0xFFE8E8EA), accent, 0.20f),
                    onSecondaryContainer = Color(0xFF1C1C1E),
                    tertiaryContainer = Color(0xFFDCDCDF), onTertiaryContainer = Color(0xFF1C1C1E)
                )
            }
            androidx.compose.runtime.SideEffect {
                androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !useDarkTheme
                    isAppearanceLightNavigationBars = !useDarkTheme
                }
            }
            MaterialTheme(colorScheme = scheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                  val rootFocus = LocalFocusManager.current
                  androidx.compose.foundation.layout.Box(
                    Modifier.fillMaxSize()
                        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                        // App-wide: tapping any blank area drops the text-field focus (cursor + keyboard).
                        .pointerInput(Unit) { detectTapGestures { rootFocus.clearFocus(force = true) } }
                  ) {
                    MCServerOneHome(
                        themeMode = themeMode,
                        themeColor = themeColor,
                        onThemeModeChange = { value ->
                            themeMode = value
                            preferences.edit().putString("theme_mode", value).apply()
                        },
                        onThemeColorChange = { value ->
                            themeColor = value
                            preferences.edit().putString("theme_color", value).apply()
                        }
                    )
                  }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MCServerOneHome(
    themeMode: String,
    themeColor: String,
    onThemeModeChange: (String) -> Unit,
    onThemeColorChange: (String) -> Unit
) {
    val context = LocalContext.current
    var terminalCommand by remember { mutableStateOf("") }
    var terminalOutput by remember { mutableStateOf(tr(R.string.main_activity_001)) }
    var isTerminalRunning by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val preferences = remember { context.getSharedPreferences("download_settings", Context.MODE_PRIVATE) }
    var selectedTab by remember { mutableStateOf("home") }
    var resumeRefreshToken by remember { mutableStateOf(0) }
    val savedTreeUriAtLaunch = remember { preferences.getString("selected_tree_uri", null) }
    val hasSavedStoragePermission = remember(savedTreeUriAtLaunch) {
        !savedTreeUriAtLaunch.isNullOrBlank() && runCatching {
            context.contentResolver.persistedUriPermissions.any {
                it.uri.toString() == savedTreeUriAtLaunch && (it.isReadPermission || it.isWritePermission)
            }
        }.getOrDefault(false)
    }
    var selectedTreeUri by remember {
        mutableStateOf(if (hasSavedStoragePermission) Uri.parse(savedTreeUriAtLaunch) else null)
    }
    var status by remember { mutableStateOf(tr(R.string.main_activity_002)) }
    var isReady by remember { mutableStateOf(hasSavedStoragePermission) }
    var isRestoringStorage by remember { mutableStateOf(hasSavedStoragePermission) }
    var hasServerFolder by remember {
        val savedId = preferences.getString("selected_instance", "").orEmpty()
        val savedIds = preferences.getStringSet("instance_ids", emptySet()) ?: emptySet()
        mutableStateOf(
            preferences.getBoolean("instance_has_folder_$savedId", savedId.isNotBlank() && savedId in savedIds)
        )
    }
    var hasServerJar by remember {
        val savedId = preferences.getString("selected_instance", "").orEmpty()
        val cachedCore = preferences.getString("mc_core_$savedId", null)
        val cachedVersion = preferences.getString("mc_version_$savedId", null)
        mutableStateOf(
            preferences.getBoolean("instance_has_jar_$savedId", !cachedCore.isNullOrBlank() || !cachedVersion.isNullOrBlank())
        )
    }
    var detectedJarName by remember {
        mutableStateOf(preferences.getString("instance_jar_name_${preferences.getString("selected_instance", "")}", null))
    }
    // Which instance hasServerFolder/hasServerJar currently describe (they are refreshed by an asynchronous scan).
    var flagsOwner by remember { mutableStateOf<String?>(null) }
    var installedCore by remember { mutableStateOf<String?>(null) }
    var installedVersion by remember { mutableStateOf<String?>(null) }
    // Which instance installedVersion was loaded for; it lags behind quick instance switches.
    var installedVersionOwner by remember { mutableStateOf<String?>(null) }
    var preloadRevision by remember { mutableStateOf(0) }
    // One entry per instance with a core install running; several can run in parallel.
    val downloads = remember { androidx.compose.runtime.mutableStateMapOf<String, InstallProgress>() }
    // Running core installs, so the download page can cancel one: stops the coroutine, the installer process and cleans up.
    val coreJobs = remember { mutableMapOf<String, kotlinx.coroutines.Job>() }
    fun cancelCoreDownload(id: String) {
        InstallerProcesses.cancelled.add(id)
        coreJobs[id]?.cancel()
        InstallerProcesses.killFor(id)
        downloads[id]?.let { downloads[id] = it.copy(message = tr(R.string.download_cancelling)) }
    }
    // Keep the process alive while cores download, and ask once per launch for unrestricted background use.
    LaunchedEffect(downloads.size) {
        if (downloads.isNotEmpty()) InstallKeepAliveService.start(context, downloads.size) else InstallKeepAliveService.stop(context)
    }
    // Notifications (Android 13+): ask once on the first launch, with a reason, instead of waiting for whichever feature
    // happens to create a notification first. Shown before the other start-up prompts.
    var showNotifDialog by remember { mutableStateOf(false) }
    val notifPermissionLauncher = rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { }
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
    var showBackgroundDialog by remember { mutableStateOf(false) }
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
    fun versionFor(id: String): String? {
        preloadRevision
        downloads[id]?.version?.let { return it } // the version being installed decides Java while downloading
        return if (installedVersionOwner == id) installedVersion else preferences.getString("mc_version_$id", null)
    }
    var installedBuild by remember { mutableStateOf<Int?>(null) }
    var core by remember { mutableStateOf("Vanilla") }
    val isDownloading by remember { androidx.compose.runtime.derivedStateOf { downloads.isNotEmpty() } }
    var installFailureMessage by remember { mutableStateOf<String?>(null) }
    // The instance a core download/install is running for, and the instance the downloads page targets.
    // They are independent of the home-page selection so installing for B never disturbs a running A.
    var downloadTargetId by remember { mutableStateOf<String?>(null) }
    var javaRuntimeStatus by remember { mutableStateOf(tr(R.string.main_activity_009)) }
    val javaInstallProgresses = remember { androidx.compose.runtime.mutableStateMapOf<Int, Float>() }
    val javaInstallMessages = remember { androidx.compose.runtime.mutableStateMapOf<Int, String>() }
    // 先同步做一次很快的存在性检查，避免设置页先闪“尚未安装”；体积等耗时检测仍在后台进行。
    val javaInstalled = remember {
        androidx.compose.runtime.mutableStateMapOf<Int, Boolean>().also { map ->
            SUPPORTED_JAVA_VERSIONS.forEach { major -> map[major] = File(javaRuntimeDirectory(context, major), "bin/java").isFile }
        }
    }
    val javaSizes = remember { androidx.compose.runtime.mutableStateMapOf<Int, Long>() }
    var javaDeleteTarget by remember { mutableStateOf<Int?>(null) }
    var javaMenuFor by remember { mutableStateOf<Int?>(null) }
    // Global download source (Settings); pages left on 自动 follow it.
    var globalSource by remember { mutableStateOf(DownloadSources.global(preferences)) }
    // In-app update: check (GitHub stable releases) -> download + verify -> system installer.
    var updateChecking by remember { mutableStateOf(false) }
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var updateDialog by remember { mutableStateOf(false) }
    var updateNote by remember { mutableStateOf("") }
    var updateProgress by remember { mutableStateOf<Float?>(null) }
    var updateProgressText by remember { mutableStateOf("") }
    var updateFile by remember { mutableStateOf<File?>(null) }
    var updateError by remember { mutableStateOf<String?>(null) }
    // [silent] is the automatic check at launch: no progress text or snackbars, and a failure is ignored.
    fun checkForUpdate(silent: Boolean = false) {
        if (updateChecking || updateProgress != null) return
        updateChecking = true
        if (!silent) updateNote = tr(R.string.main_activity_010)
        scope.launch {
            try {
                val found = withContext(Dispatchers.IO) { UpdateManager.checkLatest(BuildConfig.VERSION_NAME, globalSource) }
                if (found == null) {
                    if (!silent) {
                        updateInfo = null
                        updateNote = tr(R.string.main_activity_011)
                        AppSnackbar.show(tr(R.string.main_activity_011))
                    }
                } else {
                    if (updateInfo?.tag != found.tag) { updateFile = null; updateError = null }
                    updateInfo = found
                    updateNote = tr(R.string.main_activity_012, found.tag)
                    updateDialog = true
                    if (silent) preferences.edit().putLong("update_last_prompt", System.currentTimeMillis()).apply()
                }
            } catch (error: Exception) {
                if (!silent) {
                    updateNote = tr(R.string.update_check_failed, error.message ?: tr(R.string.common_unknown_error))
                    AppSnackbar.show(updateNote)
                }
            } finally {
                updateChecking = false
            }
        }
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
    fun startUpdateDownload() {
        val info = updateInfo ?: return
        if (updateProgress != null) return
        updateError = null
        updateProgress = 0f
        updateProgressText = tr(R.string.main_activity_013)
        scope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    UpdateManager.download(context, info, globalSource) { value, text ->
                        scope.launch { updateProgress = value; updateProgressText = text }
                    }
                }
                updateFile = file
                updateProgressText = tr(R.string.main_activity_014)
                // Open the installer right away (the system asks for the install permission itself when it is missing).
                // While a server runs the user keeps the install button instead, to stop it first.
                if (!ServerRuntimeState.running) {
                    runCatching { UpdateManager.install(context, file) }
                        .onSuccess { opened -> if (!opened) updateProgressText = tr(R.string.main_activity_286) }
                        .onFailure { updateError = tr(R.string.main_activity_287, it.message) }
                }
            } catch (error: Exception) {
                updateError = error.message ?: tr(R.string.main_activity_015)
            } finally {
                updateProgress = null
            }
        }
    }
    var selectedJavaSource by remember { mutableStateOf(DownloadSources.normalize(preferences.getString("java_download_source", "auto"))) }
    var instanceIds by remember {
        mutableStateOf((preferences.getStringSet("instance_ids", emptySet()) ?: emptySet()).toList().sorted().also {
            preferences.edit().putStringSet("instance_ids", it.toSet()).apply()
        })
    }
    var selectedInstanceId by remember {
        mutableStateOf(preferences.getString("selected_instance", null)?.takeIf { it in instanceIds } ?: instanceIds.firstOrNull().orEmpty())
    }
    var configInstanceId by remember { mutableStateOf(selectedInstanceId) }
    var configuredJavaMajor by remember(configInstanceId, versionFor(configInstanceId)) { mutableStateOf(effectiveJavaMajor(preferences, configInstanceId, versionFor(configInstanceId))) }
    var javaPromptRecommended by remember { mutableStateOf<Int?>(null) }
    var javaBypassOnce by remember { mutableStateOf(false) }
    /** Java versions the pending core install needs but that are not downloaded yet. */
    var javaMissingPrompt by remember { mutableStateOf<List<Int>?>(null) }
    var configuredXms by remember(configInstanceId) { mutableStateOf(memoryMbDigits(preferences.getString("jvm_xms_$configInstanceId", null), DEFAULT_XMS_MB)) }
    var configuredXmx by remember(configInstanceId) { mutableStateOf(memoryMbDigits(preferences.getString("jvm_xmx_$configInstanceId", null), DEFAULT_XMX_MB)) }
    var configuredJvmArgs by remember(configInstanceId) { mutableStateOf(preferences.getString("jvm_args_$configInstanceId", "") ?: "") }
    var configuredServerArgs by remember(configInstanceId) { mutableStateOf(preferences.getString("server_args_$configInstanceId", "nogui") ?: "nogui") }
    var instanceName by remember {
        mutableStateOf(selectedInstanceId.takeIf { it.isNotBlank() }?.let {
            preferences.getString("instance_name_$it", it) ?: it
        }.orEmpty())
    }
    var showInstanceSheet by remember { mutableStateOf(false) }
    var pendingInstanceId by remember { mutableStateOf<String?>(null) }
    var showRunningSwitchDialog by remember { mutableStateOf(false) }
    var showServerActionsMenu by remember { mutableStateOf(false) }
    var isDeleteSelectionMode by remember { mutableStateOf(false) }
    var favoriteIds by remember { mutableStateOf(preferences.getStringSet("favorite_instances", emptySet()).orEmpty().toSet()) }
    fun clearFavoriteInstances(ids: Collection<String>) {
        if (ids.isEmpty()) return
        val updatedFavorites = favoriteIds - ids.toSet()
        if (updatedFavorites != favoriteIds) {
            favoriteIds = updatedFavorites
            preferences.edit().putStringSet("favorite_instances", updatedFavorites).apply()
        }
    }
    var selectedDeleteIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showBatchDeleteDialog by remember { mutableStateOf(false) }
    var backupBeforeDelete by remember { mutableStateOf(true) }
    var isCheckingDirectory by remember { mutableStateOf(false) }
    var isDeletingInstances by remember { mutableStateOf(false) }
    var createInstanceDialog by remember { mutableStateOf(false) }
    val importInstanceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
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
    var exportDialog by remember { mutableStateOf(false) }
    var exportCore by remember { mutableStateOf(false) }
    var exportLogs by remember { mutableStateOf(false) }
    var exportInstanceId by remember { mutableStateOf("") }
    val exportInstanceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri: Uri? ->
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
    var lastTaskDone by remember { mutableStateOf(WorldTaskState.doneCounter) }
    LaunchedEffect(WorldTaskState.doneCounter) {
        if (WorldTaskState.doneCounter != lastTaskDone) {
            lastTaskDone = WorldTaskState.doneCounter
            if (WorldTaskState.instanceId == "") WorldTaskState.result?.let { AppSnackbar.show(it) }
        }
    }
    var deleteInstanceDialog by remember { mutableStateOf(false) }
    var newInstanceName by remember { mutableStateOf("") }
    var renameInstanceDraft by remember { mutableStateOf(instanceName) }
    var showRenameInstanceDialog by remember { mutableStateOf(false) }
    var renameTargetInstanceId by remember { mutableStateOf<String?>(null) }
    var availableVersions by remember { mutableStateOf<List<String>>(emptyList()) }
    var isLoadingVersions by remember { mutableStateOf(false) }
    var selectedVersion by remember { mutableStateOf("") }
    var versionSearch by remember { mutableStateOf("") }
    var loaderSearch by remember { mutableStateOf("") }
    var versionQuery by remember { mutableStateOf("") }
    var loaderQuery by remember { mutableStateOf("") }
    var showPreVersions by remember { mutableStateOf(false) }
    var showPreLoaders by remember { mutableStateOf(false) }
    var buildSearch by remember { mutableStateOf("") }
    var versionMenuExpanded by remember { mutableStateOf(false) }
    var selectionSheet by remember { mutableStateOf("") }
    var versionLoadMessage by remember { mutableStateOf(tr(R.string.main_activity_016)) }
    var paperBuilds by remember { mutableStateOf<List<PaperBuild>>(emptyList()) }
    var isLoadingBuilds by remember { mutableStateOf(false) }
    var selectedBuildId by remember { mutableStateOf(-1) }
    var buildMenuExpanded by remember { mutableStateOf(false) }
    var loaderVersions by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedLoaderVersion by remember { mutableStateOf("") }
    var isLoadingLoaderVersions by remember { mutableStateOf(false) }
    var loaderMenuExpanded by remember { mutableStateOf(false) }
    // 官方/镜像/自动 (+ "custom" template). Legacy "bmclapi" becomes 镜像. Picking a global source writes it here too.
    var downloadSource by remember { mutableStateOf(preferences.getString("source", "auto").let { if (it == "custom") it else DownloadSources.normalize(it) }) }
    fun resolvedCoreSource(forCore: String): String {
        if (downloadSource == "custom") return "custom"
        return when (DownloadSources.normalize(downloadSource)) {
            DownloadSources.OFFICIAL -> "official"
            DownloadSources.MIRROR -> if (forCore in listOf("Vanilla", "Forge", "NeoForge")) "bmclapi" else "official"
            else -> "auto"
        }
    }
    var customDownloadTemplate by remember { mutableStateOf(preferences.getString("custom_template", "") ?: "") }
    var showEulaDialog by remember { mutableStateOf(false) }
    var eulaConfirmed by remember { mutableStateOf(false) }
    var pendingServerDirectory by remember { mutableStateOf<File?>(null) }
    var pendingServerJar by remember { mutableStateOf<String?>(null) }
    var consoleCommand by remember { mutableStateOf("") }
    fun sendConsoleCommand() {
        val command = consoleCommand.trim()
        if (command.isNotEmpty() && ServerRuntimeState.running) {
            context.startService(Intent(context, ServerRuntimeService::class.java)
                .setAction(ServerRuntimeService.ACTION_INPUT)
                .putExtra(ServerRuntimeService.EXTRA_COMMAND, command))
            consoleCommand = ""
        }
    }
    fun executeTerminalCommand() {
        val command = terminalCommand.trim()
        if (command.isNotEmpty() && !isTerminalRunning) {
            terminalCommand = ""
            scope.launch {
                isTerminalRunning = true
                terminalOutput = (terminalOutput + "\n$ " + command + "\n").takeLast(12000)
                try {
                    val result = withContext(Dispatchers.IO) {
                        val outputFile = File(context.cacheDir, "terminal-output.txt")
                        val process = ProcessBuilder("/system/bin/sh", "-c", "(\n$command\n) 2>&1 | head -c 262144")
                            .directory(context.filesDir)
                            .redirectErrorStream(true)
                            .redirectOutput(outputFile)
                            .start()
                        val completed = process.waitFor(15, TimeUnit.SECONDS)
                        if (!completed) process.destroyForcibly()
                        val output = if (outputFile.isFile) outputFile.readText().takeLast(12000) else ""
                        if (completed) output else output + tr(R.string.main_activity_017)
                    }
                    terminalOutput = (terminalOutput + result + "\n").takeLast(12000)
                } catch (error: Exception) {
                    terminalOutput = (terminalOutput + tr(R.string.main_activity_018) + (error.message ?: error.javaClass.simpleName) + "\n").takeLast(12000)
                } finally {
                    isTerminalRunning = false
                }
            }
        }
    }
    var showConsoleFullscreen by remember { mutableStateOf(false) }
    // One Text per console (not one per line) so selection handles line up with the selected line.
    val inlineConsoleScroll = rememberScrollState()
    val fullscreenConsoleScroll = rememberScrollState()
    val consoleLines = if (ServerRuntimeState.logsInstanceId == selectedInstanceId) ServerRuntimeState.logs.takeLast(500) else emptyList()
    fun runtimeStatusFor(instanceId: String): String {
        val activeId = ServerRuntimeState.activeInstanceId
        return when {
            (ServerRuntimeState.running || ServerRuntimeState.starting) && activeId == instanceId -> ServerRuntimeState.status
            ServerRuntimeState.statusInstanceId == instanceId -> ServerRuntimeState.status
            (ServerRuntimeState.running || ServerRuntimeState.starting) && activeId != null ->
                tr(R.string.main_activity_019) + (preferences.getString("instance_name_$activeId", activeId) ?: activeId)
            else -> tr(R.string.main_activity_020)
        }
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

    val lifecycleOwner = context as? LifecycleOwner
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
                if (isForeground && !isCheckingDirectory && !isDownloading) {
                    try {
                        val actualFolders = withContext(Dispatchers.IO) {
                            val root = AppStorage.docRoot(context, tree)
                                ?: return@withContext null
                            val servers = root.findFile(AppStorage.appDirName)?.findFile("servers")
                                ?: return@withContext null
                            servers.listFiles().filter { it.isDirectory }
                                .mapNotNull { it.name }.toSet()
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

    val downloadInstanceId = downloadTargetId ?: selectedInstanceId
    // The "服务器" tab reopens the sub-page (detail/downloads/files/...) the user left, not always the list.
    var lastServerTab by remember { mutableStateOf("instances") }
    LaunchedEffect(selectedTab) {
        if (selectedTab in setOf("instances", "detail", "downloads", "serverSettings", "mods", "worlds")) lastServerTab = selectedTab
    }
    val homeDownloadBusy = selectedInstanceId in downloads
    val targetDownloading = downloadInstanceId in downloads
    val progress = downloads[downloadInstanceId]?.progress ?: 0f
    val downloadKeys = downloads.keys.sorted().joinToString(",")
    LaunchedEffect(selectedTab, downloadKeys) {
        if (selectedTab != "downloads" && downloadTargetId != null && downloadTargetId !in downloads) downloadTargetId = null
    }

    fun cachedHasFolder(id: String) = preferences.getBoolean("instance_has_folder_$id", id in instanceIds)
    fun cachedHasJar(id: String) = preferences.getBoolean(
        "instance_has_jar_$id",
        !preferences.getString("mc_core_$id", null).isNullOrBlank() || !preferences.getString("mc_version_$id", null).isNullOrBlank()
    )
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

    val javaDetectMutex = remember { kotlinx.coroutines.sync.Mutex() }
    suspend fun detectJavaRuntimes() {
        if (!javaDetectMutex.tryLock()) return
        try {
            val results = withContext(Dispatchers.IO) {
                SUPPORTED_JAVA_VERSIONS.associateWith { major -> describeJavaRuntime(context, major) }
            }
            results.forEach { (major, text) ->
                if (!javaInstallProgresses.containsKey(major)) javaInstallMessages[major] = text
            }
            withContext(Dispatchers.IO) {
                SUPPORTED_JAVA_VERSIONS.forEach { major ->
                    val dir = javaRuntimeDirectory(context, major)
                    val installed = File(dir, "bin/java").isFile
                    javaInstalled[major] = installed
                    javaSizes[major] = if (installed) dir.walkTopDown().filter { it.isFile }.sumOf { it.length() } else 0L
                }
            }
            javaRuntimeStatus = ""
        } finally {
            javaDetectMutex.unlock()
        }
    }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(1500)
        detectJavaRuntimes()
    }
    fun startJavaInstall(major: Int) {
        if (javaInstallProgresses.containsKey(major)) return
        javaInstallProgresses[major] = 0f
        javaInstallMessages[major] = tr(R.string.main_activity_013)
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    installJavaRuntime(context, major) { value, text ->
                        scope.launch {
                            javaInstallProgresses[major] = value
                            javaInstallMessages[major] = text
                        }
                    }
                }
                javaInstallMessages[major] = withContext(Dispatchers.IO) { describeJavaRuntime(context, major) }
                // Mark it installed before the progress state is cleared, otherwise the row flashes "Download" until the re-detect finishes.
                javaInstalled[major] = true
                status = tr(R.string.main_activity_031, major)
                AppSnackbar.show(tr(R.string.main_activity_032, major))
            } catch (error: Exception) {
                javaInstallMessages[major] = tr(R.string.java_install_failed, error.message ?: tr(R.string.common_unknown_error))
                AppSnackbar.show(tr(R.string.java_install_failed_snackbar, major, error.message ?: tr(R.string.common_unknown_error)))
            } finally {
                javaInstallProgresses.remove(major)
                detectJavaRuntimes()
            }
        }
    }
    // Re-detect in the background whenever the settings page is opened.
    LaunchedEffect(selectedTab) {
        if (selectedTab == "settings") detectJavaRuntimes()
    }

    var versionsLoadedFor by remember { mutableStateOf("") }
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

    // Takes over a storage location: either a folder chosen with the system picker (SAF tree) or the plain
    // /storage/emulated/0 root used by the MSO folder (file:// URI, no picker needed).
    fun adoptStorage(uri: Uri, dirName: String? = null) {
            AppStorage.apply(uri, dirName)
            try {
                if (!AppStorage.isFileTree(uri)) context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
                preferences.edit().putString("selected_tree_uri", uri.toString()).apply()
                isCheckingDirectory = true
                isRestoringStorage = false
                selectedTreeUri = uri
                isReady = true
                scope.launch {
                    try {
                        val restored = withContext(Dispatchers.IO) {
                            val root = AppStorage.docRoot(context, uri)
                                ?: throw IOException(tr(R.string.main_activity_044))
                            val servers = root.findFile(AppStorage.appDirName)
                                ?.findFile("servers")
                            servers?.listFiles()
                                ?.filter { it.isDirectory }
                                ?.mapNotNull { it.name }
                                ?.sorted()
                                .orEmpty()
                        }
                        val previousIds = preferences.getStringSet("instance_ids", emptySet()).orEmpty().toList()
                        val previousSelected = preferences.getString("selected_instance", null)
                        val restoredMetas = readFolderMetas(context, uri, restored.toSet() - previousIds.map { preferences.getString("instance_folder_$it", it) ?: it }.toSet())
                        val sync = reconcileInstances(
                            currentIds = previousIds,
                            selectedId = previousSelected,
                            actualFolders = restored.toSet(),
                            folderMeta = restoredMetas
                        ) { id ->
                            preferences.getString("instance_folder_$id", id) ?: id
                        }
                        clearFavoriteInstances(sync.removedIds)
                        sync.removedIds.forEach { id ->
                            preferences.edit().remove("instance_name_$id")
                                .remove("instance_folder_$id").apply()
                        }
                        sync.instances.filter { it.id in sync.addedIds || it.id in sync.movedIds }.forEach { item ->
                            val name = item.displayName ?: item.folderName
                            preferences.edit().putString("instance_folder_${item.id}", item.folderName)
                                .putString("instance_name_${item.id}", name).apply()
                            if (item.rewriteInfo || item.id in sync.movedIds) withContext(Dispatchers.IO) {
                                runCatching {
                                    val folder = AppStorage.docRoot(context, uri)?.findFile(AppStorage.appDirName)
                                        ?.findFile("servers")?.findFile(item.folderName)
                                    if (folder != null) writeInstanceDisplayName(context, folder, item.id, name)
                                }
                            }
                        }
                        val finalIds = sync.instances.map { it.id }
                        val activeId = previousSelected?.takeIf { it in finalIds } ?: sync.selectedId.orEmpty()
                        if (finalIds.isNotEmpty()) {
                            instanceIds = finalIds
                            selectedInstanceId = activeId
                            instanceName = if (activeId.isBlank()) "" else
                                (preferences.getString("instance_name_$activeId", activeId) ?: activeId)
                            renameInstanceDraft = instanceName
                            val editor = preferences.edit().putStringSet("instance_ids", finalIds.toSet())
                            if (activeId.isBlank()) editor.remove("selected_instance")
                            else editor.putString("selected_instance", activeId)
                            editor.apply()
                            status = tr(R.string.main_activity_045, finalIds.size)
                            AppSnackbar.show(tr(R.string.main_activity_046, finalIds.size))
                        } else {
                            instanceIds = emptyList()
                            selectedInstanceId = ""
                            instanceName = ""
                            renameInstanceDraft = ""
                            preferences.edit().putStringSet("instance_ids", emptySet()).remove("selected_instance").apply()
                            status = tr(R.string.main_activity_047)
                            AppSnackbar.show(tr(R.string.main_activity_048))
                        }
                    } catch (error: Exception) {
                        status = tr(R.string.main_activity_049) + (error.message ?: tr(R.string.main_activity_050))
                        AppSnackbar.show(status)
                    } finally {
                        isCheckingDirectory = false
                    }
                }
            } catch (error: SecurityException) {
                preferences.edit().remove("selected_tree_uri").apply()
                selectedTreeUri = uri
                isReady = true
                status = tr(R.string.main_activity_051)
                AppSnackbar.show(status)
            }
    }
    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            val plain = AppStorage.resolvePicked(context, uri)
            if (plain != null) adoptStorage(plain.first, plain.second) else adoptStorage(uri)
        }
    }

    var storagePickerForced by remember { mutableStateOf(false) }
    val chooseStorage = {
        // Default: the MSO folder in shared storage. Fall back to the system folder picker when the user asked
        // for it or when this device does not let us write to the storage root.
        if (!storagePickerForced && AppStorage.canWriteRoot()) adoptStorage(AppStorage.fileTreeUri(), AppStorage.MSO_DIR)
        else folderPicker.launch(null)
    }
    val storagePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.all { it }) {
            chooseStorage()
        } else {
            status = tr(R.string.main_activity_052)
            AppSnackbar.show(status)
        }
    }
    val openStoragePicker: (Boolean) -> Unit = { forcePicker ->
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
    var startPending by remember { mutableStateOf(false) }
    // Bumped by Force Close; a start that is still preparing (Java check, directory lookup) notices and aborts.
    val startEpoch = remember { intArrayOf(0) }
    var stopPending by remember { mutableStateOf(false) }
    val startCurrentServer = {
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

    val appVersionName = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"
        } catch (error: Exception) {
            "?"
        }
    }
    // Release tags already include the leading "v"; avoid rendering it twice in the footer.
    val appVersionLabel = if (appVersionName.startsWith("v", ignoreCase = true)) appVersionName else "v$appVersionName"
    val detailPageScrollState = rememberScrollState()
    // Keep the detail page's scroll position when opening and closing nested tools.
    // Reset only when switching to a different server instance.
    LaunchedEffect(configInstanceId) {
        detailPageScrollState.scrollTo(0)
    }

    val settingsRotation = remember { androidx.compose.animation.core.Animatable(0f) }
    var settingsTapTrigger by remember { mutableStateOf(0) }
    var settingsAnimationRequested by remember { mutableStateOf(false) }
    var settingsAnimationCount by remember { mutableStateOf(0) }
    var lastSettingsAnimationTime by remember { mutableStateOf(0L) }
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
    fun resetHiddenTerminalSequence() {
        settingsAnimationRequested = false
        settingsAnimationCount = 0
        lastSettingsAnimationTime = 0L
        settingsTapTrigger++
    }
    var homeTapTrigger by remember { mutableStateOf(0) }
    var tunnelTapTrigger by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { TunnelState.autoEnabled = preferences.getBoolean(TUNNEL_AUTO_PREF, false) }
    val tunnelRotation = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(tunnelTapTrigger) {
        if (tunnelTapTrigger > 0) {
            tunnelRotation.snapTo(0f)
            tunnelRotation.animateTo(360f, tween(durationMillis = 700, easing = androidx.compose.animation.core.FastOutSlowInEasing))
            tunnelRotation.snapTo(0f)
        }
    }
    var serverTapTrigger by remember { mutableStateOf(0) }
    // Keyboard handling lives in exactly one place: the Scaffold reports the bar's height as consumed
    // bottom inset and the page then applies imePadding(), which only adds what the keyboard needs
    // beyond that. The bar simply stays under the keyboard, so there is no gap and no hide/show logic.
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
        if (tab == "detail") {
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
                    HintIconButton(
                        hint = tr(R.string.ib_import_instance),
                        onClick = { importInstanceLauncher.launch(arrayOf("application/zip", "application/octet-stream", "application/x-zip-compressed")) },
                        enabled = isReady && !isCheckingDirectory && !homeDownloadBusy && !WorldTaskState.running
                    ) {
                        androidx.compose.material3.Icon(Icons.Filled.FileUpload, contentDescription = tr(R.string.ib_import_instance))
                    }
                    HintIconButton(
                        hint = tr(R.string.main_activity_169),
                        onClick = { newInstanceName = ""; createInstanceDialog = true },
                        enabled = isReady && !isCheckingDirectory && !homeDownloadBusy
                    ) {
                        androidx.compose.material3.Icon(Icons.Filled.Add, contentDescription = tr(R.string.main_activity_169))
                    }
                    HintIconButton(
                        hint = tr(R.string.instance_edit_hint),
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

        fun beginCoreDownload(javaToInstall: List<Int> = emptyList()) {
            val uri = selectedTreeUri
            if (uri == null) {
                status = tr(R.string.main_activity_187)
                return
            }
            val target = downloadInstanceId
            if (target in downloads) return
            val coreName = core
            val versionName = selectedVersion
            val loaderName = selectedLoaderVersion
            val buildId = selectedBuildId
            val source = resolvedCoreSource(coreName)
            val template = customDownloadTemplate
            downloads[target] = InstallProgress(0f, tr(R.string.main_activity_188, coreName), versionName)
            InstallerProcesses.cancelled.remove(target)
            coreJobs[target] = scope.launch {
                var lastUpdate = 0L
                // What the instance was called before the download renamed it after the core; put back if nothing gets installed.
                var previousNaming: Triple<String, String, Boolean>? = null
                try {
                    // Name the instance after its core before anything is written into the folder:
                    // fresh instances become "<core>-<version>", and Forge (which cannot run from a
                    // non-ASCII folder) never keeps a non-ASCII name.
                    withContext(Dispatchers.IO) {
                        val currentName = preferences.getString("instance_name_$target", target) ?: target
                        val currentFolder = preferences.getString("instance_folder_$target", target) ?: target
                        val auto = preferences.getBoolean("instance_autoname_$target", false)
                        val forgeNeedsAscii = FORGE_REQUIRES_ASCII && coreName.equals("Forge", true) && (!isAsciiName(currentFolder) || !isAsciiName(currentName))
                        if ((auto || forgeNeedsAscii) && ServerRuntimeState.activeInstanceId != target) {
                            val others = instanceIds.filter { it != target }.map { preferences.getString("instance_name_$it", it) ?: it }
                            val newName = uniqueInstanceName("$coreName-$versionName", others)
                            previousNaming = Triple(currentName, currentFolder, auto)
                            applyInstanceName(context, uri, preferences, target, newName, coreName)
                        }
                    }
                    instanceName = if (selectedInstanceId == target) (preferences.getString("instance_name_$target", target) ?: target) else instanceName
                    for (major in javaToInstall) {
                        withContext(Dispatchers.IO) {
                            installJavaRuntime(context, major) { value, text ->
                                if (target in InstallerProcesses.cancelled) throw kotlinx.coroutines.CancellationException(tr(R.string.download_cancelled))
                                downloads[target] = InstallProgress(value, tr(R.string.main_activity_189, major, text), versionName)
                            }
                        }
                    }
                    if (javaToInstall.isNotEmpty()) downloads[target] = InstallProgress(0f, tr(R.string.main_activity_190, coreName), versionName)
                    val result = downloadSelectedServer(
                        context, uri, target, coreName, versionName, buildId,
                        loaderName, source, template
                    ) { value, message ->
                        val now = System.currentTimeMillis()
                        // Throttled so a chatty installer cannot make the UI flicker.
                        if (now - lastUpdate >= 400 || value >= 1f) {
                            lastUpdate = now
                            downloads[target] = InstallProgress(value, message, versionName)
                        }
                    }
                    status = tr(R.string.main_activity_191, target, result)
                    preferences.edit()
                        .remove("instance_autoname_$target")
                        .putBoolean("instance_has_jar_$target", true)
                        .putBoolean("instance_has_folder_$target", true)
                        .putString("mc_core_$target", coreName)
                        .putString("mc_version_$target", versionName)
                        .putInt("mc_build_$target", if (coreName == "Paper") buildId else -1)
                        .putString("mc_loader_$target", if (coreName == "Arclight") loaderName else "")
                        .apply()
                    preloadRevision++
                    AppSnackbar.show(tr(R.string.main_activity_192) + (preferences.getString("instance_name_$target", target) ?: target))
                    // Back to the server list, unless the user already moved on to another page meanwhile.
                    if (selectedTab == "downloads") selectedTab = "instances"
                } catch (error: Exception) {
                    // Nothing was installed, so the empty instance keeps the name it had (not "<core>-<version>" of a download that never happened).
                    previousNaming?.let { (oldName, oldFolder, wasAuto) ->
                        withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) {
                            runCatching { restoreInstanceName(context, uri, preferences, target, oldName, oldFolder, wasAuto) }
                        }
                        if (selectedInstanceId == target) instanceName = oldName
                        preloadRevision++
                    }
                    if (error is kotlinx.coroutines.CancellationException || target in InstallerProcesses.cancelled) {
                        // Cancelled by the user: the core install already rolled back its files; drop what a Java download left behind.
                        javaToInstall.forEach { cleanupJavaInstallLeftovers(context, it) }
                        status = tr(R.string.download_cancelled)
                        AppSnackbar.show(status)
                    } else {
                        status = tr(R.string.java_install_failed, error.message ?: tr(R.string.network_or_storage_error))
                        installFailureMessage = (preferences.getString("instance_name_$target", target) ?: target) + "\n" + status
                    }
                } finally {
                    downloads.remove(target)
                    coreJobs.remove(target)
                    InstallerProcesses.cancelled.remove(target)
                }
            }
        }

        fun requestCoreDownload() {
            if (downloadInstanceId in downloads) return
            val coreName = core
            val versionName = selectedVersion
            scope.launch {
                val needed = buildList {
                    add(recommendedJavaMajor(versionName))
                    if (coreName == "Quilt") add(17)
                }.distinct()
                val missing = withContext(Dispatchers.IO) { needed.filter { runCatching { verifyInstalledJava(context, it) }.getOrNull() == null } }
                if (missing.isEmpty()) beginCoreDownload() else javaMissingPrompt = missing
            }
        }

        javaMissingPrompt?.let { missing ->
            val names = missing.joinToString(tr(R.string.main_activity_078)) { "Java $it" }
            AlertDialog(
                onDismissRequest = { javaMissingPrompt = null },
                title = { Text(tr(R.string.main_activity_193)) },
                text = { Text(tr(R.string.core_requires_java_prompt, if (core == "Forge" || core == "NeoForge" || core == "Quilt") tr(R.string.and_install) else "", names)) },
                confirmButton = { TextButton(onClick = { javaMissingPrompt = null; beginCoreDownload(missing) }) { Text(tr(R.string.main_activity_194)) } },
                dismissButton = {
                    Row {
                        if (core != "Forge" && core != "NeoForge" && core != "Quilt") {
                            TextButton(onClick = { javaMissingPrompt = null; beginCoreDownload() }) { Text(tr(R.string.main_activity_195)) }
                        }
                        TextButton(onClick = { javaMissingPrompt = null }) { Text(tr(R.string.main_activity_061)) }
                    }
                }
            )
        }

        installFailureMessage?.let { failure ->
            AlertDialog(
                onDismissRequest = { installFailureMessage = null },
                title = { Text(tr(R.string.main_activity_196)) },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        androidx.compose.foundation.text.selection.SelectionContainer { Text(failure) }
                    }
                },
                confirmButton = { TextButton(onClick = { installFailureMessage = null }) { Text(tr(R.string.main_activity_197)) } },
                dismissButton = {
                    TextButton(onClick = {
                        copyToClipboard(context, tr(R.string.main_activity_198), failure)
                        AppSnackbar.show(tr(R.string.main_activity_199))
                    }) { Text(tr(R.string.main_activity_069)) }
                }
            )
        }

        if (showEulaDialog) {
            AlertDialog(
                onDismissRequest = { showEulaDialog = false },
                title = { Text(tr(R.string.main_activity_200)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(tr(R.string.main_activity_201))
                        Text(
                            "https://aka.ms/MinecraftEULA",
                            modifier = Modifier.clickable {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aka.ms/MinecraftEULA")))
                            },
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            androidx.compose.material3.Switch(
                                checked = eulaConfirmed,
                                onCheckedChange = { eulaConfirmed = it }
                            )
                            Text(tr(R.string.main_activity_202))
                        }
                    }
                },
                confirmButton = {
                    Button(
                        enabled = eulaConfirmed && pendingServerDirectory != null && pendingServerJar != null,
                        onClick = {
                            try {
                                val directory = pendingServerDirectory!!
                                val eulaFile = File(directory, "eula.txt")
                                val eulaLines = if (eulaFile.isFile) eulaFile.readLines().toMutableList()
                                    else mutableListOf("# Minecraft EULA")
                                val eulaIndex = eulaLines.indexOfFirst { it.trim().startsWith("eula=", ignoreCase = true) }
                                if (eulaIndex >= 0) eulaLines[eulaIndex] = "eula=true"
                                else eulaLines.add("eula=true")
                                eulaFile.writeText(eulaLines.joinToString("\n", postfix = "\n"), Charsets.UTF_8)
                                val runtime = javaRuntimeDirectory(context, effectiveJavaMajor(preferences, selectedInstanceId, versionFor(selectedInstanceId)))
                                val intent = Intent(context, ServerRuntimeService::class.java).apply {
                                    action = ServerRuntimeService.ACTION_START
                                    putExtra(ServerRuntimeService.EXTRA_JAVA, File(runtime, "bin/java").absolutePath)
                                    putExtra(ServerRuntimeService.EXTRA_RUNTIME, runtime.absolutePath)
                                    putExtra(ServerRuntimeService.EXTRA_WORKING, directory.absolutePath)
                                    putExtra(ServerRuntimeService.EXTRA_JAR, pendingServerJar)
                                    putExtra(ServerRuntimeService.EXTRA_INSTANCE_ID, selectedInstanceId)
                            putExtra(ServerRuntimeService.EXTRA_XMS, memoryArgMb(preferences.getString("jvm_xms_$selectedInstanceId", null), DEFAULT_XMS_MB))
                            putExtra(ServerRuntimeService.EXTRA_XMX, memoryArgMb(preferences.getString("jvm_xmx_$selectedInstanceId", null), DEFAULT_XMX_MB))
                            putExtra(ServerRuntimeService.EXTRA_JVM_ARGS, preferences.getString("jvm_args_$selectedInstanceId", "") ?: "")
                            putExtra(ServerRuntimeService.EXTRA_SERVER_ARGS, preferences.getString("server_args_$selectedInstanceId", "nogui") ?: "")
                                }
                                ContextCompat.startForegroundService(context, intent)
                                showEulaDialog = false
                            } catch (error: Exception) {
                                status = tr(R.string.main_activity_203, error.message)
                                AppSnackbar.show(status)
                            }
                        }
                    ) { Text(tr(R.string.main_activity_204)) }
                },
                dismissButton = {
                    OutlinedButton(onClick = { showEulaDialog = false }) { Text(tr(R.string.main_activity_205)) }
                }
            )
        }

        if (tab == "downloads") {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(if (hasServerJar) tr(R.string.main_activity_206) else tr(R.string.main_activity_207), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(tr(R.string.main_activity_208) + (preferences.getString("instance_name_$downloadInstanceId", downloadInstanceId) ?: downloadInstanceId), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(if (hasServerJar) tr(R.string.main_activity_209) else tr(R.string.main_activity_210, downloadInstanceId))
                OutlinedButton(onClick = { selectionSheet = "core" }, enabled = !targetDownloading && !hasServerJar, modifier = Modifier.fillMaxWidth()) {
                    Text(tr(R.string.main_activity_211, core))
                    Spacer(Modifier.weight(1f))
                    androidx.compose.material3.Icon(Icons.Filled.KeyboardArrowDown, contentDescription = tr(R.string.main_activity_212))
                }
                if (core == "Forge" || core == "NeoForge") {
                    Text(
                        tr(R.string.main_activity_213, core),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(tr(R.string.main_activity_129), fontWeight = FontWeight.Medium)
                OutlinedButton(onClick = { versionSearch = ""; versionQuery = ""; selectionSheet = "version" }, enabled = availableVersions.isNotEmpty() && !isLoadingVersions && !targetDownloading && !hasServerJar, modifier = Modifier.fillMaxWidth()) {
                    Text(tr(R.string.main_activity_214) + selectedVersion.ifBlank { if (isLoadingVersions) tr(R.string.main_activity_215) else tr(R.string.main_activity_216) })
                    Spacer(Modifier.weight(1f))
                    androidx.compose.material3.Icon(Icons.Filled.KeyboardArrowDown, contentDescription = tr(R.string.main_activity_217))
                }
                Text(versionLoadMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (core == "Quilt") {
                    Text(
                        tr(R.string.main_activity_218),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (core == "Arclight") {
                    Text(
                        tr(R.string.main_activity_219),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (core == "CatServer") {
                    Text(
                        tr(R.string.main_activity_220),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (core == "Fabric" || core == "Quilt" || core == "Forge" || core == "NeoForge" || core == "Arclight") {
                    Text(if (core == "Forge" || core == "NeoForge" || core == "Arclight") tr(R.string.main_activity_221, core) else tr(R.string.main_activity_222, core), fontWeight = FontWeight.Medium)
                    OutlinedButton(onClick = { loaderSearch = ""; loaderQuery = ""; selectionSheet = "loader" }, enabled = loaderVersions.isNotEmpty() && !targetDownloading, modifier = Modifier.fillMaxWidth()) {
                        Text((if (core == "Forge" || core == "NeoForge" || core == "Arclight") tr(R.string.main_activity_223, core) else tr(R.string.main_activity_224)) + selectedLoaderVersion.ifBlank { if (isLoadingLoaderVersions) tr(R.string.main_activity_215) else tr(R.string.main_activity_225) })
                        Spacer(Modifier.weight(1f))
                        androidx.compose.material3.Icon(Icons.Filled.KeyboardArrowDown, contentDescription = tr(R.string.main_activity_226, core))
                    }
                }
                if (core == "Paper") {
                    val selectedBuild = paperBuilds.firstOrNull { it.id == selectedBuildId }
                    OutlinedButton(onClick = { buildSearch = ""; selectionSheet = "build" }, enabled = paperBuilds.isNotEmpty() && !targetDownloading, modifier = Modifier.fillMaxWidth()) {
                        Text(if (selectedBuild != null) tr(R.string.main_activity_227, selectedBuild.id) else if (isLoadingBuilds) tr(R.string.main_activity_228) else tr(R.string.main_activity_229))
                        Spacer(Modifier.weight(1f))
                        androidx.compose.material3.Icon(Icons.Filled.KeyboardArrowDown, contentDescription = tr(R.string.main_activity_230))
                    }
                }

                Text(tr(R.string.main_activity_231), fontWeight = FontWeight.Medium)
                OutlinedButton(onClick = { selectionSheet = "source" }, enabled = !targetDownloading, modifier = Modifier.fillMaxWidth()) {
                    Text(tr(R.string.main_activity_232) + when (downloadSource) { "custom" -> tr(R.string.main_activity_233); else -> DownloadSources.label(downloadSource) })
                    Spacer(Modifier.weight(1f))
                    androidx.compose.material3.Icon(Icons.Filled.KeyboardArrowDown, contentDescription = tr(R.string.main_activity_234))
                }
                if (downloadSource == "custom") {
                    OutlinedTextField(
                        value = customDownloadTemplate,
                        onValueChange = {
                            customDownloadTemplate = it
                            preferences.edit().putString("custom_template", it).apply()
                        },
                        label = { Text(tr(R.string.main_activity_235)) },
                        placeholder = { Text("https://mirror.example/{file}") },
                        supportingText = {
                            Text(tr(R.string.main_activity_236))
                        },
                        singleLine = true,
                        enabled = !targetDownloading,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                val resolvedNow = resolvedCoreSource(core)
                if (resolvedNow == "bmclapi") {
                    Text(
                        if (core == "Vanilla") tr(R.string.main_activity_237) else tr(R.string.main_activity_238),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (resolvedNow == "auto" || (downloadSource == DownloadSources.MIRROR && core !in listOf("Vanilla", "Forge", "NeoForge"))) {
                    Text(
                        if (core in listOf("Vanilla", "Forge", "NeoForge")) tr(R.string.main_activity_239) else tr(R.string.main_activity_240, core),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = { if (!hasServerJar) requestCoreDownload() },
                    enabled = !hasServerJar && isReady && instanceIds.isNotEmpty() && !targetDownloading && selectedVersion.isNotBlank() &&
                        !isLoadingVersions &&
                        (core != "Paper" || (!isLoadingBuilds && selectedBuildId >= 0)) &&
                        ((core !in listOf("Fabric", "Quilt", "Forge", "NeoForge", "Arclight")) || (!isLoadingLoaderVersions && selectedLoaderVersion.isNotBlank())) &&
                        (downloadSource != "custom" || customDownloadTemplate.contains("{file}")) &&
                        true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (hasServerJar) tr(R.string.main_activity_241) else if (targetDownloading) tr(R.string.main_activity_242) else tr(R.string.main_activity_243))
                }
                if (targetDownloading) {
                    if (progress < 0f) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    else LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    Text(if (progress < 0f) (downloads[downloadInstanceId]?.message ?: "") else "${(progress * 100).toInt()}%")
                    OutlinedButton(onClick = { cancelCoreDownload(downloadInstanceId) }, modifier = Modifier.fillMaxWidth()) { Text(tr(R.string.main_activity_061)) }
                }
                Text(
                    tr(R.string.main_activity_244),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        }
        if (tab == "settings") {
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

@Composable
private fun DetailInfoRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f).padding(start = 16.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
    }
}

@Composable
private fun DetailFeatureRow(title: String, description: String, status: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(status, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp))
    }
}

private data class ServerDownload(
    val url: String,
    val fileName: String,
    val versionLabel: String,
    val checksum: String = "",
    val checksumAlgorithm: String = ""
)

private data class PaperBuild(
    val id: Int,
    val channel: String,
    val url: String,
    val fileName: String,
    val sha256: String
)

private const val DEFAULT_XMS_MB = 1024
private const val DEFAULT_XMX_MB = 2048

/** Stored values may be legacy "1G"/"512M" strings; the UI always shows plain megabytes. */
private fun memoryMbDigits(stored: String?, defaultMb: Int): String = (stored?.let { parseMemoryMb(it) } ?: defaultMb).toString()
private fun memoryArgMb(stored: String?, defaultMb: Int): String = memoryMbDigits(stored, defaultMb) + "M"

private data class InstallProgress(val progress: Float, val message: String, val version: String? = null)

private suspend fun downloadSelectedServer(
    context: Context,
    treeUri: Uri,
    instanceId: String,
    selectedCore: String,
    version: String,
    buildId: Int,
    loaderVersion: String,
    requestedSource: String,
    customTemplate: String,
    onProgress: suspend (Float, String) -> Unit
): String {
    // "Auto" ranks the sources by the real speed of this very file; the others are kept as fallbacks if the first one fails.
    val sources: List<String> = if (requestedSource == "auto") {
        onProgress(0f, tr(R.string.main_activity_399))
        val ranked = withContext(Dispatchers.IO) { ServerCoreCatalog.rankSources(selectedCore, version, loaderVersion) }
        onProgress(0f, tr(R.string.main_activity_400, ranked.first().label))
        ranked.map { it.source }
    } else listOf(requestedSource)
    var source = sources.first()
    val infoFor: (String) -> ServerDownload = { source ->
        when (selectedCore) {
            "Vanilla" -> getVanillaDownload(version, source, customTemplate)
            "Paper" -> getPaperDownload(version, buildId, source, customTemplate)
            "Fabric" -> {
                val artifact = ServerCoreCatalog.serverArtifact(selectedCore, version, loaderVersion)
                ServerDownload(
                    if (source == "custom") applyCustomTemplate(customTemplate, artifact.fileName, version, loaderVersion) else artifact.url, artifact.fileName,
                    "$selectedCore $version loader ${artifact.loaderVersion}"
                )
            }
            "Quilt" -> {
                val artifact = ServerCoreCatalog.installerArtifact(selectedCore, loaderVersion, "official")
                val custom = source == "custom"
                ServerDownload(
                    if (custom) applyCustomTemplate(customTemplate, artifact.fileName, version, loaderVersion) else artifact.url, artifact.fileName,
                    "Quilt $version loader $loaderVersion · Installer " + artifact.fileName.removePrefix("quilt-installer-").removeSuffix(".jar"),
                    if (custom) "" else artifact.checksum, if (custom) "" else artifact.checksumAlgorithm
                )
            }
            "Arclight" -> {
                val artifact = ServerCoreCatalog.serverArtifact(selectedCore, version, loaderVersion)
                ServerDownload(
                    if (source == "custom") applyCustomTemplate(customTemplate, artifact.fileName, version, loaderVersion) else artifact.url,
                    artifact.fileName, tr(R.string.main_activity_401, version, loaderVersion)
                )
            }
            "CatServer" -> {
                val artifact = ServerCoreCatalog.catServerArtifact(version)
                ServerDownload(
                    if (source == "custom") applyCustomTemplate(customTemplate, artifact.fileName, version, "") else artifact.url,
                    artifact.fileName, "CatServer Minecraft $version"
                )
            }
            "Forge", "NeoForge" -> {
                val artifact = ServerCoreCatalog.installerArtifact(selectedCore, loaderVersion, source)
                val url = if (source == "custom") applyCustomTemplate(customTemplate, artifact.fileName, version, loaderVersion) else artifact.url
                ServerDownload(url, artifact.fileName, tr(R.string.main_activity_402, selectedCore, version, loaderVersion))
            }
            else -> throw IOException(tr(R.string.main_activity_403, selectedCore))
        }
    }
    var info = withContext(Dispatchers.IO) { infoFor(source) }
    val sourceTag = when (source) { "bmclapi" -> tr(R.string.main_activity_404); "custom" -> tr(R.string.main_activity_405); "official" -> tr(R.string.main_activity_406); else -> "" }
    onProgress(0f, tr(R.string.main_activity_407) + info.versionLabel + tr(R.string.main_activity_408) + sourceTag + "……")
    val root = AppStorage.docRoot(context, treeUri) ?: throw IOException(tr(R.string.main_activity_044))
    val appFolder = getOrCreateDirectory(root, AppStorage.appDirName).also { AppStorage.ensureNoMedia() }
    val serversFolder = getOrCreateDirectory(appFolder, "servers")
    val preferences = context.getSharedPreferences("download_settings", Context.MODE_PRIVATE)
    val folderName = preferences.getString("instance_folder_$instanceId", instanceId) ?: instanceId
    val serverFolder = getOrCreateDirectory(serversFolder, folderName)
    // Remove files left by a force-stopped install before deciding whether a core exists.
    withContext(Dispatchers.IO) { recoverInterruptedCoreInstall(context, treeUri, instanceId, folderName) }
    val existingJars = serverFolder.listFiles().filter {
        it.isFile && it.name?.endsWith(".jar", ignoreCase = true) == true &&
            it.name?.contains("installer", ignoreCase = true) != true
    }
    if (existingJars.isNotEmpty()) {
        throw IOException(tr(R.string.main_activity_409))
    }
    val backups = mutableListOf<Pair<String, String>>()
    // Core replacement is disabled: each instance keeps one core type.
    // Persist a recovery marker before any network write or installer execution. Android may kill
    // the process without running finally blocks; the next app start will roll this install back.
    writeCoreInstallMarker(context, serverFolder, selectedCore, version, info.fileName, backups)
    var launchTarget: String? = null
    val installStartedAt = System.currentTimeMillis()
    try {
        var downloadError: Exception? = null
        for ((index, candidate) in sources.withIndex()) {
            try {
                if (index > 0) info = withContext(Dispatchers.IO) { infoFor(candidate) }
                source = candidate
                downloadFileToDocument(context, serverFolder, info, onProgress) { instanceId in InstallerProcesses.cancelled }
                downloadError = null
                break
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (error: Exception) {
                downloadError = error
                if (index == sources.lastIndex) break
                // A failed attempt removes its own partial file; carry on with the next source.
                onProgress(0f, tr(R.string.download_source_fallback, DownloadSources.shortLabel(if (candidate == "bmclapi") DownloadSources.MIRROR else DownloadSources.OFFICIAL), error.message ?: error.javaClass.simpleName))
            }
        }
        downloadError?.let { throw it }
        if (selectedCore == "Quilt") {
            onProgress(-1f, tr(R.string.main_activity_410))
            launchTarget = withContext(Dispatchers.IO) {
                InstallerProcesses.owner.set(instanceId)
                try {
                    val directory = resolveServerDirectory(context, treeUri, folderName)
                    runQuiltInstaller(context, directory, info.fileName, version, loaderVersion) { line ->
                        if (line.isNotBlank()) kotlinx.coroutines.runBlocking { onProgress(-1f, tr(R.string.main_activity_411, (System.currentTimeMillis() - installStartedAt) / 1000) + line.take(120)) }
                    }
                } finally {
                    InstallerProcesses.owner.remove()
                    removeInstallerFiles(context, treeUri, folderName, serverFolder, info.fileName)
                }
            }
        } else if (selectedCore == "Forge" || selectedCore == "NeoForge") {
            onProgress(-1f, tr(R.string.main_activity_412, selectedCore))
            launchTarget = withContext(Dispatchers.IO) {
                InstallerProcesses.owner.set(instanceId)
                try {
                    val directory = resolveServerDirectory(context, treeUri, folderName)
                    runLoaderInstaller(context, directory, info.fileName, recommendedJavaMajor(version)) { line ->
                        if (line.isNotBlank()) kotlinx.coroutines.runBlocking { onProgress(-1f, tr(R.string.main_activity_413, (System.currentTimeMillis() - installStartedAt) / 1000) + line.take(120)) }
                    }
                } finally {
                    InstallerProcesses.owner.remove()
                    removeInstallerFiles(context, treeUri, folderName, serverFolder, info.fileName)
                }
            }
        }
        val visibleNames = withContext(Dispatchers.IO) { serverFolder.listFiles().mapNotNull { it.name } }
        val target0 = launchTarget
        if (target0 != null) {
            val rootEntry = if (target0.startsWith("@")) target0.removePrefix("@").substringBefore('/') else target0
            if (rootEntry !in visibleNames) {
                throw IOException(tr(R.string.main_activity_414, rootEntry) + visibleNames.joinToString().take(400))
            }
        }
        writeCoreInstallMarker(
            context, serverFolder, selectedCore, version, info.fileName, backups,
            artifactsReady = true, launchTarget = launchTarget ?: info.fileName
        )
        val metadata = JSONObject().apply {
            put("schemaVersion", 1)
            put("instanceId", instanceId)
            put("displayName", preferences.getString("instance_name_$instanceId", instanceId) ?: instanceId)
            put("core", selectedCore)
            put("minecraftVersion", version)
            if (selectedCore == "Paper") put("build", buildId)
            if (selectedCore !in listOf("Vanilla", "Paper", "CatServer")) put("loaderVersion", loaderVersion)
            val target = launchTarget
            if (target != null) put("launchTarget", target)
            put("jarFile", target ?: info.fileName)
            put("downloadedAt", System.currentTimeMillis())
            put("source", source)
            put("checksumAlgorithm", info.checksumAlgorithm)
            put("checksum", info.checksum)
        }
        writeServerInfo(context, serverFolder, metadata.toString(2))
        serverFolder.findFile(CORE_INSTALL_MARKER)?.delete()
    } catch (error: Exception) {
        // Roll back immediately on ordinary errors; the same routine also handles force-stop recovery.
        recoverInterruptedCoreInstall(context, treeUri, instanceId, folderName)
        throw error
    }
    return (launchTarget ?: info.fileName) + tr(R.string.main_activity_302) + info.versionLabel + tr(R.string.main_activity_415)
}

/** The installer is only needed once; delete it (and its side logs) so it is never mistaken for the server core. */
private fun removeInstallerFiles(context: Context, treeUri: Uri, folderName: String, serverFolder: DocumentFile, installerName: String) {
    try {
        val directory = resolveServerDirectory(context, treeUri, folderName)
        File(directory, installerName).delete()
        File(directory, "$installerName.log").delete()
    } catch (_: Exception) { }
    // Fall back to the storage provider if the direct delete did not work.
    serverFolder.findFile(installerName)?.delete()
    serverFolder.findFile("$installerName.log")?.delete()
}

/**
 * Runs once when the saved storage location becomes available at app startup.
 * It deliberately scans all instance directories, not just IDs currently cached in preferences.
 */
private fun cleanupOrphanCoreInstallersOnStartup(context: Context, treeUri: Uri) {
    val root = AppStorage.docRoot(context, treeUri) ?: return
    val serversFolder = root.findFile(AppStorage.appDirName)?.findFile("servers") ?: return
    val preferences = context.getSharedPreferences("download_settings", Context.MODE_PRIVATE)
    val knownIds = preferences.getStringSet("instance_ids", emptySet()).orEmpty()
    val folderToId = knownIds.associate { id ->
        (preferences.getString("instance_folder_$id", id) ?: id) to id
    }
    serversFolder.listFiles()
        .filter { it.isDirectory }
        .forEach { folder ->
            val folderName = folder.name ?: return@forEach
            val instanceId = folderToId[folderName] ?: folderName
            runCatching {
                recoverInterruptedCoreInstall(context, treeUri, instanceId, folderName)
            }
        }
}

/**
 * Delete incomplete core-install output while preserving the files and data folders
 * created for an instance, plus backup copies that may be restored after a failed install.
 */
private fun removeIncompleteCoreArtifacts(serverFolder: DocumentFile) {
    val preservedRootFiles = setOf("eula.txt", "server.properties")
    val preservedRootDirectories = setOf("mods", "plugins", "logs", "world", "config")
    serverFolder.listFiles().forEach { entry ->
        val name = entry.name ?: return@forEach
        if (entry.isDirectory && name in preservedRootDirectories) return@forEach
        if (entry.isFile && name in preservedRootFiles) return@forEach
        if (entry.isFile && (name.contains(".backup-") || name.contains(".replace-temp-"))) return@forEach
        deleteDocumentTree(entry)
    }
}

private fun deleteDocumentTree(entry: DocumentFile) {
    if (entry.isDirectory) entry.listFiles().forEach { child -> deleteDocumentTree(child) }
    runCatching { entry.delete() }
}

private const val CORE_INSTALL_MARKER = ".mcserverone-installing.json"

private fun documentFileAtRelativePath(parent: DocumentFile, rawPath: String): DocumentFile? {
    val cleanPath = rawPath.removePrefix("@").trimStart('/')
    if (cleanPath.isBlank()) return null
    var current = parent
    for (segment in cleanPath.split('/').filter { it.isNotBlank() }) {
        current = current.findFile(segment) ?: return null
    }
    return current
}

private fun isServerCoreInstalled(
    serverFolder: DocumentFile,
    metadata: JSONObject?,
    jarNames: List<String>
): Boolean {
    val launchTarget = metadata?.optString("launchTarget")?.takeIf { it.isNotBlank() }
    if (launchTarget != null) return documentFileAtRelativePath(serverFolder, launchTarget)?.isFile == true
    val jarFile = metadata?.optString("jarFile")?.takeIf { it.isNotBlank() }
    if (jarFile != null) return documentFileAtRelativePath(serverFolder, jarFile)?.isFile == true
    return jarNames.any { name ->
        !name.contains("installer", ignoreCase = true) &&
            !name.contains(".backup-", ignoreCase = true) &&
            !name.contains(".replace-temp-", ignoreCase = true) &&
            serverFolder.findFile(name)?.isFile == true
    }
}

private fun writeCoreInstallMarker(
    context: Context,
    serverFolder: DocumentFile,
    core: String,
    version: String,
    installerOrJarName: String,
    backups: List<Pair<String, String>>,
    artifactsReady: Boolean = false,
    launchTarget: String? = null
) {
    val marker = JSONObject().apply {
        put("core", core)
        put("version", version)
        put("downloadFile", installerOrJarName)
        put("artifactsReady", artifactsReady)
        if (!launchTarget.isNullOrBlank()) put("launchTarget", launchTarget)
        put("backups", org.json.JSONArray().apply {
            backups.forEach { (backup, original) ->
                put(JSONObject().put("backup", backup).put("original", original))
            }
        })
    }
    val file = serverFolder.findFile(CORE_INSTALL_MARKER)
        ?: AppStorage.createFileIn(serverFolder, "application/json", CORE_INSTALL_MARKER)
        ?: throw IOException(tr(R.string.main_activity_416))
    context.contentResolver.openOutputStream(file.uri, "wt")?.use { output ->
        output.write(marker.toString().toByteArray(Charsets.UTF_8))
        output.flush()
    } ?: throw IOException(tr(R.string.main_activity_417))
}

/**
 * Repairs an install interrupted by force-stop, process death or an ordinary exception.
 * Only files created by the in-progress install are removed; old core JARs are restored from
 * the recorded backup names whenever possible.
 */
private fun recoverInterruptedCoreInstall(
    context: Context,
    treeUri: Uri,
    instanceId: String,
    folderName: String
) {
    val root = AppStorage.docRoot(context, treeUri) ?: return
    val serverFolder = root.findFile(AppStorage.appDirName)
        ?.findFile("servers")
        ?.findFile(folderName) ?: return
    val markerFile = serverFolder.findFile(CORE_INSTALL_MARKER)
    val marker = markerFile?.let {
        runCatching {
            context.contentResolver.openInputStream(it.uri)?.bufferedReader(Charsets.UTF_8)?.use { reader ->
                JSONObject(reader.readText())
            }
        }.getOrNull()
    }
    val hadInterruptedMarker = marker != null
    val backupPairs = mutableListOf<Pair<String, String>>()
    marker?.optJSONArray("backups")?.let { array ->
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val backup = item.optString("backup")
            val original = item.optString("original")
            if (backup.isNotBlank() && original.isNotBlank()) backupPairs += backup to original
        }
    }
    val filesBeforeRecovery = serverFolder.listFiles()
    val jarsBeforeRecovery = filesBeforeRecovery.filter {
        it.isFile && it.name?.endsWith(".jar", ignoreCase = true) == true &&
            it.name?.contains("installer", ignoreCase = true) != true
    }.mapNotNull { it.name }
    val metadataBeforeRecovery = serverFolder.findFile("server-info.json")?.let { file ->
        runCatching {
            context.contentResolver.openInputStream(file.uri)?.bufferedReader(Charsets.UTF_8)?.use { JSONObject(it.readText()) }
        }.getOrNull()
    }
    // A server-info file is the normal commit point. The explicit marker stage also covers a
    // process death after all artifacts were verified but while server-info.json was being written.
    val markerTarget = marker?.optString("launchTarget")?.takeIf { it.isNotBlank() }
    val markerArtifactsReady = marker?.optBoolean("artifactsReady", false) == true &&
        markerTarget != null && documentFileAtRelativePath(serverFolder, markerTarget)?.isFile == true
    val metadataCommit = metadataBeforeRecovery != null &&
        isServerCoreInstalled(serverFolder, metadataBeforeRecovery, jarsBeforeRecovery)
    val installWasCommitted = hadInterruptedMarker && (markerArtifactsReady || metadataCommit)
    if (markerArtifactsReady && !metadataCommit) {
        val recoveredMetadata = JSONObject().apply {
            put("schemaVersion", 1)
            put("core", marker?.optString("core").orEmpty())
            put("minecraftVersion", marker?.optString("version").orEmpty())
            put("launchTarget", markerTarget)
            put("jarFile", markerTarget)
            put("downloadedAt", System.currentTimeMillis())
        }
        runCatching { writeServerInfo(context, serverFolder, recoveredMetadata.toString(2)) }
    }
    if (hadInterruptedMarker && !installWasCommitted) {
        // Remove shim JARs, libraries, scripts and every other artifact created by the
        // interrupted installer; preserve the instance skeleton and user data directories.
        removeIncompleteCoreArtifacts(serverFolder)
    } else if (installWasCommitted) {
        // The new core is complete; only discard temporary rollback copies, keeping requested backups.
        filesBeforeRecovery.filter { it.name?.contains(".replace-temp-") == true }.forEach { it.delete() }
    }
    // Also recover backups if the process died between renaming the old JAR and writing the marker.
    serverFolder.listFiles().forEach { file ->
        val name = file.name ?: return@forEach
        val separator = when {
            name.contains(".replace-temp-") -> ".replace-temp-"
            name.contains(".backup-") -> ".backup-"
            else -> null
        } ?: return@forEach
        val original = name.substringBefore(separator)
        if (original.isBlank()) return@forEach
        val explicitlyRecorded = backupPairs.any { it.first == name && it.second == original }
        if (installWasCommitted) {
            if (separator == ".replace-temp-") file.delete()
        } else if (explicitlyRecorded || serverFolder.findFile(original) == null) {
            if (serverFolder.findFile(original) == null) file.renameTo(original)
            else if (separator == ".replace-temp-") file.delete()
        }
    }
    // Installer JARs and installer logs are never runnable cores. A shim JAR, however,
    // can be a required part of a successfully installed modern Forge/NeoForge server.
    // Incomplete marked installs are already fully cleaned above; never delete shims from
    // an instance without a confirmed incomplete-install marker.
    serverFolder.listFiles().filter {
        val name = it.name.orEmpty()
        it.isFile && ((name.endsWith(".jar", true) && name.contains("installer", true)) ||
            name.endsWith(".jar.log", true) || name.endsWith(".installer.log", true))
    }.forEach { runCatching { it.delete() } }
    markerFile?.delete()

    val remainingJars = serverFolder.listFiles().filter {
        it.isFile && it.name?.endsWith(".jar", true) == true &&
            it.name?.contains("installer", true) != true &&
            it.name?.contains(".backup-", true) != true &&
            it.name?.contains(".replace-temp-", true) != true
    }.mapNotNull { it.name }
    val infoFile = serverFolder.findFile("server-info.json")
    val metadata = infoFile?.let {
        runCatching {
            context.contentResolver.openInputStream(it.uri)?.bufferedReader(Charsets.UTF_8)?.use { reader ->
                JSONObject(reader.readText())
            }
        }.getOrNull()
    }
    val installed = isServerCoreInstalled(serverFolder, metadata, remainingJars)
    if (!installed) infoFile?.delete()
    val detected = if (installed) remainingJars.firstNotNullOfOrNull { parseServerJarName(it) } else null
    val prefs = context.getSharedPreferences("download_settings", Context.MODE_PRIVATE)
    prefs.edit()
        .putBoolean("instance_has_jar_$instanceId", installed)
        .putString("mc_core_$instanceId", if (installed) metadata?.optString("core")?.takeIf { it.isNotBlank() } ?: detected?.core else null)
        .putString("mc_version_$instanceId", if (installed) metadata?.optString("minecraftVersion")?.takeIf { it.isNotBlank() } ?: detected?.version else null)
        .putInt("mc_build_$instanceId", if (installed) metadata?.optInt("build", -1)?.takeIf { it >= 0 } ?: detected?.build ?: -1 else -1)
        .putString("instance_jar_name_$instanceId", if (installed) metadata?.optString("launchTarget")?.takeIf { it.isNotBlank() } ?: remainingJars.firstOrNull() else null)
        .apply()
}

private fun vanillaManifestText(source: String): String {
    val official = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"
    val mirror = "https://bmclapi2.bangbang93.com/mc/game/version_manifest_v2.json"
    return when (source) {
        "bmclapi" -> httpGet(mirror)
        "official" -> httpGet(official)
        else -> try { httpGet(official) } catch (_: Exception) { httpGet(mirror) }
    }
}

private fun getVanillaVersions(source: String = "auto"): List<String> {
    val manifest = JSONObject(vanillaManifestText(source))
    val versions = manifest.getJSONArray("versions")
    val result = mutableListOf<String>()
    for (i in 0 until versions.length()) {
        val item = versions.getJSONObject(i)
        if (item.optString("type") in listOf("release", "snapshot")) result.add(item.getString("id"))
    }
    return result
}

private fun getPaperVersions(): List<String> {
    val project = JSONObject(httpGet("https://fill.papermc.io/v3/projects/paper"))
    val versionGroups = project.getJSONObject("versions")
    val result = mutableListOf<String>()
    val groups = versionGroups.keys()
    while (groups.hasNext()) {
        val group = versionGroups.getJSONArray(groups.next())
        for (i in 0 until group.length()) result.add(group.getString(i))
    }
    return result.distinct()
}

private fun getPaperBuilds(version: String): List<PaperBuild> {
    val builds = org.json.JSONArray(
        httpGet("https://fill.papermc.io/v3/projects/paper/versions/" + version + "/builds")
    )
    val result = mutableListOf<PaperBuild>()
    for (i in 0 until builds.length()) {
        val item = builds.getJSONObject(i)
        if (item.optString("channel") != "STABLE") continue
        val download = item.optJSONObject("downloads")?.optJSONObject("server:default") ?: continue
        val url = download.optString("url")
        val name = download.optString("name")
        if (url.isBlank() || name.isBlank()) continue
        val checksums = download.optJSONObject("checksums")
        result.add(
            PaperBuild(
                id = item.optInt("id", -1),
                channel = item.optString("channel", "STABLE"),
                url = url,
                fileName = name,
                sha256 = checksums?.optString("sha256").orEmpty()
            )
        )
    }
    return result
}

private fun getVanillaDownload(version: String, source: String, customTemplate: String): ServerDownload {
    val fileName = "server-" + version + ".jar"
    if (source == "bmclapi") {
        // The mirror serves the jar directly; Mojang's metadata is only used for the checksum when reachable.
        val sha1 = runCatching {
            val manifest = JSONObject(vanillaManifestText("bmclapi")).getJSONArray("versions")
            val url = (0 until manifest.length()).map { manifest.getJSONObject(it) }.first { it.getString("id") == version }.getString("url")
            JSONObject(httpGet(url)).getJSONObject("downloads").getJSONObject("server").optString("sha1")
        }.getOrDefault("")
        return ServerDownload("https://bmclapi2.bangbang93.com/version/$version/server", fileName, "Vanilla $version", sha1, if (sha1.isBlank()) "" else "SHA-1")
    }
    val manifest = JSONObject(vanillaManifestText(source))
    val versions = manifest.getJSONArray("versions")
    var versionUrl: String? = null
    for (i in 0 until versions.length()) {
        val item = versions.getJSONObject(i)
        if (item.getString("id") == version) {
            versionUrl = item.getString("url")
            break
        }
    }
    val metadataUrl = versionUrl ?: throw IOException(tr(R.string.main_activity_418) + version)
    val metadata = JSONObject(httpGet(metadataUrl))
    val server = metadata.getJSONObject("downloads").getJSONObject("server")
    val officialUrl = server.getString("url")
    val resolvedUrl = when (source) {
        "custom" -> applyCustomTemplate(customTemplate, fileName, version, "")
        else -> officialUrl
    }
    return ServerDownload(
        resolvedUrl, fileName, "Vanilla " + version,
        server.optString("sha1"), "SHA-1"
    )
}

private fun getPaperDownload(
    version: String,
    buildId: Int,
    source: String,
    customTemplate: String
): ServerDownload {
    val build = getPaperBuilds(version).firstOrNull { it.id == buildId }
        ?: throw IOException(tr(R.string.main_activity_419) + version + tr(R.string.main_activity_420) + buildId)
    val url = if (source == "custom") {
        applyCustomTemplate(customTemplate, build.fileName, version, build.id.toString())
    } else {
        build.url
    }
    return ServerDownload(
        url, build.fileName, "Paper " + version + " build " + build.id,
        build.sha256, "SHA-256"
    )
}

internal fun applyCustomTemplate(template: String, fileName: String, version: String, build: String): String {
    if (!template.startsWith("https://", ignoreCase = true)) {
        throw IOException(tr(R.string.main_activity_421))
    }
    if (!template.contains("{file}")) {
        throw IOException(tr(R.string.main_activity_422))
    }
    return template
        .replace("{file}", fileName)
        .replace("{version}", version)
        .replace("{build}", build)
}

private fun httpGet(address: String): String = httpGetText(address, connectMs = 15000, readMs = 20000)

private suspend fun downloadFileToDocument(
    context: Context,
    parent: DocumentFile,
    info: ServerDownload,
    onProgress: suspend (Float, String) -> Unit,
    cancelled: () -> Boolean = { false }
) {
    withContext(Dispatchers.IO) {
        if (parent.findFile(info.fileName) != null) throw IOException(tr(R.string.main_activity_423, info.fileName))
        val target = AppStorage.createFileIn(parent, "application/java-archive", info.fileName)
            ?: throw IOException(tr(R.string.main_activity_424))
        val connection = (URL(info.url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 20000
            readTimeout = 30000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "MCServerOne/0.4 (https://github.com/MinaseShiu/McServerOne)")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IOException(tr(R.string.main_activity_425) + code)
            val total = connection.contentLengthLong
            var downloaded = 0L
            val digest = if (info.checksum.isNotBlank()) {
                java.security.MessageDigest.getInstance(
                    if (info.checksumAlgorithm == "SHA-256") "SHA-256" else "SHA-1"
                )
            } else null
            context.contentResolver.openOutputStream(target.uri, "w")?.use { output ->
                connection.inputStream.use { input ->
                    val buffer = ByteArray(64 * 1024)
                    var count: Int
                    while (input.read(buffer).also { count = it } >= 0) {
                        if (cancelled()) throw kotlinx.coroutines.CancellationException(tr(R.string.download_cancelled))
                        if (count == 0) continue
                        output.write(buffer, 0, count)
                        digest?.update(buffer, 0, count)
                        downloaded += count
                        if (total > 0L) {
                            val value = (downloaded.toFloat() / total).coerceIn(0f, 1f)
                            onProgress(value, tr(R.string.main_activity_426) + info.fileName + "……")
                        }
                    }
                    output.flush()
                }
            } ?: throw IOException(tr(R.string.main_activity_427))
            if (downloaded == 0L) throw IOException(tr(R.string.main_activity_428))
            if (digest != null) {
                val actual = digest.digest().joinToString("") { "%02x".format(it) }
                if (!actual.equals(info.checksum, ignoreCase = true)) {
                    throw IOException(tr(R.string.main_activity_429) + info.checksumAlgorithm + tr(R.string.main_activity_430))
                }
            }
        } catch (error: Exception) {
            target.delete()
            throw error
        } finally {
            connection.disconnect()
        }
    }
}

@Throws(IOException::class)
private fun createServerSkeleton(context: Context, treeUri: Uri, instanceId: String, displayName: String, folderName: String = instanceId) {
    val root = AppStorage.docRoot(context, treeUri) ?: throw IOException(tr(R.string.main_activity_044))
    val appFolder = getOrCreateDirectory(root, AppStorage.appDirName).also { AppStorage.ensureNoMedia() }
    val serversFolder = getOrCreateDirectory(appFolder, "servers")
    val serverFolder = getOrCreateDirectory(serversFolder, folderName)
    listOf("plugins", "mods", "logs", "world", "config").forEach { getOrCreateDirectory(serverFolder, it) }
    writeTextFile(context, serverFolder, "eula.txt",
        tr(R.string.main_activity_431))
    writeTextFile(context, serverFolder, "server.properties",
        "motd=MC Server One\nserver-port=25565\nmax-players=20\nonline-mode=true\n")
    writeInstanceDisplayName(context, serverFolder, instanceId, displayName)
}

/** Reads server-info.json of the given server folders (IO thread work; missing/broken files give empty metadata). */
private suspend fun readFolderMetas(context: Context, treeUri: Uri, folders: Collection<String>): Map<String, FolderMeta> =
    withContext(Dispatchers.IO) {
        val servers = AppStorage.docRoot(context, treeUri)?.findFile(AppStorage.appDirName)?.findFile("servers")
            ?: return@withContext emptyMap()
        folders.associateWith { name ->
            runCatching {
                val file = servers.findFile(name)?.findFile("server-info.json") ?: return@runCatching FolderMeta(null, null)
                context.contentResolver.openInputStream(file.uri)?.bufferedReader(Charsets.UTF_8)?.use {
                    val json = JSONObject(it.readText())
                    FolderMeta(
                        json.optString("instanceId").trim().takeIf(String::isNotEmpty),
                        json.optString("displayName").trim().takeIf(String::isNotEmpty)
                    )
                } ?: FolderMeta(null, null)
            }.getOrDefault(FolderMeta(null, null))
        }
    }

private fun readInstanceDisplayName(context: Context, serverFolder: DocumentFile): String? {
    val file = serverFolder.findFile("server-info.json") ?: return null
    return runCatching {
        context.contentResolver.openInputStream(file.uri)?.bufferedReader(Charsets.UTF_8)?.use {
            JSONObject(it.readText()).optString("displayName").trim().takeIf(String::isNotEmpty)
        }
    }.getOrNull()
}

@Throws(IOException::class)
private fun writeInstanceDisplayName(context: Context, serverFolder: DocumentFile, instanceId: String, displayName: String) {
    val metadata = serverFolder.findFile("server-info.json")?.let { file ->
        runCatching {
            context.contentResolver.openInputStream(file.uri)?.bufferedReader(Charsets.UTF_8)?.use {
                JSONObject(it.readText())
            }
        }.getOrNull()
    } ?: JSONObject()
    metadata.put("schemaVersion", maxOf(1, metadata.optInt("schemaVersion", 1)))
    metadata.put("instanceId", instanceId)
    metadata.put("displayName", displayName)
    writeServerInfo(context, serverFolder, metadata.toString(2))
}

/**
 * Forge cannot boot from a folder with non-ASCII characters on its own; since its libraries are started from a shared
 * ASCII folder (SharedLibraries.kt) any name is allowed. Set to true to bring the old "Forge names must be ASCII" rule back.
 */
internal const val FORGE_REQUIRES_ASCII = false

internal fun isAsciiName(value: String): Boolean = value.all { it.code in 32..126 }

/** Folder name for a display name, or null when it is unusable for this core (Forge needs ASCII). */
internal fun instanceFolderFor(display: String, core: String?): String? {
    val folder = display.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").trim().trim('.').take(64).trim().trim('.')
    if (folder.isEmpty()) return null
    if (FORGE_REQUIRES_ASCII && core.equals("Forge", true) && !isAsciiName(folder)) return null
    return folder
}

internal fun uniqueInstanceName(base: String, taken: Collection<String>): String {
    if (taken.none { it.equals(base, true) }) return base
    var n = 2
    while (taken.any { it.equals("$base $n", true) }) n++
    return "$base $n"
}

/** Renames the instance's folder to match its display name and records both. Runs on the IO dispatcher. */
@Throws(IOException::class)
private fun applyInstanceName(
    context: Context, tree: Uri, preferences: android.content.SharedPreferences, id: String, display: String,
    coreOverride: String? = null
) {
    val core = coreOverride ?: preferences.getString("mc_core_$id", null)
    val folder = instanceFolderFor(display, core) ?: throw IOException(tr(R.string.forge_name_ascii_only))
    val oldFolder = preferences.getString("instance_folder_$id", id) ?: id
    if (folder != oldFolder) renameServerInstance(context, tree, id, oldFolder, folder)
    val root = AppStorage.docRoot(context, tree) ?: throw IOException(tr(R.string.main_activity_044))
    val serverFolder = root.findFile(AppStorage.appDirName)?.findFile("servers")?.findFile(folder)
        ?: throw IOException(tr(R.string.main_activity_312, folder))
    writeInstanceDisplayName(context, serverFolder, id, display)
    preferences.edit().putString("instance_name_$id", display).putString("instance_folder_$id", folder)
        .remove("instance_autoname_$id").apply()
}

/** Undoes [applyInstanceName]: the previous display name and folder (and the "named automatically" mark) come back. */
private fun restoreInstanceName(
    context: Context, tree: Uri, preferences: android.content.SharedPreferences, id: String,
    name: String, folder: String, wasAuto: Boolean
) {
    val current = preferences.getString("instance_folder_$id", id) ?: id
    if (current != folder) renameServerInstance(context, tree, id, current, folder)
    val root = AppStorage.docRoot(context, tree)
    root?.findFile(AppStorage.appDirName)?.findFile("servers")?.findFile(folder)?.let { writeInstanceDisplayName(context, it, id, name) }
    val edit = preferences.edit().putString("instance_name_$id", name).putString("instance_folder_$id", folder)
    if (wasAuto) edit.putBoolean("instance_autoname_$id", true)
    edit.apply()
}

private fun renameServerInstance(context: Context, treeUri: Uri, instanceId: String, oldFolderName: String, newFolderName: String) {
    val root = AppStorage.docRoot(context, treeUri) ?: throw IOException(tr(R.string.main_activity_044))
    val appFolder = root.findFile(AppStorage.appDirName) ?: throw IOException(tr(R.string.main_activity_432))
    val serversFolder = appFolder.findFile("servers") ?: throw IOException(tr(R.string.main_activity_433))
    if (oldFolderName == newFolderName) return
    val oldFolder = serversFolder.findFile(oldFolderName)
    if (oldFolder == null) {
        if (serversFolder.findFile(newFolderName) != null) return
        throw IOException(tr(R.string.main_activity_434) + oldFolderName)
    }
    if (serversFolder.findFile(newFolderName) != null) throw IOException(tr(R.string.main_activity_435) + newFolderName)
    if (!oldFolder.renameTo(newFolderName)) throw IOException(tr(R.string.main_activity_436))
}

private fun deleteServerInstance(context: Context, treeUri: Uri, instanceId: String) {
    val root = AppStorage.docRoot(context, treeUri) ?: throw IOException(tr(R.string.main_activity_044))
    val appFolder = root.findFile(AppStorage.appDirName) ?: return
    val serversFolder = appFolder.findFile("servers") ?: return
    val preferences = context.getSharedPreferences("download_settings", Context.MODE_PRIVATE)
    val folderName = preferences.getString("instance_folder_$instanceId", instanceId) ?: instanceId
    val instanceFolder = serversFolder.findFile(folderName) ?: return
    if (!instanceFolder.delete()) throw IOException(tr(R.string.main_activity_437))
}

@Throws(IOException::class)
private fun writeServerInfo(context: Context, parent: DocumentFile, content: String) {
    val existing = parent.findFile("server-info.json")
    val target = existing ?: AppStorage.createFileIn(parent, "application/json", "server-info.json")
        ?: throw IOException(tr(R.string.main_activity_438))
    try {
        context.contentResolver.openOutputStream(target.uri, "wt")?.use { output ->
            output.write(content.toByteArray(Charsets.UTF_8))
            output.flush()
        } ?: throw IOException(tr(R.string.main_activity_439))
    } catch (error: Exception) {
        throw IOException(tr(R.string.server_downloaded_but_meta_failed, error.message ?: tr(R.string.common_storage_error)), error)
    }
}

private fun getOrCreateDirectory(parent: DocumentFile, name: String): DocumentFile {
    val existing = parent.findFile(name)
    if (existing != null && existing.isDirectory) return existing
    return parent.createDirectory(name) ?: throw IOException(tr(R.string.main_activity_440, name))
}

@Throws(IOException::class)
private fun writeTextFile(context: Context, parent: DocumentFile, name: String, content: String) {
    // Some SAF providers append ".txt" to text/plain files. Detect both forms.
    val existing = parent.listFiles().firstOrNull {
        it.isFile && (it.name.equals(name, ignoreCase = true) ||
            it.name.equals("$name.txt", ignoreCase = true))
    }
    if (existing != null) return
    // application/octet-stream prevents providers from silently appending ".txt".
    val file = AppStorage.createFileIn(parent, "application/octet-stream", name)
        ?: throw IOException(tr(R.string.main_activity_441, name))
    context.contentResolver.openOutputStream(file.uri, "wt")?.use {
        it.write(content.toByteArray(Charsets.UTF_8))
    } ?: throw IOException(tr(R.string.main_activity_442, name))
}


private fun coreIconUrlFor(core: String?): String? = when (core?.lowercase()?.replace("-", "")?.replace("_", "")) {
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

private fun coreIconAssetFor(core: String?): String? {
    val assetName = core
        ?.lowercase()
        ?.filter { it.isLetterOrDigit() }
        ?.takeIf { it.isNotBlank() }
        ?: return null
    // Any matching PNG bundled in assets/core-icons is supported, including custom cores.
    return "file:///android_asset/core-icons/$assetName.png"
}

@Composable
private fun CoreIcon(core: String?, size: Int) {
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
private fun HomeNavGlyph(animationTrigger: Int) {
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
private fun ServerNavGlyph(selected: Boolean, animationTrigger: Int) {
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
private fun ConsoleCommandInputBar(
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
private fun resolveLaunchTarget(directory: File): String? {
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

private val PLAYER_NAME_PATTERN = Regex("[A-Za-z0-9_.]{1,32}")

@Composable
private fun PlayerManageDialog(name: String, canSend: Boolean, onSend: (String) -> Unit, onDismiss: () -> Unit) {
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
private fun tabDepth(tab: String): Int = when (tab) {
    "detail" -> 1
    "downloads", "serverSettings", "mods", "worlds" -> 2
    else -> 0
}


/** Release versions look like 1.21 or 1.21.4; anything else (snapshots, -pre, -rc, 24w14a) is a test build. */
internal fun isStableMcVersion(version: String): Boolean = Regex("^\\d+\\.\\d+(\\.\\d+)?$").matches(version)

internal fun isStableLoaderVersion(version: String): Boolean =
    !Regex("(alpha|beta|rc|pre|snapshot|dev|nightly)", RegexOption.IGNORE_CASE).containsMatchIn(version)

/** Maps a picker label ("自动（推荐）", "官方", "镜像", "自定义下载地址模板") to its stored key. */
private fun sourceKeyOf(choice: String): String = when {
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
private fun SettingsLabel(text: String) {
    Text(
        text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 6.dp, top = 10.dp, bottom = 2.dp)
    )
}

@Composable
private fun SettingsGroup(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) { Column(content = content) }
}

/** One row of the settings list: icon, title + grey caption, and either a value with a chevron or a custom trailing control. */
@Composable
private fun SettingsItem(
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
private fun CircleIconButton(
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
