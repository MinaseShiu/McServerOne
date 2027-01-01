package com.mcserverone.app

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val GOOD = Color(0xFF2E9E5B)
private val WARN = Color(0xFFD98A00)
private val BAD = Color(0xFFD04A4A)

/** Experimental "public direct connect" tab: tells the player which direct route their network supports and helps set it up. */
@Composable
internal fun PublicDirectPage(serverPort: Int?, serverRunning: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("download_settings", android.content.Context.MODE_PRIVATE) }
    val port = serverPort ?: 25565
    var report by remember { mutableStateOf<DirectReport?>(null) }
    var busy by remember { mutableStateOf(false) }

    var mappedPort by remember { mutableStateOf(prefs.getInt("upnp_mapped_port", 0)) }
    var upnpBusy by remember { mutableStateOf(false) }
    var upnpMessage by remember { mutableStateOf<String?>(null) }

    var ddnsHost by remember { mutableStateOf(prefs.getString(DDNS_HOST_PREF, "").orEmpty()) }
    var ddnsSrv by remember { mutableStateOf(prefs.getBoolean(DDNS_SRV_PREF, false)) }
    var ddnsToken by remember { mutableStateOf("") }
    var ddnsHasToken by remember { mutableStateOf(hasDdnsToken(prefs)) }
    var ddnsBusy by remember { mutableStateOf(false) }
    var ddnsMessage by remember { mutableStateOf<String?>(null) }
    var ddnsSheet by remember { mutableStateOf(false) }
    var ddnsAuto by remember { mutableStateOf(prefs.getBoolean(DDNS_AUTO_PREF, false)) }

    fun check() {
        if (busy) return
        busy = true
        scope.launch {
            report = withContext(Dispatchers.IO) { runDirectDiagnosis(context, serverPort, serverRunning) }
            busy = false
        }
    }

    fun mapPort() {
        if (upnpBusy) return
        upnpBusy = true; upnpMessage = null
        scope.launch {
            val msg = withContext(Dispatchers.IO) {
                runCatching {
                    val gw = Upnp.discover(context)
                    val ext = Upnp.externalIp(gw)
                    Upnp.addMapping(gw, port)
                    prefs.edit().putInt("upnp_mapped_port", port).apply()
                    when {
                        ext == null -> tr(R.string.upnp_done_noip, port)
                        isPrivateOrCgnatV4(ext) -> tr(R.string.upnp_done_private, ext)
                        else -> tr(R.string.upnp_done, ext + ":" + port)
                    }
                }.getOrElse { it.message ?: tr(R.string.upnp_err_unknown) }
            }
            mappedPort = prefs.getInt("upnp_mapped_port", 0)
            upnpMessage = msg; upnpBusy = false
        }
    }

    fun unmapPort() {
        if (upnpBusy) return
        upnpBusy = true; upnpMessage = null
        val p = mappedPort
        scope.launch {
            val msg = withContext(Dispatchers.IO) {
                runCatching { Upnp.removeMapping(Upnp.discover(context), p); prefs.edit().remove("upnp_mapped_port").apply(); tr(R.string.upnp_removed, p) }
                    .getOrElse { it.message ?: tr(R.string.upnp_err_unknown) }
            }
            mappedPort = prefs.getInt("upnp_mapped_port", 0)
            upnpMessage = msg; upnpBusy = false
        }
    }

    fun updateDdns() {
        if (ddnsBusy) return
        val host = ddnsHost.trim().trimEnd('.').lowercase()
        if (!validDdnsHost(host)) { ddnsMessage = tr(R.string.ddns_err_host); return }
        if (ddnsToken.isNotBlank()) {
            if (!saveDdnsToken(prefs, ddnsToken.trim())) { ddnsMessage = tr(R.string.ddns_err_save); return }
            ddnsToken = ""; ddnsHasToken = true
        }
        if (!hasDdnsToken(prefs)) { ddnsMessage = tr(R.string.ddns_err_token); return }
        prefs.edit().putString(DDNS_HOST_PREF, host).putBoolean(DDNS_SRV_PREF, ddnsSrv).apply()
        ddnsBusy = true; ddnsMessage = null
        scope.launch {
            val msg = withContext(Dispatchers.IO) { runSavedDdnsSync(prefs, port) }
            ddnsMessage = msg; ddnsBusy = false
        }
    }

    val r = report
    val savedHost = prefs.getString(DDNS_HOST_PREF, "").orEmpty()
    val v6Addr = r?.globalV6?.firstOrNull()?.let { "[$it]:$port" }
    // Green = ready, yellow = needs a step, red = not possible, null = not checked yet.
    val v6State: Boolean? = r?.let { if (it.globalV6.isNotEmpty() && it.v6Listening != false) true else false }
    val v4State: Boolean? = r?.let { if (it.publicV4 == null || it.cgnat) false else !it.behindNat || mappedPort > 0 }
    val upnpPossible = r != null && r.publicV4 != null && !r.cgnat

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(onClick = { check() }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
            Text(if (busy) tr(R.string.direct_checking) else if (r == null) tr(R.string.direct_check) else tr(R.string.direct_recheck), maxLines = 1, softWrap = false)
        }

        if (r != null) {
            // Verdict hero
            val (tone, title, body) = when {
                v6State == true -> Triple(GOOD, tr(R.string.direct_hero_v6), tr(R.string.direct_hero_v6_body))
                r.publicV4 != null && !r.cgnat && !r.behindNat -> Triple(GOOD, tr(R.string.direct_hero_v4), tr(R.string.direct_hero_v4_body))
                upnpPossible -> Triple(WARN, tr(R.string.direct_hero_upnp), tr(R.string.direct_hero_upnp_body))
                else -> Triple(BAD, tr(R.string.direct_hero_tunnel), tr(R.string.direct_hero_tunnel_body))
            }
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = tone.copy(alpha = 0.12f))) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = tone)
                    Text(body, style = MaterialTheme.typography.bodySmall)
                    if (r.globalV6.isNotEmpty() && r.v6Listening == false) Hint(tr(R.string.direct_v6_listen_fail))
                    if (r.globalV6.isNotEmpty() && r.v6Listening == null) Hint(tr(R.string.direct_v6_listen_skip))
                    if (r.transport == "cellular") Hint(tr(R.string.direct_cellular_hint))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusChip(v6State, tr(R.string.direct_chip_v6))
                        StatusChip(
                            if (r.publicV4 == null || r.cgnat) false else if (r.behindNat) null else true,
                            if (r.cgnat) tr(R.string.direct_chip_cgnat) else if (r.behindNat) tr(R.string.direct_chip_nat) else tr(R.string.direct_chip_v4)
                        )
                        StatusChip(true, when (r.transport) { "wifi" -> tr(R.string.direct_net_wifi); "cellular" -> tr(R.string.direct_net_cellular); "none" -> tr(R.string.direct_net_none); else -> tr(R.string.direct_net_other) }, neutral = true)
                    }
                }
            }
        }

        // Methods
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
            Column {
                MethodRow(v6State, tr(R.string.direct_m_v6), tr(R.string.direct_m_v6_desc)) {
                    OutlinedButton(onClick = { v6Addr?.let { copyToClipboard(context, "address", it); AppSnackbar.show(tr(R.string.direct_copied)) } }, enabled = v6Addr != null) {
                        Text(tr(R.string.direct_copy_addr), maxLines = 1, softWrap = false)
                    }
                }
                MethodDivider()
                MethodRow(if (mappedPort > 0) true else if (r == null) null else if (upnpPossible) null else false, tr(R.string.direct_m_upnp), tr(R.string.direct_m_upnp_desc)) {
                    if (mappedPort > 0) OutlinedButton(onClick = { unmapPort() }, enabled = !upnpBusy) { Text(tr(R.string.upnp_unmap, mappedPort), maxLines = 1, softWrap = false) }
                    else Button(onClick = { mapPort() }, enabled = !upnpBusy) { Text(if (upnpBusy) tr(R.string.direct_checking) else tr(R.string.upnp_map), maxLines = 1, softWrap = false) }
                }
                upnpMessage?.let { Text(it, Modifier.padding(horizontal = 16.dp).padding(bottom = 10.dp), style = MaterialTheme.typography.bodySmall) }
                if (r != null && r.behindNat && !r.cgnat && mappedPort == 0) Hint(tr(R.string.direct_manual, port), Modifier.padding(horizontal = 16.dp).padding(bottom = 10.dp))
                MethodDivider()
                MethodRow(if (savedHost.isNotBlank() && ddnsHasToken) true else null, tr(R.string.direct_m_domain), if (savedHost.isNotBlank()) savedHost else tr(R.string.direct_m_domain_desc)) {
                    OutlinedButton(onClick = { ddnsSheet = true }) { Text(tr(R.string.direct_set), maxLines = 1, softWrap = false) }
                }
            }
        }

        // Addresses for friends
        val addrs = buildList {
            if (v6Addr != null) add("IPv6" to v6Addr)
            if (r?.publicV4 != null && !r.cgnat) add("IPv4" to "${r.publicV4}:$port")
            if (savedHost.isNotBlank()) add(tr(R.string.direct_addr_domain) to savedHost + if (ddnsSrv) "" else ":$port")
        }
        if (addrs.isNotEmpty()) Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr(R.string.direct_addr_title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                addrs.forEach { (label, addr) ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(addr, style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace)
                        }
                        TextButton(onClick = { copyToClipboard(context, "address", addr); AppSnackbar.show(tr(R.string.direct_copied)) }) { Text(tr(R.string.direct_copy), maxLines = 1, softWrap = false) }
                    }
                }
            }
        }
        Hint(tr(R.string.direct_experimental), Modifier.padding(horizontal = 4.dp))
        Spacer(Modifier.height(24.dp))
    }

    if (ddnsSheet) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { if (!ddnsBusy) ddnsSheet = false },
            title = { Text(tr(R.string.ddns_sheet_title)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Hint(tr(R.string.ddns_desc))
                    OutlinedTextField(value = ddnsHost, onValueChange = { ddnsHost = it }, label = { Text(tr(R.string.ddns_host_label)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = ddnsToken, onValueChange = { ddnsToken = it },
                        label = { Text(if (ddnsHasToken) tr(R.string.ddns_token_saved) else tr(R.string.ddns_token_label)) },
                        singleLine = true, visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = ddnsSrv, onCheckedChange = { ddnsSrv = it })
                        Text(tr(R.string.ddns_srv, port), style = MaterialTheme.typography.bodyMedium)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = ddnsAuto, onCheckedChange = { ddnsAuto = it; prefs.edit().putBoolean(DDNS_AUTO_PREF, it).apply() })
                        Text(tr(R.string.ddns_auto), style = MaterialTheme.typography.bodyMedium)
                    }
                    if (ddnsHasToken) TextButton(onClick = { clearDdnsToken(prefs); ddnsHasToken = false; ddnsMessage = tr(R.string.ddns_token_cleared) }, enabled = !ddnsBusy) {
                        Text(tr(R.string.ddns_clear_token), maxLines = 1, softWrap = false)
                    }
                    if (ddnsBusy) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
                    ddnsMessage?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                }
            },
            confirmButton = { Button(onClick = { updateDdns() }, enabled = !ddnsBusy) { Text(tr(R.string.ddns_update), maxLines = 1, softWrap = false) } },
            dismissButton = { TextButton(onClick = { ddnsSheet = false }, enabled = !ddnsBusy) { Text(tr(R.string.main_activity_197), maxLines = 1, softWrap = false) } }
        )
    }
}

@Composable
private fun StatusDot(state: Boolean?, size: Int = 9) {
    val color = when (state) { true -> GOOD; false -> BAD; null -> WARN }
    Box(Modifier.size(size.dp).clip(CircleShape).background(if (state == null) color.copy(alpha = 0.9f) else color))
}

@Composable
private fun StatusChip(state: Boolean?, text: String, neutral: Boolean = false) {
    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surface) {
        Row(Modifier.padding(horizontal = 9.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            if (!neutral) StatusDot(state, 7)
            Text(text, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun MethodRow(state: Boolean?, title: String, desc: String, action: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                StatusDot(state)
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }
            Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
        }
        action()
    }
}

@Composable
private fun MethodDivider() {
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(1.dp).background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)))
}

@Composable
private fun Hint(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
