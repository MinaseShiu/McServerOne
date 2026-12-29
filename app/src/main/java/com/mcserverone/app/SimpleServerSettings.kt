package com.mcserverone.app

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/** Beginner-friendly server settings. The raw file editor stays reachable through the "高级" entry. */
@Composable
internal fun ServerSettingsScreen(
    treeUri: Uri?,
    folderName: String,
    instanceId: String,
    onBack: () -> Unit
) {
    var page by remember { mutableStateOf("main") }
    // Unsaved edits live here so they survive a round trip to a sub page.
    val edits = remember { mutableStateMapOf<String, String>() }
    BackHandler(enabled = page != "main") { page = "main" }
    when (page) {
        "advanced" -> AdvancedServerSettingsScreen(treeUri, folderName, instanceId, onBack = { page = "main" })
        "whitelist", "ops", "bans" -> PlayerListPage(treeUri, folderName, instanceId, page, onBack = { page = "main" })
        else -> CommonSettingsPage(treeUri, folderName, instanceId, edits, onOpen = { page = it }, onBack = onBack)
    }
}

private val DEFAULTS = mapOf(
    "motd" to "A Minecraft Server",
    "max-players" to "20",
    "level-name" to "world",
    "server-port" to "25565",
    "difficulty" to "easy",
    "gamemode" to "survival",
    "pvp" to "true",
    "allow-flight" to "false",
    "white-list" to "false",
    "online-mode" to "true",
    "level-seed" to "",
    "view-distance" to "10"
)

private data class CommonData(
    val props: DocumentFile?,
    val spigot: DocumentFile?,
    val values: Map<String, String>,
    val counts: Map<String, Int>,
    val hasWorld: Boolean,
    val worldSeed: String? = null
)

private val commonCache = java.util.concurrent.ConcurrentHashMap<String, CommonData>()

private fun loadCommonData(context: android.content.Context, treeUri: Uri, folderName: String): CommonData {
    val root = locateInstanceFolder(context, treeUri, folderName)
    val props = root.findFile("server.properties")
    val text = props?.let { readDocumentText(context, it) }
    val values = text?.let { parseValues(it) } ?: emptyMap()
    val levelName = (text?.let { readProperty(it, "level-name") } ?: "world").ifBlank { "world" }
    val data = CommonData(
        props = props,
        spigot = root.findFile("spigot.yml"),
        values = values,
        counts = mapOf(
            "whitelist" to countEntries(context, root, "whitelist"),
            "ops" to countEntries(context, root, "ops"),
            "bans" to countEntries(context, root, "bans")
        ),
        hasWorld = root.findFile(levelName)?.let { it.isDirectory && it.findFile("level.dat") != null } == true,
        worldSeed = runCatching {
            readWorldSeed(resolveServerDirectory(context, treeUri, folderName), levelName)
        }.getOrNull()
    )
    commonCache["$treeUri|$folderName"] = data
    return data
}

/** Warm the cache so the settings page opens fully populated. */
internal suspend fun preloadCommonSettings(context: android.content.Context, treeUri: Uri, folderName: String) {
    withContext(Dispatchers.IO) { loadCommonData(context, treeUri, folderName) }
}

private fun listFileName(kind: String) = when (kind) {
    "whitelist" -> "whitelist.json"
    "ops" -> "ops.json"
    else -> "banned-players.json"
}

private fun parseValues(text: String): Map<String, String> =
    (DEFAULTS.keys + "max-tick-time").mapNotNull { k -> readProperty(text, k)?.let { k to it } }.toMap()

private fun countEntries(context: android.content.Context, root: DocumentFile, kind: String): Int {
    val f = root.findFile(listFileName(kind)) ?: return 0
    return runCatching { JSONArray(readDocumentText(context, f).ifBlank { "[]" }).length() }.getOrDefault(0)
}

@Composable
private fun CommonSettingsPage(
    treeUri: Uri?,
    folderName: String,
    instanceId: String,
    edits: MutableMap<String, String>,
    onOpen: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var data by remember(treeUri, folderName) { mutableStateOf(treeUri?.let { commonCache["$it|$folderName"] }) }
    var loading by remember { mutableStateOf(data == null) }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }
    var saving by remember { mutableStateOf(false) }
    val locked = isServerInstanceLocked(instanceId)

    LaunchedEffect(treeUri, folderName, reload) {
        if (treeUri == null) { error = tr(R.string.mod_screens_006); loading = false; return@LaunchedEffect }
        try {
            data = withContext(Dispatchers.IO) { loadCommonData(context, treeUri, folderName) }
            error = null
        } catch (e: Exception) { error = e.message ?: tr(R.string.simple_server_settings_001) }
        finally { loading = false }
    }
    LaunchedEffect(message) {
        message?.let { AppSnackbar.show(it); message = null }
    }

    val d = data
    fun orig(key: String): String = d?.values?.get(key) ?: DEFAULTS[key].orEmpty()
    fun cur(key: String): String = edits[key] ?: orig(key)
    fun set(key: String, v: String) { if (v == orig(key)) edits.remove(key) else edits[key] = v }
    fun bool(key: String) = cur(key).equals("true", true)

    fun validation(): String? {
        val port = cur("server-port").toIntOrNull()
        if (port == null || port !in 1..65535) return tr(R.string.simple_server_settings_002)
        val max = cur("max-players").toIntOrNull()
        if (max == null || max !in 1..10000) return tr(R.string.simple_server_settings_003)
        val vd = cur("view-distance").toIntOrNull()
        if (vd == null || vd !in 2..32) return tr(R.string.simple_server_settings_004)
        if (cur("level-name").isBlank()) return tr(R.string.simple_server_level_name_empty)
        return null
    }

    Column(Modifier.fillMaxSize().clearFocusOnTap(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(tr(R.string.simple_server_settings_005), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            BackIconButton(onClick = onBack)
        }
        if (locked) Text(tr(R.string.simple_server_settings_006), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)

        if (loading && d == null) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else if (error != null && d == null) {
            Text(error.orEmpty(), color = MaterialTheme.colorScheme.error)
        } else if (d != null) {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (d.props == null) {
                    SectionCard(tr(R.string.simple_server_settings_007)) {
                        Text(tr(R.string.simple_server_settings_008), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    SectionCard(tr(R.string.simple_server_settings_009)) {
                        ServerIconRow(treeUri, folderName)
                        OutlinedTextField(
                            value = cur("motd"), onValueChange = { set("motd", it.replace("\n", " ")) },
                            enabled = !locked, singleLine = true, label = { Text(tr(R.string.simple_server_settings_010)) },
                            shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
                        )
                        val max = cur("max-players").toIntOrNull() ?: 20
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(tr(R.string.simple_server_settings_011), fontWeight = FontWeight.SemiBold)
                                Text(tr(R.string.simple_server_settings_012), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            MiniStepButton("−", !locked && max > 1) { set("max-players", (max - 1).coerceAtLeast(1).toString()) }
                            androidx.compose.foundation.text.BasicTextField(
                                value = cur("max-players"),
                                onValueChange = { set("max-players", it.filter { c -> c.isDigit() }.take(5)) },
                                enabled = !locked, singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.width(56.dp).height(32.dp)
                                    .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outline), RoundedCornerShape(10.dp)),
                                decorationBox = { inner -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { inner() } }
                            )
                            MiniStepButton("+", !locked && max < 10000) { set("max-players", (max + 1).coerceAtMost(10000).toString()) }
                        }
                        OutlinedTextField(
                            value = cur("server-port"), onValueChange = { set("server-port", it.filter { c -> c.isDigit() }.take(5)) },
                            enabled = !locked, singleLine = true, label = { Text(tr(R.string.simple_server_settings_013)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
                        )
                    }
                    SectionCard(tr(R.string.simple_server_settings_014)) {
                        Text(tr(R.string.simple_server_settings_015), fontWeight = FontWeight.SemiBold)
                        Segmented(
                            listOf("peaceful" to tr(R.string.server_file_tools_177), "easy" to tr(R.string.server_file_tools_178), "normal" to tr(R.string.server_file_tools_179), "hard" to tr(R.string.server_file_tools_180)),
                            normalizeDifficulty(cur("difficulty")), !locked
                        ) { set("difficulty", it) }
                        Text(tr(R.string.simple_server_settings_016), fontWeight = FontWeight.SemiBold)
                        Segmented(
                            listOf("survival" to tr(R.string.simple_server_settings_017), "creative" to tr(R.string.simple_server_settings_018), "adventure" to tr(R.string.simple_server_settings_019)),
                            normalizeGamemode(cur("gamemode")), !locked
                        ) { set("gamemode", it) }
                        ToggleRow(tr(R.string.simple_server_settings_020), null, bool("pvp"), !locked) { set("pvp", it.toString()) }
                        ToggleRow(tr(R.string.simple_server_settings_021), tr(R.string.simple_server_settings_022), bool("allow-flight"), !locked) { set("allow-flight", it.toString()) }
                    }
                    SectionCard(tr(R.string.simple_server_settings_023)) {
                        ToggleRow(tr(R.string.server_file_tools_050), tr(R.string.simple_server_settings_024), bool("white-list"), !locked) { set("white-list", it.toString()) }
                        ToggleRow(
                            tr(R.string.simple_server_settings_025), tr(R.string.simple_server_settings_026),
                            bool("online-mode"), !locked
                        ) { set("online-mode", it.toString()) }
                        EntryRow(tr(R.string.server_file_tools_013), tr(R.string.simple_server_settings_027, d.counts["whitelist"] ?: 0)) { onOpen("whitelist") }
                        EntryRow(tr(R.string.simple_server_settings_028), tr(R.string.simple_server_settings_027, d.counts["ops"] ?: 0)) { onOpen("ops") }
                        EntryRow(tr(R.string.simple_server_settings_029), tr(R.string.simple_server_settings_027, d.counts["bans"] ?: 0)) { onOpen("bans") }
                    }
                    SectionCard(tr(R.string.simple_server_settings_030)) {
                        OutlinedTextField(
                            value = cur("level-name"),
                            onValueChange = { set("level-name", it.filter { c -> c !in "/\\:*?\"<>|" && c != '\n' && c != '\r' }.take(64)) },
                            enabled = !locked, singleLine = true, label = { Text(tr(R.string.simple_server_level_name)) },
                            supportingText = { Text(tr(R.string.simple_server_level_name_hint)) },
                            shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = if (d.hasWorld) (d.worldSeed ?: tr(R.string.simple_server_settings_031)) else cur("level-seed"), onValueChange = { set("level-seed", it.replace("\n", "")) },
                            enabled = !locked && !d.hasWorld, singleLine = true, label = { Text(tr(R.string.simple_server_settings_032)) },
                            supportingText = { Text(if (d.hasWorld) tr(R.string.simple_server_settings_033) else tr(R.string.simple_server_settings_034)) },
                            shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
                        )
                        val vd = (cur("view-distance").toIntOrNull() ?: 10).coerceIn(2, 32)
                        Row(Modifier.fillMaxWidth()) {
                            Text(tr(R.string.simple_server_settings_035), Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                            Text(tr(R.string.simple_server_settings_036, vd), fontWeight = FontWeight.Bold)
                        }
                        Slider(value = vd.toFloat(), onValueChange = { set("view-distance", it.toInt().toString()) }, valueRange = 2f..32f, steps = 29, enabled = !locked)
                        Text(tr(R.string.simple_server_settings_037), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    SectionCard(tr(R.string.simple_server_settings_038)) {
                        val watchdogPrefs = remember { context.getSharedPreferences("download_settings", android.content.Context.MODE_PRIVATE) }
                        var watchdogChosen by remember(instanceId) { mutableStateOf(watchdogPrefs.getBoolean("watchdog_user_set_$instanceId", false)) }
                        // 默认视为“已禁用看门狗”（启动时自动应用）；用户手动切换过之后以实际配置为准。
                        val off = if (watchdogChosen) d.values["max-tick-time"] == "-1" else true
                        ToggleRow(
                            tr(R.string.simple_server_settings_039),
                            tr(R.string.simple_server_settings_040),
                            off, !locked
                        ) { enable ->
                            watchdogPrefs.edit().putBoolean("watchdog_user_set_$instanceId", true).apply()
                            watchdogChosen = true
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) {
                                        val p = d.props ?: return@withContext
                                        writeDocumentText(context, p, setProperty(readDocumentText(context, p), "max-tick-time", if (enable) "-1" else "60000"))
                                        val sp = d.spigot
                                        if (sp != null) {
                                            val yml = readDocumentText(context, sp)
                                            val updated = Regex("(?m)^(\\s*)timeout-time:\\s*\\S+").replace(yml) { "${it.groupValues[1]}timeout-time: ${if (enable) 86400 else 60}" }
                                            if (updated != yml) writeDocumentText(context, sp, updated)
                                        }
                                    }
                                    data = d.copy(values = d.values + ("max-tick-time" to if (enable) "-1" else "60000")).also { if (treeUri != null) commonCache["$treeUri|$folderName"] = it }
                                    message = if (enable) tr(R.string.simple_server_settings_041) else tr(R.string.simple_server_settings_042)
                                } catch (e: Exception) { message = e.message ?: tr(R.string.simple_server_settings_043) }
                            }
                        }
                    }
                }
                Card(
                    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { onOpen("advanced") },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(tr(R.string.server_file_tools_147), fontWeight = FontWeight.SemiBold)
                        Text(tr(R.string.simple_server_settings_044), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (edits.isNotEmpty()) {
                val problem = validation()
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(problem ?: tr(R.string.simple_server_settings_045, edits.size), style = MaterialTheme.typography.bodySmall,
                            color = if (problem != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSecondaryContainer)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(onClick = { edits.clear() }, modifier = Modifier.weight(1f)) { Text(tr(R.string.simple_server_settings_046)) }
                            Button(
                                enabled = !locked && !saving && problem == null,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    val props = d?.props ?: return@Button
                                    val snapshot = edits.toMap()
                                    saving = true
                                    scope.launch {
                                        try {
                                            withContext(Dispatchers.IO) {
                                                if (isServerInstanceLocked(instanceId)) throw IOException(tr(R.string.server_file_tools_173))
                                                var text = readDocumentText(context, props)
                                                snapshot.forEach { (k, v) -> text = setProperty(text, k, v) }
                                                writeDocumentText(context, props, text)
                                            }
                                            data = d.copy(values = d.values + snapshot).also { if (treeUri != null) commonCache["$treeUri|$folderName"] = it }
                                            snapshot.forEach { (k, v) -> if (edits[k] == v) edits.remove(k) }
                                            message = tr(R.string.simple_server_settings_047)
                                        } catch (e: Exception) { message = e.message ?: tr(R.string.server_file_tools_184) }
                                        finally { saving = false }
                                    }
                                }
                            ) { Text(if (saving) tr(R.string.simple_server_settings_048) else tr(R.string.server_file_tools_185)) }
                        }
                    }
                }
            }
        }
    }
}

private fun normalizeDifficulty(v: String): String = when (v.trim().lowercase()) {
    "0", "peaceful" -> "peaceful"
    "1", "easy" -> "easy"
    "2", "normal" -> "normal"
    "3", "hard" -> "hard"
    else -> "easy"
}

private fun normalizeGamemode(v: String) = when (v.trim().lowercase()) {
    "1", "creative" -> "creative"; "2", "adventure" -> "adventure"; "3", "spectator" -> "spectator"; else -> "survival"
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun ToggleRow(title: String, desc: String?, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            if (desc != null) Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, enabled = enabled, onCheckedChange = onChange)
    }
}

@Composable
private fun EntryRow(title: String, trailing: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
        Text(trailing, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        Text("  ›", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MiniStepButton(label: String, enabled: Boolean, onStep: () -> Unit) {
    val latest by androidx.compose.runtime.rememberUpdatedState(onStep)
    val scope = rememberCoroutineScope()
    Box(
        Modifier.size(32.dp).clip(RoundedCornerShape(10.dp))
            .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), RoundedCornerShape(10.dp))
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(onPress = {
                    latest()
                    // Hold: after a short delay repeat, speeding up the longer it is held.
                    val job = scope.launch {
                        delay(400)
                        var interval = 120L
                        while (true) {
                            latest()
                            delay(interval)
                            if (interval > 35L) interval -= 8L
                        }
                    }
                    try { tryAwaitRelease() } finally { job.cancel() }
                })
            },
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f), fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Segmented(options: List<Pair<String, String>>, selected: String, enabled: Boolean, onSelect: (String) -> Unit) {
    val index = options.indexOfFirst { it.first == selected }
    BoxWithConstraints(Modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.45f).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
        val segment = maxWidth / options.size
        val offsetX by animateDpAsState(segment * index.coerceAtLeast(0), tween(220), label = "seg-offset")
        if (index >= 0) {
            Box(Modifier.offset(x = offsetX).width(segment).height(40.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primary))
        }
        Row(Modifier.fillMaxWidth()) {
            options.forEach { (key, label) ->
                val on = key == selected
                val textColor by animateColorAsState(if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface, tween(220), label = "seg-text")
                Box(
                    Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(12.dp)).clickable(enabled = enabled) { onSelect(key) },
                    contentAlignment = Alignment.Center
                ) { Text(label, color = textColor, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal) }
            }
        }
    }
}

@Composable
private fun Modifier.clearFocusOnTap(): Modifier {
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    return this.pointerInput(Unit) {
        detectTapGestures { focusManager.clearFocus(force = true); keyboard?.hide() }
    }
}

private data class PlayerEntry(val name: String, val uuid: String)

@Composable
private fun PlayerListPage(treeUri: Uri?, folderName: String, instanceId: String, kind: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val title = when (kind) { "whitelist" -> tr(R.string.server_file_tools_013); "ops" -> tr(R.string.simple_server_settings_028); else -> tr(R.string.simple_server_settings_029) }
    var root by remember { mutableStateOf<DocumentFile?>(null) }
    var entries by remember { mutableStateOf<List<PlayerEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf<String?>(null) }
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var whitelistOn by remember { mutableStateOf(false) }
    var reload by remember { mutableStateOf(0) }
    var pendingRemove by remember { mutableStateOf<PlayerEntry?>(null) }
    var fileBroken by remember { mutableStateOf(false) }
    val online = ServerRuntimeState.isOnline && ServerRuntimeState.activeInstanceId == instanceId
    val locked = isServerInstanceLocked(instanceId)
    val canEdit = !busy && (online || !locked)
    val onlineNames = ServerRuntimeState.players

    fun send(cmd: String) {
        context.startService(Intent(context, ServerRuntimeService::class.java)
            .setAction(ServerRuntimeService.ACTION_INPUT)
            .putExtra(ServerRuntimeService.EXTRA_COMMAND, cmd))
    }

    LaunchedEffect(treeUri, folderName, reload) {
        if (treeUri == null) { message = tr(R.string.mod_screens_006); loading = false; return@LaunchedEffect }
        try {
            withContext(Dispatchers.IO) {
                val r = locateInstanceFolder(context, treeUri, folderName)
                root = r
                val f = r.findFile(listFileName(kind))
                val text = f?.let { readDocumentText(context, it) }.orEmpty().ifBlank { "[]" }
                val arr = runCatching { JSONArray(text) }.getOrNull()
                fileBroken = arr == null
                entries = arr?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { PlayerEntry(it.optString("name"), it.optString("uuid")) } }.orEmpty()
                whitelistOn = r.findFile("server.properties")?.let { readProperty(readDocumentText(context, it), "white-list") }?.equals("true", true) == true
            }
        } catch (e: Exception) { message = e.message ?: tr(R.string.server_file_tools_154) }
        finally { loading = false }
    }
    LaunchedEffect(message) {
        message?.let { AppSnackbar.show(it); message = null }
    }

    suspend fun writeList(list: List<JSONObject>) {
        withContext(Dispatchers.IO) {
            val r = root ?: throw IOException(tr(R.string.server_file_tools_164))
            val f = r.findFile(listFileName(kind)) ?: AppStorage.createFileIn(r, "application/octet-stream", listFileName(kind)) ?: throw IOException(tr(R.string.simple_server_settings_049))
            val arr = JSONArray(); list.forEach { arr.put(it) }
            writeDocumentText(context, f, arr.toString(2))
        }
    }
    suspend fun readRaw(): List<JSONObject> = withContext(Dispatchers.IO) {
        val f = root?.findFile(listFileName(kind))
        val arr = JSONArray(f?.let { readDocumentText(context, it) }.orEmpty().ifBlank { "[]" })
        (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
    }

    fun add(name: String) {
        if (!Regex("[A-Za-z0-9_]{1,16}").matches(name)) { message = tr(R.string.simple_server_settings_050); return }
        if (entries.any { it.name.equals(name, true) }) { message = tr(R.string.simple_server_settings_051); return }
        busy = true
        scope.launch {
            try {
                if (online) {
                    send(when (kind) { "whitelist" -> "whitelist add $name"; "ops" -> "op $name"; else -> "ban $name" })
                    delay(900); reload++
                } else {
                    val uuid = withContext(Dispatchers.IO) { resolveMinecraftPlayerUuid(context, root ?: throw IOException(tr(R.string.server_file_tools_164)), name) }
                    val item = JSONObject().put("uuid", uuid).put("name", name)
                    if (kind == "ops") { item.put("level", 4); item.put("bypassesPlayerLimit", false) }
                    if (kind == "bans") {
                        item.put("created", java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", java.util.Locale.US).format(java.util.Date()))
                        item.put("source", "MC Server One"); item.put("expires", "forever"); item.put("reason", "Banned via MC Server One")
                    }
                    writeList(readRaw() + item)
                    reload++
                }
                input = ""; message = tr(R.string.simple_server_settings_052, name)
            } catch (e: Exception) { message = e.message ?: tr(R.string.server_file_tools_166) }
            finally { busy = false }
        }
    }

    fun remove(p: PlayerEntry) {
        busy = true
        scope.launch {
            try {
                if (online) {
                    send(when (kind) { "whitelist" -> "whitelist remove ${p.name}"; "ops" -> "deop ${p.name}"; else -> "pardon ${p.name}" })
                    delay(900); reload++
                } else {
                    writeList(readRaw().filterNot { it.optString("uuid") == p.uuid && it.optString("name") == p.name })
                    reload++
                }
                message = tr(R.string.simple_server_settings_053, p.name)
            } catch (e: Exception) { message = e.message ?: tr(R.string.server_file_tools_175) }
            finally { busy = false }
        }
    }

    pendingRemove?.let { p ->
        AlertDialog(
            onDismissRequest = { pendingRemove = null },
            title = { Text(if (kind == "bans") tr(R.string.simple_server_settings_054) else if (kind == "ops") tr(R.string.simple_server_settings_055) else tr(R.string.simple_server_settings_056)) },
            text = { Text(tr(R.string.simple_server_settings_057, p.name)) },
            confirmButton = { TextButton(onClick = { pendingRemove = null; remove(p) }) { Text(tr(R.string.simple_server_settings_058)) } },
            dismissButton = { TextButton(onClick = { pendingRemove = null }) { Text(tr(R.string.mod_screens_066)) } }
        )
    }

    Column(Modifier.fillMaxSize().clearFocusOnTap(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            BackIconButton(onClick = onBack)
        }
        Text(
            if (online) tr(R.string.simple_server_settings_059) else if (locked) tr(R.string.simple_server_settings_060) else tr(R.string.simple_server_settings_061),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (kind == "whitelist") {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.padding(14.dp)) {
                    ToggleRow(tr(R.string.server_file_tools_050), tr(R.string.simple_server_settings_062), whitelistOn, canEdit) { on ->
                        busy = true
                        scope.launch {
                            try {
                                if (online) send(if (on) "whitelist on" else "whitelist off")
                                else withContext(Dispatchers.IO) {
                                    val p = root?.findFile("server.properties") ?: throw IOException(tr(R.string.simple_server_settings_063))
                                    writeDocumentText(context, p, setProperty(readDocumentText(context, p), "white-list", on.toString()))
                                }
                                whitelistOn = on
                                message = if (on) tr(R.string.simple_server_settings_064) else tr(R.string.simple_server_settings_065)
                            } catch (e: Exception) { message = e.message ?: tr(R.string.simple_server_settings_043) }
                            finally { busy = false }
                        }
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = input, onValueChange = { input = it.trim() }, singleLine = true, enabled = canEdit && !fileBroken,
                label = { Text(tr(R.string.server_file_tools_135)) }, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f)
            )
            Button(enabled = canEdit && !fileBroken && input.isNotBlank(), onClick = { add(input) }) { Text(if (busy) tr(R.string.simple_server_settings_066) else tr(R.string.server_file_tools_168)) }
        }
        if (fileBroken) Text(tr(R.string.simple_server_settings_067), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        if (loading) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else if (entries.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(tr(R.string.simple_server_settings_068), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(entries, key = { it.uuid + it.name }) { p ->
                    Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(p.name.ifBlank { tr(R.string.simple_server_settings_069) }, fontWeight = FontWeight.SemiBold)
                                    if (online) {
                                        val here = onlineNames.any { it.equals(p.name, true) }
                                        Text(if (here) tr(R.string.simple_server_settings_070) else tr(R.string.simple_server_settings_071), style = MaterialTheme.typography.bodySmall,
                                            color = if (here) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Text(p.uuid, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                            TextButton(enabled = canEdit && !fileBroken, onClick = { pendingRemove = p }) {
                                Text(if (kind == "bans") tr(R.string.simple_server_settings_072) else tr(R.string.server_file_tools_176), color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** server-icon.png in the instance folder; Minecraft needs exactly 64x64 PNG, so picked images are scaled to that. */
@Composable
private fun ServerIconRow(treeUri: Uri?, folderName: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var version by remember { mutableStateOf(0) }
    val iconFile = remember(treeUri, folderName) {
        treeUri?.let { runCatching { java.io.File(resolveServerDirectory(context, it, folderName), "server-icon.png") }.getOrNull() }
    }
    var bitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(iconFile, version) {
        bitmap = withContext(kotlinx.coroutines.Dispatchers.IO) {
            iconFile?.takeIf { it.isFile }?.let { runCatching { android.graphics.BitmapFactory.decodeFile(it.absolutePath) }.getOrNull() }
        }
    }
    val picker = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null || iconFile == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val type = context.contentResolver.getType(uri)
                    if (type != "image/png") error(tr(R.string.simple_server_settings_073))
                    val src = context.contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it) } ?: error(tr(R.string.simple_server_settings_074))
                    val scaled = android.graphics.Bitmap.createScaledBitmap(src, 64, 64, true)
                    iconFile.parentFile?.mkdirs()
                    iconFile.outputStream().use { scaled.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                    tr(R.string.simple_server_settings_075)
                }.getOrElse { it.message ?: tr(R.string.simple_server_settings_076) }
            }
            AppSnackbar.show(result)
            version++
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            val bmp = bitmap
            if (bmp != null) androidx.compose.foundation.Image(bmp.asImageBitmap(), contentDescription = tr(R.string.simple_server_settings_077), modifier = Modifier.fillMaxSize())
            else Text(tr(R.string.simple_server_settings_078), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(Modifier.weight(1f)) {
            Text(tr(R.string.simple_server_settings_077), fontWeight = FontWeight.SemiBold)
            Text(tr(R.string.simple_server_settings_079), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // Same layout with or without an icon: one fixed button; with an icon it opens a small menu instead.
        var iconMenu by remember { mutableStateOf(false) }
        Box {
            OutlinedButton(
                onClick = { if (bitmap != null) iconMenu = true else picker.launch(arrayOf("image/png")) },
                enabled = iconFile != null
            ) { Text(if (bitmap != null) tr(R.string.simple_server_settings_080) else tr(R.string.simple_server_settings_081)) }
            androidx.compose.material3.DropdownMenu(expanded = iconMenu, onDismissRequest = { iconMenu = false }) {
                androidx.compose.material3.DropdownMenuItem(text = { Text(tr(R.string.simple_server_settings_082)) }, onClick = { iconMenu = false; picker.launch(arrayOf("image/png")) })
                androidx.compose.material3.DropdownMenuItem(text = { Text(tr(R.string.simple_server_settings_083)) }, onClick = {
                    iconMenu = false
                    iconFile?.delete(); version++; AppSnackbar.show(tr(R.string.simple_server_settings_084))
                })
            }
        }
    }
}
