@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.mcserverone.app

import android.net.Uri
import com.mcserverone.app.ui.BottomSelectionSheet
import com.mcserverone.app.ui.SelectionOptionRow
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private fun channelLabel(channel: String) = when (channel) {
    "release" -> tr(R.string.mod_screens_001)
    "beta" -> tr(R.string.mod_screens_002)
    else -> tr(R.string.mod_screens_003)
}

private fun formatCount(n: Long): String {
    // 中文按 亿/万 进位，其他语言按 M/K。
    val chinese = McApp.appContext?.resources?.configuration?.locales?.get(0)?.language == "zh"
    return when {
        chinese && n >= 100_000_000 -> tr(R.string.mod_screens_004).format(n / 100_000_000.0)
        chinese && n >= 10_000 -> tr(R.string.mod_screens_005).format(n / 10_000.0)
        !chinese && n >= 1_000_000 -> "%.1fM".format(java.util.Locale.US, n / 1_000_000.0)
        !chinese && n >= 1_000 -> "%.1fK".format(java.util.Locale.US, n / 1_000.0)
        else -> n.toString()
    }
}

@Composable
internal fun ModManagerScreen(
    treeUri: Uri?,
    folderName: String,
    core: String,
    mcVersion: String?,
    serverRunning: Boolean,
    loaderVariant: String? = null,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { ModRepository(BuildConfig.CURSEFORGE_API_KEY).also { r -> context.getSharedPreferences("download_settings", android.content.Context.MODE_PRIVATE).let { r.downloadMode = DownloadSources.effective(it.getString("mod_source", "auto"), it) } } }
    val loaders = remember(core, loaderVariant) { modLoadersFor(core, loaderVariant).orEmpty() }

    var serverDir by remember { mutableStateOf<File?>(null) }
    var dirError by remember { mutableStateOf<String?>(null) }
    var tab by remember { mutableStateOf("browse") }
    var source by remember { mutableStateOf(ModSource.MODRINTH) }
    var queryText by remember { mutableStateOf("") }
    var submittedQuery by remember { mutableStateOf("") }
    val results = remember { mutableStateListOf<ModProject>() }
    var loading by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var canLoadMore by remember { mutableStateOf(false) }
    var opened by remember { mutableStateOf<ModProject?>(null) }
    var category by remember { mutableStateOf<ModCategory?>(null) }
    var categorySheet by remember { mutableStateOf(false) }
    var categories by remember { mutableStateOf<List<ModCategory>>(emptyList()) }
    var installedRevision by remember { mutableStateOf(0) }

    LaunchedEffect(treeUri, folderName) {
        try {
            serverDir = withContext(Dispatchers.IO) { resolveServerDirectory(context, treeUri ?: throw java.io.IOException(tr(R.string.mod_screens_006)), folderName) }
            dirError = null
        } catch (e: Exception) {
            dirError = e.message ?: tr(R.string.mod_screens_007)
        }
    }

    LaunchedEffect(source) {
        category = null
        categories = withContext(Dispatchers.IO) { repo.categories(source) }
    }

    suspend fun runSearch(offset: Int) {
        val version = mcVersion ?: return
        loading = true
        searchError = null
        try {
            val page = withContext(Dispatchers.IO) { repo.search(source, submittedQuery, version, loaders, offset, category?.id) }
            if (offset == 0) results.clear()
            results.addAll(page.filter { p -> results.none { it.id == p.id } })
            canLoadMore = page.size >= 20
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e // a newer search (source/filter switch) replaced this one; not an error
        } catch (e: Exception) {
            searchError = tr(R.string.mod_search_failed, e.message ?: tr(R.string.common_network_error))
            if (offset == 0) results.clear()
            canLoadMore = false
        } finally {
            loading = false
        }
    }

    var sourceModeKey by remember { mutableStateOf(0) }
    LaunchedEffect(source, submittedQuery, mcVersion, tab, category, sourceModeKey) {
        if (tab == "browse" && opened == null) runSearch(0)
    }

    BackHandler(enabled = opened != null) { opened = null }

    val current = opened
    if (current != null && mcVersion != null) {
        ModDetailPage(
            repo = repo, project = current, mcVersion = mcVersion, loaders = loaders, serverDir = serverDir,
            serverRunning = serverRunning,
            onInstalled = { installedRevision++ },
            onBack = { opened = null }
        )
        return
    }

    var pageBottomPx by remember { mutableStateOf(0f) }
    Column(
        Modifier.fillMaxSize().onGloballyPositioned { pageBottomPx = it.boundsInWindow().bottom },
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(tr(R.string.mod_screens_008), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(
                        tr(R.string.mod_filter_note, core, mcVersion ?: tr(R.string.common_unknown)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                    )
                }
                BackIconButton(onClick = onBack)
            }
        }

        if (mcVersion == null) {
            Text(tr(R.string.mod_screens_010), color = MaterialTheme.colorScheme.error)
            return@Column
        }
        dirError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (serverRunning) {
            Text(tr(R.string.mod_screens_011), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            listOf("browse" to tr(R.string.mod_screens_012), "installed" to tr(R.string.mod_screens_013)).forEach { (id, label) ->
                val chosen = tab == id
                Surface(
                    onClick = { tab = id },
                    modifier = Modifier.weight(1f).height(40.dp),
                    shape = MaterialTheme.shapes.medium,
                    color = if (chosen) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
                ) {
                    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) { Text(label, style = MaterialTheme.typography.labelLarge) }
                }
            }
        }

        if (tab == "installed") {
            InstalledModsPanel(repo = repo, serverDir = serverDir, mcVersion = mcVersion, loaders = loaders, revision = installedRevision, onChanged = { installedRevision++ }, modifier = Modifier.weight(1f))
            return@Column
        }

        val kbM = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
        OutlinedTextField(
            value = queryText,
            onValueChange = { queryText = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text(tr(R.string.mod_screens_014)) },
            leadingIcon = { androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.Search, contentDescription = null) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { submittedQuery = queryText.trim(); kbM?.hide() }),
            trailingIcon = { TextButton(onClick = { submittedQuery = queryText.trim() }) { Text(tr(R.string.mod_screens_015)) } },
            shape = MaterialTheme.shapes.large
        )
        val modPrefs = remember { context.getSharedPreferences("download_settings", android.content.Context.MODE_PRIVATE) }
        var modMode by remember { mutableStateOf(DownloadSources.normalize(modPrefs.getString("mod_source", "auto"))) }
        // 自动 follows the global choice from Settings; 官方/镜像 here wins over it.
        repo.downloadMode = DownloadSources.effective(modMode, modPrefs)
        val modModes = listOf("auto" to tr(R.string.mod_screens_017), "mirror" to tr(R.string.mod_screens_018), "official" to tr(R.string.mod_screens_019))
        var modModeMenu by remember { mutableStateOf(false) }
        androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth()) {
            Surface(
                modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).clickable { modModeMenu = true },
                shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr(R.string.mod_screens_016), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                    Spacer(Modifier.weight(1f))
                    Text(modModes.firstOrNull { it.first == modMode }?.second.orEmpty(), fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                }
            }
        }
        run {
            BottomSelectionSheet(visible = modModeMenu, title = tr(R.string.mod_screens_016), subtitle = null, onDismiss = { modModeMenu = false }) {
                items(modModes, key = { it.first }) { (id, label) ->
                    SelectionOptionRow(label, modMode == id) {
                        modModeMenu = false
                        if (modMode != id) {
                            modMode = id; modPrefs.edit().putString("mod_source", id).apply(); repo.downloadMode = DownloadSources.effective(id, modPrefs)
                            sourceModeKey++
                        }
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).height(40.dp).clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.surfaceVariant).padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                ModSource.values().forEach { s ->
                    val enabled = s != ModSource.CURSEFORGE || repo.curseForgeAvailable
                    val chosen = source == s
                    Surface(
                        onClick = {
                            if (enabled && source != s) {
                                source = s
                                results.clear()
                                canLoadMore = false
                                searchError = null
                            }
                        },
                        enabled = enabled,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        shape = RoundedCornerShape(9.dp),
                        color = if (chosen) MaterialTheme.colorScheme.primary else Color.Transparent,
                        contentColor = if (chosen) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    ) {
                        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                            Text(if (enabled) s.label else tr(R.string.mod_screens_020, s.label), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                    }
                }
            }
            androidx.compose.foundation.layout.Box(Modifier.weight(1f)) {
                OutlinedButton(
                    onClick = { categorySheet = true },
                    enabled = categories.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().height(40.dp),
                    shape = MaterialTheme.shapes.medium,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp)
                ) {
                    Text(category?.label ?: tr(R.string.mod_screens_021), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.ArrowDropDown, contentDescription = tr(R.string.mod_screens_022))
                }
                if (categorySheet) {
                    val density = androidx.compose.ui.platform.LocalDensity.current
                    var buttonBottomPx by remember { mutableStateOf(0f) }
                    androidx.compose.ui.window.Popup(
                        popupPositionProvider = object : androidx.compose.ui.window.PopupPositionProvider {
                            override fun calculatePosition(
                                anchorBounds: androidx.compose.ui.unit.IntRect,
                                windowSize: androidx.compose.ui.unit.IntSize,
                                layoutDirection: androidx.compose.ui.unit.LayoutDirection,
                                popupContentSize: androidx.compose.ui.unit.IntSize
                            ): androidx.compose.ui.unit.IntOffset {
                                buttonBottomPx = anchorBounds.bottom.toFloat()
                                return androidx.compose.ui.unit.IntOffset(anchorBounds.right - popupContentSize.width, anchorBounds.bottom)
                            }
                        },
                        onDismissRequest = { categorySheet = false },
                        properties = androidx.compose.ui.window.PopupProperties(focusable = true)
                    ) {
                        val maxHeight = with(density) { (pageBottomPx - buttonBottomPx).coerceAtLeast(160f).toDp() }
                        Surface(
                            modifier = Modifier.width(200.dp).heightIn(max = maxHeight - 4.dp),
                            shape = MaterialTheme.shapes.medium,
                            tonalElevation = 6.dp,
                            shadowElevation = 8.dp,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 6.dp)) {
                                (listOf<ModCategory?>(null) + categories).forEach { option ->
                                    Text(
                                        option?.label ?: tr(R.string.mod_screens_021),
                                        fontWeight = if (category?.id == option?.id) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (category?.id == option?.id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.fillMaxWidth().clickable { category = option; categorySheet = false }
                                            .padding(horizontal = 16.dp, vertical = 12.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        AnimatedContent(
            targetState = source,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = {
                if (targetState == ModSource.CURSEFORGE) {
                    (slideInHorizontally(animationSpec = tween(360)) { width -> width } + fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(animationSpec = tween(360)) { width -> -width } + fadeOut(tween(180)))
                } else {
                    (slideInHorizontally(animationSpec = tween(360)) { width -> -width } + fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(animationSpec = tween(360)) { width -> width } + fadeOut(tween(180)))
                }
            },
            label = "modSourceSlide"
        ) { displayedSource ->
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                searchError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                if (displayedSource == ModSource.CURSEFORGE) {
                    Text(tr(R.string.mod_screens_023), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                val listState = rememberLazyListState()
                LaunchedEffect(displayedSource, listState, results.size, canLoadMore) {
                    androidx.compose.runtime.snapshotFlow {
                        val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
                        last >= listState.layoutInfo.totalItemsCount - 3
                    }.collect { nearEnd ->
                        if (displayedSource == source && nearEnd && canLoadMore && !loading && results.isNotEmpty()) runSearch(results.size)
                    }
                }
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState, contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(results, key = { it.source.name + it.id }) { project ->
                        Surface(
                            modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { opened = project },
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                AsyncImage(
                                    model = project.iconUrl, contentDescription = null,
                                    modifier = Modifier.size(44.dp).then(Modifier)
                                )
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(project.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(project.summary, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(tr(R.string.mod_screens_024, formatCount(project.downloads)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    item {
                        when {
                            loading -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 8.dp))
                            results.isEmpty() && searchError == null -> Text(tr(R.string.mod_screens_025, core, mcVersion), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp))
                        }
                    }
                }
            }
        }


    }
}

@Composable
private fun ModDetailPage(
    repo: ModRepository,
    project: ModProject,
    mcVersion: String,
    loaders: List<String>,
    serverDir: File?,
    serverRunning: Boolean,
    onInstalled: () -> Unit,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var versions by remember(project.id) { mutableStateOf<List<ModFileVersion>?>(null) }
    var versionError by remember(project.id) { mutableStateOf<String?>(null) }
    var chosen by remember(project.id) { mutableStateOf<ModFileVersion?>(null) }
    var plan by remember(project.id) { mutableStateOf<ModPlan?>(null) }
    var planLoading by remember(project.id) { mutableStateOf(false) }
    val optionalChecked = remember(project.id) { mutableStateMapOf<String, Boolean>() }
    var showAll by remember(project.id) { mutableStateOf(false) }
    var installing by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableStateOf(0f) }
    val cancelInstall = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
    var failure by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(project.id) {
        try {
            val list = withContext(Dispatchers.IO) { repo.versionsFor(project.source, project.id, mcVersion, loaders) }
            versions = list
            chosen = repo.recommended(list)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            versionError = tr(R.string.mod_version_read_failed, e.message ?: tr(R.string.common_network_error))
            versions = emptyList()
        }
    }
    LaunchedEffect(chosen, serverDir) {
        val c = chosen ?: return@LaunchedEffect
        val dir = serverDir ?: return@LaunchedEffect
        planLoading = true
        plan = null
        try {
            plan = withContext(Dispatchers.IO) { repo.buildPlan(c, mcVersion, loaders, installedModKeys(dir), dir) }
            optionalChecked.clear()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            versionError = tr(R.string.mod_deps_failed, e.message ?: tr(R.string.common_network_error))
        } finally {
            planLoading = false
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text(project.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("${project.source.label} · Minecraft $mcVersion", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            BackIconButton(onClick = onBack, enabled = !installing)
        }
        Text(project.summary, color = MaterialTheme.colorScheme.onSurfaceVariant)
        versionError?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        val list = versions
        if (list == null) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            return@Column
        }
        if (list.isEmpty()) {
            Text(tr(R.string.mod_screens_027, mcVersion), color = MaterialTheme.colorScheme.error)
            return@Column
        }

        val recommended = remember(list) { repo.recommended(list) }
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val c = chosen
                Text(if (c != null && c == recommended) tr(R.string.mod_screens_028) else tr(R.string.mod_screens_029), style = MaterialTheme.typography.labelLarge)
                Text(c?.versionNumber ?: "-", fontWeight = FontWeight.SemiBold)
                Text(
                    "${c?.fileName.orEmpty()} · ${channelLabel(c?.channel ?: "release")}" +
                        if (c != null && c.channel != "release") tr(R.string.mod_screens_030) else "",
                    style = MaterialTheme.typography.bodySmall
                )
                TextButton(onClick = { showAll = !showAll }, enabled = !installing) { Text(if (showAll) tr(R.string.mod_screens_031) else tr(R.string.mod_screens_032, list.size)) }
                if (showAll) {
                    list.forEach { v ->
                        Surface(
                            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(enabled = !installing) { chosen = v; showAll = false },
                            shape = MaterialTheme.shapes.small,
                            color = if (v == chosen) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                        ) {
                            Column(Modifier.padding(10.dp)) {
                                Text(v.versionNumber, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${channelLabel(v.channel)} · ${v.published.take(10)}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        if (planLoading) {
            Text(tr(R.string.mod_screens_033), style = MaterialTheme.typography.bodySmall)
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        val p = plan
        if (p != null) {
            if (p.required.isNotEmpty()) {
                Text(tr(R.string.mod_screens_034), fontWeight = FontWeight.SemiBold)
                p.required.forEach { e ->
                    Text(tr(R.string.mod_screens_035, e.project?.title ?: e.version.projectId, e.version.versionNumber, channelLabel(e.version.channel)), style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                Text(tr(R.string.mod_screens_036), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (p.optional.isNotEmpty()) {
                Text(tr(R.string.mod_screens_037), fontWeight = FontWeight.SemiBold)
                p.optional.forEach { e ->
                    val key = e.version.projectId
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = optionalChecked[key] == true, onCheckedChange = { optionalChecked[key] = it }, enabled = !installing)
                        Column {
                            Text(e.project?.title ?: key)
                            Text(e.version.versionNumber, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            p.warnings.forEach { Text("⚠ $it", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        }
        if (serverRunning) Text(tr(R.string.mod_screens_038), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        if (installing) {
            status?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            OutlinedButton(onClick = { cancelInstall.set(true) }, modifier = Modifier.fillMaxWidth()) { Text(tr(R.string.main_activity_061)) }
        } else status?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }

        Button(
            enabled = !installing && !planLoading && p != null && serverDir != null,
            onClick = {
                val dir = serverDir ?: return@Button
                val current = p ?: return@Button
                installing = true
                failure = null
                cancelInstall.set(false)
                scope.launch {
                    val queue = buildList {
                        add(ModPlanEntry(project, current.main))
                        addAll(current.required)
                        addAll(current.optional.filter { optionalChecked[it.version.projectId] == true })
                    }
                    val finished = mutableListOf<ModPlanEntry>()
                    try {
                        withContext(Dispatchers.IO) {
                            queue.forEachIndexed { index, entry ->
                                if (cancelInstall.get()) throw kotlinx.coroutines.CancellationException(tr(R.string.download_cancelled))
                                status = tr(R.string.mod_screens_039, index + 1, queue.size, entry.version.fileName)
                                progress = 0f
                                repo.download(entry.version, File(dir, "mods")) {
                                    progress = it
                                    if (cancelInstall.get()) throw kotlinx.coroutines.CancellationException(tr(R.string.download_cancelled))
                                }
                                finished += entry
                                recordInstalledMod(
                                    dir,
                                    InstalledModRecord(
                                        entry.version.source.name, entry.version.projectId, entry.version.versionId,
                                        entry.project?.title ?: entry.version.fileName, entry.version.fileName
                                    )
                                )
                            }
                        }
                        status = tr(R.string.mod_screens_040, queue.size)
                        onInstalled()
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        if (!cancelInstall.get()) throw e
                        // Cancelled by the user: the half-written file is already gone; also take back what this run had finished.
                        withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) {
                            finished.forEach { entry ->
                                val name = File(entry.version.fileName).name
                                File(File(dir, "mods"), name).delete()
                                File(File(dir, "mods"), name + DISABLED_SUFFIX).delete()
                                removeInstalledMod(dir, entry.version.fileName)
                            }
                        }
                        status = tr(R.string.download_cancelled)
                        onInstalled()
                    } catch (e: Exception) {
                        failure = e.message ?: tr(R.string.mod_screens_041)
                        status = null
                        onInstalled()
                    } finally {
                        installing = false
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            val extra = (p?.required?.size ?: 0) + (p?.optional?.count { optionalChecked[it.version.projectId] == true } ?: 0)
            Text(if (extra > 0) tr(R.string.mod_screens_042, extra) else tr(R.string.mod_screens_043))
        }
        Spacer(Modifier.height(12.dp))
    }

    failure?.let { message ->
        AlertDialog(
            onDismissRequest = { failure = null },
            title = { Text(tr(R.string.mod_screens_041)) },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { failure = null }) { Text(tr(R.string.mod_screens_044)) } }
        )
    }
}

private data class InstalledRow(val fileName: String, val record: InstalledModRecord?, val enabled: Boolean = true)

@Composable
private fun InstalledModsPanel(
    repo: ModRepository,
    serverDir: File?,
    mcVersion: String,
    loaders: List<String>,
    revision: Int,
    onChanged: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var rows by remember { mutableStateOf<List<InstalledRow>>(emptyList()) }
    val updates = remember { mutableStateMapOf<String, ModUpdate>() }
    val selected = remember { mutableStateListOf<String>() }
    var selectMode by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableStateOf(0f) }
    var confirmDelete by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var search by remember { mutableStateOf("") }

    BackHandler(enabled = selectMode) { selectMode = false; selected.clear() }

    LaunchedEffect(serverDir, revision) {
        val dir = serverDir ?: return@LaunchedEffect
        rows = withContext(Dispatchers.IO) {
            val records = readInstalledMods(dir).associateBy { it.fileName }
            File(dir, "mods").listFiles { f ->
                f.isFile && (f.name.endsWith(".jar", ignoreCase = true) || f.name.endsWith(".jar$DISABLED_SUFFIX", ignoreCase = true))
            }
                .orEmpty().sortedBy { it.name.lowercase() }
                .map {
                    val off = it.name.endsWith(DISABLED_SUFFIX, ignoreCase = true)
                    val logical = if (off) it.name.dropLast(DISABLED_SUFFIX.length) else it.name
                    InstalledRow(logical, records[logical], !off)
                }
        }
        selected.removeAll { name -> rows.none { it.fileName == name } }
        updates.keys.toList().forEach { key -> if (rows.none { it.fileName == key }) updates.remove(key) }
    }

    suspend fun checkUpdates() {
        checking = true
        message = null
        try {
            val found = withContext(Dispatchers.IO) {
                rows.mapNotNull { r -> r.record?.let { rec -> runCatching { repo.checkUpdate(rec, mcVersion, loaders) }.getOrNull() } }
            }
            updates.clear()
            found.forEach { updates[it.record.fileName] = it }
            AppSnackbar.show(if (found.isEmpty()) tr(R.string.mod_screens_045) else tr(R.string.mod_screens_046, found.size))
        } finally {
            checking = false
        }
    }

    fun runUpdates(targets: List<ModUpdate>) {
        val dir = serverDir ?: return
        if (targets.isEmpty() || busy) return
        busy = true
        message = null
        scope.launch {
            var done = 0
            val failed = mutableListOf<String>()
            try {
                withContext(Dispatchers.IO) {
                    targets.forEach { u ->
                        try {
                            repo.applyUpdate(u, dir, mcVersion, loaders) { text, p -> status = tr(R.string.mod_screens_047, done + 1, targets.size, text); progress = p }
                            done++
                        } catch (e: Exception) {
                            failed.add(tr(R.string.mod_update_failed_item, u.record.title, e.message ?: tr(R.string.common_failed)))
                        }
                    }
                }
            } finally {
                busy = false
                status = null
                selectMode = false
                selected.clear()
                updates.clear()
                if (failed.isEmpty()) AppSnackbar.show(tr(R.string.mod_screens_048, done)) else message = tr(R.string.mod_screens_049, done, failed.size) + failed.joinToString("\n")
                onChanged()
            }
        }
    }

    Column(modifier.fillMaxWidth()) {
        androidx.compose.animation.AnimatedVisibility(visible = selectMode) {
            Column {
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.secondaryContainer) {
                    Row(Modifier.fillMaxWidth().padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { selectMode = false; selected.clear() }, enabled = !busy) {
                            Icon(Icons.Filled.Close, contentDescription = tr(R.string.mod_screens_050))
                        }
                        Text(tr(R.string.mod_screens_051, selected.size), Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        TextButton(onClick = { val vis = rows.filter { search.isBlank() || it.fileName.contains(search.trim(), true) || (it.record?.title?.contains(search.trim(), true) == true) }.map { it.fileName }; if (selected.containsAll(vis) && vis.isNotEmpty()) selected.removeAll(vis.toSet()) else { vis.forEach { if (it !in selected) selected.add(it) } } }, enabled = !busy) { Text(tr(R.string.mod_screens_052)) }
                        TextButton(onClick = { runUpdates(selected.mapNotNull { updates[it] }) }, enabled = !busy && selected.any { it in updates }) { Text(tr(R.string.mod_screens_053)) }
                        IconButton(onClick = { confirmDelete = true }, enabled = !busy && selected.isNotEmpty()) {
                            Icon(Icons.Filled.Delete, contentDescription = tr(R.string.mod_screens_054), tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = search, onValueChange = { search = it }, singleLine = true,
                placeholder = { Text(tr(R.string.mod_screens_055), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f)
            )
            OutlinedButton(onClick = { scope.launch { checkUpdates() } }, enabled = !checking && !busy) {
                Text(if (checking) tr(R.string.mod_screens_056) else if (updates.isNotEmpty()) tr(R.string.mod_screens_057, updates.size) else tr(R.string.mod_screens_058), maxLines = 1, softWrap = false)
            }
            IconButton(
                onClick = { if (selectMode) { selectMode = false; selected.clear() } else { selected.clear(); selectMode = true } },
                enabled = (rows.isNotEmpty() || selectMode) && !busy
            ) {
                Icon(Icons.Filled.Menu, contentDescription = tr(R.string.mod_screens_059), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(8.dp))
        if (busy) {
            status?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
        }
        message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant); Spacer(Modifier.height(8.dp)) }

        if (rows.isEmpty()) {
            Text(tr(R.string.mod_screens_060), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp))
        }
        val shownRows = rows.filter { search.isBlank() || it.fileName.contains(search.trim(), true) || (it.record?.title?.contains(search.trim(), true) == true) }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(shownRows, key = { it.fileName }) { row ->
                val isSelected = row.fileName in selected
                val update = updates[row.fileName]
                Surface(
                    modifier = Modifier.fillMaxWidth().combinedClickable(
                        onClick = {
                            if (selectMode) { if (isSelected) selected.remove(row.fileName) else selected.add(row.fileName) }
                        },
                        onLongClick = {
                            if (!busy) { selectMode = true; if (!isSelected) selected.add(row.fileName) }
                        }
                    ),
                    shape = MaterialTheme.shapes.medium,
                    color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f).compositeOver(MaterialTheme.colorScheme.surfaceVariant) else MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(Modifier.padding(start = 4.dp, top = 4.dp, bottom = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(row.record?.title ?: row.fileName, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold,
                                color = if (row.enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f))
                            Text(
                                (if (row.record != null) row.fileName else tr(R.string.mod_screens_061)) + if (row.enabled) "" else tr(R.string.mod_screens_062),
                                style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (update != null) Text(tr(R.string.mod_screens_063, update.latest.versionNumber), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        if (!selectMode && update != null) TextButton(onClick = { runUpdates(listOf(update)) }, enabled = !busy) { Text(tr(R.string.mod_screens_053)) }
                        Checkbox(
                            checked = row.enabled,
                            enabled = !busy,
                            onCheckedChange = { on ->
                                serverDir?.let { dir ->
                                    scope.launch {
                                        withContext(Dispatchers.IO) { setModEnabled(dir, row.fileName, on) }
                                        onChanged()
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false; if (!selectMode) selected.clear() },
            title = { Text(tr(R.string.mod_screens_064)) },
            text = { Text(tr(R.string.mod_screens_065, selected.size)) },
            confirmButton = {
                TextButton(onClick = {
                    serverDir?.let { dir -> selected.toList().forEach { removeInstalledMod(dir, it) } }
                    selected.clear()
                    selectMode = false
                    confirmDelete = false
                    onChanged()
                }) { Text(tr(R.string.mod_screens_054), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false; if (!selectMode) selected.clear() }) { Text(tr(R.string.mod_screens_066)) } }
        )
    }
}
