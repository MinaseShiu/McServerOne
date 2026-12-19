package com.mcserverone.app

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import com.mcserverone.app.ui.BottomSelectionSheet
import com.mcserverone.app.ui.SelectionOptionRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.activity.compose.BackHandler
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

// ---------------------------------------------------------------------------------------------
// CurseForge "Worlds" (Minecraft class 17)
// ---------------------------------------------------------------------------------------------

internal data class WorldProject(
    val id: String,
    val name: String,
    val summary: String,
    val downloads: Long,
    val logo: String?,
    val pageUrl: String?,
    val author: String?
)

internal data class WorldFileVersion(
    val id: String,
    val displayName: String,
    val fileName: String,
    val gameVersions: List<String>,
    val date: String,
    val size: Long,
    val downloadUrl: String?
)

internal class WorldRepository(private val key: String) {
    val available: Boolean get() = key.isNotBlank()

    private fun enc(v: String) = URLEncoder.encode(v, "UTF-8")

    private fun cfGet(path: String): JSONObject {
        if (!available) throw IOException(tr(R.string.mod_repository_022))
        return JSONObject(httpGetText("https://api.curseforge.com/v1$path", mapOf("Accept" to "application/json", "x-api-key" to key), errorPrefix = tr(R.string.mod_repository_021)))
    }

    /** World categories (id to English name) as CurseForge defines them. */
    fun categories(): List<Pair<Int, String>> {
        val data = cfGet("/categories?gameId=432&classId=17").optJSONArray("data") ?: return emptyList()
        return (0 until data.length()).mapNotNull { i ->
            val c = data.getJSONObject(i)
            if (c.optBoolean("isClass")) null else c.optInt("id") to c.optString("name")
        }.filter { it.second.isNotBlank() }
    }

    fun search(query: String, mcVersion: String?, offset: Int, limit: Int = 20, categoryId: Int? = null): List<WorldProject> {
        val path = "/mods/search?gameId=432&classId=17&searchFilter=${enc(query)}&sortField=2&sortOrder=desc" +
            "&index=$offset&pageSize=$limit" + (mcVersion?.let { "&gameVersion=${enc(it)}" } ?: "") +
            (categoryId?.let { "&categoryId=$it" } ?: "")
        val data = cfGet(path).optJSONArray("data") ?: return emptyList()
        return (0 until data.length()).map { i ->
            val m = data.getJSONObject(i)
            WorldProject(
                id = m.get("id").toString(),
                name = m.optString("name"),
                summary = m.optString("summary"),
                downloads = m.optLong("downloadCount"),
                logo = m.optJSONObject("logo")?.optString("thumbnailUrl")?.takeIf { it.isNotEmpty() },
                pageUrl = m.optJSONObject("links")?.optString("websiteUrl")?.takeIf { it.isNotEmpty() },
                author = m.optJSONArray("authors")?.optJSONObject(0)?.optString("name")?.takeIf { it.isNotEmpty() }
            )
        }
    }

    fun files(projectId: String, mcVersion: String?): List<WorldFileVersion> {
        val path = "/mods/${enc(projectId)}/files?pageSize=30" + (mcVersion?.let { "&gameVersion=${enc(it)}" } ?: "")
        val data = cfGet(path).optJSONArray("data") ?: return emptyList()
        return (0 until data.length()).mapNotNull { i ->
            val f = data.getJSONObject(i)
            val name = f.optString("fileName")
            if (!name.endsWith(".zip", ignoreCase = true)) return@mapNotNull null
            val versions = f.optJSONArray("gameVersions")
            WorldFileVersion(
                id = f.get("id").toString(),
                displayName = f.optString("displayName").ifBlank { name },
                fileName = name,
                gameVersions = (0 until (versions?.length() ?: 0)).map { versions!!.optString(it) }.filter { it.firstOrNull()?.isDigit() == true },
                date = f.optString("fileDate").take(10),
                size = f.optLong("fileLength"),
                downloadUrl = if (f.isNull("downloadUrl")) null else f.optString("downloadUrl").takeIf { it.isNotEmpty() }
            )
        }
    }

    private fun resolveUrl(projectId: String, file: WorldFileVersion): String? {
        file.downloadUrl?.let { return it }
        return try {
            cfGet("/mods/${enc(projectId)}/files/${enc(file.id)}/download-url").let { if (it.isNull("data")) null else it.optString("data").takeIf { s -> s.isNotEmpty() } }
        } catch (_: Exception) { null }
    }

    /** Downloads the file into [target]; throws a readable error when the author blocks third-party downloads. */
    fun download(projectId: String, file: WorldFileVersion, target: File, onProgress: (Float) -> Unit, cancelled: () -> Boolean) {
        val url = resolveUrl(projectId, file)
            ?: throw IOException(tr(R.string.world_download_001))
        target.parentFile?.mkdirs()
        val part = File(target.path + ".part")
        val c = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 30000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "MinaseShiu/McServerOne (https://github.com/MinaseShiu/McServerOne)")
        }
        try {
            if (c.responseCode !in 200..299) throw IOException(tr(R.string.mod_repository_031, c.responseCode))
            val total = c.contentLengthLong.takeIf { it > 0 } ?: file.size
            var done = 0L
            c.inputStream.use { input ->
                part.outputStream().use { out ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        if (cancelled()) throw kotlinx.coroutines.CancellationException(tr(R.string.world_download_002))
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                        done += n
                        if (total > 0) onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
            if (target.exists()) target.delete()
            if (!part.renameTo(target)) throw IOException(tr(R.string.world_download_003))
        } catch (e: Exception) {
            part.delete()
            throw e
        } finally {
            c.disconnect()
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Shared import launcher (picker zips and downloaded zips go through the same task)
// ---------------------------------------------------------------------------------------------

internal class ImportSource(val open: () -> InputStream, val size: Long, val name: String, val cleanup: (() -> Unit)? = null)

/** mode: "switch" (import and make it the current world), "replace" (overwrite the current world) or "only". */
internal fun launchImportTask(
    title: String,
    instanceId: String,
    rootProvider: () -> File,
    mode: String,
    prepare: suspend (report: (Float, String) -> Unit) -> ImportSource
): Boolean = runWorldTask(title, instanceId) { report ->
    val src = prepare(report)
    try {
        val r = rootProvider()
        when (mode) {
            "replace" -> {
                val active = readActiveLevelName(r)
                val written = extractWorlds(r, src.open, src.size, src.name, true, report, active) { WorldTaskState.cancelRequested }
                tr(R.string.world_download_004, written.first())
            }
            "switch" -> {
                val written = extractWorlds(r, src.open, src.size, src.name, false, report) { WorldTaskState.cancelRequested }
                setActiveWorld(r, written.first())
                tr(R.string.world_download_005, written.first())
            }
            else -> {
                val written = extractWorlds(r, src.open, src.size, src.name, false, report) { WorldTaskState.cancelRequested }
                tr(R.string.world_download_006) + written.joinToString(tr(R.string.world_download_007))
            }
        }
    } finally {
        src.cleanup?.invoke()
    }
}

@Composable
internal fun WorldTaskCard(instanceId: String) {
    // Quick tasks (like switching worlds) finish in a blink; showing the card for them just makes the page jump.
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(WorldTaskState.running) {
        if (WorldTaskState.running) { kotlinx.coroutines.delay(500); shown = true } else shown = false
    }
    if (WorldTaskState.instanceId != instanceId || !WorldTaskState.running || !shown) return
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (WorldTaskState.running) {
                Text(WorldTaskState.title, fontWeight = FontWeight.SemiBold)
                if (WorldTaskState.progress < 0f) LinearProgressIndicator(Modifier.fillMaxWidth())
                else LinearProgressIndicator(progress = { WorldTaskState.progress }, modifier = Modifier.fillMaxWidth())
                Text(WorldTaskState.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                OutlinedButton(onClick = { WorldTaskState.cancelRequested = true }) { Text(tr(R.string.world_download_008)) }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// UI
// ---------------------------------------------------------------------------------------------

@Composable
internal fun WorldDownloadScreen(
    treeUri: Uri?,
    folderName: String,
    instanceId: String,
    mcVersion: String?,
    opened: WorldProject?,
    onOpenedChange: (WorldProject?) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val repo = remember { WorldRepository(BuildConfig.CURSEFORGE_API_KEY) }
    var query by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf("") }
    var category by remember { mutableStateOf<Int?>(null) }
    var categorySheet by remember { mutableStateOf(false) }
    var categories by remember { mutableStateOf<List<Pair<Int, String>>>(emptyList()) }
    var versionOnly by remember { mutableStateOf(mcVersion != null) }
    var results by remember { mutableStateOf<List<WorldProject>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var endReached by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var files by remember { mutableStateOf<List<WorldFileVersion>?>(null) }
    var filesError by remember { mutableStateOf<String?>(null) }
    var chosenFile by remember { mutableStateOf<WorldFileVersion?>(null) }
    val locked = isServerInstanceLocked(instanceId)
    val busy = WorldTaskState.running
    val listState = rememberLazyListState()
    val filter = if (versionOnly) mcVersion else null

    suspend fun loadMore(reset: Boolean) {
        if (loading) return
        loading = true
        try {
            val offset = if (reset) 0 else results.size
            val page = withContext(Dispatchers.IO) { repo.search(submitted, filter, offset, categoryId = category) }
            results = if (reset) page else results + page.filter { n -> results.none { it.id == n.id } }
            endReached = page.size < 20
            error = null
        } catch (e: Exception) {
            error = e.message ?: tr(R.string.world_download_009)
        } finally { loading = false }
    }

    LaunchedEffect(Unit) {
        if (repo.available && categories.isEmpty()) categories = runCatching { withContext(Dispatchers.IO) { repo.categories() } }.getOrDefault(emptyList())
    }
    LaunchedEffect(submitted, filter, category) {
        if (!repo.available) return@LaunchedEffect
        results = emptyList(); endReached = false
        loadMore(true)
    }
    // Auto-load the next page when the end of the list comes into view.
    val nearEnd by remember { androidx.compose.runtime.derivedStateOf {
        val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
        results.isNotEmpty() && last >= results.size - 3
    } }
    LaunchedEffect(nearEnd, results.size) {
        if (nearEnd && !loading && !endReached && error == null) loadMore(false)
    }
    LaunchedEffect(opened) {
        val p = opened ?: return@LaunchedEffect
        files = null; filesError = null
        try { files = withContext(Dispatchers.IO) { repo.files(p.id, null) } }
        catch (e: Exception) { filesError = e.message ?: tr(R.string.world_download_010) }
    }

    fun startDownload(project: WorldProject, file: WorldFileVersion, mode: String) {
        val uri = treeUri ?: return
        val started = launchImportTask(
            tr(R.string.world_download_011, project.name), instanceId,
            { resolveServerDirectory(appContext, uri, folderName) }, mode
        ) { report ->
            val tmp = File(appContext.cacheDir, "world-download/${System.currentTimeMillis()}.zip")
            report(0f, tr(R.string.world_download_012, file.fileName))
            repo.download(project.id, file, tmp, { p -> report(p, tr(R.string.world_download_013, file.fileName, (p * 100).toInt())) }) { WorldTaskState.cancelRequested }
            ImportSource({ tmp.inputStream() }, tmp.length(), project.name.ifBlank { file.fileName.removeSuffix(".zip") }) { tmp.delete() }
        }
        if (!started) AppSnackbar.show(tr(R.string.world_download_014))
    }

    val chosen = chosenFile
    val project = opened
    if (chosen != null && project != null) {
        AlertDialog(
            onDismissRequest = { chosenFile = null },
            title = { Text(tr(R.string.world_download_015)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(chosen.fileName, style = MaterialTheme.typography.bodySmall)
                    Text(tr(R.string.world_download_016), style = MaterialTheme.typography.bodySmall)
                    Text(tr(R.string.world_download_017), style = MaterialTheme.typography.bodySmall)
                    Text(tr(R.string.world_download_018), style = MaterialTheme.typography.bodySmall)
                    if (mcVersion != null && chosen.gameVersions.isNotEmpty() && mcVersion !in chosen.gameVersions) {
                        Text(tr(R.string.world_version_mismatch, chosen.gameVersions.joinToString(tr(R.string.list_separator)), mcVersion), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = { chosenFile = null; startDownload(project, chosen, "switch") }) { Text(tr(R.string.world_download_019)) }
                    TextButton(onClick = { chosenFile = null; startDownload(project, chosen, "replace") }) { Text(tr(R.string.world_download_020)) }
                    TextButton(onClick = { chosenFile = null; startDownload(project, chosen, "only") }) { Text(tr(R.string.world_download_021)) }
                }
            },
            dismissButton = { TextButton(onClick = { chosenFile = null }) { Text(tr(R.string.world_download_008)) } }
        )
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(if (project == null) tr(R.string.world_download_022) else project.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            TextButton(onClick = { if (project != null) { onOpenedChange(null); files = null } else onBack() }) { Text(tr(R.string.world_download_023)) }
        }
        WorldTaskCard(instanceId)
        if (locked) Text(tr(R.string.world_download_024), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        if (!repo.available) {
            Text(tr(R.string.world_download_025), color = MaterialTheme.colorScheme.error)
        } else if (project == null) {
            val kbW = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
            OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                label = { Text(tr(R.string.world_download_026)) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { submitted = query.trim(); kbW?.hide() }),
                shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
            )
            if (mcVersion != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = versionOnly, onClick = { versionOnly = !versionOnly }, label = { Text(tr(R.string.world_download_027, mcVersion)) })
                }
            }
            if (categories.isNotEmpty()) {
                OutlinedButton(
                    onClick = { categorySheet = true },
                    modifier = Modifier.fillMaxWidth().height(40.dp),
                    shape = MaterialTheme.shapes.medium,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp)
                ) {
                    Text(
                        categories.firstOrNull { it.first == category }?.let { worldCategoryName(it.second) } ?: tr(R.string.world_download_028),
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                    )
                    androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.ArrowDropDown, contentDescription = tr(R.string.world_download_029))
                }
            }
            if (categorySheet) {
                BottomSelectionSheet(
                    title = tr(R.string.world_download_029),
                    subtitle = tr(R.string.world_download_030),
                    onDismiss = { categorySheet = false }
                ) {
                    items(listOf<Pair<Int, String>?>(null) + categories, key = { it?.first ?: -1 }) { option ->
                        SelectionOptionRow(option?.let { worldCategoryName(it.second) } ?: tr(R.string.world_download_028), category == option?.first) {
                            category = option?.first
                            categorySheet = false
                        }
                    }
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(results, key = { it.id }) { p ->
                    Card(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).clickable { onOpenedChange(p) },
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                    ) {
                        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (p.logo != null) {
                                AsyncImage(model = p.logo, contentDescription = null, contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)))
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(p.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(listOfNotNull(p.author, tr(R.string.world_download_031, p.downloads)).joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(p.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                if (loading) item { Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(24.dp)) } }
                if (!loading && results.isEmpty() && error == null) item { Text(tr(R.string.world_download_032), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        } else {
            Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(project.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                project.pageUrl?.let { url ->
                    OutlinedButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }, modifier = Modifier.fillMaxWidth()) {
                        Text(tr(R.string.world_download_033))
                    }
                }
                val fileList = files
                when {
                    filesError != null -> Text(filesError.orEmpty(), color = MaterialTheme.colorScheme.error)
                    fileList == null -> Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    fileList.isEmpty() -> Text(tr(R.string.world_download_034), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else -> LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(fileList, key = { it.id }) { f ->
                            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(f.displayName, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    val meta = listOfNotNull(
                                        f.gameVersions.takeIf { it.isNotEmpty() }?.joinToString(tr(R.string.world_download_007)),
                                        f.date.takeIf { it.isNotEmpty() },
                                        formatBytes(f.size).takeIf { f.size > 0 }
                                    )
                                    Text(meta.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Button(onClick = { chosenFile = f }, enabled = !busy && !locked, modifier = Modifier.fillMaxWidth()) { Text(tr(R.string.world_download_035)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun worldCategoryName(name: String): String = when (name.trim().lowercase()) {
    "adventure" -> tr(R.string.mod_repository_001)
    "creative" -> tr(R.string.world_download_036)
    "game map" -> tr(R.string.world_download_037)
    "parkour" -> tr(R.string.world_download_038)
    "puzzle" -> tr(R.string.world_download_039)
    "survival" -> tr(R.string.world_download_040)
    "modded world" -> tr(R.string.world_download_041)
    "pvp" -> "PVP"
    "horror" -> tr(R.string.world_download_042)
    "minigame", "mini game", "mini-game" -> tr(R.string.mod_repository_011)
    "map" -> tr(R.string.world_download_043)
    else -> name
}
