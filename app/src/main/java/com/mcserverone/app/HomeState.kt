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

/** MCServerOneHome 的全部界面状态与操作（原先是同一个大函数里的局部变量）。 */
internal class HomeState(val context: Context, val scope: kotlinx.coroutines.CoroutineScope, val preferences: android.content.SharedPreferences) {
    var terminalCommand by run { mutableStateOf("") }
    var terminalOutput by run { mutableStateOf(tr(R.string.main_activity_001)) }
    var isTerminalRunning by run { mutableStateOf(false) }
    var selectedTab by run { mutableStateOf("home") }
    var resumeRefreshToken by run { mutableStateOf(0) }
    val savedTreeUriAtLaunch = run { preferences.getString("selected_tree_uri", null) }
    val hasSavedStoragePermission = run {
        !savedTreeUriAtLaunch.isNullOrBlank() && runCatching {
            context.contentResolver.persistedUriPermissions.any {
                it.uri.toString() == savedTreeUriAtLaunch && (it.isReadPermission || it.isWritePermission)
            }
        }.getOrDefault(false)
    }
    var selectedTreeUri by run {
        mutableStateOf(if (hasSavedStoragePermission) Uri.parse(savedTreeUriAtLaunch) else null)
    }
    var status by run { mutableStateOf(tr(R.string.main_activity_002)) }
    var isReady by run { mutableStateOf(hasSavedStoragePermission) }
    var isRestoringStorage by run { mutableStateOf(hasSavedStoragePermission) }
    var hasServerFolder by run {
        val savedId = preferences.getString("selected_instance", "").orEmpty()
        val savedIds = preferences.getStringSet("instance_ids", emptySet()) ?: emptySet()
        mutableStateOf(
            preferences.getBoolean("instance_has_folder_$savedId", savedId.isNotBlank() && savedId in savedIds)
        )
    }
    var hasServerJar by run {
        val savedId = preferences.getString("selected_instance", "").orEmpty()
        val cachedCore = preferences.getString("mc_core_$savedId", null)
        val cachedVersion = preferences.getString("mc_version_$savedId", null)
        mutableStateOf(
            preferences.getBoolean("instance_has_jar_$savedId", !cachedCore.isNullOrBlank() || !cachedVersion.isNullOrBlank())
        )
    }
    var detectedJarName by run {
        mutableStateOf(preferences.getString("instance_jar_name_${preferences.getString("selected_instance", "")}", null))
    }
    // Which instance hasServerFolder/hasServerJar currently describe (they are refreshed by an asynchronous scan).
    var flagsOwner by run { mutableStateOf<String?>(null) }
    var installedCore by run { mutableStateOf<String?>(null) }
    var installedVersion by run { mutableStateOf<String?>(null) }
    // Which instance installedVersion was loaded for; it lags behind quick instance switches.
    var installedVersionOwner by run { mutableStateOf<String?>(null) }
    var preloadRevision by run { mutableStateOf(0) }
    // One entry per instance with a core install running; several can run in parallel.
    val downloads = run { androidx.compose.runtime.mutableStateMapOf<String, InstallProgress>() }
    // Running core installs, so the download page can cancel one: stops the coroutine, the installer process and cleans up.
    val coreJobs = run { mutableMapOf<String, kotlinx.coroutines.Job>() }
    fun cancelCoreDownload(id: String) {
        InstallerProcesses.cancelled.add(id)
        coreJobs[id]?.cancel()
        InstallerProcesses.killFor(id)
        downloads[id]?.let { downloads[id] = it.copy(message = tr(R.string.download_cancelling)) }
    }
    // Notifications (Android 13+): ask once on the first launch, with a reason, instead of waiting for whichever feature
    // happens to create a notification first. Shown before the other start-up prompts.
    var showNotifDialog by run { mutableStateOf(false) }
    lateinit var notifPermissionLauncher: androidx.activity.compose.ManagedActivityResultLauncher<String, Boolean>
    var showBackgroundDialog by run { mutableStateOf(false) }
    fun versionFor(id: String): String? {
        preloadRevision
        downloads[id]?.version?.let { return it } // the version being installed decides Java while downloading
        return if (installedVersionOwner == id) installedVersion else preferences.getString("mc_version_$id", null)
    }
    var installedBuild by run { mutableStateOf<Int?>(null) }
    var core by run { mutableStateOf("Vanilla") }
    val isDownloading by run { androidx.compose.runtime.derivedStateOf { downloads.isNotEmpty() } }
    var installFailureMessage by run { mutableStateOf<String?>(null) }
    // The instance a core download/install is running for, and the instance the downloads page targets.
    // They are independent of the home-page selection so installing for B never disturbs a running A.
    var downloadTargetId by run { mutableStateOf<String?>(null) }
    var javaRuntimeStatus by run { mutableStateOf(tr(R.string.main_activity_009)) }
    val javaInstallProgresses = run { androidx.compose.runtime.mutableStateMapOf<Int, Float>() }
    val javaInstallMessages = run { androidx.compose.runtime.mutableStateMapOf<Int, String>() }
    // 先同步做一次很快的存在性检查，避免设置页先闪“尚未安装”；体积等耗时检测仍在后台进行。
    val javaInstalled = run {
        androidx.compose.runtime.mutableStateMapOf<Int, Boolean>().also { map ->
            SUPPORTED_JAVA_VERSIONS.forEach { major -> map[major] = File(javaRuntimeDirectory(context, major), "bin/java").isFile }
        }
    }
    val javaSizes = run { androidx.compose.runtime.mutableStateMapOf<Int, Long>() }
    var javaDeleteTarget by run { mutableStateOf<Int?>(null) }
    var javaMenuFor by run { mutableStateOf<Int?>(null) }
    // Global download source (Settings); pages left on 自动 follow it.
    var globalSource by run { mutableStateOf(DownloadSources.global(preferences)) }
    // In-app update: check (GitHub stable releases) -> download + verify -> system installer.
    var updateChecking by run { mutableStateOf(false) }
    var updateInfo by run { mutableStateOf<UpdateInfo?>(null) }
    var updateDialog by run { mutableStateOf(false) }
    var updateNote by run { mutableStateOf("") }
    var updateProgress by run { mutableStateOf<Float?>(null) }
    var updateProgressText by run { mutableStateOf("") }
    var updateFile by run { mutableStateOf<File?>(null) }
    var updateError by run { mutableStateOf<String?>(null) }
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
    var selectedJavaSource by run { mutableStateOf(DownloadSources.normalize(preferences.getString("java_download_source", "auto"))) }
    var instanceIds by run {
        mutableStateOf((preferences.getStringSet("instance_ids", emptySet()) ?: emptySet()).toList().sorted().also {
            preferences.edit().putStringSet("instance_ids", it.toSet()).apply()
        })
    }
    var selectedInstanceId by run {
        mutableStateOf(preferences.getString("selected_instance", null)?.takeIf { it in instanceIds } ?: instanceIds.firstOrNull().orEmpty())
    }
    var configInstanceId by run { mutableStateOf(selectedInstanceId) }
    var configuredJavaMajor by run { mutableStateOf(effectiveJavaMajor(preferences, configInstanceId, versionFor(configInstanceId))) }
    var javaPromptRecommended by run { mutableStateOf<Int?>(null) }
    var javaBypassOnce by run { mutableStateOf(false) }
    /** Java versions the pending core install needs but that are not downloaded yet. */
    var javaMissingPrompt by run { mutableStateOf<List<Int>?>(null) }
    var configuredXms by run { mutableStateOf(memoryMbDigits(preferences.getString("jvm_xms_$configInstanceId", null), DEFAULT_XMS_MB)) }
    var configuredXmx by run { mutableStateOf(memoryMbDigits(preferences.getString("jvm_xmx_$configInstanceId", null), DEFAULT_XMX_MB)) }
    var configuredJvmArgs by run { mutableStateOf(preferences.getString("jvm_args_$configInstanceId", "") ?: "") }
    var configuredServerArgs by run { mutableStateOf(preferences.getString("server_args_$configInstanceId", "nogui") ?: "nogui") }
    var instanceName by run {
        mutableStateOf(selectedInstanceId.takeIf { it.isNotBlank() }?.let {
            preferences.getString("instance_name_$it", it) ?: it
        }.orEmpty())
    }
    var showInstanceSheet by run { mutableStateOf(false) }
    var pendingInstanceId by run { mutableStateOf<String?>(null) }
    var showRunningSwitchDialog by run { mutableStateOf(false) }
    var showServerActionsMenu by run { mutableStateOf(false) }
    var isDeleteSelectionMode by run { mutableStateOf(false) }
    var favoriteIds by run { mutableStateOf(preferences.getStringSet("favorite_instances", emptySet()).orEmpty().toSet()) }
    fun clearFavoriteInstances(ids: Collection<String>) {
        if (ids.isEmpty()) return
        val updatedFavorites = favoriteIds - ids.toSet()
        if (updatedFavorites != favoriteIds) {
            favoriteIds = updatedFavorites
            preferences.edit().putStringSet("favorite_instances", updatedFavorites).apply()
        }
    }
    var selectedDeleteIds by run { mutableStateOf<Set<String>>(emptySet()) }
    var showBatchDeleteDialog by run { mutableStateOf(false) }
    var backupBeforeDelete by run { mutableStateOf(true) }
    var isCheckingDirectory by run { mutableStateOf(false) }
    var isDeletingInstances by run { mutableStateOf(false) }
    var createInstanceDialog by run { mutableStateOf(false) }
    lateinit var importInstanceLauncher: androidx.activity.compose.ManagedActivityResultLauncher<Array<String>, Uri?>
    var exportDialog by run { mutableStateOf(false) }
    var exportCore by run { mutableStateOf(false) }
    var exportLogs by run { mutableStateOf(false) }
    var exportInstanceId by run { mutableStateOf("") }
    lateinit var exportInstanceLauncher: androidx.activity.compose.ManagedActivityResultLauncher<String, Uri?>
    var lastTaskDone by run { mutableStateOf(WorldTaskState.doneCounter) }
    var deleteInstanceDialog by run { mutableStateOf(false) }
    var newInstanceName by run { mutableStateOf("") }
    var renameInstanceDraft by run { mutableStateOf(instanceName) }
    var showRenameInstanceDialog by run { mutableStateOf(false) }
    var renameTargetInstanceId by run { mutableStateOf<String?>(null) }
    var availableVersions by run { mutableStateOf<List<String>>(emptyList()) }
    var isLoadingVersions by run { mutableStateOf(false) }
    var selectedVersion by run { mutableStateOf("") }
    var versionSearch by run { mutableStateOf("") }
    var loaderSearch by run { mutableStateOf("") }
    var versionQuery by run { mutableStateOf("") }
    var loaderQuery by run { mutableStateOf("") }
    var showPreVersions by run { mutableStateOf(false) }
    var showPreLoaders by run { mutableStateOf(false) }
    var buildSearch by run { mutableStateOf("") }
    var versionMenuExpanded by run { mutableStateOf(false) }
    var selectionSheet by run { mutableStateOf("") }
    var versionLoadMessage by run { mutableStateOf(tr(R.string.main_activity_016)) }
    var paperBuilds by run { mutableStateOf<List<PaperBuild>>(emptyList()) }
    var isLoadingBuilds by run { mutableStateOf(false) }
    var selectedBuildId by run { mutableStateOf(-1) }
    var buildMenuExpanded by run { mutableStateOf(false) }
    var loaderVersions by run { mutableStateOf<List<String>>(emptyList()) }
    var selectedLoaderVersion by run { mutableStateOf("") }
    var isLoadingLoaderVersions by run { mutableStateOf(false) }
    var loaderMenuExpanded by run { mutableStateOf(false) }
    // 官方/镜像/自动 (+ "custom" template). Legacy "bmclapi" becomes 镜像. Picking a global source writes it here too.
    var downloadSource by run { mutableStateOf(preferences.getString("source", "auto").let { if (it == "custom") it else DownloadSources.normalize(it) }) }
    fun resolvedCoreSource(forCore: String): String {
        if (downloadSource == "custom") return "custom"
        return when (DownloadSources.normalize(downloadSource)) {
            DownloadSources.OFFICIAL -> "official"
            DownloadSources.MIRROR -> if (forCore in listOf("Vanilla", "Forge", "NeoForge")) "bmclapi" else "official"
            else -> "auto"
        }
    }
    var customDownloadTemplate by run { mutableStateOf(preferences.getString("custom_template", "") ?: "") }
    var showEulaDialog by run { mutableStateOf(false) }
    var eulaConfirmed by run { mutableStateOf(false) }
    var pendingServerDirectory by run { mutableStateOf<File?>(null) }
    var pendingServerJar by run { mutableStateOf<String?>(null) }
    var consoleCommand by run { mutableStateOf("") }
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
    var showConsoleFullscreen by run { mutableStateOf(false) }
    lateinit var inlineConsoleScroll: androidx.compose.foundation.ScrollState
    lateinit var fullscreenConsoleScroll: androidx.compose.foundation.ScrollState
    val consoleLines get() = if (ServerRuntimeState.logsInstanceId == selectedInstanceId) ServerRuntimeState.logs.takeLast(500) else emptyList()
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
    val lifecycleOwner get() = context as? LifecycleOwner
    val downloadInstanceId get() = downloadTargetId ?: selectedInstanceId
    // The "服务器" tab reopens the sub-page (detail/downloads/files/...) the user left, not always the list.
    var lastServerTab by run { mutableStateOf("instances") }
    val homeDownloadBusy get() = selectedInstanceId in downloads
    val targetDownloading get() = downloadInstanceId in downloads
    val progress get() = downloads[downloadInstanceId]?.progress ?: 0f
    val downloadKeys get() = downloads.keys.sorted().joinToString(",")
    fun cachedHasFolder(id: String) = preferences.getBoolean("instance_has_folder_$id", id in instanceIds)
    fun cachedHasJar(id: String) = preferences.getBoolean(
        "instance_has_jar_$id",
        !preferences.getString("mc_core_$id", null).isNullOrBlank() || !preferences.getString("mc_version_$id", null).isNullOrBlank()
    )
    val javaDetectMutex = run { kotlinx.coroutines.sync.Mutex() }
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
    var versionsLoadedFor by run { mutableStateOf("") }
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
    lateinit var folderPicker: androidx.activity.compose.ManagedActivityResultLauncher<Uri?, Uri?>
    var storagePickerForced by run { mutableStateOf(false) }
    var chooseStorage: () -> Unit = {}
    lateinit var storagePermissionLauncher: androidx.activity.compose.ManagedActivityResultLauncher<Array<String>, Map<String, Boolean>>
    var openStoragePicker: (Boolean) -> Unit = {}
    var startPending by run { mutableStateOf(false) }
    // Bumped by Force Close; a start that is still preparing (Java check, directory lookup) notices and aborts.
    val startEpoch = run { intArrayOf(0) }
    var stopPending by run { mutableStateOf(false) }
    var startCurrentServer: () -> Unit = {}
    val appVersionName = run {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"
        } catch (error: Exception) {
            "?"
        }
    }
    // Release tags already include the leading "v"; avoid rendering it twice in the footer.
    val appVersionLabel get() = if (appVersionName.startsWith("v", ignoreCase = true)) appVersionName else "v$appVersionName"
    lateinit var detailPageScrollState: androidx.compose.foundation.ScrollState
    val settingsRotation = run { androidx.compose.animation.core.Animatable(0f) }
    var settingsTapTrigger by run { mutableStateOf(0) }
    var settingsAnimationRequested by run { mutableStateOf(false) }
    var settingsAnimationCount by run { mutableStateOf(0) }
    var lastSettingsAnimationTime by run { mutableStateOf(0L) }
    fun resetHiddenTerminalSequence() {
        settingsAnimationRequested = false
        settingsAnimationCount = 0
        lastSettingsAnimationTime = 0L
        settingsTapTrigger++
    }
    var homeTapTrigger by run { mutableStateOf(0) }
    var tunnelTapTrigger by run { mutableStateOf(0) }
    val tunnelRotation = run { androidx.compose.animation.core.Animatable(0f) }
    var serverTapTrigger by run { mutableStateOf(0) }
    /** 原先是按实例/版本为键的 remember：切换实例后重新读取各项启动配置。 */
    fun reloadConfigured() {
        configuredJavaMajor = effectiveJavaMajor(preferences, configInstanceId, versionFor(configInstanceId))
        configuredXms = memoryMbDigits(preferences.getString("jvm_xms_$configInstanceId", null), DEFAULT_XMS_MB)
        configuredXmx = memoryMbDigits(preferences.getString("jvm_xmx_$configInstanceId", null), DEFAULT_XMX_MB)
        configuredJvmArgs = preferences.getString("jvm_args_$configInstanceId", "") ?: ""
        configuredServerArgs = preferences.getString("server_args_$configInstanceId", "nogui") ?: "nogui"
    }
}
