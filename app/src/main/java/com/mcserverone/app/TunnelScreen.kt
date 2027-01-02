package com.mcserverone.app

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import android.content.SharedPreferences
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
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
    // Remembered across navigation: leaving the page and coming back keeps the tab that was open.
    var direct by remember { mutableStateOf(prefs.getBoolean("tunnel_direct_tab", false)) }
    fun selectDirect(value: Boolean) { direct = value; prefs.edit().putBoolean("tunnel_direct_tab", value).apply() }
    // One provider is in use at a time; credentials, client and tunnel selection are kept per provider.
    var providerId by remember { mutableStateOf(currentProviderId(prefs)) }
    val provider = TunnelProviders.get(providerId)
    val isET = providerId == EASYTIER_ID
    var roomVersion by remember { mutableStateOf(0) }
    var key by remember(providerId) { mutableStateOf(loadTunnelKey(prefs, providerId)) }
    val serverPort = remember(instanceId) { currentServerPort(context) }
    // Tunnel selection is bound to the server; credentials and the frpc client are shared.
    var ids by remember(instanceId, providerId) { mutableStateOf(loadTunnelIds(prefs, instanceId, providerId)) }
    var url by remember(providerId) { mutableStateOf(prefs.getString(tunnelUrlPref(providerId), "").orEmpty()) }
    var showKey by remember { mutableStateOf(false) }
    var installed by remember(providerId) { mutableStateOf(if (providerId == EASYTIER_ID) easyTierInstalled(context) else frpcFile(context, providerId).let { it.isFile && it.canExecute() }) }
    val working = ClientDownload.working
    val progress = ClientDownload.progress
    // The download keeps running when this page is left; refresh the "installed" mark when it ends while the page is open.
    LaunchedEffect(working, providerId) {
        if (!working) installed = if (providerId == EASYTIER_ID) easyTierInstalled(context) else frpcFile(context, providerId).let { it.isFile && it.canExecute() }
    }
    // Speed-test the download mirrors in the background as soon as the page opens, so pressing "download" starts at once.
    LaunchedEffect(providerId) {
        if (installed) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            runCatching {
                val source = globalDownloadSource(context)
                val links = if (providerId == EASYTIER_ID) findEasyTierUrls() else provider.findClientUrls().map { it.first }
                links.forEach { rankByRealSpeed(githubDownloadCandidates(it, source)) }
            }
        }
    }
    fun verifiedId(k: String) = "$providerId|$k"
    // 先显示本次运行或上次保存的结果，避免每次进入页面都闪一下“验证中/空白”，后台再静默刷新。
    val initialTunnels = remember(providerId, key) { if (providerId == EASYTIER_ID || key.isBlank()) null else TunnelState.verified[verifiedId(key)] ?: loadTunnelCache(prefs, providerId) }
    var tunnels by remember(providerId) { mutableStateOf<List<TunnelInfo>?>(initialTunnels) }
    var loadingTunnels by remember { mutableStateOf(false) }
    var tunnelError by remember { mutableStateOf<String?>(null) }
    // null = not verified yet, true = the provider accepted the key, false = rejected
    var keyValid by remember(providerId) { mutableStateOf<Boolean?>(if (initialTunnels != null) true else null) }
    var checkId by remember { mutableStateOf(0) }
    var keyDialog by remember { mutableStateOf(false) }
    var auto by remember { mutableStateOf(prefs.getBoolean(TUNNEL_AUTO_PREF, false)) }
    var logFullscreen by remember { mutableStateOf(false) }
    val running = TunnelState.running
    val idList = ids.split(',', '，', ' ').filter { it.isNotBlank() }
    val roomReady = remember(roomVersion, providerId) { easyTierRoomReady(prefs) }
    val ready = if (isET) instanceId != null && installed && roomReady
        else instanceId != null && installed && key.isNotBlank() && keyValid != false && idList.isNotEmpty()
    val green = Color(0xFF2E9E5B)

    BackHandler(enabled = page != TunnelPage.Main) { page = TunnelPage.Main }

    fun runInstall(block: suspend () -> String) {
        if (ClientDownload.working) return
        ClientDownload.working = true; ClientDownload.progress = -1f
        ClientDownload.scope.launch {
            ClientDownload.cancelled = false
            val r = runCatching { withContext(Dispatchers.IO) { block() } }
            ClientDownload.working = false
            installed = if (providerId == EASYTIER_ID) easyTierInstalled(context) else frpcFile(context, providerId).let { it.isFile && it.canExecute() }
            AppSnackbar.show(
                if (r.isSuccess) tr(R.string.tunnel_screen_001) + r.getOrNull().orEmpty()
                else if (r.exceptionOrNull() is DownloadCancelledException) tr(R.string.download_cancelled)
                else tr(R.string.tunnel_screen_002, r.exceptionOrNull()?.message)
            )
        }
    }

    fun refreshTunnels() {
        val k = key
        val p = provider
        if (k.isBlank() || providerId == EASYTIER_ID) return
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
                    TunnelState.verified[verifiedId(k)] = result.tunnels; saveTunnelCache(prefs, p.id, result.tunnels)
                    tunnels = result.tunnels
                    TunnelState.warning = portMismatchWarning(serverPort, result.tunnels, ids.split(',', '，', ' ').filter { x -> x.isNotBlank() }, p.displayName)
                }
                KeyCheck.Invalid -> { keyValid = false; tunnels = null; tunnelError = tr(R.string.tunnel_screen_003, p.keyLabel); TunnelState.verified.remove(verifiedId(k)); saveTunnelCache(prefs, p.id, null) }
                is KeyCheck.Failed -> tunnelError = result.message
            }
        }
    }
    // Whenever the key changes, forget everything that belonged to the old one, then verify the new key.
    LaunchedEffect(providerId, key) {
        if (providerId == EASYTIER_ID) return@LaunchedEffect // the key here is the room secret: it is never sent anywhere
        if (key.isNotBlank() && TunnelState.verified.containsKey(verifiedId(key)) && keyValid == true) return@LaunchedEffect // already verified in this session
        if (key.isBlank()) { tunnels = null; tunnelError = null; keyValid = null; checkId++; loadingTunnels = false; return@LaunchedEffect }
        // 有缓存时保留已显示的内容，仅在后台静默校验；没有缓存才显示“验证中”。
        if (tunnels == null) { tunnelError = null; keyValid = null }
        refreshTunnels()
    }
    // Another server has its own selection, so its port check starts over.
    LaunchedEffect(instanceId, tunnels) {
        TunnelState.warning = tunnels?.let { portMismatchWarning(serverPort, it, idList, provider.displayName) }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runInstall { if (providerId == EASYTIER_ID) importEasyTier(context, uri) { ClientDownload.progress = it } else importFrpc(context, providerId, uri) { ClientDownload.progress = it } }
    }

    val siteUrl = if (isET) ET_SITE else provider.siteUrl
    fun openSakuraSite() {
        runCatching {
            context.startActivity(
                android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(siteUrl))
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.onFailure { AppSnackbar.show(tr(R.string.tunnel_screen_004, siteUrl)) }
    }

    val keyStatus = when { key.isBlank() -> tr(R.string.tunnel_screen_005, provider.keyLabel); keyValid == false -> tr(R.string.tunnel_screen_006, provider.keyLabel); keyValid == true -> tr(R.string.tunnel_screen_007, provider.keyLabel); else -> tr(R.string.tunnel_screen_008) }
    val tunnelSummary = when {
        instanceId == null -> tr(R.string.tunnel_screen_009)
        idList.isEmpty() -> tr(R.string.tunnel_screen_010)
        isPastedSelection(ids) -> tr(R.string.tunnel_screen_011, if (ids == PASTED_CONFIG_IDS) loadPastedConfigs(context, instanceId).size else pastedSelectedIds(ids).size)
        else -> tr(R.string.tunnel_screen_011, idList.size) + (tunnels?.let { all -> tr(R.string.tunnel_screen_012) + all.filter { it.id.toString() in idList }.joinToString(tr(R.string.server_runtime_service_029)) { it.name.ifBlank { "#${it.id}" } } } ?: "")
    }

    @Composable
    fun SubHeader(title: String, trailing: (@Composable () -> Unit)? = null) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            trailing?.invoke()
            BackIconButton(onClick = { page = TunnelPage.Main })
        }
    }

    @Composable
    fun Banners() {
        TunnelState.warning?.let { warning ->
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(tr(R.string.tunnel_screen_014), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onTertiaryContainer)
                    Text(warning, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
                }
            }
        }
        TunnelState.problem?.let { problem ->
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr(R.string.tunnel_screen_015), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onErrorContainer)
                    Text(problem, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!running) Button(onClick = { TunnelService.start(context, instanceId) }, enabled = ready) { Text(tr(R.string.tunnel_screen_016)) }
                        OutlinedButton(onClick = { TunnelState.setProblem(null) }) { Text(tr(R.string.tunnel_screen_017)) }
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
                        color = if (TunnelState.isConnectedStatus()) green else if (running) Color(0xFFE0A030) else MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(10.dp)
                    ) {}
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (isET) tr(R.string.easytier_console_title) else tr(R.string.tunnel_screen_018), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(TunnelState.status, style = MaterialTheme.typography.bodySmall, color = if (TunnelState.isConnectedStatus()) green else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(
                        onClick = { if (running) TunnelService.stop(context) else TunnelService.start(context, instanceId) },
                        enabled = running || (ready && !working),
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = if (running) MaterialTheme.colorScheme.error else green, contentColor = Color.White
                        )
                    ) { Text(if (running) tr(R.string.tunnel_screen_019) else tr(R.string.tunnel_screen_020)) }
                }
                if (running && TunnelState.boundInstanceId != null && TunnelState.boundInstanceId != instanceId) {
                    val other = prefs.getString("instance_name_${TunnelState.boundInstanceId}", TunnelState.boundInstanceId) ?: ""
                    Text(tr(R.string.tunnel_screen_021, other), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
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
                    if (instanceId == null) Missing(tr(R.string.tunnel_screen_022), tr(R.string.tunnel_screen_023), onPickServer)
                    if (!installed) Missing(tr(R.string.tunnel_screen_024), tr(R.string.tunnel_screen_025)) { page = TunnelPage.Provider }
                    if (isET) { if (!roomReady) Missing(tr(R.string.easytier_missing_room), tr(R.string.easytier_missing_room_action)) { page = TunnelPage.Tunnels } }
                    else if (key.isBlank()) Missing(tr(R.string.tunnel_screen_026, provider.keyLabel), tr(R.string.tunnel_screen_027)) { keyDialog = true }
                    else if (keyValid == false) Missing(tr(R.string.tunnel_screen_006, provider.keyLabel), tr(R.string.tunnel_screen_028)) { keyDialog = true }
                    if (!isET && instanceId != null && idList.isEmpty()) Missing(tr(R.string.tunnel_screen_010), tr(R.string.tunnel_screen_029)) { page = TunnelPage.Tunnels }
                }
                TunnelState.addresses.forEach { addr ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(addr, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        TextButton(onClick = {
                            copyToClipboard(context, "address", addr)
                            AppSnackbar.show(tr(R.string.tunnel_screen_030))
                        }) { Text(tr(R.string.tunnel_screen_031)) }
                    }
                }
                if (isET && roomReady && running) {
                    Text(tr(if (loadEasyTierRoom(prefs)?.scaffoldingCode != null) R.string.scaffolding_console_hint else R.string.easytier_console_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = {
                        loadEasyTierRoom(prefs)?.let { copyToClipboard(context, "easytier invite", it.scaffoldingCode ?: easyTierInvite(it, serverPort ?: 25565)); AppSnackbar.show(tr(R.string.easytier_invite_copied)) }
                    }) { Text(tr(R.string.easytier_copy_invite)) }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(tr(R.string.tunnel_screen_032), fontWeight = FontWeight.SemiBold)
                        Text(tr(R.string.tunnel_screen_033), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    androidx.compose.material3.Switch(checked = auto, onCheckedChange = { auto = it; TunnelState.autoEnabled = it; prefs.edit().putBoolean(TUNNEL_AUTO_PREF, it).apply() })
                }
                androidx.compose.material3.Surface(
                    onClick = { logFullscreen = true },
                    shape = RoundedCornerShape(12.dp), color = Color(0xFF121314), modifier = Modifier.fillMaxWidth()
                ) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            TunnelState.log.lastOrNull() ?: tr(R.string.tunnel_screen_034), Modifier.weight(1f), maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            color = Color(0xFF8FE3A0), fontSize = 11.sp, fontFamily = FontFamily.Monospace
                        )
                        Text(tr(R.string.tunnel_screen_035), color = Color(0xFFDDE6F0), style = MaterialTheme.typography.labelLarge)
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
        // The pill gets at most ~42% of the row (and never less than 110dp); the title takes the rest, so neither can
        // squeeze the other to nothing in any language. A long subtitle wraps to a second line instead of being cut.
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
            val pillMax = maxWidth * 0.42f
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(tr(R.string.tunnel_manager_060), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    Text(tr(R.string.tunnel_screen_036), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
                androidx.compose.material3.Surface(
                    onClick = onPickServer, enabled = instanceId != null,
                    modifier = Modifier.padding(start = 8.dp).widthIn(min = 110.dp, max = pillMax),
                    shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            tr(R.string.tunnel_screen_037) + (if (instanceId == null) tr(R.string.simple_server_settings_078) else instanceName),
                            Modifier.weight(1f, fill = false), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(" ›", maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
        androidx.compose.material3.TabRow(selectedTabIndex = if (direct) 1 else 0) {
            androidx.compose.material3.Tab(selected = !direct, onClick = { selectDirect(false) }, text = { Text(tr(R.string.common_tunnel), maxLines = 1, softWrap = false) })
            androidx.compose.material3.Tab(selected = direct, onClick = { selectDirect(true) }, text = { Text(tr(R.string.direct_tab), maxLines = 1, softWrap = false) })
        }
        androidx.compose.animation.AnimatedContent(
            targetState = direct,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = {
                val toDirect = targetState
                (androidx.compose.animation.slideInHorizontally(androidx.compose.animation.core.tween(300)) { if (toDirect) it / 3 else -it / 3 } +
                    androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(260))) togetherWith
                    (androidx.compose.animation.slideOutHorizontally(androidx.compose.animation.core.tween(300)) { if (toDirect) -it / 3 else it / 3 } +
                        androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(160)))
            },
            label = "tunnelDirectSwitch"
        ) { isDirect ->
        if (isDirect) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (TunnelState.running) {
                    androidx.compose.material3.Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                        Text(tr(R.string.direct_tunnel_running, if (isET) "EasyTier" else provider.displayName), Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                }
                PublicDirectPage(serverPort, ServerRuntimeState.running)
            }
        } else
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Banners()
            Console()
            Text(tr(R.string.tunnel_screen_038), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            // The chosen provider moves to the front of this row, so bring the row back to the start (otherwise it stays scrolled past it).
            val providerRowScroll = rememberScrollState()
            LaunchedEffect(providerId) { providerRowScroll.animateScrollTo(0) }
            Row(Modifier.fillMaxWidth().horizontalScroll(providerRowScroll), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                (TunnelProviders.all.map { it.id to it.displayName } + (EASYTIER_ID to "EasyTier")).sortedBy { if (it.first == providerId) 0 else 1 }.forEach { (pid, pname) ->
                    val current = pid == providerId
                    Card(
                        Modifier.width(190.dp).clickable {
                            when {
                                current -> page = TunnelPage.Provider
                                running -> AppSnackbar.show(tr(R.string.tunnel_screen_039))
                                else -> {
                                    // A provider that already has its client and credential needs no setup page.
                                    val ready = if (pid == EASYTIER_ID) easyTierInstalled(context) && easyTierRoomReady(prefs)
                                        else frpcFile(context, pid).canExecute() && loadTunnelKey(prefs, pid).isNotBlank()
                                    saveCurrentProvider(prefs, pid); providerId = pid
                                    TunnelState.warning = null; TunnelState.setProblem(null)
                                    if (ready) AppSnackbar.show(tr(R.string.tunnel_screen_040, pname)) else page = TunnelPage.Provider
                                }
                            }
                        },
                        colors = CardDefaults.cardColors(containerColor = if (current) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow)
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(pname, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                                color = if (current) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface)
                            Text(
                                if (current) tr(R.string.tunnel_screen_041, if (isET) (if (roomReady) tr(R.string.easytier_card_ready) else tr(R.string.easytier_card_noroom)) else keyStatus) + if (installed) "" else tr(R.string.tunnel_screen_042) else tr(R.string.tunnel_screen_043),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (current) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            if (isET) {
                Text(tr(R.string.easytier_room_nav_title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val etNet = loadEasyTierNetwork(prefs)
                NavCard(
                    title = tr(R.string.easytier_room_nav_title),
                    summary = if (roomReady) tr(R.string.easytier_room_nav_summary, etNet, loadEasyTierIp(prefs)) else tr(R.string.easytier_room_nav_none)
                ) { page = TunnelPage.Tunnels }
            } else {
            val pastedCount = remember(instanceId, providerId, ids, page) { if (provider.usesPastedConfig) loadPastedConfigs(context, instanceId).size else null }
            Text(tr(R.string.common_tunnel), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            NavCard(
                title = if (instanceId == null) tr(R.string.common_tunnel) else tr(R.string.tunnel_screen_044, instanceName), summary = tunnelSummary,
                badge = if (provider.usesPastedConfig) pastedCount?.let { tr(R.string.tunnel_screen_045, it) } else tunnels?.let { tr(R.string.tunnel_screen_045, it.size) }
            ) { page = TunnelPage.Tunnels }
            }
            Spacer(Modifier.height(24.dp))
        }
        }
    }

    @Composable
    fun androidx.compose.foundation.layout.ColumnScope.RoomPage() {
        SubHeader(tr(R.string.easytier_room_nav_title))
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            EasyTierRoomContent(prefs, serverPort, running) { roomVersion++ }
            Spacer(Modifier.height(24.dp))
        }
    }

    @Composable
    fun androidx.compose.foundation.layout.ColumnScope.ProviderPage() {
        SubHeader(if (isET) "EasyTier" else provider.displayName)
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(if (isET) tr(R.string.easytier_client_title) else tr(R.string.tunnel_screen_046), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (installed) tr(R.string.tunnel_screen_047) else if (isET) tr(R.string.easytier_client_missing) else tr(R.string.tunnel_screen_048, provider.displayName),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = url, onValueChange = { url = it; prefs.edit().putString(tunnelUrlPref(providerId), it.trim()).apply() },
                        singleLine = true, enabled = !working && !running,
                        label = { Text(tr(R.string.tunnel_screen_049)) },
                        shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
                    )
                    if (working) {
                        if (progress in 0f..1f) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                        else LinearProgressIndicator(Modifier.fillMaxWidth())
                        OutlinedButton(onClick = { ClientDownload.cancelled = true }, modifier = Modifier.fillMaxWidth()) { Text(tr(R.string.main_activity_061)) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(onClick = {
                            runInstall {
                                val manual = url.trim()
                                val candidates = if (manual.isBlank()) {
                                    if (isET) findEasyTierUrls().map { it to true }.ifEmpty { error(tr(R.string.easytier_err_no_download)) }
                                    else provider.findClientUrls().ifEmpty { error(tr(R.string.tunnel_screen_050)) }
                                } else listOf(manual to true)
                                val failures = mutableListOf<String>()
                                val source = globalDownloadSource(context)
                                for ((link, native) in candidates.asSequence().flatMap { (l, n) -> rankByRealSpeed(githubDownloadCandidates(l, source)).asSequence().map { it to n } }) {
                                    try {
                                        val version = if (isET) downloadEasyTier(context, link) { ClientDownload.progress = it } else downloadFrpc(context, providerId, link) { ClientDownload.progress = it }
                                        // Only the Linux build may be on offer: it passed the ELF check and a test run, but say so.
                                        return@runInstall if (native) version else tr(R.string.tunnel_screen_051, version)
                                    } catch (e: DownloadCancelledException) {
                                        throw e
                                    } catch (e: Exception) {
                                        if (ClientDownload.cancelled) throw DownloadCancelledException()
                                        failures += link.substringAfter("//").substringBefore('/') + tr(R.string.tunnel_screen_012) + (e.message ?: e.javaClass.simpleName)
                                    }
                                }
                                error(tr(R.string.tunnel_screen_052) + failures.joinToString(tr(R.string.tunnel_screen_053)) + tr(R.string.tunnel_screen_054))
                            }
                        }, enabled = !working && !running, modifier = Modifier.weight(1f)) { Text(if (installed) tr(R.string.tunnel_screen_055) else tr(R.string.tunnel_screen_056)) }
                        OutlinedButton(
                            onClick = { picker.launch(arrayOf("*/*")) },
                            enabled = !working && !running, modifier = Modifier.weight(1f)
                        ) { Text(tr(R.string.tunnel_screen_057)) }
                    }
                }
            }
            if (isET) Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tr(R.string.easytier_provider_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = { openSakuraSite() }) { Text(tr(R.string.tunnel_screen_062, "EasyTier")) }
                }
            } else Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(provider.keyLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                when { key.isBlank() -> tr(R.string.tunnel_screen_058); keyValid == false -> tr(R.string.tunnel_screen_059); keyValid == true -> tr(R.string.tunnel_screen_060); else -> tr(R.string.tunnel_screen_008) },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (keyValid == false) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(onClick = { keyDialog = true }, enabled = !running) { Text(if (key.isBlank()) tr(R.string.tunnel_screen_061) else tr(R.string.tunnel_screen_028)) }
                    }
                    if (key.isBlank() || keyValid == false) {
                        Text(
                            provider.keyGuide,
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(onClick = { openSakuraSite() }) { Text(tr(R.string.tunnel_screen_062, provider.displayName)) }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    @Composable
    fun androidx.compose.foundation.layout.ColumnScope.TunnelsPage() {
        SubHeader(if (instanceId == null) tr(R.string.common_tunnel) else tr(R.string.tunnel_screen_044, instanceName)) {
            TextButton(onClick = { refreshTunnels() }, enabled = key.isNotBlank() && !loadingTunnels) { Text(tr(R.string.tunnel_screen_063)) }
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (running) Text(tr(R.string.tunnel_screen_064), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val list = if (provider.usesPastedConfig) null else tunnels
            if (!provider.usesPastedConfig) when {
                key.isBlank() -> {
                    Text(tr(R.string.tunnel_screen_065, provider.keyLabel), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = { page = TunnelPage.Provider }) { Text(tr(R.string.tunnel_screen_066)) }
                }
                loadingTunnels && list == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                keyValid == false -> Text(tr(R.string.tunnel_screen_067, provider.keyLabel), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                tunnelError != null && list == null -> Text(tr(R.string.tunnel_screen_068, tunnelError), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                list != null && list.isEmpty() -> {
                    Text(tr(R.string.tunnel_screen_069), fontWeight = FontWeight.SemiBold)
                    Text(
                        provider.createGuide(serverPort ?: 25565),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(onClick = { openSakuraSite() }) { Text(tr(R.string.tunnel_screen_062, provider.displayName)) }
                }
            }
            if (provider.manualTunnelIds && provider.usesPastedConfig) {
                var draft by remember(instanceId, providerId) { mutableStateOf("") }
                var cfgVersion by remember(instanceId, providerId) { mutableStateOf(0) }
                val cfgs = remember(instanceId, providerId, cfgVersion) { loadPastedConfigs(context, instanceId) }
                val allSelected = ids == PASTED_CONFIG_IDS
                val selected = if (allSelected) cfgs.map { it.id } else pastedSelectedIds(ids)
                fun commit(newList: List<PastedConfig>, newSelected: List<String>) {
                    if (instanceId == null) return
                    if (!savePastedConfigs(prefs, instanceId, newList)) { AppSnackbar.show(tr(R.string.tunnel_cfg_encrypt_failed)); return }
                    ids = newSelected.filter { id -> newList.any { it.id == id } }.joinToString(",") { "$PASTED_CONFIG_IDS:$it" }
                    saveTunnelIds(prefs, instanceId, providerId, ids)
                    cfgVersion++
                }
                fun addConfig(raw: String) {
                    val text = raw.trim()
                    if (!(text.contains("serverAddr") || text.contains("server_addr"))) { AppSnackbar.show(tr(R.string.tunnel_cfg_not_config)); return }
                    val id = newPastedConfigId(cfgs)
                    userKeyFromConfig(text)?.let { u -> if (saveTunnelKey(prefs, providerId, u)) key = u }
                    commit(cfgs + PastedConfig(id, text), selected + id)
                    draft = ""
                    AppSnackbar.show(tr(R.string.tunnel_cfg_saved))
                }
                Text(tr(R.string.tunnel_cfg_paste_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = draft, onValueChange = { draft = it },
                    enabled = !running && instanceId != null, minLines = 3, maxLines = 6,
                    label = { Text(tr(R.string.tunnel_cfg_label)) }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = !running && instanceId != null,
                        onClick = {
                            val clip = (context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager)
                                .primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                            if (clip.isBlank()) AppSnackbar.show(tr(R.string.tunnel_cfg_clip_empty)) else addConfig(clip)
                        }
                    ) { Text(tr(R.string.tunnel_cfg_paste_clip), maxLines = 1, softWrap = false) }
                    if (draft.isNotBlank()) OutlinedButton(enabled = !running && instanceId != null, onClick = { addConfig(draft) }) {
                        Text(tr(R.string.tunnel_cfg_save), maxLines = 1, softWrap = false)
                    }
                }
                if (cfgs.isEmpty()) Text(tr(R.string.tunnel_cfg_empty), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                cfgs.forEach { c ->
                    val info = remember(c.id, c.config) { describePastedConfig(c.config) }
                    val on = c.id in selected
                    androidx.compose.material3.Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (on) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(info.name ?: "#${c.id}", fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                Text(
                                    listOfNotNull(info.address, info.localPort?.let { tr(R.string.tunnel_cfg_local, it) }).joinToString(" · ").ifBlank { "—" },
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            }
                            androidx.compose.material3.Checkbox(
                                checked = on, enabled = !running,
                                onCheckedChange = { v -> commit(cfgs, if (v) selected + c.id else selected - c.id) }
                            )
                            androidx.compose.material3.IconButton(enabled = !running, onClick = {
                                commit(cfgs.filter { it.id != c.id }, selected - c.id)
                                AppSnackbar.show(tr(R.string.tunnel_cfg_deleted))
                            }) { androidx.compose.material3.Icon(Icons.Filled.Delete, contentDescription = tr(R.string.tunnel_cfg_delete)) }
                        }
                    }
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
                            Text(tr(R.string.tunnel_title_with_id, t.name.ifBlank { tr(R.string.common_tunnel) }, t.id), fontWeight = FontWeight.SemiBold)
                            Text(
                                listOfNotNull(
                                    t.type.takeIf { it.isNotBlank() },
                                    t.localPort.takeIf { it.isNotBlank() }?.let { tr(R.string.tunnel_screen_070, it) },
                                    t.node.takeIf { it.isNotBlank() },
                                    t.address
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (mismatch) Text(tr(R.string.tunnel_screen_071, serverPort), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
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
        val tunnelFocus = androidx.compose.ui.platform.LocalFocusManager.current
        Column(
            Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { tunnelFocus.clearFocus(force = true) } },
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (p) {
                TunnelPage.Main -> MainPage()
                TunnelPage.Provider -> ProviderPage()
                TunnelPage.Tunnels -> if (isET) RoomPage() else TunnelsPage()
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
                        trailingIcon = { TextButton(onClick = { showKey = !showKey }) { Text(if (showKey) tr(R.string.tunnel_screen_072) else tr(R.string.tunnel_screen_073)) } },
                        shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
                    )
                    if (verifying) LinearProgressIndicator(Modifier.fillMaxWidth())
                    dialogError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(enabled = !verifying, onClick = {
                    if (draft.isBlank()) {
                        saveTunnelKey(prefs, providerId, ""); saveTunnelCache(prefs, providerId, null)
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
                                        TunnelState.verified["${p.id}|$draft"] = result.tunnels; saveTunnelCache(prefs, p.id, result.tunnels)
                                        tunnels = result.tunnels; tunnelError = null; keyValid = true
                                        key = draft; keyDialog = false
                                    }
                                    else dialogError = tr(R.string.tunnel_screen_074, p.keyLabel)
                                }
                                KeyCheck.Invalid -> dialogError = tr(R.string.tunnel_screen_075, p.keyLabel)
                                is KeyCheck.Failed -> dialogError = tr(R.string.tunnel_screen_076, result.message)
                            }
                        }
                    }
                }) { Text(if (verifying) tr(R.string.tunnel_screen_077) else tr(R.string.server_file_tools_185)) }
            },
            dismissButton = { TextButton(enabled = !verifying, onClick = { keyDialog = false }) { Text(tr(R.string.mod_screens_066)) } }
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
                        Text(tr(R.string.tunnel_screen_078), Modifier.weight(1f), color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        TextButton(onClick = { logFullscreen = false }) { Text(tr(R.string.tunnel_screen_079)) }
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
                    if (TunnelState.log.isEmpty()) tr(R.string.tunnel_screen_080) else TunnelState.log.joinToString("\n"),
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
                        AppSnackbar.show(tr(R.string.tunnel_screen_081))
                    },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 0.dp), modifier = Modifier.height(30.dp)
                ) { Text(tr(R.string.tunnel_screen_082), style = MaterialTheme.typography.labelLarge, color = Color(0xFFDDE6F0)) }
                TextButton(
                    onClick = { TunnelState.log.clear() },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 0.dp), modifier = Modifier.height(30.dp)
                ) { Text(tr(R.string.tunnel_screen_083), style = MaterialTheme.typography.labelLarge, color = Color(0xFFDDE6F0)) }
                if (onEnlarge != null) androidx.compose.material3.IconButton(onClick = onEnlarge, modifier = Modifier.size(30.dp)) {
                    Text("⛶", style = MaterialTheme.typography.titleMedium, color = Color(0xFFDDE6F0))
                }
            }
        }
    }
}

