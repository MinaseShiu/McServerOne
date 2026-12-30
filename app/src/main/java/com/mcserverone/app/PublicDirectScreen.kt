package com.mcserverone.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Experimental page: tells the player which direct-connection routes their network can support. */
@Composable
internal fun PublicDirectPage(serverPort: Int?, serverRunning: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var report by remember { mutableStateOf<DirectReport?>(null) }
    var busy by remember { mutableStateOf(false) }
    val port = serverPort ?: 25565

    val prefs = remember { context.getSharedPreferences("download_settings", android.content.Context.MODE_PRIVATE) }
    var mappedPort by remember { mutableStateOf(prefs.getInt("upnp_mapped_port", 0)) }
    var upnpBusy by remember { mutableStateOf(false) }
    var upnpMessage by remember { mutableStateOf<String?>(null) }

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

    var ddnsHost by remember { mutableStateOf(prefs.getString(DDNS_HOST_PREF, "").orEmpty()) }
    var ddnsSrv by remember { mutableStateOf(prefs.getBoolean(DDNS_SRV_PREF, false)) }
    var ddnsToken by remember { mutableStateOf("") }
    var ddnsHasToken by remember { mutableStateOf(hasDdnsToken(prefs)) }
    var ddnsBusy by remember { mutableStateOf(false) }
    var ddnsMessage by remember { mutableStateOf<String?>(null) }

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
            val msg = withContext(Dispatchers.IO) {
                runCatching {
                    val v4 = fetchIp(listOf("https://4.ipw.cn", "https://api.ipify.org", "https://ipv4.icanhazip.com"), false)?.takeIf { !isPrivateOrCgnatV4(it) }
                    val v6 = fetchIp(listOf("https://6.ipw.cn", "https://api6.ipify.org", "https://ipv6.icanhazip.com"), true)
                    tr(R.string.ddns_done, CloudflareDdns(loadDdnsToken(prefs)).sync(host, v4, v6, port, ddnsSrv))
                }.getOrElse { it.message ?: tr(R.string.upnp_err_unknown) }
            }
            ddnsMessage = msg; ddnsBusy = false
        }
    }

    fun run() {
        if (busy) return
        busy = true
        scope.launch {
            report = withContext(Dispatchers.IO) { runDirectDiagnosis(context, serverPort, serverRunning) }
            busy = false
        }
    }

    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
            Text(tr(R.string.direct_experimental), Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
        }
        Button(onClick = { run() }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
            Text(if (busy) tr(R.string.direct_checking) else tr(R.string.direct_check), maxLines = 1, softWrap = false)
        }
        val r = report
        if (r != null) {
            val transportText = when (r.transport) {
                "wifi" -> tr(R.string.direct_net_wifi)
                "cellular" -> tr(R.string.direct_net_cellular)
                "none" -> tr(R.string.direct_net_none)
                else -> tr(R.string.direct_net_other)
            }
            InfoCard(tr(R.string.direct_step_check)) {
                Line(tr(R.string.direct_line_connection), transportText)
                Line(tr(R.string.direct_line_local_v4), r.localV4.joinToString().ifBlank { "-" })
                Line(tr(R.string.direct_line_public_v4), r.publicV4 ?: tr(R.string.direct_unknown))
                Line(tr(R.string.direct_line_v6), r.globalV6.firstOrNull() ?: tr(R.string.direct_none))
            }
            InfoCard(tr(R.string.direct_card_verdict)) {
                // IPv6
                if (r.globalV6.isNotEmpty()) {
                    Verdict(true, tr(R.string.direct_v6_ok, "[${r.globalV6.first()}]:$port"))
                    when (r.v6Listening) {
                        true -> Verdict(true, tr(R.string.direct_v6_listen_ok))
                        false -> Verdict(false, tr(R.string.direct_v6_listen_fail))
                        null -> Hint(tr(R.string.direct_v6_listen_skip))
                    }
                    Hint(tr(R.string.direct_v6_firewall))
                } else {
                    Verdict(false, tr(R.string.direct_v6_none))
                }
                // IPv4
                when {
                    r.publicV4 == null -> Verdict(false, tr(R.string.direct_v4_unknown))
                    r.cgnat -> Verdict(false, tr(R.string.direct_v4_cgnat))
                    r.behindNat -> {
                        Verdict(null, tr(R.string.direct_v4_nat, r.publicV4 + ":" + port))
                        Hint(tr(R.string.direct_v4_nat_hint))
                    }
                    else -> Verdict(true, tr(R.string.direct_v4_public, r.publicV4 + ":" + port))
                }
                if (r.transport == "cellular") Hint(tr(R.string.direct_cellular_hint))
            }
        }
        if (r != null) {
            val addrs = buildList {
                if (r.globalV6.isNotEmpty()) add("IPv6" to "[${r.globalV6.first()}]:$port")
                if (r.publicV4 != null && !r.cgnat) add("IPv4" to "${r.publicV4}:$port")
                if (prefs.getString(DDNS_HOST_PREF, "").orEmpty().isNotBlank()) add(tr(R.string.direct_addr_domain) to prefs.getString(DDNS_HOST_PREF, "").orEmpty() + if (ddnsSrv) "" else ":$port")
            }
            if (addrs.isNotEmpty()) InfoCard(tr(R.string.direct_addr_title)) {
                addrs.forEach { (label, addr) ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(addr, style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace)
                        }
                        androidx.compose.material3.TextButton(onClick = { copyToClipboard(context, "address", addr); AppSnackbar.show(tr(R.string.direct_copied)) }) { Text(tr(R.string.direct_copy), maxLines = 1, softWrap = false) }
                    }
                }
            }
        }
        InfoCard(tr(R.string.upnp_title)) {
            Hint(tr(R.string.upnp_desc, port))
            Hint(tr(R.string.direct_manual, port))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { mapPort() }, enabled = !upnpBusy) { Text(if (upnpBusy) tr(R.string.direct_checking) else tr(R.string.upnp_map), maxLines = 1, softWrap = false) }
                if (mappedPort > 0) OutlinedButton(onClick = { unmapPort() }, enabled = !upnpBusy) { Text(tr(R.string.upnp_unmap, mappedPort), maxLines = 1, softWrap = false) }
            }
            upnpMessage?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
        InfoCard(tr(R.string.ddns_title)) {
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
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { updateDdns() }, enabled = !ddnsBusy) { Text(if (ddnsBusy) tr(R.string.direct_checking) else tr(R.string.ddns_update), maxLines = 1, softWrap = false) }
                if (ddnsHasToken) OutlinedButton(onClick = { clearDdnsToken(prefs); ddnsHasToken = false; ddnsMessage = tr(R.string.ddns_token_cleared) }, enabled = !ddnsBusy) {
                    Text(tr(R.string.ddns_clear_token), maxLines = 1, softWrap = false)
                }
            }
            ddnsMessage?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun InfoCard(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
private fun Line(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
    }
}

/** ok: true = good, false = not possible, null = possible with extra steps */
@Composable
private fun Verdict(ok: Boolean?, text: String) {
    val mark = when (ok) { true -> "✓"; false -> "✗"; null -> "!" }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        Text(mark, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold,
            color = when (ok) { true -> androidx.compose.ui.graphics.Color(0xFF2E9E5B); false -> MaterialTheme.colorScheme.error; null -> MaterialTheme.colorScheme.tertiary })
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
