@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.mcserverone.app

import android.net.Uri
import com.mcserverone.app.ui.BottomSelectionSheet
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
    "release" -> "正式版"
    "beta" -> "测试版"
    else -> "早期版"
}

private fun formatCount(n: Long): String = when {
    n >= 100_000_000 -> "%.1f 亿".format(n / 100_000_000.0)
    n >= 10_000 -> "%.1f 万".format(n / 10_000.0)
    else -> n.toString()
}

@Composable
internal fun ModManagerScreen(
    treeUri: Uri?,
    folderName: String,
    core: String,
    mcVersion: String?,
    serverRunning: Boolean,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { ModRepository(BuildConfig.CURSEFORGE_API_KEY).also { it.downloadMode = context.getSharedPreferences("download_settings", android.content.Context.MODE_PRIVATE).getString("mod_source", "auto") ?: "auto" } }
    val loaders = remember(core) { modLoadersFor(core).orEmpty() }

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
            serverDir = withContext(Dispatchers.IO) { resolveServerDirectory(context, treeUri ?: throw java.io.IOException("请先选择服务器存储位置"), folderName) }
            dirError = null
        } catch (e: Exception) {
            dirError = e.message ?: "无法打开实例目录"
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
        } catch (e: Exception) {
            searchError = "搜索失败：${e.message ?: "网络错误"}"
            if (offset == 0) results.clear()
            canLoadMore = false
        } finally {
            loading = false
        }
    }

    LaunchedEffect(source, submittedQuery, mcVersion, tab, category) {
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

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("模组下载", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(
                        "$core · Minecraft ${mcVersion ?: "未知"} · 仅显示严格匹配的模组",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                    )
                }
                TextButton(onClick = onBack) { Text("返回") }
            }
        }

        if (mcVersion == null) {
            Text("这个实例还没有安装核心，请先下载服务端核心后再安装模组。", color = MaterialTheme.colorScheme.error)
            return@Column
        }
        dirError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (serverRunning) {
            Text("服务器正在运行，新安装或删除的模组需要重启服务器后才会生效。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            listOf("browse" to "浏览", "installed" to "已安装").forEach { (id, label) ->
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
            placeholder = { Text("搜索模组（留空显示热门）") },
            leadingIcon = { androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.Search, contentDescription = null) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { submittedQuery = queryText.trim(); kbM?.hide() }),
            trailingIcon = { TextButton(onClick = { submittedQuery = queryText.trim() }) { Text("搜索") } },
            shape = MaterialTheme.shapes.large
        )
        val modPrefs = remember { context.getSharedPreferences("download_settings", android.content.Context.MODE_PRIVATE) }
        var modMode by remember { mutableStateOf(modPrefs.getString("mod_source", "auto") ?: "auto") }
        repo.downloadMode = modMode
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("下载源", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            listOf("auto" to "推荐", "mirror" to "镜像", "official" to "官方").forEach { (id, label) ->
                androidx.compose.material3.FilterChip(
                    selected = modMode == id,
                    onClick = { modMode = id; repo.downloadMode = id; modPrefs.edit().putString("mod_source", id).apply() },
                    label = { Text(label) }
                )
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
                            Text(if (enabled) s.label else "${s.label}（不可用）", style = MaterialTheme.typography.labelMedium, maxLines = 1)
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
                    Text(category?.label ?: "全部类型", maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.ArrowDropDown, contentDescription = "选择模组类型")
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
                    Text("CurseForge 无法区分仅客户端模组，安装前请确认模组支持服务端。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState, verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                    Text("${formatCount(project.downloads)} 次下载", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    item {
                        when {
                            loading -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 8.dp))
                            results.isEmpty() && searchError == null -> Text("没有找到适配 $core / Minecraft $mcVersion 的模组。", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp))
                        }
                    }
                }
            }
        }
        if (categorySheet) {
            BottomSelectionSheet(
                title = "选择模组类型",
                subtitle = "筛选适配当前 Minecraft 版本的模组",
                onDismiss = { categorySheet = false }
            ) {
                items(
                    listOf<ModCategory?>(null) + categories,
                    key = { it?.id ?: "__all_categories__" }
                ) { option ->
                    val selected = category?.id == option?.id
                    Surface(
                        onClick = {
                            category = option
                            categorySheet = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(option?.label ?: "全部类型", fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                            if (selected) Text("✓", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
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
    var failure by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(project.id) {
        try {
            val list = withContext(Dispatchers.IO) { repo.versionsFor(project.source, project.id, mcVersion, loaders) }
            versions = list
            chosen = repo.recommended(list)
        } catch (e: Exception) {
            versionError = "读取版本失败：${e.message ?: "网络错误"}"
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
        } catch (e: Exception) {
            versionError = "分析前置模组失败：${e.message ?: "网络错误"}"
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
            TextButton(onClick = onBack, enabled = !installing) { Text("返回") }
        }
        Text(project.summary, color = MaterialTheme.colorScheme.onSurfaceVariant)
        versionError?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        val list = versions
        if (list == null) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            return@Column
        }
        if (list.isEmpty()) {
            Text("没有与 Minecraft $mcVersion 和当前核心严格匹配的版本，无法安装。", color = MaterialTheme.colorScheme.error)
            return@Column
        }

        val recommended = remember(list) { repo.recommended(list) }
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val c = chosen
                Text(if (c != null && c == recommended) "推荐版本" else "已选版本", style = MaterialTheme.typography.labelLarge)
                Text(c?.versionNumber ?: "-", fontWeight = FontWeight.SemiBold)
                Text(
                    "${c?.fileName.orEmpty()} · ${channelLabel(c?.channel ?: "release")}" +
                        if (c != null && c.channel != "release") " · 没有正式版，使用较新的非正式版本" else "",
                    style = MaterialTheme.typography.bodySmall
                )
                TextButton(onClick = { showAll = !showAll }, enabled = !installing) { Text(if (showAll) "收起其他版本" else "选择其他版本（${list.size}）") }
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
            Text("正在分析前置模组…", style = MaterialTheme.typography.bodySmall)
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        val p = plan
        if (p != null) {
            if (p.required.isNotEmpty()) {
                Text("必要前置模组（将自动一并安装）", fontWeight = FontWeight.SemiBold)
                p.required.forEach { e ->
                    Text("• ${e.project?.title ?: e.version.projectId} ${e.version.versionNumber}（${channelLabel(e.version.channel)}）", style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                Text("无需额外的必要前置模组（或已安装）。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (p.optional.isNotEmpty()) {
                Text("可选推荐模组（默认不安装）", fontWeight = FontWeight.SemiBold)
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
        if (serverRunning) Text("服务器正在运行，安装后需重启才会加载。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        if (installing) {
            status?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        } else status?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }

        Button(
            enabled = !installing && !planLoading && p != null && serverDir != null,
            onClick = {
                val dir = serverDir ?: return@Button
                val current = p ?: return@Button
                installing = true
                failure = null
                scope.launch {
                    val queue = buildList {
                        add(ModPlanEntry(project, current.main))
                        addAll(current.required)
                        addAll(current.optional.filter { optionalChecked[it.version.projectId] == true })
                    }
                    try {
                        withContext(Dispatchers.IO) {
                            queue.forEachIndexed { index, entry ->
                                status = "正在下载 ${index + 1}/${queue.size}：${entry.version.fileName}"
                                progress = 0f
                                repo.download(entry.version, File(dir, "mods")) { progress = it }
                                recordInstalledMod(
                                    dir,
                                    InstalledModRecord(
                                        entry.version.source.name, entry.version.projectId, entry.version.versionId,
                                        entry.project?.title ?: entry.version.fileName, entry.version.fileName
                                    )
                                )
                            }
                        }
                        status = "已安装 ${queue.size} 个模组到 mods 目录。"
                        onInstalled()
                    } catch (e: Exception) {
                        failure = e.message ?: "安装失败"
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
            Text(if (extra > 0) "安装（含 $extra 个前置/推荐模组）" else "安装")
        }
        Spacer(Modifier.height(12.dp))
    }

    failure?.let { message ->
        AlertDialog(
            onDismissRequest = { failure = null },
            title = { Text("安装失败") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { failure = null }) { Text("知道了") } }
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
            AppSnackbar.show(if (found.isEmpty()) "所有可检查的模组都是最新的" else "发现 ${found.size} 个可更新的模组")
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
                            repo.applyUpdate(u, dir, mcVersion, loaders) { text, p -> status = "更新 ${done + 1}/${targets.size}：$text"; progress = p }
                            done++
                        } catch (e: Exception) {
                            failed.add("${u.record.title}：${e.message ?: "失败"}")
                        }
                    }
                }
            } finally {
                busy = false
                status = null
                selectMode = false
                selected.clear()
                updates.clear()
                if (failed.isEmpty()) AppSnackbar.show("已更新 $done 个模组") else message = "已更新 $done 个模组，${failed.size} 个失败：\n" + failed.joinToString("\n")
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
                            Icon(Icons.Filled.Close, contentDescription = "退出")
                        }
                        Text("已选择 ${selected.size} 项", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        TextButton(onClick = { val vis = rows.filter { search.isBlank() || it.fileName.contains(search.trim(), true) || (it.record?.title?.contains(search.trim(), true) == true) }.map { it.fileName }; if (selected.containsAll(vis) && vis.isNotEmpty()) selected.removeAll(vis.toSet()) else { vis.forEach { if (it !in selected) selected.add(it) } } }, enabled = !busy) { Text("全选") }
                        TextButton(onClick = { runUpdates(selected.mapNotNull { updates[it] }) }, enabled = !busy && selected.any { it in updates }) { Text("更新") }
                        IconButton(onClick = { confirmDelete = true }, enabled = !busy && selected.isNotEmpty()) {
                            Icon(Icons.Filled.Delete, contentDescription = "删除", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = search, onValueChange = { search = it }, singleLine = true,
                placeholder = { Text("搜索已安装模组") },
                shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f)
            )
            OutlinedButton(onClick = { scope.launch { checkUpdates() } }, enabled = !checking && !busy) {
                Text(if (checking) "检查中…" else if (updates.isNotEmpty()) "可更新 ${updates.size}" else "检查更新")
            }
            IconButton(
                onClick = { if (selectMode) { selectMode = false; selected.clear() } else { selected.clear(); selectMode = true } },
                enabled = (rows.isNotEmpty() || selectMode) && !busy
            ) {
                Icon(Icons.Filled.Menu, contentDescription = "选择模式", tint = MaterialTheme.colorScheme.onSurfaceVariant)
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
            Text("mods 目录里还没有模组。", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp))
        }
        val shownRows = rows.filter { search.isBlank() || it.fileName.contains(search.trim(), true) || (it.record?.title?.contains(search.trim(), true) == true) }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                (if (row.record != null) row.fileName else "手动添加，无法检查更新") + if (row.enabled) "" else " · 已停用",
                                style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (update != null) Text("可更新 → ${update.latest.versionNumber}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        if (!selectMode && update != null) TextButton(onClick = { runUpdates(listOf(update)) }, enabled = !busy) { Text("更新") }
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
            title = { Text("删除模组") },
            text = { Text("确定删除选中的 ${selected.size} 个模组吗？被它们依赖的其他模组可能无法启动。") },
            confirmButton = {
                TextButton(onClick = {
                    serverDir?.let { dir -> selected.toList().forEach { removeInstalledMod(dir, it) } }
                    selected.clear()
                    selectMode = false
                    confirmDelete = false
                    onChanged()
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false; if (!selectMode) selected.clear() }) { Text("取消") } }
        )
    }
}
