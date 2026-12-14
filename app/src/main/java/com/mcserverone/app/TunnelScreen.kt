package com.mcserverone.app

import android.content.SharedPreferences
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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

@Composable
internal fun TunnelScreen(prefs: SharedPreferences, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var key by remember { mutableStateOf(loadTunnelKey(prefs)) }
    val serverPort = remember { currentServerPort(context) }
    var ids by remember { mutableStateOf(prefs.getString(TUNNEL_IDS_PREF, "").orEmpty()) }
    var url by remember { mutableStateOf(prefs.getString(TUNNEL_URL_PREF, "").orEmpty()) }
    var showKey by remember { mutableStateOf(false) }
    var installed by remember { mutableStateOf(frpcFile(context).let { it.isFile && it.canExecute() }) }
    var working by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(-1f) }
    val cacheHit = TunnelState.verifiedKey != null && TunnelState.verifiedKey == key
    var tunnels by remember { mutableStateOf<List<TunnelInfo>?>(if (cacheHit) TunnelState.cachedTunnels else null) }
    var loadingTunnels by remember { mutableStateOf(false) }
    var tunnelError by remember { mutableStateOf<String?>(null) }
    // null = not verified yet, true = SakuraFrp accepted the key, false = rejected
    var keyValid by remember { mutableStateOf<Boolean?>(if (cacheHit) true else null) }
    var checkId by remember { mutableStateOf(0) }
    var keyDialog by remember { mutableStateOf(false) }
    var auto by remember { mutableStateOf(prefs.getBoolean(TUNNEL_AUTO_PREF, false)) }
    var logFullscreen by remember { mutableStateOf(false) }
    var frpcOpen by remember { mutableStateOf(!installed) }
    var tunnelsOpen by remember { mutableStateOf(ids.isBlank()) }
    var accountOpen by remember { mutableStateOf(true) }
    val running = TunnelState.running
    val idList = ids.split(',', '，', ' ').filter { it.isNotBlank() }
    // While a saved key is still being verified the page stays in console mode; only a rejected key falls back to the checklist.
    val ready = installed && key.isNotBlank() && keyValid != false && idList.isNotEmpty()
    // Until everything is configured the page is a checklist; afterwards it becomes the console.
    val consoleMode = ready || running

    fun runInstall(block: suspend () -> String) {
        if (working) return
        working = true; progress = -1f
        scope.launch {
            val r = runCatching { withContext(Dispatchers.IO) { block() } }
            working = false
            installed = frpcFile(context).let { it.isFile && it.canExecute() }
            AppSnackbar.show(if (r.isSuccess) "frpc 已就绪 " + r.getOrNull().orEmpty() else "失败：${r.exceptionOrNull()?.message}")
        }
    }

    fun refreshTunnels() {
        val k = key
        if (k.isBlank()) return
        val myCheck = ++checkId
        loadingTunnels = true; tunnelError = null
        scope.launch {
            val result = withContext(Dispatchers.IO) { checkSakuraKey(k) }
            // A newer check (for example after the key was changed) supersedes this one.
            if (myCheck != checkId) return@launch
            loadingTunnels = false
            when (result) {
                is KeyCheck.Valid -> {
                    keyValid = true
                    TunnelState.verifiedKey = k; TunnelState.cachedTunnels = result.tunnels
                    tunnels = result.tunnels
                    TunnelState.warning = portMismatchWarning(serverPort, result.tunnels, ids.split(',', '，', ' ').filter { x -> x.isNotBlank() })
                }
                KeyCheck.Invalid -> { keyValid = false; tunnels = null; tunnelError = "访问密钥无效，请重新设置"; TunnelState.verifiedKey = null; TunnelState.cachedTunnels = null }
                is KeyCheck.Failed -> tunnelError = result.message
            }
        }
    }
    // Whenever the key changes, forget everything that belonged to the old one, then verify the new key.
    LaunchedEffect(key) {
        if (key.isNotBlank() && key == TunnelState.verifiedKey && keyValid == true) return@LaunchedEffect // already verified in this session
        tunnels = null; tunnelError = null; keyValid = null
        if (key.isNotBlank()) refreshTunnels() else { checkId++; loadingTunnels = false }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runInstall { importFrpc(context, uri) { progress = it } }
    }

    fun openSakuraSite() {
        runCatching {
            context.startActivity(
                android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://www.natfrp.com/"))
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.onFailure { AppSnackbar.show("无法打开浏览器，请手动访问 www.natfrp.com") }
    }

    // Shared by the console-mode tunnel card and the setup-mode account card.
    @Composable
    fun TunnelListBody() {
        val list = tunnels
        when {
            key.isBlank() -> {
                Text("如何获取访问密钥", fontWeight = FontWeight.SemiBold)
                Text(
                    "1. 点下面的按钮打开 SakuraFrp 官网并登录\n2. 在“用户信息”里找到“访问密钥”并复制\n3. 回到这里，点右上角“设置”粘贴。保存后隧道会自动读取，密钥经系统密钥库加密，只保存在本机。",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(onClick = { openSakuraSite() }) { Text("打开 SakuraFrp 官网") }
            }
            loadingTunnels && list == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
            keyValid == false -> Text("访问密钥无效，已无法使用。请点右上角“修改”重新输入正确的密钥。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            tunnelError != null && list == null -> Text("读取失败：$tunnelError，点右上角“刷新”重试。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            list != null && list.isEmpty() -> {
                Text("账号下还没有隧道，先去官网创建一条", fontWeight = FontWeight.SemiBold)
                Text(
                    "在官网的隧道页面新建隧道：类型选 TCP，本地地址填 127.0.0.1，本地端口填 ${serverPort ?: 25565}（当前服务器的 server-port），节点任选一个可用的。创建后回到这里点“刷新”，再勾选它。",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(onClick = { openSakuraSite() }) { Text("打开 SakuraFrp 官网") }
            }
        }
        list?.forEach { t ->
            val isPicked = t.id.toString() in idList
            val mismatch = serverPort != null && t.localPort.toIntOrNull()?.let { it != serverPort } == true
            androidx.compose.material3.Surface(
                onClick = {
                    val set = idList.toMutableList()
                    if (isPicked) set.remove(t.id.toString()) else set.add(t.id.toString())
                    ids = set.joinToString(","); prefs.edit().putString(TUNNEL_IDS_PREF, ids).apply()
                    TunnelState.warning = portMismatchWarning(serverPort, tunnels.orEmpty(), set)
                },
                enabled = !running,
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
    }

    @Composable
    fun FrpcSection(step: Int?) {
        SectionCard(
            title = "客户端（frpc）", summary = if (installed) "已就绪" else "未安装", step = step, done = installed,
            expanded = frpcOpen, onToggle = { frpcOpen = !frpcOpen }
        ) {
            Text(
                if (installed) "可以重新下载或导入新的文件。" else "可以自动下载，也可以导入你自己下载的 ARM64 frpc 文件。",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = url, onValueChange = { url = it; prefs.edit().putString(TUNNEL_URL_PREF, it.trim()).apply() },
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
                        val found = if (manual.isBlank()) findSakuraFrpcUrl() ?: error("没有自动找到下载地址，请手动填写链接或导入文件") else manual to true
                        val version = downloadFrpc(context, found.first) { progress = it }
                        // Only the Linux build was on offer: it passed the ELF check and a test run, but say so.
                        if (found.second) version else "$version（Linux 通用版，已通过运行自检）"
                    }
                }, enabled = !working && !running, modifier = Modifier.weight(1f)) { Text(if (installed) "重新下载" else "下载") }
                OutlinedButton(
                    onClick = { picker.launch(arrayOf("*/*")) },
                    enabled = !working && !running, modifier = Modifier.weight(1f)
                ) { Text("导入文件") }
            }
        }
    }

    @Composable
    fun KeySection(step: Int?) {
        SectionCard(
            title = "访问密钥", summary = when { key.isBlank() -> "未设置"; keyValid == false -> "无效，请重新设置"; keyValid == true -> "有效（已加密保存）"; else -> "正在验证…" }, step = step, done = keyValid == true,
            expanded = false, onToggle = {}, expandable = false,
            trailing = { OutlinedButton(onClick = { keyDialog = true }, enabled = !running) { Text(if (key.isBlank()) "设置" else "修改") } }
        ) {}
    }

    @Composable
    fun TunnelSection(step: Int?) {
        val picked = idList.size
        SectionCard(
            title = "隧道",
            badge = if (picked > 0 || tunnels != null) "已选 $picked" + (tunnels?.let { " / 共 ${it.size}" } ?: "") else null,
            summary = when {
                key.isBlank() -> "设置访问密钥后自动读取"
                keyValid == false -> "访问密钥无效"
                loadingTunnels -> "正在验证并读取…"
                running -> "运行中不可更改"
                else -> "勾选要使用的隧道"
            },
            step = step, done = keyValid == true && idList.isNotEmpty(),
            expanded = tunnelsOpen, onToggle = { tunnelsOpen = !tunnelsOpen },
            contentKey = tunnels?.size,
            trailing = { TextButton(onClick = { refreshTunnels() }, enabled = key.isNotBlank() && !loadingTunnels) { Text("刷新") } }
        ) {
            TunnelListBody()
        }
    }

    // Setup mode: key and tunnels are one step, because tunnels can only be read once a key exists.
    @Composable
    fun AccountSection(step: Int) {
        SectionCard(
            title = "账号与隧道",
            badge = if (idList.isNotEmpty() || tunnels != null) "已选 ${idList.size}" + (tunnels?.let { " / 共 ${it.size}" } ?: "") else null,
            summary = when {
                key.isBlank() -> "先设置访问密钥"
                keyValid == false -> "访问密钥无效，请重新设置"
                loadingTunnels -> "正在验证访问密钥…"
                idList.isEmpty() -> "勾选要使用的隧道"
                else -> "访问密钥有效"
            },
            step = step, done = key.isNotBlank() && keyValid == true && idList.isNotEmpty(),
            expanded = accountOpen, onToggle = { accountOpen = !accountOpen },
            contentKey = tunnels?.size,
            trailing = {
                if (key.isNotBlank()) TextButton(onClick = { refreshTunnels() }, enabled = !loadingTunnels) { Text("刷新") }
                OutlinedButton(onClick = { keyDialog = true }, enabled = !running) { Text(if (key.isBlank()) "设置" else "修改") }
            }
        ) {
            TunnelListBody()
        }
    }

    Column(modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("内网穿透", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (consoleMode) "通过 SakuraFrp 让朋友从外网连接你的服务器" else "完成下面 2 步就能使用",
                    Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = { openSakuraSite() }) { Text("SakuraFrp 官网") }
            }
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                            if (!running) Button(onClick = { TunnelService.start(context) }, enabled = ready) { Text("重试") }
                            OutlinedButton(onClick = { TunnelState.setProblem(null) }) { Text("忽略") }
                        }
                    }
                }
            }
            if (consoleMode) {
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("连接状态", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(TunnelState.status, color = if (TunnelState.status == "已连接") Color(0xFF2E9E5B) else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Button(
                                onClick = { if (running) TunnelService.stop(context) else TunnelService.start(context) },
                                enabled = running || (ready && !working),
                                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                    containerColor = if (running) MaterialTheme.colorScheme.error else Color(0xFF2E9E5B), contentColor = Color.White
                                )
                            ) { Text(if (running) "停止" else "启动") }
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("随服务器自动启停", fontWeight = FontWeight.SemiBold)
                                Text("服务器启动时自动连接，停止后自动断开", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            androidx.compose.material3.Switch(checked = auto, onCheckedChange = { auto = it; TunnelState.autoEnabled = it; prefs.edit().putBoolean(TUNNEL_AUTO_PREF, it).apply() })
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
                        TunnelLogView(Modifier.fillMaxWidth().height(260.dp), onEnlarge = { logFullscreen = true })
                    }
                }
                KeySection(null)
                TunnelSection(null)
                FrpcSection(null)
            } else {
                FrpcSection(1)
                AccountSection(2)
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (keyDialog) {
        var draft by remember { mutableStateOf(key) }
        var verifying by remember { mutableStateOf(false) }
        var dialogError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { if (!verifying) keyDialog = false },
            title = { Text("访问密钥") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = draft, onValueChange = { draft = it.trim(); dialogError = null },
                        singleLine = true, enabled = !verifying,
                        label = { Text("SakuraFrp 访问密钥") },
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
                        saveTunnelKey(prefs, "")
                        key = ""
                        keyDialog = false
                    } else {
                        verifying = true; dialogError = null
                        scope.launch {
                            val result = withContext(Dispatchers.IO) { checkSakuraKey(draft) }
                            verifying = false
                            when (result) {
                                is KeyCheck.Valid -> {
                                    if (saveTunnelKey(prefs, draft)) {
                                        TunnelState.verifiedKey = draft; TunnelState.cachedTunnels = result.tunnels
                                        tunnels = result.tunnels; tunnelError = null; keyValid = true
                                        key = draft; keyDialog = false
                                    }
                                    else dialogError = "无法用系统密钥库加密保存访问密钥，本次不会保存"
                                }
                                KeyCheck.Invalid -> dialogError = "访问密钥无效，请检查后重新输入"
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

/** A card with a numbered/checked header that can fold its content away. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun SectionCard(
    title: String,
    summary: String,
    step: Int?,
    done: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    badge: String? = null,
    expandable: Boolean = true,
    contentKey: Any? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    val requester = remember { BringIntoViewRequester() }
    var firstPass by remember { mutableStateOf(true) }
    // Scroll the card fully into view after it opens, and again when its content (the tunnel list) arrives.
    LaunchedEffect(expanded, contentKey) {
        if (firstPass) { firstPass = false; return@LaunchedEffect }
        if (expanded && expandable) { delay(320); requester.bringIntoView() }
    }
    Card(Modifier.fillMaxWidth().bringIntoViewRequester(requester), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column {
            Row(
                Modifier.fillMaxWidth()
                    .then(if (expandable) Modifier.clickable(onClick = onToggle) else Modifier)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (step != null) {
                    androidx.compose.material3.Surface(
                        shape = androidx.compose.foundation.shape.CircleShape,
                        color = if (done) Color(0xFF2E9E5B) else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(26.dp)
                    ) {
                        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                            Text(if (done) "✓" else step.toString(), color = if (done) Color.White else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        if (badge != null) androidx.compose.material3.Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                            Text(badge, Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                    Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                trailing?.invoke()
                if (expandable) Text(if (expanded) "▲" else "▼", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
            androidx.compose.animation.AnimatedVisibility(visible = expandable && expanded) {
                Column(Modifier.padding(start = 18.dp, end = 18.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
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

