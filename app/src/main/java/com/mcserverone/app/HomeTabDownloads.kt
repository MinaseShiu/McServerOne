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
internal fun HomeState.CoreDownloadSection(col: ColumnScope, tab: String) {
    with(col) {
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
    }
}
