package com.mcserverone.app

import android.content.SharedPreferences
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.Spacer
import kotlinx.coroutines.delay
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


private enum class TunnelPage { Main, Provider, Tunnels }

@Composable
internal fun TunnelScreen(
    prefs: SharedPreferences,
    instanceId: String?,
    instanceName: String,
    onPickServer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var page by remember { mutableStateOf(TunnelPage.Main) }
    // One provider is in use at a time; credentials, client and tunnel selection are kept per provider.
    var providerId by remember { mutableStateOf(currentProviderId(prefs)) }
    val provider = TunnelProviders.get(providerId)
    var key by remember(providerId) { mutableStateOf(loadTunnelKey(prefs, providerId)) }
    val serverPort = remember(instanceId) { currentServerPort(context) }
    // Tunnel selection is bound to the server; credentials and the frpc client are shared.
    var ids by remember(instanceId, providerId) { mutableStateOf(loadTunnelIds(prefs, instanceId, providerId)) }
    var url by remember(providerId) { mutableStateOf(prefs.getString(tunnelUrlPref(providerId), "").orEmpty()) }
    var showKey by remember { mutableStateOf(false) }
    var installed by remember(providerId) { mutableStateOf(frpcFile(context, providerId).let { it.isFile && it.canExecute() }) }
    var working by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(-1f) }
    fun verifiedId(k: String) = "$providerId|$k"
    val cacheHit = TunnelState.verifiedKey != null && TunnelState.verifiedKey == verifiedId(key)
    var tunnels by remember(providerId) { mutableStateOf<List<TunnelInfo>?>(if (cacheHit) TunnelState.cachedTunnels else null) }
    var loadingTunnels by remember { mutableStateOf(false) }
    var tunnelError by remember { mutableStateOf<String?>(null) }
    // null = not verified yet, true = the provider accepted the key, false = rejected
    var keyValid by remember(providerId) { mutableStateOf<Boolean?>(if (cacheHit) true else null) }
    var checkId by remember { mutableStateOf(0) }
    var keyDialog by remember { mutableStateOf(false) }
    var auto by remember { mutableStateOf(prefs.getBoolean(TUNNEL_AUTO_PREF, false)) }
    var logFullscreen by remember { mutableStateOf(false) }
    val running = TunnelState.running
    val idList = ids.split(',', '，', ' ').filter { it.isNotBlank() }
    val ready = instanceId != null && installed && key.isNotBlank() && keyValid != false && idList.isNotEmpty()
    val green = Color(0xFF2E9E5B)

    BackHandler(enabled = page != TunnelPage.Main) { page = TunnelPage.Main }

    fun runInstall(block: suspend () -> String) {
        if (working) return
        working = true; progress = -1f
        scope.launch {
            val r = runCatching { withContext(Dispatchers.IO) { block() } }
            working = false
            installed = frpcFile(context, providerId).let { it.isFile && it.canExecute() }
            AppSnackbar.show(if (r.isSuccess) "frpc 已就绪 " + r.getOrNull().orEmpty() else "失败：${r.exceptionOrNull()?.message}")
        }
    }

    fun refreshTunnels() {
        val k = key
        val p = provider
        if (k.isBlank()) return
        val myCheck = ++checkId
        loadingTunnels = true; tunnelError = null
        scope.launch {
            val result = withContext(Dispatchers.IO) { p.check(k) }
            // A newer check (for example after the key was changed) supersedes this one.
            if (myCheck != checkId) return@launch
            loadingTunnels = false
            when (result) {
                is KeyCheck.Valid -> {
                    keyValid = true
                    TunnelState.verifiedKey = verifiedId(k); TunnelState.cachedTunnels = result.tunnels
                    tunnels = result.tunnels
                    TunnelState.warning = portMismatchWarning(serverPort, result.tunnels, ids.split(',', '，', ' ').filter { x -> x.isNotBlank() }, p.displayName)
                }
                KeyCheck.Invalid -> { keyValid = false; tunnels = null; tunnelError = "${p.keyLabel}无效，请重新设置"; TunnelState.verifiedKey = null; TunnelState.cachedTunnels = null }
                is KeyCheck.Failed -> tunnelError = result.message
            }
        }
    }
    // Whenever the key changes, forget everything that belonged to the old one, then verify the new key.
    LaunchedEffect(providerId, key) {
        if (key.isNotBlank() && verifiedId(key) == TunnelState.verifiedKey && keyValid == true) return@LaunchedEffect // already verified in this session
        tunnels = null; tunnelError = null; keyValid = null
        if (key.isNotBlank()) refreshTunnels() else { checkId++; loadingTunnels = false }
    }
    // Another server has its own selection, so its port check starts over.
    LaunchedEffect(instanceId, tunnels) {
        TunnelState.warning = tunnels?.let { portMismatchWarning(serverPort, it, idList, provider.displayName) }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runInstall { importFrpc(context, providerId, uri) { progress = it } }
    }

    fun openSakuraSite() {
        runCatching {
            context.startActivity(
                android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(provider.siteUrl))
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.onFailure { AppSnackbar.show("无法打开浏览器，请手动访问 ${provider.siteUrl}") }
    }

    val keyStatus = when { key.isBlank() -> "未配置${provider.keyLabel}"; keyValid == false -> "${provider.keyLabel}无效"; keyValid == true -> "${provider.keyLabel}有效"; else -> "正在验证…" }
    val tunnelSummary = when {
        instanceId == null -> "请先创建一个服务器实例"
        idList.isEmpty() -> "这台服务器还没有选择隧道"
        ids == PASTED_CONFIG_IDS -> "使用已粘贴的配置文件"
        else -> "已选 ${idList.size} 条" + (tunnels?.let { all -> "：" + all.filter { it.id.toString() in idList }.joinToString("、") { it.name.ifBlank { "#${it.id}" } } } ?: "")
    }

    @Composable
    fun SubHeader(title: String, trailing: (@Composable () -> Unit)? = null) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            trailing?.invoke()
            TextButton(onClick = { page = TunnelPage.Main }) { Text("返回 ›") }
        }
    }

    @Composable
    fun Banners() {
        TunnelState.warning?.let { warning ->
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("请检查端口", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onTertiaryContainer)
                    Text(warning, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
                }
            }
        }
        TunnelState.problem?.let { problem ->
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("连接出现问题", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onErrorContainer)
                    Text(problem, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!running) Button(onClick = { TunnelService.start(context, instanceId) }, enabled = ready) { Text("重试") }
                        OutlinedButton(onClick = { TunnelState.setProblem(null) }) { Text("忽略") }
                    }
                }
            }
        }
    }

    @Composable
    fun Console() {
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Surface(
                        shape = androidx.compose.foundation.shape.CircleShape,
                        color = if (TunnelState.status == "已连接") green else if (running) Color(0xFFE0A030) else MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(10.dp)
                    ) {}
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text("控制台", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(TunnelState.status, style = MaterialTheme.typography.bodySmall, color = if (TunnelState.status == "已连接") green else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(
                        onClick = { if (running) TunnelService.stop(context) else TunnelService.start(context, instanceId) },
                        enabled = running || (ready && !working),
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = if (running) MaterialTheme.colorScheme.error else green, contentColor = Color.White
                        )
                    ) { Text(if (running) "停止" else "启动") }
                }
                if (running && TunnelState.boundInstanceId != null && TunnelState.boundInstanceId != instanceId) {
                    val other = prefs.getString("instance_name_${TunnelState.boundInstanceId}", TunnelState.boundInstanceId) ?: ""
                    Text("当前运行的是「$other」的隧道，停止后才能启动这台服务器的隧道。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                if (!running && !ready) {
                    // Say exactly what is missing and jump to where it is fixed.
                    @Composable
                    fun Missing(text: String, action: String, onClick: () -> Unit) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            TextButton(onClick = onClick) { Text(action) }
                        }
                    }
                    if (instanceId == null) Missing("还没有服务器实例", "选择服务器", onPickServer)
                    if (!installed) Missing("还没有安装 frpc 客户端", "去安装") { page = TunnelPage.Provider }
                    if (key.isBlank()) Missing("还没有设置${provider.keyLabel}", "去设置") { keyDialog = true }
                    else if (keyValid == false) Missing("${provider.keyLabel}无效", "修改") { keyDialog = true }
                    if (instanceId != null && idList.isEmpty()) Missing("这台服务器还没有选择隧道", "去选择") { page = TunnelPage.Tunnels }
                }
                TunnelState.addresses.forEach { addr ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(addr, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        TextButton(onClick = {
                            copyToClipboard(context, "address", addr)
                            AppSnackbar.show("已复制")
                        }) { Text("复制") }
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("随服务器自动启停", fontWeight = FontWeight.SemiBold)
                        Text("服务器启动时自动连接，停止后自动断开", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    androidx.compose.material3.Switch(checked = auto, onCheckedChange = { auto = it; TunnelState.autoEnabled = it; prefs.edit().putBoolean(TUNNEL_AUTO_PREF, it).apply() })
                }
                androidx.compose.material3.Surface(
                    onClick = { logFullscreen = true },
                    shape = RoundedCornerShape(12.dp), color = Color(0xFF121314), modifier = Modifier.fillMaxWidth()
                ) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            TunnelState.log.lastOrNull() ?: "暂无日志", Modifier.weight(1f), maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            color = Color(0xFF8FE3A0), fontSize = 11.sp, fontFamily = FontFamily.Monospace
                        )
                        Text("日志 ⛶", color = Color(0xFFDDE6F0), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }

    @Composable
    fun NavCard(title: String, summary: String, badge: String? = null, onClick: () -> Unit) {
        Card(Modifier.fillMaxWidth().clickable(onClick = onClick), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
            Row(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        if (badge != null) androidx.compose.material3.Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                            Text(badge, Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                    Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                }
                Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    @Composable
    fun androidx.compose.foundation.layout.ColumnScope.MainPage() {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("内网穿透", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("让朋友从外网连接你的服务器", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            androidx.compose.material3.Surface(
                onClick = onPickServer, enabled = instanceId != null,
                shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text("服务器：" + (if (instanceId == null) "无" else instanceName) + " ›", Modifier.padding(horizontal = 12.dp, vertical = 8.dp), maxLines = 1, style = MaterialTheme.typography.labelLarge)
            }
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Banners()
            Console()
            Text("服务商", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TunnelProviders.all.forEach { p ->
                    val current = p.id == providerId
                    Card(
                        Modifier.width(190.dp).clickable {
                            when {
                                current -> page = TunnelPage.Provider
                                running -> AppSnackbar.show("请先停止当前连接，再切换服务商")
                                else -> {
                                    // A provider that already has its client and credential needs no setup page.
                                    val ready = frpcFile(context, p.id).canExecute() && loadTunnelKey(prefs, p.id).isNotBlank()
                                    saveCurrentProvider(prefs, p.id); providerId = p.id
                                    TunnelState.warning = null; TunnelState.setProblem(null)
                                    if (ready) AppSnackbar.show("已切换到 ${p.displayName}") else page = TunnelPage.Provider
                                }
                            }
                        },
                        colors = CardDefaults.cardColors(containerColor = if (current) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow)
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(p.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                                color = if (current) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface)
                            Text(
                                if (current) "使用中 · $keyStatus" + if (installed) "" else " · 未安装客户端" else "点击切换",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (current) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            Text("隧道", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            NavCard(
                title = if (instanceId == null) "隧道" else "「$instanceName」的隧道", summary = tunnelSummary,
                badge = tunnels?.let { "共 ${it.size}" }
            ) { page = TunnelPage.Tunnels }
            Spacer(Modifier.height(24.dp))
        }
    }

    @Composable
    fun androidx.compose.foundation.layout.ColumnScope.ProviderPage() {
        SubHeader(provider.displayName)
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("客户端（frpc）", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (installed) "已就绪，可以重新下载或导入新的文件。" else "未安装。可以自动下载，也可以导入你自己下载的 ARM64 frpc 文件（${provider.displayName} 的客户端与其他服务商不通用）。",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = url, onValueChange = { url = it; prefs.edit().putString(tunnelUrlPref(providerId), it.trim()).apply() },
                        singleLine = true, enabled = !working && !running,
                        label = { Text("下载链接（留空则自动查找）") },
                        shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
                    )
                    if (working) {
                        if (progress in 0f..1f) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                        else LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(onClick = {
                            runInstall {
                                val manual = url.trim()
                                val candidates = if (manual.isBlank()) provider.findClientUrls().ifEmpty { error("没有自动找到下载地址，请手动填写链接或导入文件") } else listOf(manual to true)
                                val failures = mutableListOf<String>()
                                for ((link, native) in candidates) {
                                    try {
                                        val version = downloadFrpc(context, providerId, link) { progress = it }
                                        // Only the Linux build may be on offer: it passed the ELF check and a test run, but say so.
                                        return@runInstall if (native) version else "$version（Linux 通用版，已通过运行自检）"
                                    } catch (e: Exception) {
                                        failures += link.substringAfter("//").substringBefore('/') + "：" + (e.message ?: e.javaClass.simpleName)
                                    }
                                }
                                error("下载失败（" + failures.joinToString("；") + "）。可以手动填写链接，或导入自己下载的文件")
                            }
                        }, enabled = !working && !running, modifier = Modifier.weight(1f)) { Text(if (installed) "重新下载" else "下载") }
                        OutlinedButton(
                            onClick = { picker.launch(arrayOf("*/*")) },
                            enabled = !working && !running, modifier = Modifier.weight(1f)
                        ) { Text("导入文件") }
                    }
                }
            }
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(provider.keyLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                when { key.isBlank() -> "未设置"; keyValid == false -> "无效，请重新设置"; keyValid == true -> "有效（已加密保存）"; else -> "正在验证…" },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (keyValid == false) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(onClick = { keyDialog = true }, enabled = !running) { Text(if (key.isBlank()) "设置" else "修改") }
                    }
                    if (key.isBlank() || keyValid == false) {
                        Text(
                            provider.keyGuide,
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(onClick = { openSakuraSite() }) { Text("打开 ${provider.displayName} 官网") }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    @Composable
    fun androidx.compose.foundation.layout.ColumnScope.TunnelsPage() {
        SubHeader(if (instanceId == null) "隧道" else "「$instanceName」的隧道") {
            TextButton(onClick = { refreshTunnels() }, enabled = key.isNotBlank() && !loadingTunnels) { Text("刷新") }
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (running) Text("运行中不可更改勾选，请先停止。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val list = tunnels
            when {
                key.isBlank() -> {
                    Text("还没有设置${provider.keyLabel}，设置后会自动读取账号下的隧道。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = { page = TunnelPage.Provider }) { Text("去服务商页设置") }
                }
                loadingTunnels && list == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                keyValid == false -> Text("${provider.keyLabel}无效或已过期，已无法使用。请到服务商页修改。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                tunnelError != null && list == null -> Text("读取失败：$tunnelError，点右上角“刷新”重试。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                list != null && list.isEmpty() -> {
                    Text("账号下还没有隧道，先去官网创建一条", fontWeight = FontWeight.SemiBold)
                    Text(
                        provider.createGuide(serverPort ?: 25565),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(onClick = { openSakuraSite() }) { Text("打开 ${provider.displayName} 官网") }
                }
            }
            if (provider.manualTunnelIds) {
                provider.lastListError?.takeIf { list.isNullOrEmpty() }?.let {
                    Text("自动读取隧道失败：$it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                if (provider.usesPastedConfig) {
                    var draft by remember(instanceId, providerId) { mutableStateOf("") }
                    val saved = ids == PASTED_CONFIG_IDS
                    Text(
                        if (saved) "已为这台服务器保存了配置文件（已加密）。要更换，重新粘贴并保存；清空后保存即可删除。"
                        else "在面板“隧道管理 → 配置文件”里选节点生成配置，整段复制后粘贴到这里。",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = draft, onValueChange = { draft = it },
                        enabled = !running && instanceId != null, minLines = 4, maxLines = 8,
                        label = { Text("配置文件内容") }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        enabled = !running && instanceId != null && (draft.isNotBlank() || saved),
                        onClick = {
                            val text = draft.trim()
                            if (text.isNotBlank() && !(text.contains("serverAddr") || text.contains("server_addr"))) {
                                AppSnackbar.show("这不像是配置文件：缺少 serverAddr / server_addr")
                            } else if (instanceId != null && savePastedConfig(prefs, instanceId, text)) {
                                ids = if (text.isBlank()) "" else PASTED_CONFIG_IDS
                                saveTunnelIds(prefs, instanceId, providerId, ids)
                                userKeyFromConfig(text)?.let { u -> if (saveTunnelKey(prefs, providerId, u)) key = u }
                                draft = ""
                                AppSnackbar.show(if (text.isBlank()) "已删除配置文件" else "配置文件已保存")
                            } else AppSnackbar.show("无法用系统密钥库加密，未保存")
                        }
                    ) { Text(if (draft.isBlank() && saved) "删除配置" else "保存配置") }
                }
            }
            list?.forEach { t ->
                val isPicked = t.id.toString() in idList
                val mismatch = serverPort != null && t.localPort.toIntOrNull()?.let { it != serverPort } == true
                androidx.compose.material3.Surface(
                    onClick = {
                        val set = idList.toMutableList()
                        if (isPicked) set.remove(t.id.toString()) else set.add(t.id.toString())
                        ids = set.joinToString(",")
                        if (instanceId != null) saveTunnelIds(prefs, instanceId, providerId, ids)
                        TunnelState.warning = portMismatchWarning(serverPort, tunnels.orEmpty(), set, provider.displayName)
                    },
                    enabled = !running && instanceId != null,
                    shape = RoundedCornerShape(14.dp),
                    color = if (isPicked) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${t.name.ifBlank { "隧道" }}  #${t.id}", fontWeight = FontWeight.SemiBold)
                            Text(
                                listOfNotNull(
                                    t.type.takeIf { it.isNotBlank() },
                                    t.localPort.takeIf { it.isNotBlank() }?.let { "本地端口 $it" },
                                    t.node.takeIf { it.isNotBlank() },
                                    t.address
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (mismatch) Text("本地端口与服务器端口 $serverPort 不一致", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        androidx.compose.material3.Checkbox(checked = isPicked, onCheckedChange = null)
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    androidx.compose.animation.AnimatedContent(
        targetState = page,
        modifier = modifier.fillMaxSize(),
        transitionSpec = {
            val forward = targetState != TunnelPage.Main
            if (forward) {
                (androidx.compose.animation.slideInHorizontally { it / 4 } + androidx.compose.animation.fadeIn()) togetherWith
                    (androidx.compose.animation.slideOutHorizontally { -it / 6 } + androidx.compose.animation.fadeOut())
            } else {
                (androidx.compose.animation.slideInHorizontally { -it / 6 } + androidx.compose.animation.fadeIn()) togetherWith
                    (androidx.compose.animation.slideOutHorizontally { it / 4 } + androidx.compose.animation.fadeOut())
            }
        },
        label = "tunnelPage"
    ) { p ->
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            when (p) {
                TunnelPage.Main -> MainPage()
                TunnelPage.Provider -> ProviderPage()
                TunnelPage.Tunnels -> TunnelsPage()
            }
        }
    }

    if (keyDialog) {
        var draft by remember { mutableStateOf(key) }
        var verifying by remember { mutableStateOf(false) }
        var dialogError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { if (!verifying) keyDialog = false },
            title = { Text(provider.keyLabel) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = draft, onValueChange = { draft = it.trim(); dialogError = null },
                        singleLine = true, enabled = !verifying,
                        label = { Text("${provider.displayName} ${provider.keyLabel}") },
                        isError = dialogError != null,
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = { TextButton(onClick = { showKey = !showKey }) { Text(if (showKey) "隐藏" else "显示") } },
                        shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
                    )
                    if (verifying) LinearProgressIndicator(Modifier.fillMaxWidth())
                    dialogError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(enabled = !verifying, onClick = {
                    if (draft.isBlank()) {
                        saveTunnelKey(prefs, providerId, "")
                        key = ""
                        keyDialog = false
                    } else {
                        verifying = true; dialogError = null
                        scope.launch {
                            val p = provider
                            val result = withContext(Dispatchers.IO) { p.check(draft) }
                            verifying = false
                            when (result) {
                                is KeyCheck.Valid -> {
                                    if (saveTunnelKey(prefs, p.id, draft)) {
                                        TunnelState.verifiedKey = "${p.id}|$draft"; TunnelState.cachedTunnels = result.tunnels
                                        tunnels = result.tunnels; tunnelError = null; keyValid = true
                                        key = draft; keyDialog = false
                                    }
                                    else dialogError = "无法用系统密钥库加密保存${p.keyLabel}，本次不会保存"
                                }
                                KeyCheck.Invalid -> dialogError = "${p.keyLabel}无效或已过期，请检查后重新输入"
                                is KeyCheck.Failed -> dialogError = "暂时无法验证（${result.message}），请检查网络后重试"
                            }
                        }
                    }
                }) { Text(if (verifying) "验证中…" else "保存") }
            },
            dismissButton = { TextButton(enabled = !verifying, onClick = { keyDialog = false }) { Text("取消") } }
        )
    }

    if (logFullscreen) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { logFullscreen = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            androidx.compose.material3.Surface(Modifier.fillMaxSize(), color = Color(0xFF121314)) {
                Column(
                    Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("内网穿透日志", Modifier.weight(1f), color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        TextButton(onClick = { logFullscreen = false }) { Text("关闭") }
                    }
                    TunnelLogView(Modifier.fillMaxWidth().weight(1f), onEnlarge = null)
                }
            }
        }
    }
}

/** Log window styled like the console on the home page: a translucent action bar floats over the text. */
@Composable
private fun TunnelLogView(modifier: Modifier, onEnlarge: (() -> Unit)?) {
    val context = LocalContext.current
    val logScroll = rememberScrollState()
    LaunchedEffect(TunnelState.log.size) { logScroll.scrollTo(logScroll.maxValue) }
    val keepInside = remember {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            override fun onPostScroll(consumed: androidx.compose.ui.geometry.Offset, available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource) = available
            override suspend fun onPostFling(consumed: androidx.compose.ui.unit.Velocity, available: androidx.compose.ui.unit.Velocity) = available
        }
    }
    androidx.compose.material3.Surface(
        modifier = modifier.nestedScroll(keepInside),
        color = Color(0xFF121314), shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2E3033))
    ) {
        androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
            androidx.compose.foundation.text.selection.SelectionContainer {
                Text(
                    if (TunnelState.log.isEmpty()) "日志会显示在这里（长按可选择文字）" else TunnelState.log.joinToString("\n"),
                    color = if (TunnelState.log.isEmpty()) Color(0xFF8A8D91) else Color(0xFF8FE3A0),
                    fontSize = 11.sp, fontFamily = FontFamily.Monospace, lineHeight = 15.sp,
                    modifier = Modifier.fillMaxSize().verticalScroll(logScroll).padding(start = 10.dp, end = 10.dp, top = 42.dp, bottom = 10.dp)
                )
            }
            Row(
                Modifier.fillMaxWidth().height(32.dp).align(androidx.compose.ui.Alignment.TopStart).background(Color(0x55808080)).padding(horizontal = 4.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = {
                        copyToClipboard(context, "tunnel log", TunnelState.log.joinToString("\n"))
                        AppSnackbar.show("已复制全部日志")
                    },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 0.dp), modifier = Modifier.height(30.dp)
                ) { Text("复制全部", style = MaterialTheme.typography.labelLarge, color = Color(0xFFDDE6F0)) }
                TextButton(
                    onClick = { TunnelState.log.clear() },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 0.dp), modifier = Modifier.height(30.dp)
                ) { Text("清空", style = MaterialTheme.typography.labelLarge, color = Color(0xFFDDE6F0)) }
                if (onEnlarge != null) androidx.compose.material3.IconButton(onClick = onEnlarge, modifier = Modifier.size(30.dp)) {
                    Text("⛶", style = MaterialTheme.typography.titleMedium, color = Color(0xFFDDE6F0))
                }
            }
        }
    }
}

