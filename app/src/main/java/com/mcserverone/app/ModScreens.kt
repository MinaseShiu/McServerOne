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
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
    var installedCount by remember { mutableStateOf(0) }
    var installedIndex by remember { mutableStateOf<InstalledIndex?>(null) }
    LaunchedEffect(serverDir, installedRevision) {
        val dir = serverDir ?: return@LaunchedEffect
        installedIndex = withContext(Dispatchers.IO) { loadInstalledIndex(dir) }
    }
    LaunchedEffect(treeUri, folderName, installedRevision) {
        val dir = runCatching { withContext(Dispatchers.IO) { resolveServerDirectory(context, treeUri ?: return@withContext null, folderName) } }.getOrNull() ?: return@LaunchedEffect
        installedCount = withContext(Dispatchers.IO) {
            File(dir, "mods").listFiles { f -> f.isFile && (f.name.endsWith(".jar", true) || f.name.endsWith(".jar$DISABLED_SUFFIX", true)) }?.size ?: 0
        }
    }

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
            installedRecord = installedIndex?.find(current),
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
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(tr(R.string.mod_page_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            BackIconButton(onClick = onBack)
        }
        Text(
            tr(R.string.mod_filter_note, core, mcVersion ?: tr(R.string.common_unknown)),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (mcVersion == null) {
            Text(tr(R.string.mod_screens_010), color = MaterialTheme.colorScheme.error)
            return@Column
        }
        dirError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (serverRunning) {
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.tertiaryContainer) {
                Text(tr(R.string.mod_screens_011), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp))
            }
        }

        BackupKindSwitch(
            selected = if (tab == "installed") 1 else 0,
            labels = listOf(tr(R.string.mod_screens_012), tr(R.string.mod_installed_count, installedCount))
        ) { tab = if (it == 1) "installed" else "browse" }

        if (tab == "installed") {
            InstalledModsPanel(repo = repo, serverDir = serverDir, mcVersion = mcVersion, loaders = loaders, revision = installedRevision, onChanged = { installedRevision++ }, modifier = Modifier.weight(1f))
            return@Column
        }

        val kbM = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
        val modPrefs = remember { context.getSharedPreferences("download_settings", android.content.Context.MODE_PRIVATE) }
        var modMode by remember { mutableStateOf(DownloadSources.normalize(modPrefs.getString("mod_source", "auto"))) }
        // 自动 follows the global choice from Settings; 官方/镜像 here wins over it.
        repo.downloadMode = DownloadSources.effective(modMode, modPrefs)
        val modModes = listOf("auto" to tr(R.string.mod_screens_017), "mirror" to tr(R.string.mod_screens_018), "official" to tr(R.string.mod_screens_019))
        var modModeMenu by remember { mutableStateOf(false) }
        OutlinedTextField(
            value = queryText,
            onValueChange = { queryText = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text(tr(R.string.mod_screens_014), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = { androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.Search, contentDescription = null) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { submittedQuery = queryText.trim(); kbM?.hide() }),
            trailingIcon = {
                IconButton(onClick = { modModeMenu = true }) {
                    androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.Settings, contentDescription = tr(R.string.mod_screens_016), tint = MaterialTheme.colorScheme.primary)
                }
            },
            shape = RoundedCornerShape(28.dp)
        )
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
            ModSource.values().forEach { sc ->
                val enabled = sc != ModSource.CURSEFORGE || repo.curseForgeAvailable
                androidx.compose.material3.FilterChip(
                    selected = source == sc,
                    onClick = {
                        if (enabled && source != sc) {
                            source = sc
                            results.clear()
                            canLoadMore = false
                            searchError = null
                        }
                    },
                    enabled = enabled,
                    label = { Text(if (enabled) sc.label else tr(R.string.mod_screens_020, sc.label), maxLines = 1, softWrap = false) }
                )
            }
            Spacer(Modifier.weight(1f))
            androidx.compose.foundation.layout.Box {
                OutlinedButton(
                    onClick = { categorySheet = true },
                    enabled = categories.isNotEmpty(),
                    modifier = Modifier.widthIn(max = 150.dp).height(36.dp),
                    shape = MaterialTheme.shapes.medium,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp)
                ) {
                    Text(category?.label ?: tr(R.string.mod_screens_021), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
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
                            modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).clickable { opened = project },
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                                AsyncImage(
                                    model = project.iconUrl, contentDescription = null,
                                    modifier = Modifier.size(52.dp).clip(RoundedCornerShape(12.dp))
                                )
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(project.title, Modifier.weight(1f, fill = false), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (installedIndex?.find(project) != null) DetailChip(tr(R.string.mod_installed_badge), good = true)
                                    }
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
    installedRecord: InstalledModRecord?,
    onInstalled: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var versions by remember(project.id) { mutableStateOf<List<ModFileVersion>?>(null) }
    var versionError by remember(project.id) { mutableStateOf<String?>(null) }
    var chosen by remember(project.id) { mutableStateOf<ModFileVersion?>(null) }
    var plan by remember(project.id) { mutableStateOf<ModPlan?>(null) }
    var planLoading by remember(project.id) { mutableStateOf(false) }
    val optionalChecked = remember(project.id) { mutableStateMapOf<String, Boolean>() }
    var versionSheet by remember(project.id) { mutableStateOf(false) }
    var channelFilter by remember(project.id) { mutableStateOf("all") }
    var details by remember(project.id) { mutableStateOf<ModDetails?>(null) }
    var descExpanded by remember(project.id) { mutableStateOf(false) }
    var shotIndex by remember(project.id) { mutableStateOf(-1) }
    var installing by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableStateOf(0f) }
    val cancelInstall = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
    var failure by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(project.id) {
        details = withContext(Dispatchers.IO) { repo.details(project.source, project.id) }
    }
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

    val list = versions
    val recommended = remember(list) { list?.let { repo.recommended(it) } }
    val p = plan
    val extra = (p?.required?.size ?: 0) + (p?.optional?.count { optionalChecked[it.version.projectId] == true } ?: 0)
    val sameVersion = installedRecord != null && chosen != null && installedRecord.versionId == chosen?.versionId

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(tr(R.string.mod_detail_title), Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            BackIconButton(onClick = onBack, enabled = !installing)
        }

        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Project card: icon, name, tags, description
            Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                        AsyncImage(model = project.iconUrl, contentDescription = null, modifier = Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(project.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                DetailChip(project.source.label, primary = true)
                                DetailChip(tr(R.string.mod_screens_024, formatCount(project.downloads)))
                                if (installedRecord != null) DetailChip(tr(R.string.mod_installed_badge), good = true)
                            }
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                loaders.firstOrNull()?.let { DetailChip(it.replaceFirstChar { c -> c.uppercase() }) }
                                DetailChip(mcVersion)
                                details?.categories?.take(3)?.forEach { DetailChip(it) }
                            }
                        }
                    }
                    val full = details?.description?.takeIf { it.isNotBlank() } ?: project.summary
                    Text(tr(R.string.mod_about), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(full, style = MaterialTheme.typography.bodyMedium, maxLines = if (descExpanded) Int.MAX_VALUE else 6, overflow = TextOverflow.Ellipsis)
                    if (full.length > 160) {
                        Text(
                            if (descExpanded) tr(R.string.mod_collapse) else tr(R.string.mod_expand),
                            Modifier.clickable { descExpanded = !descExpanded },
                            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary
                        )
                    }
                    details?.pageUrl?.let { url ->
                        Text(
                            tr(R.string.mod_open_page), Modifier.clickable {
                                runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(url)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
                            },
                            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Screenshots
            val shots = details?.screenshots.orEmpty()
            if (shots.isNotEmpty()) {
                Text(tr(R.string.mod_screenshots), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(shots.size) { i ->
                        AsyncImage(
                            model = shots[i], contentDescription = null,
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier.height(150.dp).width(266.dp).clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant).clickable { shotIndex = i }
                        )
                    }
                }
            }

            versionError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (list == null) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            } else if (list.isEmpty()) {
                Text(tr(R.string.mod_screens_027, mcVersion), color = MaterialTheme.colorScheme.error)
            } else {
                // Version to install
                Text(tr(R.string.mod_install_version), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val c = chosen
                Surface(
                    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).clickable(enabled = !installing) { versionSheet = true },
                    shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(c?.versionNumber ?: "-", Modifier.weight(1f, fill = false), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            c?.let { DetailChip(channelLabel(it.channel), good = it.channel == "release", warn = it.channel != "release") }
                            if (c != null && c == recommended) DetailChip(tr(R.string.mod_recommended_tag), primary = true)
                        }
                        Text(
                            "${c?.fileName.orEmpty()} · ${c?.published.orEmpty().take(10)}" + if (c != null && c.channel != "release") tr(R.string.mod_screens_030) else "",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis
                        )
                        if (installedRecord != null) {
                            Text(
                                if (sameVersion) tr(R.string.mod_installed_current) else if (installedRecord.fileName.isNotBlank()) tr(R.string.mod_installed_other, installedRecord.fileName) else tr(R.string.mod_installed_manual),
                                style = MaterialTheme.typography.bodySmall, color = Color(0xFF2E9E5B)
                            )
                        }
                        Text(tr(R.string.mod_pick_other, list.size), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                }

                // Dependencies
                if (planLoading) {
                    Text(tr(R.string.mod_screens_033), style = MaterialTheme.typography.bodySmall)
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                if (p != null && (p.required.isNotEmpty() || p.optional.isNotEmpty())) {
                    Text(tr(R.string.mod_deps), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                        Column(Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
                            p.required.forEach { e ->
                                DepRow(e, tr(R.string.mod_dep_required_line, e.version.versionNumber)) {
                                    Text(tr(R.string.mod_dep_auto), style = MaterialTheme.typography.labelMedium, color = Color(0xFF2E9E5B))
                                }
                            }
                            p.optional.forEach { e ->
                                val key = e.version.projectId
                                DepRow(e, tr(R.string.mod_dep_optional_line, e.version.versionNumber)) {
                                    androidx.compose.material3.Switch(checked = optionalChecked[key] == true, onCheckedChange = { optionalChecked[key] = it }, enabled = !installing)
                                }
                            }
                        }
                    }
                } else if (p != null) {
                    Text(tr(R.string.mod_screens_036), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                p?.warnings?.forEach { Text("⚠ $it", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                if (serverRunning) Text(tr(R.string.mod_screens_038), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(8.dp))
        }

        // Action bar stays at the bottom: install button, or progress with cancel while installing.
        if (list != null && list.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (installing) {
                    status?.let { Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    OutlinedButton(onClick = { cancelInstall.set(true) }, modifier = Modifier.fillMaxWidth()) { Text(tr(R.string.main_activity_061)) }
                } else {
                    status?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                    Button(
                        enabled = !planLoading && p != null && serverDir != null,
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
                                        // Replacing an installed version: remove the old file so the two jars do not clash.
                                        val old = installedRecord
                                        if (old != null && old.projectId.isNotBlank() && old.fileName.isNotBlank() && old.fileName != current.main.fileName) {
                                            val name = File(old.fileName).name
                                            File(File(dir, "mods"), name).delete()
                                            File(File(dir, "mods"), name + DISABLED_SUFFIX).delete()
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
                        Text(
                            when {
                                installedRecord != null && sameVersion -> tr(R.string.mod_reinstall)
                                installedRecord != null -> tr(R.string.mod_switch_version)
                                extra > 0 -> tr(R.string.mod_screens_042, extra)
                                else -> tr(R.string.mod_screens_043)
                            },
                            maxLines = 1, softWrap = false
                        )
                    }
                }
            }
        }
    }

    // Version picker
    val allVersions = list.orEmpty()
    BottomSelectionSheet(
        title = tr(R.string.mod_pick_title), onDismiss = { versionSheet = false },
        subtitle = tr(R.string.mod_pick_count, allVersions.size), visible = versionSheet,
        pinnedContent = {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("all" to tr(R.string.mod_filter_all), "release" to channelLabel("release"), "beta" to channelLabel("beta"), "alpha" to channelLabel("alpha")).forEach { (key, label) ->
                    androidx.compose.material3.FilterChip(selected = channelFilter == key, onClick = { channelFilter = key }, label = { Text(label, maxLines = 1, softWrap = false) })
                }
            }
        }
    ) {
        items(allVersions.filter { channelFilter == "all" || it.channel == channelFilter }, key = { it.versionId }) { v ->
            Surface(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp).clip(MaterialTheme.shapes.medium).clickable { chosen = v; versionSheet = false },
                shape = MaterialTheme.shapes.medium,
                color = if (v == chosen) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
            ) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(v.versionNumber, Modifier.weight(1f, fill = false), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            DetailChip(channelLabel(v.channel), good = v.channel == "release", warn = v.channel != "release")
                            if (v == recommended) DetailChip(tr(R.string.mod_recommended_tag), primary = true)
                            if (installedRecord?.versionId == v.versionId) DetailChip(tr(R.string.mod_installed_badge), good = true)
                        }
                        Text("${v.published.take(10)} · ${v.fileName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (v == chosen) Text("✓", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // Full-screen screenshot viewer
    if (shotIndex >= 0) {
        val shots = details?.screenshots.orEmpty()
        androidx.compose.ui.window.Dialog(onDismissRequest = { shotIndex = -1 }, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.92f)).clickable { shotIndex = -1 }) {
                val pager = androidx.compose.foundation.pager.rememberPagerState(initialPage = shotIndex.coerceIn(0, (shots.size - 1).coerceAtLeast(0))) { shots.size }
                androidx.compose.foundation.pager.HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
                    AsyncImage(model = shots[page], contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Fit, modifier = Modifier.fillMaxSize())
                }
                Text("${pager.currentPage + 1} / ${shots.size}", Modifier.align(Alignment.BottomCenter).padding(24.dp), color = Color.White)
            }
        }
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

@Composable
private fun DetailChip(text: String, primary: Boolean = false, good: Boolean = false, warn: Boolean = false) {
    val green = Color(0xFF2E9E5B)
    val amber = Color(0xFFD98A00)
    val bg = when {
        primary -> MaterialTheme.colorScheme.primaryContainer
        good -> green.copy(alpha = 0.15f)
        warn -> amber.copy(alpha = 0.18f)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val fg = when {
        primary -> MaterialTheme.colorScheme.onPrimaryContainer
        good -> green
        warn -> amber
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(shape = RoundedCornerShape(9.dp), color = bg) {
        Text(text, Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun DepRow(entry: ModPlanEntry, subtitle: String, trailing: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AsyncImage(model = entry.project?.iconUrl, contentDescription = null, modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)))
        Column(Modifier.weight(1f)) {
            Text(entry.project?.title ?: entry.version.projectId, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        trailing()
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
                    shape = MaterialTheme.shapes.large,
                    color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f).compositeOver(MaterialTheme.colorScheme.surfaceContainerLow) else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(Modifier.padding(start = 4.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Spacer(Modifier.width(10.dp))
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
                        androidx.compose.material3.Switch(
                            modifier = Modifier.padding(end = 8.dp),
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
