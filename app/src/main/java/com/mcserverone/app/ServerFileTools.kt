package com.mcserverone.app

import androidx.activity.compose.BackHandler
import kotlinx.coroutines.delay
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedContent

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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

private fun isServerInstanceLocked(instanceId: String): Boolean =
    ServerRuntimeState.activeInstanceId == instanceId &&
        (ServerRuntimeState.running || ServerRuntimeState.starting || ServerRuntimeState.process?.isAlive == true)

private fun locateInstanceFolder(context: Context, treeUri: Uri, folderName: String): DocumentFile {
    val root = DocumentFile.fromTreeUri(context, treeUri) ?: throw IOException("无法访问服务器存储位置")
    val app = root.findFile("MC Server One") ?: throw IOException("找不到 MC Server One 目录")
    val servers = app.findFile("servers") ?: throw IOException("找不到 servers 目录")
    return servers.findFile(folderName)?.takeIf { it.isDirectory }
        ?: throw IOException("找不到服务器实例目录：$folderName")
}

private fun resolveChildDirectory(root: DocumentFile, segments: List<String>): DocumentFile {
    var current = root
    segments.forEach { segment ->
        current = current.findFile(segment)?.takeIf { it.isDirectory }
            ?: throw IOException("目录不存在：$segment")
    }
    return current
}

private fun isEditableTextFile(name: String?): Boolean =
    name?.substringAfterLast('.', "")?.lowercase()?.let { it in setOf("txt", "properties", "json", "yml", "yaml", "conf", "cfg", "log", "md", "xml") } == true

private fun readDocumentText(context: Context, file: DocumentFile): String {
    if (file.length() > 1024L * 1024L) throw IOException("文件超过 1 MB，暂不支持在应用内编辑")
    return context.contentResolver.openInputStream(file.uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        ?: throw IOException("无法读取文件")
}

private fun resolveMinecraftPlayerUuid(context: Context, root: DocumentFile, playerName: String): String {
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
        if (connection.responseCode != 200) throw IOException("无法从 Mojang 查询玩家 UUID，请检查玩家名和网络连接")
        val id = connection.inputStream.bufferedReader(Charsets.UTF_8).use { JSONObject(it.readText()).getString("id") }
        if (id.length != 32) throw IOException("Mojang 返回的玩家 UUID 格式无效")
        return UUID.fromString("${id.substring(0, 8)}-${id.substring(8, 12)}-${id.substring(12, 16)}-${id.substring(16, 20)}-${id.substring(20)}").toString()
    } finally {
        connection.disconnect()
    }
}

private fun writeDocumentText(context: Context, file: DocumentFile, text: String) {
    context.contentResolver.openOutputStream(file.uri, "wt")?.use {
        it.write(text.toByteArray(Charsets.UTF_8))
        it.flush()
    } ?: throw IOException("无法打开文件进行写入")
}

private fun documentDisplayName(context: Context, uri: Uri): String {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) return cursor.getString(0) ?: "imported-file"
    }
    return uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':') ?: "imported-file"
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
    return result.sortedBy { it.name?.lowercase().orEmpty() }
}

internal suspend fun preloadServerSettingsFiles(context: Context, treeUri: Uri, folderName: String) {
    val key = serverSettingsCacheKey(treeUri, folderName)
    if (serverSettingsPreloadCache.containsKey(key)) return
    val cached = withContext(Dispatchers.IO) {
        val root = locateInstanceFolder(context, treeUri, folderName)
        CachedServerSettings(root, scanServerSettingsFiles(root))
    }
    serverSettingsPreloadCache[key] = cached
}

private fun configFileDescription(name: String): String = when (name.lowercase()) {
    "server.properties" -> "服务器基础参数：人数、难度、白名单、端口等"
    "ops.json" -> "操作员（OP）名单：拥有管理服务器权限的玩家"
    "whitelist.json" -> "白名单：只有名单中的玩家可以加入"
    "banned-players.json" -> "封禁玩家名单：禁止指定玩家加入"
    "banned-ips.json" -> "封禁 IP 名单：禁止指定网络地址连接"
    "bukkit.yml" -> "Bukkit 服务端设置"
    "spigot.yml" -> "Spigot 服务端设置"
    "paper-global.yml" -> "Paper 全局性能与功能设置"
    "paper-world-defaults.yml" -> "Paper 世界默认设置"
    "purpur.yml" -> "Purpur 扩展功能设置"
    "velocity.toml" -> "Velocity 代理服务器设置"
    else -> "服务端配置文件 · 点击查看和编辑"
}

private data class ServerFileEntry(val file: DocumentFile, val name: String, val isDirectory: Boolean, val size: Long)

private fun formatServerFileSize(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024L * 1024 -> String.format(java.util.Locale.US, "%.1f KB", bytes / 1024.0)
    else -> String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
}

@Composable
internal fun ServerFileManagerScreen(
    treeUri: Uri?,
    folderName: String,
    instanceId: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var root by remember(treeUri, folderName) { mutableStateOf<DocumentFile?>(null) }
    var path by remember(treeUri, folderName) { mutableStateOf<List<String>>(emptyList()) }
    var entries by remember { mutableStateOf<List<ServerFileEntry>>(emptyList()) }
    var entriesLoaded by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<DocumentFile?>(null) }
    val lastSelectedFile = remember { object { var value: DocumentFile? = null } }
    if (selected != null) lastSelectedFile.value = selected
    var preview by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var exportFile by remember { mutableStateOf<DocumentFile?>(null) }
    var searchQuery by remember(treeUri, folderName, path) { mutableStateOf("") }
    val fileListState = rememberLazyListState()
    val previewListState = rememberLazyListState()

    // Consume system Back inside the file manager before the parent screen handles navigation.
    BackHandler(enabled = selected != null || path.isNotEmpty()) {
        if (selected != null) {
            selected = null
        } else if (path.isNotEmpty()) {
            path = path.dropLast(1)
        }
    }

    LaunchedEffect(treeUri, folderName) {
        root = null; path = emptyList(); selected = null; preview = null
        if (treeUri != null) {
            try { root = withContext(Dispatchers.IO) { locateInstanceFolder(context, treeUri, folderName) }; error = null }
            catch (e: Exception) { error = e.message ?: "无法打开实例目录" }
        } else error = "请先选择服务器存储位置"
    }
    LaunchedEffect(root, path) {
        val base = root ?: return@LaunchedEffect
        entriesLoaded = false
        entries = emptyList()
        try {
            entries = withContext(Dispatchers.IO) {
                resolveChildDirectory(base, path).listFiles().map { file ->
                    val directory = file.isDirectory
                    ServerFileEntry(
                        file = file,
                        name = file.name.orEmpty(),
                        isDirectory = directory,
                        size = if (directory) 0L else file.length()
                    )
                }.sortedWith(compareBy<ServerFileEntry>({ !it.isDirectory }, { it.name.lowercase() }))
            }
            error = null
        } catch (e: Exception) { error = e.message ?: "读取目录失败" }
        entriesLoaded = true
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        val source = exportFile
        if (uri != null && source != null) {
            try {
                context.contentResolver.openInputStream(source.uri)?.use { input ->
                    context.contentResolver.openOutputStream(uri, "wt")?.use { output -> input.copyTo(output) }
                        ?: throw IOException("无法写入导出目标")
                } ?: throw IOException("无法读取源文件")
                error = "已导出：${source.name}"
            } catch (e: Exception) { error = e.message ?: "导出失败" }
        }
        exportFile = null
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(if (selected == null) "文件管理器" else selected?.name ?: "文件预览", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text("只读浏览 · 不会修改服务器文件", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f))
                }
                TextButton(onClick = {
                    if (selected != null) { selected = null; preview = null }
                    else if (path.isNotEmpty()) path = path.dropLast(1)
                    else onBack()
                }) { Text(if (selected != null || path.isNotEmpty()) "返回" else "关闭") }
            }
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
        ) {
            Text(
                text = "服务器  /  " + path.joinToString("  /  ").ifBlank { "根目录" },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2
            )
        }
        error?.let {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Text(it, Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onErrorContainer)
            }
        }

        AnimatedContent(
            targetState = if (selected != null) "preview:${selected?.uri}" else "directory:${path.joinToString("/")}",
            modifier = Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = {
                fadeIn(tween(140)) togetherWith fadeOut(tween(90))
            },
            label = "nested-page-transition"
        ) { page ->
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (page.startsWith("directory:")) {
            if (root == null) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator()
                        Text("正在打开服务器目录…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else if (entriesLoaded && entries.isEmpty()) {
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("📂", style = MaterialTheme.typography.headlineLarge)
                        Text("这个文件夹是空的", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text("服务器文件和世界数据会显示在这里。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                label = { Text("搜索当前目录") },
                placeholder = { Text("输入文件名或文件夹名") }
            )
            val visibleEntries = entries.filter { it.name.contains(searchQuery, ignoreCase = true) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("目录内容", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("${visibleEntries.size} 项", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            LazyColumn(state = fileListState, modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(visibleEntries, key = { it.file.uri.toString() }, contentType = { if (it.isDirectory) "directory" else "file" }) { entry ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable {
                            if (entry.isDirectory) { path = path + entry.name; searchQuery = "" } else { preview = null; selected = entry.file }
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(42.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(if (entry.isDirectory) "📁" else "📄", style = MaterialTheme.typography.titleLarge)
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(entry.name, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Text(if (entry.isDirectory) "文件夹" else formatServerFileSize(entry.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (entry.isDirectory) {
                                Text("打开  ›", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            } else {
                                TextButton(onClick = { exportFile = entry.file; exportLauncher.launch(entry.name) }) { Text("导出") }
                            }
                        }
                    }
                }
            }
        } else {
            val shownFile = selected ?: lastSelectedFile.value
            LaunchedEffect(selected) {
                val file = selected ?: return@LaunchedEffect
                val extension = file.name?.substringAfterLast('.', "")?.lowercase()
                preview = if (extension in setOf("txt", "properties", "json", "yml", "yaml", "conf", "cfg", "log", "md", "xml")) {
                    try { withContext(Dispatchers.IO) { if (file.length() > 256L * 1024L) null else readDocumentText(context, file) } }
                    catch (e: Exception) { error = e.message ?: "读取失败"; null }
                } else null
            }
            if (preview != null) {
                LazyColumn(state = previewListState, modifier = Modifier.weight(1f).fillMaxWidth()) {
                    item { Text(preview.orEmpty(), style = MaterialTheme.typography.bodySmall, maxLines = 3000, modifier = Modifier.padding(8.dp)) }
                }
            } else Text("此文件类型不支持预览，或文件超过 256 KB。可导出后使用其他应用查看。", color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = { exportFile = shownFile; exportLauncher.launch(shownFile?.name ?: "server-file") }, modifier = Modifier.fillMaxWidth()) {
                Text("导出文件")
            }
            }
        }
        }
    }
}

private val configKeyTranslations = mapOf(
    // Vanilla server.properties
    "motd" to "服务器描述（显示在服务器列表）",
    "server-port" to "服务器端口（默认 25565）",
    "server-ip" to "服务器绑定地址（通常留空）",
    "max-players" to "最大玩家人数",
    "online-mode" to "正版身份验证",
    "white-list" to "启用白名单",
    "whitelist" to "启用白名单",
    "enforce-whitelist" to "强制执行白名单",
    "difficulty" to "游戏难度",
    "gamemode" to "默认游戏模式",
    "force-gamemode" to "强制玩家使用默认模式",
    "level-name" to "世界存档文件夹名称",
    "level-seed" to "世界生成种子",
    "level-type" to "世界生成类型",
    "generate-structures" to "生成村庄等建筑",
    "view-distance" to "玩家视距（区块）",
    "simulation-distance" to "实体模拟距离（区块）",
    "spawn-protection" to "出生点保护半径",
    "pvp" to "允许玩家互相攻击",
    "allow-flight" to "允许飞行（防止误踢）",
    "allow-nether" to "允许进入下界",
    "enable-command-block" to "启用命令方块",
    "enable-rcon" to "启用远程控制台",
    "rcon.password" to "远程控制台密码（请勿泄露）",
    "rcon.port" to "远程控制台端口",
    "enable-query" to "启用服务器查询协议",
    "query.port" to "查询协议端口",
    "spawn-animals" to "生成动物",
    "spawn-monsters" to "生成敌对生物",
    "spawn-npcs" to "生成村民等 NPC",
    "hardcore" to "启用极限模式",
    "resource-pack" to "资源包下载地址",
    "resource-pack-sha1" to "资源包 SHA-1 校验值",
    "require-resource-pack" to "强制玩家使用资源包",
    "player-idle-timeout" to "挂机超时踢出时间（分钟）",
    "op-permission-level" to "管理员默认权限等级",
    "function-permission-level" to "函数权限等级",
    "network-compression-threshold" to "网络数据压缩阈值",
    "max-world-size" to "世界最大边界",
    "max-tick-time" to "单刻最长执行时间",
    "enable-status" to "允许显示服务器状态",
    "hide-online-players" to "隐藏在线玩家列表",
    "prevent-proxy-connections" to "阻止代理连接",
    "accepts-transfers" to "允许玩家转移到其他服务器",
    "use-native-transport" to "使用原生网络传输",
    "enable-jmx-monitoring" to "启用 JMX 监控",
    "sync-chunk-writes" to "同步写入区块数据",
    "entity-broadcast-range-percentage" to "实体广播范围比例",
    "rate-limit" to "玩家连接频率限制",
    "text-filtering-config" to "聊天文本过滤配置",
    "initial-disabled-packs" to "默认禁用的数据包",
    "initial-enabled-packs" to "默认启用的数据包",
    "enforce-secure-profile" to "强制安全玩家档案",
    "log-ips" to "在日志中记录玩家 IP",
    "pause-when-empty-seconds" to "无人在线时暂停计时的等待秒数",
    "broadcast-console-to-ops" to "向管理员广播控制台消息",
    "broadcast-rcon-to-ops" to "向管理员广播远程控制台消息",
    "previews-chat" to "启用聊天预览",
    // Paper / Spigot / Bukkit / proxy YAML
    "enabled" to "启用此功能",
    "velocity" to "Velocity 代理设置",
    "bungeecord" to "启用 BungeeCord 支持",
    "secret" to "代理转发密钥（请勿泄露）",
    "forwarding" to "玩家信息转发模式",
    "compression-threshold" to "网络压缩阈值",
    "max-joins-per-tick" to "每游戏刻允许加入的最大人数",
    "per-player-mob-spawns" to "按玩家计算生物生成上限",
    "entity-activation-range" to "实体激活距离",
    "despawn-ranges" to "生物消失距离",
    "spawn-limits" to "各类生物生成数量上限",
    "merge-radius" to "掉落物与经验球合并范围",
    "mob-spawn-range" to "生物生成范围",
    "hopper" to "漏斗性能设置",
    "anti-xray" to "反矿透设置",
    "use-alternative-luck-formula" to "使用替代幸运公式",
    "fix-climbing-bypassing-cramming-rule" to "修复攀爬绕过实体挤压限制",
    "log-player-ip-addresses" to "记录玩家 IP 地址",
    "announce-advancements" to "广播玩家进度",
    "disable-elytra-movement-check" to "关闭鞘翅移动检查",
    "max-auto-save-chunks-per-tick" to "每游戏刻自动保存区块上限",
    "chunk-loading" to "区块加载设置",
    "chunks-per-tick" to "每游戏刻处理区块数",
    "default" to "默认配置",
    "world-settings" to "世界相关设置",
    "messages" to "服务器消息文本",
    "settings" to "常规设置",
    "misc" to "杂项设置",
    "performance" to "性能设置",
    "security" to "安全设置",
    "proxies" to "代理服务器设置",
    "commands" to "命令设置",
    "config-version" to "配置文件版本（请勿随意修改）",
    // ops.json / whitelist.json / user cache
    "uuid" to "玩家 UUID",
    "name" to "玩家名称",
    "ops" to "操作员（OP）：拥有管理服务器权限的玩家名单",
    "op" to "操作员：拥有服务器管理权限的玩家",
    "whitelist" to "白名单：仅允许名单中的玩家加入",
    "banned-players" to "封禁玩家名单：禁止指定玩家加入",
    "banned-ips" to "封禁 IP 名单：禁止指定网络地址连接",
    "players" to "玩家列表",
    "operators" to "操作员列表",
    "level" to "管理员权限等级",
    "bypassesplayerlimit" to "可绕过服务器人数限制",
    "permission-level" to "权限等级",
    "expireson" to "缓存过期时间"
)
private fun translatedConfigKey(key: String): String {
    val raw = key.trim().trim('"')
    return configKeyTranslations.entries.firstOrNull { it.key.equals(raw, ignoreCase = true) }?.value ?: raw
}

@Composable
internal fun ServerSettingsScreen(
    treeUri: Uri?,
    folderName: String,
    instanceId: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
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
        val current = message
        if (current != null && current.startsWith("已")) {
            delay(1600)
            if (message == current) message = null
        }
    }

    // Return from the configuration editor to the settings list first.
    BackHandler(enabled = selected != null) {
        selected = null
    }

    LaunchedEffect(treeUri, folderName) {
        if (root == null && treeUri != null) {
            try { root = withContext(Dispatchers.IO) { locateInstanceFolder(context, treeUri, folderName) } }
            catch (e: Exception) { message = e.message ?: "无法读取实例目录" }
        } else if (treeUri == null) message = "请先选择服务器存储位置"
    }
    LaunchedEffect(root, refresh) {
        val base = root
        if (base != null) {
            isLoadingSettings = files.isEmpty()
            try {
                val discovered = withContext(Dispatchers.IO) { scanServerSettingsFiles(base) }
                files = discovered
                treeUri?.let { serverSettingsPreloadCache[serverSettingsCacheKey(it, folderName)] = CachedServerSettings(base, discovered) }
            } catch (e: Exception) { message = e.message ?: "读取配置文件失败" }
            finally { isLoadingSettings = false }
        }
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(if (selected == null) "服务器设置" else selected?.name ?: "配置编辑", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            TextButton(onClick = { if (selected != null) selected = null else onBack() }) { Text("返回") }
        }
        Text("仅显示可识别的服务端配置；server-info 等运行信息文件不会列出。普通配置修改后请手动保存，名单添加和移除会立即保存。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (locked) Text("当前服务器正在启动或在线，配置已锁定为只读。停止服务器后才能修改。", color = MaterialTheme.colorScheme.error)
        message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = if (it.startsWith("已")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error) }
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
                        Text("正在读取配置文件…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else if (files.isEmpty()) {
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("还没有找到配置文件", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text("安装服务端核心后，server.properties、ops.json、whitelist.json 等文件会显示在这里。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            LazyColumn(state = settingsListState, modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(files, key = { it.uri.toString() }) { file ->
                    Card(Modifier.fillMaxWidth().clickable {
                        try {
                            draft = readDocumentText(context, file)
                            selected = file
                            message = null
                        } catch (e: Exception) { message = e.message ?: "读取失败" }
                    }) {
                        Column(Modifier.fillMaxWidth().padding(14.dp)) {
                            Text(file.name ?: "未命名配置", fontWeight = FontWeight.SemiBold)
                            Text(configFileDescription(file.name.orEmpty()), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(file.uri.path?.substringAfterLast("/") ?: "实例配置文件", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                        }
                    }
                }
            }
            OutlinedButton(onClick = { refresh++ }, modifier = Modifier.fillMaxWidth()) { Text("刷新配置文件") }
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
                    Text(if (isIpList) "输入要封禁的 IP 地址" else "输入玩家名称", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = playerNameInput,
                            onValueChange = { playerNameInput = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            label = { Text(if (isIpList) "IP 地址" else "玩家名称") },
                            placeholder = { Text(if (isIpList) "例如 192.168.1.10" else "输入 Minecraft 玩家名") },
                            enabled = !locked && !addingPlayer
                        )
                        Button(
                            enabled = !locked && !addingPlayer && validListJson && playerNameInput.isNotBlank(),
                            onClick = {
                                val value = playerNameInput.trim()
                                if (!isIpList && !value.matches(Regex("[A-Za-z0-9_]{1,16}"))) {
                                    message = "玩家名格式无效（仅支持 1–16 位字母、数字和下划线）"
                                } else {
                                    if (entries.any { (if (isIpList) it.optString("ip") else it.optString("name")).equals(value, ignoreCase = true) }) {
                                        message = "该条目已经存在"
                                    } else {
                                    addingPlayer = true
                                    scope.launch {
                                        try {
                                            val uuid = if (isIpList) "" else withContext(Dispatchers.IO) { resolveMinecraftPlayerUuid(context, root ?: throw IOException("实例目录不可用"), value) }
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
                                            message = "已添加"
                                        } catch (e: Exception) {
                                            message = e.message ?: "添加失败"
                                        } finally { addingPlayer = false }
                                    }
                                    }
                                }
                            }
                        ) { Text(if (addingPlayer) "查询中" else "添加") }
                    }
                    Text(
                        if (!validListJson) "此 JSON 文件格式有误。为避免覆盖原内容，暂时禁止添加或移除；请先修复文件格式。"
                        else "当前共 ${entries.size} 条。添加或移除会立即写入文件。",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (validListJson) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
                    )
                    LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(entries.indices.toList(), key = { index -> "${index}-${entries[index].optString("uuid")}-${entries[index].optString("ip")}" }) { index ->
                            val item = entries[index]
                            val displayName = item.optString("name").ifBlank { item.optString("ip", "未知条目") }
                            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(displayName, fontWeight = FontWeight.SemiBold)
                                        val detail = if (isIpList) item.optString("source") else item.optString("uuid")
                                        if (detail.isNotBlank()) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (selectedName == "ops.json") Text("权限等级：${item.optInt("level", 4)}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    TextButton(enabled = !locked && validListJson, onClick = {
                                        val updated = JSONArray()
                                        entries.forEachIndexed { i, entry -> if (i != index) updated.put(entry) }
                                        val updatedText = updated.toString(2)
                                        try {
                                            if (isServerInstanceLocked(instanceId)) throw IOException("服务器已启动或在线，禁止修改配置")
                                            writeDocumentText(context, sel!!, updatedText)
                                            draft = updatedText
                                            message = "已移除"
                                        } catch (e: Exception) {
                                            message = e.message ?: "移除失败"
                                        }
                                    }) { Text("移除", color = MaterialTheme.colorScheme.error) }
                                }
                            }
                        }
                    }
                }
            } else if (sel?.name?.substringAfterLast('.', "")?.lowercase()?.let { it in setOf("properties", "yml", "yaml", "conf", "cfg", "txt") } == true) {
                val lines = draft.split("\n")
                LazyColumn(state = settingsEditorListState, modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(lines.indices.toList(), key = { it }) { index ->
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
                                        var expanded by remember(draft, index) { mutableStateOf(false) }
                                        val choices = listOf("peaceful" to "和平", "easy" to "简单", "normal" to "普通", "hard" to "困难")
                                        Box {
                                            OutlinedButton(
                                                enabled = !locked,
                                                onClick = { expanded = true },
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(14.dp)
                                            ) {
                                                Text(choices.firstOrNull { it.first.equals(displayValue, true) }?.second ?: displayValue)
                                            }
                                            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                                choices.forEach { (value, label) ->
                                                    DropdownMenuItem(
                                                        text = { Text(label) },
                                                        onClick = {
                                                            val updated = lines.toMutableList()
                                                            updated[index] = line.substring(0, separator + 1) + " " + value + inlineComment
                                                            draft = updated.joinToString("\n")
                                                            expanded = false
                                                        }
                                                    )
                                                }
                                            }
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
                                            label = { Text("配置值") },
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
                    label = { Text("配置文件内容") }, minLines = 10, shape = RoundedCornerShape(16.dp)
                )
            }
            if (!isPlayerList) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = !locked, onClick = {
                        try {
                            if (isServerInstanceLocked(instanceId)) throw IOException("服务器已启动或在线，禁止修改配置")
                            writeDocumentText(context, sel!!, draft)
                            message = "已保存到 ${sel?.name}"
                        } catch (e: Exception) { message = e.message ?: "保存失败" }
                    }) { Text("保存") }
                    OutlinedButton(onClick = {
                        try { draft = readDocumentText(context, sel!!); message = "已重新载入磁盘内容" }
                        catch (e: Exception) { message = e.message }
                    }) { Text("重新载入") }
                }
            }
            }
        }
        }
    }
}
