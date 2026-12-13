package com.mcserverone.app

import android.content.SharedPreferences
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
    var key by remember { mutableStateOf(prefs.getString(TUNNEL_KEY_PREF, "").orEmpty()) }
    var ids by remember { mutableStateOf(prefs.getString(TUNNEL_IDS_PREF, "").orEmpty()) }
    var url by remember { mutableStateOf(prefs.getString(TUNNEL_URL_PREF, "").orEmpty()) }
    var showKey by remember { mutableStateOf(false) }
    var installed by remember { mutableStateOf(frpcFile(context).let { it.isFile && it.canExecute() }) }
    var working by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(-1f) }
    val running = TunnelState.running

    fun runInstall(block: suspend () -> Unit) {
        if (working) return
        working = true; progress = -1f
        scope.launch {
            val r = runCatching { withContext(Dispatchers.IO) { block() } }
            working = false
            installed = frpcFile(context).let { it.isFile && it.canExecute() }
            AppSnackbar.show(if (r.isSuccess) "frpc 已就绪" else "失败：${r.exceptionOrNull()?.message}")
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runInstall { importFrpc(context, uri) { progress = it } }
    }

    Column(modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("内网穿透", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("通过 SakuraFrp 让朋友从外网连接你的服务器", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            TunnelState.problem?.let { problem ->
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("连接出现问题", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onErrorContainer)
                        Text(problem, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!running) Button(
                                onClick = { TunnelService.start(context) },
                                enabled = installed && key.isNotBlank() && ids.isNotBlank()
                            ) { Text("重试") }
                            OutlinedButton(onClick = { TunnelState.setProblem(null) }) { Text("忽略") }
                        }
                    }
                }
            }
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("客户端（frpc）", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (installed) "已安装" else "未安装。可以自动下载，也可以导入你自己下载的 ARM64 frpc 文件。",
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
                                val link = url.trim().ifBlank { findSakuraFrpcUrl() ?: error("没有自动找到下载地址，请手动填写链接或导入文件") }
                                downloadFrpc(context, link) { progress = it }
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
                    Text("账号与隧道", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(
                        value = key, onValueChange = { key = it.trim(); prefs.edit().putString(TUNNEL_KEY_PREF, key).apply() },
                        singleLine = true, enabled = !running,
                        label = { Text("访问密钥") },
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = { TextButton(onClick = { showKey = !showKey }) { Text(if (showKey) "隐藏" else "显示") } },
                        shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = ids, onValueChange = { ids = it.filter { c -> c.isDigit() || c == ',' || c == '，' || c == ' ' }; prefs.edit().putString(TUNNEL_IDS_PREF, ids).apply() },
                        singleLine = true, enabled = !running,
                        label = { Text("隧道 ID（多个用逗号隔开）") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
                    )
                    var tunnels by remember { mutableStateOf<List<TunnelInfo>?>(null) }
                    var loadingTunnels by remember { mutableStateOf(false) }
                    OutlinedButton(
                        onClick = {
                            loadingTunnels = true
                            scope.launch {
                                val r = runCatching { withContext(Dispatchers.IO) { fetchSakuraTunnels(key) } }
                                loadingTunnels = false
                                r.onSuccess { tunnels = it; if (it.isEmpty()) AppSnackbar.show("账号下还没有隧道") }
                                    .onFailure { AppSnackbar.show("获取失败：${it.message}") }
                            }
                        },
                        enabled = key.isNotBlank() && !loadingTunnels && !running, modifier = Modifier.fillMaxWidth()
                    ) { Text(if (loadingTunnels) "获取中…" else "从账号获取隧道列表") }
                    tunnels?.forEach { t ->
                        val picked = t.id.toString() in ids.split(',', '，', ' ').filter { it.isNotBlank() }
                        androidx.compose.material3.Surface(
                            onClick = {
                                val set = ids.split(',', '，', ' ').filter { it.isNotBlank() }.toMutableList()
                                if (picked) set.remove(t.id.toString()) else set.add(t.id.toString())
                                ids = set.joinToString(","); prefs.edit().putString(TUNNEL_IDS_PREF, ids).apply()
                            },
                            enabled = !running,
                            shape = RoundedCornerShape(14.dp),
                            color = if (picked) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(Modifier.padding(12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("${t.name.ifBlank { "隧道" }}  #${t.id}", fontWeight = FontWeight.SemiBold)
                                    Text(
                                        listOfNotNull(t.type.takeIf { it.isNotBlank() }, t.localPort.takeIf { it.isNotBlank() }?.let { "本地端口 $it" }, t.address).joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                androidx.compose.material3.Checkbox(checked = picked, onCheckedChange = null)
                            }
                        }
                    }
                    Text(
                        "在 SakuraFrp 官网的用户信息里获取访问密钥，并创建一条指向 127.0.0.1:25565 的 TCP 隧道，再把隧道 ID 填到这里。访问密钥只保存在本机。",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    var auto by remember { mutableStateOf(prefs.getBoolean(TUNNEL_AUTO_PREF, false)) }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("随服务器自动启停", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("服务器启动时自动连接内网穿透，服务器停止后自动断开", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        androidx.compose.material3.Switch(checked = auto, onCheckedChange = { auto = it; TunnelState.autoEnabled = it; prefs.edit().putBoolean(TUNNEL_AUTO_PREF, it).apply() })
                    }
                    androidx.compose.material3.HorizontalDivider()
                    if (TunnelState.addresses.isNotEmpty()) {
                        TunnelState.addresses.forEach { addr ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                Text(addr, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                                TextButton(onClick = {
                                    context.getSystemService(android.content.ClipboardManager::class.java)
                                        ?.setPrimaryClip(android.content.ClipData.newPlainText("address", addr))
                                    AppSnackbar.show("已复制")
                                }) { Text("复制") }
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("连接状态", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(TunnelState.status, color = if (TunnelState.status == "已连接") Color(0xFF2E9E5B) else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Button(
                            onClick = { if (running) TunnelService.stop(context) else TunnelService.start(context) },
                            enabled = running || (installed && key.isNotBlank() && ids.isNotBlank() && !working),
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                containerColor = if (running) MaterialTheme.colorScheme.error else Color(0xFF2E9E5B), contentColor = Color.White
                            )
                        ) { Text(if (running) "停止" else "启动") }
                    }
                    val logScroll = rememberScrollState()
                    LaunchedEffect(TunnelState.log.size) { logScroll.scrollTo(logScroll.maxValue) }
                    // The box keeps its own scrolling: leftover drag at either end must not move the page behind it.
                    val keepInside = remember {
                        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
                            override fun onPostScroll(consumed: androidx.compose.ui.geometry.Offset, available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource) = available
                            override suspend fun onPostFling(consumed: androidx.compose.ui.unit.Velocity, available: androidx.compose.ui.unit.Velocity) = available
                        }
                    }
                    androidx.compose.foundation.text.selection.SelectionContainer {
                        Text(
                            if (TunnelState.log.isEmpty()) "日志会显示在这里（长按可选择文字）" else TunnelState.log.joinToString("\n"),
                            color = if (TunnelState.log.isEmpty()) Color(0xFF8A8D91) else Color(0xFFD7D9DC),
                            fontSize = 11.sp, fontFamily = FontFamily.Monospace, lineHeight = 15.sp,
                            modifier = Modifier.fillMaxWidth().height(260.dp)
                                .background(Color(0xFF121314), RoundedCornerShape(14.dp))
                                .border(1.dp, Color(0xFF2E3033), RoundedCornerShape(14.dp))
                                .nestedScroll(keepInside)
                                .verticalScroll(logScroll).padding(10.dp)
                        )
                    }
                    if (TunnelState.log.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            context.getSystemService(android.content.ClipboardManager::class.java)
                                ?.setPrimaryClip(android.content.ClipData.newPlainText("log", TunnelState.log.joinToString("\n")))
                            AppSnackbar.show("已复制全部日志")
                        }) { Text("复制全部") }
                        TextButton(onClick = { TunnelState.log.clear() }) { Text("清空") }
                    }
                }
            }
        }
    }
}
