package com.mcserverone.app

import androidx.compose.ui.draw.clip
import androidx.activity.compose.BackHandler
import kotlinx.coroutines.delay
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedContent

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import com.mcserverone.app.ui.BottomSelectionSheet
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID
import java.io.IOException

internal fun isServerInstanceLocked(instanceId: String): Boolean =
    ServerRuntimeState.activeInstanceId == instanceId &&
        (ServerRuntimeState.running || ServerRuntimeState.starting || ServerRuntimeState.process?.isAlive == true)

internal fun locateInstanceFolder(context: Context, treeUri: Uri, folderName: String): DocumentFile {
    val root = AppStorage.docRoot(context, treeUri) ?: throw IOException(tr(R.string.server_file_tools_001))
    val app = root.findFile(AppStorage.appDirName) ?: throw IOException(tr(R.string.server_file_tools_002))
    val servers = app.findFile("servers") ?: throw IOException(tr(R.string.server_file_tools_003))
    return servers.findFile(folderName)?.takeIf { it.isDirectory }
        ?: throw IOException(tr(R.string.server_file_tools_004, folderName))
}

private fun resolveChildDirectory(root: DocumentFile, segments: List<String>): DocumentFile {
    var current = root
    segments.forEach { segment ->
        current = current.findFile(segment)?.takeIf { it.isDirectory }
            ?: throw IOException(tr(R.string.server_file_tools_005, segment))
    }
    return current
}

internal fun readDocumentText(context: Context, file: DocumentFile): String {
    if (file.length() > 1024L * 1024L) throw IOException(tr(R.string.server_file_tools_006))
    return context.contentResolver.openInputStream(file.uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        ?: throw IOException(tr(R.string.server_file_tools_007))
}

internal fun resolveMinecraftPlayerUuid(context: Context, root: DocumentFile, playerName: String): String {
    val onlineMode = root.findFile("server.properties")?.let { file ->
        runCatching {
            readDocumentText(context, file).lineSequence()
                .firstOrNull { it.trim().startsWith("online-mode=", ignoreCase = true) }
                ?.substringAfter('=')?.trim()?.toBooleanStrictOrNull()
        }.getOrNull()
    } ?: true
    if (!onlineMode) {
        return UUID.nameUUIDFromBytes("OfflinePlayer:$playerName".toByteArray(Charsets.UTF_8)).toString()
    }
    val encoded = URLEncoder.encode(playerName, "UTF-8")
    val connection = (URL("https://api.mojang.com/users/profiles/minecraft/$encoded").openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 8000
        readTimeout = 8000
        setRequestProperty("User-Agent", "MC-Server-One")
    }
    try {
        if (connection.responseCode != 200) throw IOException(tr(R.string.server_file_tools_008))
        val id = connection.inputStream.bufferedReader(Charsets.UTF_8).use { JSONObject(it.readText()).getString("id") }
        if (id.length != 32) throw IOException(tr(R.string.server_file_tools_009))
        return UUID.fromString("${id.substring(0, 8)}-${id.substring(8, 12)}-${id.substring(12, 16)}-${id.substring(16, 20)}-${id.substring(20)}").toString()
    } finally {
        connection.disconnect()
    }
}

internal fun writeDocumentText(context: Context, file: DocumentFile, text: String) {
    context.contentResolver.openOutputStream(file.uri, "wt")?.use {
        it.write(text.toByteArray(Charsets.UTF_8))
        it.flush()
    } ?: throw IOException(tr(R.string.server_file_tools_010))
}

private data class CachedServerSettings(
    val root: DocumentFile,
    val files: List<DocumentFile>
)

private val serverSettingsPreloadCache = java.util.concurrent.ConcurrentHashMap<String, CachedServerSettings>()

private fun serverSettingsCacheKey(treeUri: Uri, folderName: String): String = "${treeUri}::${folderName}"

private fun scanServerSettingsFiles(base: DocumentFile): List<DocumentFile> {
    val result = mutableListOf<DocumentFile>()
    val configFolders = setOf("config", "defaultconfigs", "plugins", "paper", "spigot", "bukkit", "purpur", "pufferfish", "fabric", "forge", "neoforge", "quilt", "velocity", "waterfall")
    val configExtensions = setOf("properties", "yml", "yaml", "json", "txt", "conf", "cfg")
    fun walk(dir: DocumentFile, depth: Int) {
        if (result.size >= 250 || depth > 2) return
        dir.listFiles().forEach { file ->
            if (result.size >= 250) return@forEach
            val name = file.name.orEmpty()
            val normalized = name.substringBeforeLast('.', name).lowercase()
            if (normalized == "server-info" || name.startsWith("server-info", true)) return@forEach
            if (file.isDirectory) {
                if (depth == 0 && name.lowercase() in configFolders) walk(file, depth + 1)
                else if (depth == 1 && name.lowercase() in setOf("world", "default", "global")) walk(file, depth + 1)
            } else if (name.substringAfterLast('.', "").lowercase() in configExtensions) result.add(file)
        }
    }
    walk(base, 0)
    // server.properties is the file people open most: keep it first, the rest alphabetical.
    return result.sortedWith(compareBy({ if (it.name.equals("server.properties", true)) 0 else 1 }, { it.name?.lowercase().orEmpty() }))
}

private val importantServerProperties = listOf(
    "motd", "max-players", "difficulty", "gamemode", "hardcore", "white-list", "enforce-whitelist", "online-mode",
    "pvp", "server-port", "view-distance", "simulation-distance", "level-name", "level-seed", "allow-flight",
    "spawn-protection", "enable-command-block", "allow-nether", "force-gamemode"
)

/** Display order of the lines of a server.properties file: the important options first, everything else as in the file. */
private fun serverPropertiesDisplayOrder(lines: List<String>): List<Int> {
    val rank = HashMap<Int, Int>()
    lines.forEachIndexed { index, line ->
        val trimmed = line.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("#")) return@forEachIndexed
        val key = trimmed.substringBefore('=').trim().lowercase()
        val position = importantServerProperties.indexOf(key)
        if (position >= 0) rank[index] = position
    }
    val first = rank.entries.sortedBy { it.value }.map { it.key }
    val firstSet = first.toSet()
    return first + lines.indices.filter { it !in firstSet }
}

internal suspend fun preloadServerSettingsFiles(context: Context, treeUri: Uri, folderName: String) {
    val key = serverSettingsCacheKey(treeUri, folderName)
    runCatching { preloadCommonSettings(context, treeUri, folderName) }
    if (serverSettingsPreloadCache.containsKey(key)) return
    val cached = withContext(Dispatchers.IO) {
        val root = locateInstanceFolder(context, treeUri, folderName)
        CachedServerSettings(root, scanServerSettingsFiles(root))
    }
    serverSettingsPreloadCache[key] = cached
}

/** Plain-language title for a config file; unknown files keep their own name. */
private fun configFileTitle(name: String): String = when (name.lowercase()) {
    "server.properties" -> tr(R.string.server_file_tools_011)
    "ops.json" -> tr(R.string.server_file_tools_012)
    "whitelist.json" -> tr(R.string.server_file_tools_013)
    "banned-players.json" -> tr(R.string.server_file_tools_014)
    "banned-ips.json" -> tr(R.string.server_file_tools_015)
    "usercache.json" -> tr(R.string.server_file_tools_016)
    "eula.txt" -> tr(R.string.server_file_tools_017)
    "bukkit.yml" -> tr(R.string.server_file_tools_018)
    "spigot.yml" -> tr(R.string.server_file_tools_019)
    "paper-global.yml" -> tr(R.string.server_file_tools_020)
    "paper-world-defaults.yml" -> tr(R.string.server_file_tools_021)
    "purpur.yml" -> tr(R.string.server_file_tools_022)
    "pufferfish.yml" -> tr(R.string.server_file_tools_023)
    "commands.yml" -> tr(R.string.server_file_tools_024)
    "permissions.yml" -> tr(R.string.server_file_tools_025)
    "help.yml" -> tr(R.string.server_file_tools_026)
    "velocity.toml" -> tr(R.string.server_file_tools_027)
    "forge.cfg" -> tr(R.string.server_file_tools_028)
    else -> name.ifEmpty { tr(R.string.server_file_tools_029) }
}

private fun configFileDescription(name: String): String = when (name.lowercase()) {
    "server.properties" -> tr(R.string.server_file_tools_030)
    "ops.json" -> tr(R.string.server_file_tools_031)
    "whitelist.json" -> tr(R.string.server_file_tools_032)
    "banned-players.json" -> tr(R.string.server_file_tools_033)
    "banned-ips.json" -> tr(R.string.server_file_tools_034)
    "bukkit.yml" -> tr(R.string.server_file_tools_035)
    "spigot.yml" -> tr(R.string.server_file_tools_036)
    "paper-global.yml" -> tr(R.string.server_file_tools_037)
    "paper-world-defaults.yml" -> tr(R.string.server_file_tools_021)
    "purpur.yml" -> tr(R.string.server_file_tools_038)
    "velocity.toml" -> tr(R.string.server_file_tools_039)
    else -> tr(R.string.server_file_tools_040)
}

/**
 * Opens a server directory in an installed Android file manager. ACTION_VIEW is
 * deliberately used without a forced chooser: Android's resolver offers the
 * available file managers and can remember the user's "Always" selection.
 */
internal fun openServerDirectory(
    context: Context,
    treeUri: Uri?,
    folderName: String,
    requestedPath: List<String>,
    title: String
) {
    try {
        val tree = treeUri ?: throw IOException(tr(R.string.mod_screens_006))
        val instanceRoot = locateInstanceFolder(context, tree, folderName)
        val path = if (requestedPath == listOf("world")) {
            val configuredWorld = instanceRoot.findFile("server.properties")?.let { properties ->
                runCatching {
                    readDocumentText(context, properties).lineSequence()
                        .firstOrNull { it.substringBefore('#').trim().startsWith("level-name=") }
                        ?.substringAfter('=')?.trim()?.trim('"')
                }.getOrNull()
            }.orEmpty()
            configuredWorld.replace('\\', '/').split('/')
                .filter { it.isNotBlank() && it != "." && it != ".." }
                .ifEmpty { listOf("world") }
        } else requestedPath
        val target = if (path.isEmpty()) instanceRoot else resolveChildDirectory(instanceRoot, path)
        if (!target.isDirectory) throw IOException(tr(R.string.server_file_tools_041, title))
        // Plain-folder (MSO) mode has no URI grant for the document URI, and asking Android to pass one on makes
        // startActivity throw "UID ... does not have permission", so no grant flags are added there.
        val plainFolder = target.uri.scheme == "file"
        val viewUri = AppStorage.shareableUri(target.uri)
        val grant = if (plainFolder) 0 else Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(viewUri, "vnd.android.document/directory")
            addFlags(grant)
        }
        if (plainFolder) {
            // Plain folders are handed over by path: file managers like MT Manager and ZArchiver hold their own
            // storage permission and can open it. targetSdk 28 only objects through StrictMode's file-URI check,
            // which is switched off for this one launch.
            runCatching { android.os.StrictMode.setVmPolicy(android.os.StrictMode.VmPolicy.Builder().build()) }
            val fileUri = target.uri
            val preferred = listOf("bin.mt.plus", "ru.zdevs.zarchiver").flatMap { pkg ->
                listOf("resource/folder", "*/*").map { mime ->
                    Intent(Intent.ACTION_VIEW).setDataAndType(fileUri, mime).setPackage(pkg)
                }.filter { context.packageManager.queryIntentActivities(it, 0).isNotEmpty() }.take(1)
            }
            val documentsUi = listOf("com.android.documentsui", "com.google.android.documentsui")
                .firstOrNull { pkg -> context.packageManager.queryIntentActivities(Intent(intent).setPackage(pkg), 0).isNotEmpty() }
            val systemIntent = if (documentsUi != null) Intent(intent).setPackage(documentsUi) else null
            when {
                preferred.isNotEmpty() && systemIntent != null -> context.startActivity(
                    Intent.createChooser(systemIntent, tr(R.string.server_file_tools_042)).apply {
                        putExtra(Intent.EXTRA_INITIAL_INTENTS, preferred.toTypedArray())
                    }
                )
                preferred.isNotEmpty() -> context.startActivity(preferred.first())
                systemIntent != null -> context.startActivity(systemIntent)
                else -> context.startActivity(intent)
            }
            return
        }

        // Some file managers omit Android's directory MIME filter but support generic VIEW.
        // Add only MT Manager and ZArchiver when their installed activities can resolve it.
        val genericIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(viewUri, "*/*")
            addFlags(grant)
        }
        val preferredPackages = setOf("bin.mt.plus", "ru.zdevs.zarchiver")
        val preferredHandlers = runCatching {
            context.packageManager.queryIntentActivities(genericIntent, 0)
                .filter { it.activityInfo.packageName in preferredPackages }
                .map { resolveInfo -> Intent(genericIntent).setPackage(resolveInfo.activityInfo.packageName) }
        }.getOrDefault(emptyList())

        if (preferredHandlers.isNotEmpty()) {
            val chooser = Intent.createChooser(intent, tr(R.string.server_file_tools_042)).apply {
                putExtra(Intent.EXTRA_INITIAL_INTENTS, preferredHandlers.toTypedArray())
            }
            context.startActivity(chooser)
        } else {
            context.startActivity(intent)
        }
    } catch (e: android.content.ActivityNotFoundException) {
        AppSnackbar.show(tr(R.string.server_file_tools_043))
    } catch (e: Exception) {
        AppSnackbar.show(e.message ?: tr(R.string.server_file_tools_044, title))
    }
}

private val configKeyTranslations = mapOf(
    // Vanilla server.properties
    "motd" to tr(R.string.server_file_tools_045),
    "server-port" to tr(R.string.server_file_tools_046),
    "server-ip" to tr(R.string.server_file_tools_047),
    "max-players" to tr(R.string.server_file_tools_048),
    "online-mode" to tr(R.string.server_file_tools_049),
    "white-list" to tr(R.string.server_file_tools_050),
    "whitelist" to tr(R.string.server_file_tools_050),
    "enforce-whitelist" to tr(R.string.server_file_tools_051),
    "difficulty" to tr(R.string.server_file_tools_052),
    "gamemode" to tr(R.string.server_file_tools_053),
    "force-gamemode" to tr(R.string.server_file_tools_054),
    "level-name" to tr(R.string.server_file_tools_055),
    "level-seed" to tr(R.string.server_file_tools_056),
    "level-type" to tr(R.string.server_file_tools_057),
    "generate-structures" to tr(R.string.server_file_tools_058),
    "view-distance" to tr(R.string.server_file_tools_059),
    "simulation-distance" to tr(R.string.server_file_tools_060),
    "spawn-protection" to tr(R.string.server_file_tools_061),
    "pvp" to tr(R.string.server_file_tools_062),
    "allow-flight" to tr(R.string.server_file_tools_063),
    "allow-nether" to tr(R.string.server_file_tools_064),
    "enable-command-block" to tr(R.string.server_file_tools_065),
    "enable-rcon" to tr(R.string.server_file_tools_066),
    "rcon.password" to tr(R.string.server_file_tools_067),
    "rcon.port" to tr(R.string.server_file_tools_068),
    "enable-query" to tr(R.string.server_file_tools_069),
    "query.port" to tr(R.string.server_file_tools_070),
    "spawn-animals" to tr(R.string.server_file_tools_071),
    "spawn-monsters" to tr(R.string.server_file_tools_072),
    "spawn-npcs" to tr(R.string.server_file_tools_073),
    "hardcore" to tr(R.string.server_file_tools_074),
    "resource-pack" to tr(R.string.server_file_tools_075),
    "resource-pack-sha1" to tr(R.string.server_file_tools_076),
    "require-resource-pack" to tr(R.string.server_file_tools_077),
    "player-idle-timeout" to tr(R.string.server_file_tools_078),
    "op-permission-level" to tr(R.string.server_file_tools_079),
    "function-permission-level" to tr(R.string.server_file_tools_080),
    "network-compression-threshold" to tr(R.string.server_file_tools_081),
    "max-world-size" to tr(R.string.server_file_tools_082),
    "max-tick-time" to tr(R.string.server_file_tools_083),
    "enable-status" to tr(R.string.server_file_tools_084),
    "hide-online-players" to tr(R.string.server_file_tools_085),
    "prevent-proxy-connections" to tr(R.string.server_file_tools_086),
    "accepts-transfers" to tr(R.string.server_file_tools_087),
    "use-native-transport" to tr(R.string.server_file_tools_088),
    "enable-jmx-monitoring" to tr(R.string.server_file_tools_089),
    "sync-chunk-writes" to tr(R.string.server_file_tools_090),
    "entity-broadcast-range-percentage" to tr(R.string.server_file_tools_091),
    "rate-limit" to tr(R.string.server_file_tools_092),
    "text-filtering-config" to tr(R.string.server_file_tools_093),
    "initial-disabled-packs" to tr(R.string.server_file_tools_094),
    "initial-enabled-packs" to tr(R.string.server_file_tools_095),
    "enforce-secure-profile" to tr(R.string.server_file_tools_096),
    "log-ips" to tr(R.string.server_file_tools_097),
    "pause-when-empty-seconds" to tr(R.string.server_file_tools_098),
    "broadcast-console-to-ops" to tr(R.string.server_file_tools_099),
    "broadcast-rcon-to-ops" to tr(R.string.server_file_tools_100),
    "previews-chat" to tr(R.string.server_file_tools_101),
    // Paper / Spigot / Bukkit / proxy YAML
    "enabled" to tr(R.string.server_file_tools_102),
    "velocity" to tr(R.string.server_file_tools_103),
    "bungeecord" to tr(R.string.server_file_tools_104),
    "secret" to tr(R.string.server_file_tools_105),
    "forwarding" to tr(R.string.server_file_tools_106),
    "compression-threshold" to tr(R.string.server_file_tools_107),
    "max-joins-per-tick" to tr(R.string.server_file_tools_108),
    "per-player-mob-spawns" to tr(R.string.server_file_tools_109),
    "entity-activation-range" to tr(R.string.server_file_tools_110),
    "despawn-ranges" to tr(R.string.server_file_tools_111),
    "spawn-limits" to tr(R.string.server_file_tools_112),
    "merge-radius" to tr(R.string.server_file_tools_113),
    "mob-spawn-range" to tr(R.string.server_file_tools_114),
    "hopper" to tr(R.string.server_file_tools_115),
    "anti-xray" to tr(R.string.server_file_tools_116),
    "use-alternative-luck-formula" to tr(R.string.server_file_tools_117),
    "fix-climbing-bypassing-cramming-rule" to tr(R.string.server_file_tools_118),
    "log-player-ip-addresses" to tr(R.string.server_file_tools_119),
    "announce-advancements" to tr(R.string.server_file_tools_120),
    "disable-elytra-movement-check" to tr(R.string.server_file_tools_121),
    "max-auto-save-chunks-per-tick" to tr(R.string.server_file_tools_122),
    "chunk-loading" to tr(R.string.server_file_tools_123),
    "chunks-per-tick" to tr(R.string.server_file_tools_124),
    "default" to tr(R.string.server_file_tools_125),
    "world-settings" to tr(R.string.server_file_tools_126),
    "messages" to tr(R.string.server_file_tools_127),
    "settings" to tr(R.string.server_file_tools_128),
    "misc" to tr(R.string.server_file_tools_129),
    "performance" to tr(R.string.server_file_tools_130),
    "security" to tr(R.string.server_file_tools_131),
    "proxies" to tr(R.string.server_file_tools_027),
    "commands" to tr(R.string.server_file_tools_132),
    "config-version" to tr(R.string.server_file_tools_133),
    // ops.json / whitelist.json / user cache
    "uuid" to tr(R.string.server_file_tools_134),
    "name" to tr(R.string.server_file_tools_135),
    "ops" to tr(R.string.server_file_tools_136),
    "op" to tr(R.string.server_file_tools_137),
    "whitelist" to tr(R.string.server_file_tools_138),
    "banned-players" to tr(R.string.server_file_tools_033),
    "banned-ips" to tr(R.string.server_file_tools_034),
    "players" to tr(R.string.server_file_tools_139),
    "operators" to tr(R.string.server_file_tools_140),
    "level" to tr(R.string.server_file_tools_141),
    "bypassesplayerlimit" to tr(R.string.server_file_tools_142),
    "permission-level" to tr(R.string.server_file_tools_143),
    "expireson" to tr(R.string.server_file_tools_144)
)
private fun translatedConfigKey(key: String): String {
    val raw = key.trim().trim('"')
    return configKeyTranslations.entries.firstOrNull { it.key.equals(raw, ignoreCase = true) }?.value ?: raw
}

@Composable
internal fun AdvancedServerSettingsScreen(
    treeUri: Uri?,
    folderName: String,
    instanceId: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var showDifficultySelector by remember { mutableStateOf(false) }
    var difficultyTargetIndex by remember { mutableStateOf(-1) }
    var root by remember(treeUri, folderName) { mutableStateOf(treeUri?.let { serverSettingsPreloadCache[serverSettingsCacheKey(it, folderName)]?.root }) }
    var files by remember(treeUri, folderName) { mutableStateOf(treeUri?.let { serverSettingsPreloadCache[serverSettingsCacheKey(it, folderName)]?.files }.orEmpty()) }
    var isLoadingSettings by remember(treeUri, folderName) { mutableStateOf(files.isEmpty()) }
    val settingsListState = rememberLazyListState()
    val settingsEditorListState = rememberLazyListState()
    var selected by remember { mutableStateOf<DocumentFile?>(null) }
    var draft by remember { mutableStateOf("") }
    val lastSelectedSetting = remember { object { var value: DocumentFile? = null } }
    if (selected != null) lastSelectedSetting.value = selected
    var message by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableStateOf(0) }
    var playerNameInput by remember(selected) { mutableStateOf("") }
    var addingPlayer by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val locked = isServerInstanceLocked(instanceId)
    LaunchedEffect(message) {
        message?.let { AppSnackbar.show(it); message = null }
    }

    // Return from the configuration editor to the settings list first.
    BackHandler(enabled = selected != null) {
        selected = null
    }

    LaunchedEffect(treeUri, folderName) {
        if (root == null && treeUri != null) {
            try { root = withContext(Dispatchers.IO) { locateInstanceFolder(context, treeUri, folderName) } }
            catch (e: Exception) { message = e.message ?: tr(R.string.server_file_tools_145) }
        } else if (treeUri == null) message = tr(R.string.mod_screens_006)
    }
    LaunchedEffect(root, refresh) {
        val base = root
        if (base != null) {
            isLoadingSettings = files.isEmpty()
            try {
                val discovered = withContext(Dispatchers.IO) { scanServerSettingsFiles(base) }
                files = discovered
                treeUri?.let { serverSettingsPreloadCache[serverSettingsCacheKey(it, folderName)] = CachedServerSettings(base, discovered) }
            } catch (e: Exception) { message = e.message ?: tr(R.string.server_file_tools_146) }
            finally { isLoadingSettings = false }
        }
    }

    Column(Modifier.fillMaxSize().pointerInput(selected?.uri) {
        detectTapGestures {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
    }, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(if (selected == null) tr(R.string.server_file_tools_147) else selected?.name?.let { configFileTitle(it) } ?: tr(R.string.server_file_tools_148), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            BackIconButton(onClick = { if (selected != null) selected = null else onBack() })
        }
        Text(tr(R.string.server_file_tools_149), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (locked) Text(tr(R.string.server_file_tools_150), color = MaterialTheme.colorScheme.error)
        AnimatedContent(
            targetState = selected?.uri?.toString() ?: "settings-list",
            modifier = Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = {
                fadeIn(tween(140)) togetherWith fadeOut(tween(90))
            },
            label = "nested-page-transition"
        ) { page ->
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (page == "settings-list") {
            if (isLoadingSettings && files.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator()
                        Text(tr(R.string.server_file_tools_151), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else if (files.isEmpty()) {
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(tr(R.string.server_file_tools_152), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(tr(R.string.server_file_tools_153), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            LazyColumn(state = settingsListState, modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(files, key = { it.uri.toString() }) { file ->
                    val fileName = remember(file.uri) { file.name.orEmpty() }
                    Card(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable {
                        try {
                            draft = readDocumentText(context, file)
                            selected = file
                            message = null
                        } catch (e: Exception) { message = e.message ?: tr(R.string.server_file_tools_154) }
                    }) {
                        Column(Modifier.fillMaxWidth().padding(14.dp)) {
                            Text(configFileTitle(fileName), fontWeight = FontWeight.SemiBold)
                            Text(configFileDescription(fileName), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (configFileTitle(fileName) != fileName) Text(tr(R.string.server_file_tools_155, fileName), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                        }
                    }
                }
            }
            OutlinedButton(onClick = { refresh++ }, modifier = Modifier.fillMaxWidth()) { Text(tr(R.string.server_file_tools_156)) }
        } else {
            // The outgoing page of the transition must keep showing its own file, not the already-cleared selection.
            val sel = selected ?: lastSelectedSetting.value
            val selectedName = sel?.name?.lowercase().orEmpty()
            val isPlayerList = selectedName in setOf("ops.json", "whitelist.json", "banned-players.json", "banned-ips.json")
            if (isPlayerList) {
                val isIpList = selectedName == "banned-ips.json"
                val validListJson = remember(draft) {
                    draft.isBlank() || runCatching { JSONArray(draft); true }.getOrDefault(false)
                }
                val entries = remember(draft) {
                    runCatching {
                        val array = JSONArray(draft.ifBlank { "[]" })
                        (0 until array.length()).mapNotNull { array.optJSONObject(it) }
                    }.getOrDefault(emptyList())
                }
                Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(if (isIpList) tr(R.string.server_file_tools_157) else tr(R.string.server_file_tools_158), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = playerNameInput,
                            onValueChange = { playerNameInput = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            label = { Text(if (isIpList) tr(R.string.server_file_tools_159) else tr(R.string.server_file_tools_135)) },
                            placeholder = { Text(if (isIpList) tr(R.string.server_file_tools_160) else tr(R.string.server_file_tools_161)) },
                            enabled = !locked && !addingPlayer
                        )
                        Button(
                            enabled = !locked && !addingPlayer && validListJson && playerNameInput.isNotBlank(),
                            onClick = {
                                val value = playerNameInput.trim()
                                if (!isIpList && !value.matches(Regex("[A-Za-z0-9_]{1,16}"))) {
                                    message = tr(R.string.server_file_tools_162)
                                } else {
                                    if (entries.any { (if (isIpList) it.optString("ip") else it.optString("name")).equals(value, ignoreCase = true) }) {
                                        message = tr(R.string.server_file_tools_163)
                                    } else {
                                    addingPlayer = true
                                    scope.launch {
                                        try {
                                            val uuid = if (isIpList) "" else withContext(Dispatchers.IO) { resolveMinecraftPlayerUuid(context, root ?: throw IOException(tr(R.string.server_file_tools_164)), value) }
                                            val item = JSONObject()
                                            if (isIpList) {
                                                item.put("ip", value)
                                                item.put("created", java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", java.util.Locale.US).format(java.util.Date()))
                                                item.put("source", "MC Server One")
                                                item.put("expires", "forever")
                                                item.put("reason", "Banned via MC Server One")
                                            } else {
                                                item.put("uuid", uuid)
                                                item.put("name", value)
                                                if (selectedName == "ops.json") {
                                                    item.put("level", 4)
                                                    item.put("bypassesPlayerLimit", false)
                                                } else if (selectedName == "banned-players.json") {
                                                    item.put("created", java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", java.util.Locale.US).format(java.util.Date()))
                                                    item.put("source", "MC Server One")
                                                    item.put("expires", "forever")
                                                    item.put("reason", "Banned via MC Server One")
                                                }
                                            }
                                            val updated = JSONArray()
                                            entries.forEach { updated.put(it) }
                                            updated.put(item)
                                            val updatedText = updated.toString(2)
                                            writeDocumentText(context, sel!!, updatedText)
                                            draft = updatedText
                                            playerNameInput = ""
                                            message = tr(R.string.server_file_tools_165)
                                        } catch (e: Exception) {
                                            message = e.message ?: tr(R.string.server_file_tools_166)
                                        } finally { addingPlayer = false }
                                    }
                                    }
                                }
                            }
                        ) { Text(if (addingPlayer) tr(R.string.server_file_tools_167) else tr(R.string.server_file_tools_168)) }
                    }
                    Text(
                        if (!validListJson) tr(R.string.server_file_tools_169)
                        else tr(R.string.server_file_tools_170, entries.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (validListJson) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
                    )
                    LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(entries.indices.toList(), key = { index -> "${index}-${entries[index].optString("uuid")}-${entries[index].optString("ip")}" }) { index ->
                            val item = entries[index]
                            val displayName = item.optString("name").ifBlank { item.optString("ip", tr(R.string.server_file_tools_171)) }
                            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(displayName, fontWeight = FontWeight.SemiBold)
                                        val detail = if (isIpList) item.optString("source") else item.optString("uuid")
                                        if (detail.isNotBlank()) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (selectedName == "ops.json") Text(tr(R.string.server_file_tools_172, item.optInt("level", 4)), style = MaterialTheme.typography.bodySmall)
                                    }
                                    TextButton(enabled = !locked && validListJson, onClick = {
                                        val updated = JSONArray()
                                        entries.forEachIndexed { i, entry -> if (i != index) updated.put(entry) }
                                        val updatedText = updated.toString(2)
                                        try {
                                            if (isServerInstanceLocked(instanceId)) throw IOException(tr(R.string.server_file_tools_173))
                                            writeDocumentText(context, sel!!, updatedText)
                                            draft = updatedText
                                            message = tr(R.string.server_file_tools_174)
                                        } catch (e: Exception) {
                                            message = e.message ?: tr(R.string.server_file_tools_175)
                                        }
                                    }) { Text(tr(R.string.server_file_tools_176), color = MaterialTheme.colorScheme.error) }
                                }
                            }
                        }
                    }
                }
            } else if (sel?.name?.substringAfterLast('.', "")?.lowercase()?.let { it in setOf("properties", "yml", "yaml", "conf", "cfg", "txt") } == true) {
                val lines = draft.split("\n")
                LazyColumn(state = settingsEditorListState, modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val displayOrder = if (selectedName == "server.properties") serverPropertiesDisplayOrder(lines) else lines.indices.toList()
                    items(displayOrder, key = { it }) { index ->
                        val line = lines[index]
                        val trimmed = line.trim()
                        val separator = listOf(line.indexOf('='), line.indexOf(':')).filter { it >= 0 }.minOrNull() ?: -1
                        val rawValue = if (separator >= 0) line.substring(separator + 1).trim() else ""
                        val valueWithComment = rawValue.removeSuffix(",").trim()
                        val commentIndex = valueWithComment.indexOf(" #")
                        val inlineComment = if (commentIndex >= 0) valueWithComment.substring(commentIndex) else ""
                        val value = if (commentIndex >= 0) valueWithComment.substring(0, commentIndex).trim() else valueWithComment
                        val quote = value.firstOrNull()?.takeIf { (it == '"' || it == '\'') && value.length >= 2 && value.last() == it }
                        val displayValue = if (quote != null) value.substring(1, value.length - 1) else value
                        if (trimmed.startsWith("#") || trimmed.isBlank() || separator < 0) {
                            Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            val key = line.substring(0, separator).trim().trim('"')
                            val label = translatedConfigKey(key)
                            if (value.equals("true", true) || value.equals("false", true)) {
                                var checked by remember(draft, index) { mutableStateOf(value.equals("true", true)) }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(Modifier.weight(1f)) {
                                        Text(label, fontWeight = FontWeight.Medium)
                                        if (label != key) Text(key, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Switch(checked = checked, enabled = !locked, onCheckedChange = { next ->
                                        checked = next
                                        val updated = lines.toMutableList()
                                        val comma = if (rawValue.endsWith(",")) "," else ""
                                        updated[index] = line.substring(0, separator + 1) + " " + next.toString() + inlineComment + comma
                                        draft = updated.joinToString("\n")
                                    })
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(label, fontWeight = FontWeight.Medium)
                                    if (label != key) Text(key, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (key.equals("difficulty", ignoreCase = true)) {
                                        val choices = listOf("peaceful" to tr(R.string.server_file_tools_177), "easy" to tr(R.string.server_file_tools_178), "normal" to tr(R.string.server_file_tools_179), "hard" to tr(R.string.server_file_tools_180))
                                        OutlinedButton(
                                            enabled = !locked,
                                            onClick = { difficultyTargetIndex = index; showDifficultySelector = true },
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(14.dp)
                                        ) {
                                            Text(choices.firstOrNull { it.first.equals(displayValue, true) }?.second ?: displayValue)
                                        }
                                    } else {
                                        OutlinedTextField(
                                            value = displayValue,
                                            onValueChange = { next ->
                                                val updated = lines.toMutableList()
                                                val serialized = if (quote != null) "$quote$next$quote" else next
                                                val comma = if (rawValue.endsWith(",")) "," else ""
                                                updated[index] = line.substring(0, separator + 1) + " " + serialized + inlineComment + comma
                                                draft = updated.joinToString("\n")
                                            },
                                            enabled = !locked,
                                            modifier = Modifier.fillMaxWidth(),
                                            label = { Text(tr(R.string.server_file_tools_181)) },
                                            singleLine = true,
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                OutlinedTextField(
                    value = draft, onValueChange = { draft = it },
                    enabled = !locked, modifier = Modifier.weight(1f).fillMaxWidth(),
                    label = { Text(tr(R.string.server_file_tools_182)) }, minLines = 10, shape = RoundedCornerShape(16.dp)
                )
            }
            if (!isPlayerList) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = !locked, onClick = {
                        try {
                            if (isServerInstanceLocked(instanceId)) throw IOException(tr(R.string.server_file_tools_173))
                            writeDocumentText(context, sel!!, draft)
                            message = tr(R.string.server_file_tools_183, sel?.name)
                        } catch (e: Exception) { message = e.message ?: tr(R.string.server_file_tools_184) }
                    }) { Text(tr(R.string.server_file_tools_185)) }
                    OutlinedButton(onClick = {
                        try { draft = readDocumentText(context, sel!!); message = tr(R.string.server_file_tools_186) }
                        catch (e: Exception) { message = e.message }
                    }) { Text(tr(R.string.server_file_tools_187)) }
                }
            }
            }
        }
        }
    }

    run {
        val choices = listOf("peaceful" to tr(R.string.server_file_tools_177), "easy" to tr(R.string.server_file_tools_178), "normal" to tr(R.string.server_file_tools_179), "hard" to tr(R.string.server_file_tools_180))
        val currentDifficulty = draft.lineSequence()
            .firstOrNull { it.substringBefore('=').trim().equals("difficulty", true) }
            ?.substringAfter('=')?.trim()?.substringBefore(" #")?.trim().orEmpty()
        BottomSelectionSheet(
            visible = showDifficultySelector,
            title = tr(R.string.server_file_tools_188),
            subtitle = tr(R.string.server_file_tools_189),
            onDismiss = { showDifficultySelector = false }
        ) {
            items(choices, key = { it.first }) { (value, label) ->
                androidx.compose.material3.Surface(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable {
                        val updated = draft.split("\n").toMutableList()
                        val targetIndex = difficultyTargetIndex
                        val targetLine = updated.getOrNull(targetIndex)
                        if (targetLine != null) {
                            val separator = targetLine.indexOf('=')
                            if (separator >= 0) {
                                val raw = targetLine.substring(separator + 1).trim()
                                val commentAt = raw.indexOf(" #")
                                val comment = if (commentAt >= 0) raw.substring(commentAt) else ""
                                updated[targetIndex] = targetLine.substring(0, separator + 1) + " " + value + comment
                                draft = updated.joinToString("\n")
                            }
                        }
                        showDifficultySelector = false
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = if (value.equals(currentDifficulty, true)) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(label, fontWeight = FontWeight.Medium)
                        Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

}



internal fun readProperty(text: String, key: String): String? =
    Regex("(?m)^[ \\t]*" + Regex.escape(key) + "[ \\t]*=[ \\t]*(.*?)[ \\t]*\\r?$").find(text)?.groupValues?.get(1)

internal fun setProperty(text: String, key: String, value: String): String {
    val pattern = Regex("(?m)^[ \\t]*" + Regex.escape(key) + "[ \\t]*=.*$")
    return if (pattern.containsMatchIn(text)) pattern.replace(text) { "$key=$value" }
    else text.trimEnd('\n') + "\n$key=$value\n"
}
