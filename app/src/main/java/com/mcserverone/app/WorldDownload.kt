package com.mcserverone.app

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.background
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

internal data class WorldDetails(val description: String, val screenshots: List<String>, val categories: List<String>)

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

    /** Long description, screenshots and category names of a world project; null when unavailable. */
    fun details(projectId: String): WorldDetails? = try {
        val d = cfGet("/mods/${enc(projectId)}").getJSONObject("data")
        val shots = d.optJSONArray("screenshots")
        val cats = d.optJSONArray("categories")
        val html = runCatching { cfGet("/mods/${enc(projectId)}/description").optString("data") }.getOrDefault("")
        WorldDetails(
            description = if (html.isBlank()) d.optString("summary") else htmlToPlain(html),
            screenshots = (0 until (shots?.length() ?: 0)).mapNotNull { shots!!.getJSONObject(it).optString("url").takeIf { u -> u.isNotEmpty() } },
            categories = (0 until (cats?.length() ?: 0)).map { worldCategoryName(cats!!.getJSONObject(it).optString("name")) }.filter { it.isNotBlank() }
        )
    } catch (_: Exception) {
        null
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
    var details by remember { mutableStateOf<WorldDetails?>(null) }
    var descExpanded by remember { mutableStateOf(false) }
    var shotIndex by remember { mutableStateOf(-1) }
    var modeSheet by remember { mutableStateOf(false) }
    var modeChoice by remember { mutableStateOf("switch") }
    var pickedFile by remember(opened) { mutableStateOf<WorldFileVersion?>(null) }
    var fileSheet by remember { mutableStateOf(false) }
    var fileFitOnly by remember { mutableStateOf(false) }
    LaunchedEffect(opened) {
        details = null; descExpanded = false
        val p = opened ?: return@LaunchedEffect
        details = withContext(Dispatchers.IO) { repo.details(p.id) }
    }

    // Import mode picker: three option cards instead of a wall of text with three text buttons.
    BottomSelectionSheet(
        title = tr(R.string.world_import_title), subtitle = chosen?.let { it.fileName + if (it.size > 0) " · " + formatBytes(it.size) else "" },
        visible = modeSheet, onDismiss = { modeSheet = false }
    ) {
        item {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(
                    Triple("switch", tr(R.string.world_opt_switch), tr(R.string.world_opt_switch_desc)),
                    Triple("replace", tr(R.string.world_opt_replace), tr(R.string.world_opt_replace_desc)),
                    Triple("only", tr(R.string.world_opt_only), tr(R.string.world_opt_only_desc))
                ).forEach { (key, title, desc) ->
                    val on = modeChoice == key
                    androidx.compose.material3.Surface(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { modeChoice = key },
                        shape = RoundedCornerShape(16.dp),
                        color = if (on) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else androidx.compose.ui.graphics.Color.Transparent,
                        border = androidx.compose.foundation.BorderStroke(if (on) 1.5.dp else 1.dp, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(title, fontWeight = FontWeight.SemiBold)
                            Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (chosen != null && mcVersion != null && chosen.gameVersions.isNotEmpty() && mcVersion !in chosen.gameVersions) {
                    androidx.compose.material3.Surface(shape = RoundedCornerShape(12.dp), color = androidx.compose.ui.graphics.Color(0xFFD98A00).copy(alpha = 0.18f)) {
                        Text(
                            tr(R.string.world_version_mismatch, chosen.gameVersions.joinToString(tr(R.string.list_separator)), mcVersion),
                            Modifier.padding(11.dp), style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                Button(
                    onClick = {
                        val f = chosenFile; val pr = opened
                        modeSheet = false
                        if (f != null && pr != null) startDownload(pr, f, modeChoice)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(tr(R.string.world_start_import), maxLines = 1, softWrap = false) }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(if (project == null) tr(R.string.world_download_022) else tr(R.string.world_detail_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            BackIconButton(onClick = { if (project != null) { onOpenedChange(null); files = null } else onBack() })
        }
        if (project == null) {
            Text(
                tr(R.string.world_download_subtitle, mcVersion ?: tr(R.string.common_unknown)),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
            // Same filter row as the mod page: version switch on the left, category drop-down on the right.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (mcVersion != null) {
                    FilterChip(selected = versionOnly, onClick = { versionOnly = !versionOnly }, label = { Text(tr(R.string.world_download_027, mcVersion), maxLines = 1, softWrap = false) })
                }
                Spacer(Modifier.weight(1f))
                CategoryDropdown(
                    allLabel = tr(R.string.world_download_028),
                    options = categories.map { it.first.toString() to worldCategoryName(it.second) },
                    selectedId = category?.toString(),
                    onSelect = { id -> category = id?.toIntOrNull() }
                )
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(results, key = { it.id }) { p ->
                    androidx.compose.material3.Surface(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).clickable { onOpenedChange(p) },
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            AsyncImage(model = p.logo, contentDescription = null, contentScale = ContentScale.Crop,
                                modifier = Modifier.size(58.dp).clip(RoundedCornerShape(14.dp)))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(p.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(listOfNotNull(p.author, tr(R.string.world_download_031, p.downloads)).joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(p.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                if (loading) item { Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(24.dp)) } }
                if (!loading && results.isEmpty() && error == null) item { Text(tr(R.string.world_download_032), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        } else {
            val fileList = files
            // Files that fit the server's Minecraft version come first.
            val ordered = remember(fileList, mcVersion) {
                fileList?.sortedByDescending { f -> mcVersion != null && mcVersion in f.gameVersions }
            }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                androidx.compose.material3.Surface(
                    Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                            AsyncImage(model = project.logo, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(project.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    WorldChip("CurseForge", primary = true)
                                    project.author?.let { WorldChip(it) }
                                    WorldChip(tr(R.string.world_download_031, project.downloads))
                                }
                                val cats = details?.categories.orEmpty()
                                if (cats.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { cats.take(4).forEach { WorldChip(it) } }
                            }
                        }
                        val full = details?.description?.takeIf { it.isNotBlank() } ?: project.summary
                        Text(tr(R.string.mod_about), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(full, style = MaterialTheme.typography.bodyMedium, maxLines = if (descExpanded) Int.MAX_VALUE else 6, overflow = TextOverflow.Ellipsis)
                        if (full.length > 160) {
                            Text(if (descExpanded) tr(R.string.mod_collapse) else tr(R.string.mod_expand), Modifier.clickable { descExpanded = !descExpanded },
                                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                        project.pageUrl?.let { url ->
                            Text(tr(R.string.world_download_033), Modifier.clickable {
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                            }, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                val shots = details?.screenshots.orEmpty()
                if (shots.isNotEmpty()) {
                    Text(tr(R.string.mod_screenshots), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(shots.size) { i ->
                            AsyncImage(
                                model = shots[i], contentDescription = null, contentScale = ContentScale.Crop,
                                modifier = Modifier.height(150.dp).width(266.dp).clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant).clickable { shotIndex = i }
                            )
                        }
                    }
                }

                Text(tr(R.string.world_file_to_download), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                when {
                    filesError != null -> Text(filesError.orEmpty(), color = MaterialTheme.colorScheme.error)
                    ordered == null -> Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    ordered.isEmpty() -> Text(tr(R.string.world_download_034), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else -> {
                        val f = pickedFile ?: ordered.first()
                        val fits = mcVersion != null && mcVersion in f.gameVersions
                        androidx.compose.material3.Surface(
                            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).clickable { fileSheet = true },
                            shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                            border = androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(f.displayName, Modifier.weight(1f), fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    if (fits) WorldChip(tr(R.string.world_match_tag, mcVersion ?: ""), good = true)
                                    else if (mcVersion != null && f.gameVersions.isNotEmpty()) WorldChip(f.gameVersions.first(), warn = true)
                                }
                                val meta = listOfNotNull(
                                    f.gameVersions.takeIf { it.isNotEmpty() }?.joinToString(tr(R.string.world_download_007)),
                                    f.date.takeIf { it.isNotEmpty() },
                                    formatBytes(f.size).takeIf { f.size > 0 }
                                )
                                Text(meta.joinToString(" · ") + if (!fits && mcVersion != null && f.gameVersions.isNotEmpty()) " · " + tr(R.string.world_mismatch_short) else "",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(tr(R.string.mod_pick_other, ordered.size), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            val selected = pickedFile ?: ordered?.firstOrNull()
            if (selected != null) {
                Button(
                    onClick = { chosenFile = selected; modeChoice = "switch"; modeSheet = true },
                    enabled = !busy && !locked, modifier = Modifier.fillMaxWidth()
                ) { Text(tr(R.string.world_download_035), maxLines = 1, softWrap = false) }
            }
        }
    }

    // File picker, same pattern as the mod version picker
    BottomSelectionSheet(
        title = tr(R.string.world_pick_title), subtitle = tr(R.string.mod_pick_count, files?.size ?: 0),
        visible = fileSheet, onDismiss = { fileSheet = false },
        pinnedContent = {
            if (mcVersion != null) Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !fileFitOnly, onClick = { fileFitOnly = false }, label = { Text(tr(R.string.mod_filter_all), maxLines = 1, softWrap = false) })
                FilterChip(selected = fileFitOnly, onClick = { fileFitOnly = true }, label = { Text(tr(R.string.world_match_tag, mcVersion), maxLines = 1, softWrap = false) })
            }
        }
    ) {
        val all = files.orEmpty().sortedByDescending { f -> mcVersion != null && mcVersion in f.gameVersions }
        items(all.filter { !fileFitOnly || mcVersion == null || mcVersion in it.gameVersions }, key = { it.id }) { f ->
            val fits = mcVersion != null && mcVersion in f.gameVersions
            val on = (pickedFile ?: all.firstOrNull())?.id == f.id
            androidx.compose.material3.Surface(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp).clip(MaterialTheme.shapes.medium).clickable { pickedFile = f; fileSheet = false },
                shape = MaterialTheme.shapes.medium,
                color = if (on) MaterialTheme.colorScheme.primaryContainer else androidx.compose.ui.graphics.Color.Transparent
            ) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(f.displayName, Modifier.weight(1f, fill = false), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (fits) WorldChip(tr(R.string.world_match_tag, mcVersion ?: ""), good = true)
                            else if (f.gameVersions.isNotEmpty()) WorldChip(f.gameVersions.first(), warn = true)
                        }
                        Text(listOfNotNull(f.date.takeIf { it.isNotEmpty() }, formatBytes(f.size).takeIf { f.size > 0 }).joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (on) Text("✓", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // Full-screen screenshot viewer
    if (shotIndex >= 0) {
        val shots = details?.screenshots.orEmpty()
        androidx.compose.ui.window.Dialog(onDismissRequest = { shotIndex = -1 }, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.92f)).clickable { shotIndex = -1 }) {
                val pager = androidx.compose.foundation.pager.rememberPagerState(initialPage = shotIndex.coerceIn(0, (shots.size - 1).coerceAtLeast(0))) { shots.size }
                androidx.compose.foundation.pager.HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
                    AsyncImage(model = shots[page], contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                }
                Text("${pager.currentPage + 1} / ${shots.size}", Modifier.align(Alignment.BottomCenter).padding(24.dp), color = androidx.compose.ui.graphics.Color.White)
            }
        }
    }
}

@Composable
private fun WorldChip(text: String, primary: Boolean = false, good: Boolean = false, warn: Boolean = false) {
    val green = androidx.compose.ui.graphics.Color(0xFF2E9E5B)
    val amber = androidx.compose.ui.graphics.Color(0xFFD98A00)
    val bg = when { primary -> MaterialTheme.colorScheme.primaryContainer; good -> green.copy(alpha = 0.15f); warn -> amber.copy(alpha = 0.18f); else -> MaterialTheme.colorScheme.surfaceVariant }
    val fg = when { primary -> MaterialTheme.colorScheme.onPrimaryContainer; good -> green; warn -> amber; else -> MaterialTheme.colorScheme.onSurfaceVariant }
    androidx.compose.material3.Surface(shape = RoundedCornerShape(9.dp), color = bg) {
        Text(text, Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1, softWrap = false)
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
