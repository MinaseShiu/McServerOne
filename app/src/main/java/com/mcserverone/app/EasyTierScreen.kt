package com.mcserverone.app

import android.content.SharedPreferences
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp

/** Content of the EasyTier "房间" page: the room (network name + secret), its settings, and how friends join. */
@Composable
internal fun EasyTierRoomContent(prefs: SharedPreferences, serverPort: Int?, running: Boolean, onChanged: () -> Unit) {
    val context = LocalContext.current
    var version by remember { mutableStateOf(0) }
    val room = remember(version) { loadEasyTierRoom(prefs) }
    var showSecret by remember { mutableStateOf(false) }
    var ip by remember { mutableStateOf(loadEasyTierIp(prefs)) }
    var peers by remember { mutableStateOf(loadEasyTierPeers(prefs)) }
    var confirmRegen by remember { mutableStateOf(false) }
    var customDialog by remember { mutableStateOf(false) }
    val card = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    val sub = MaterialTheme.typography.bodySmall
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    fun create() {
        if (createEasyTierRoom(prefs)) { version++; onChanged() }
        else AppSnackbar.show(tr(R.string.tunnel_screen_074, tr(R.string.easytier_room_secret)))
    }

    Card(Modifier.fillMaxWidth(), colors = card) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(tr(R.string.easytier_room_nav_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (room == null) {
                Text(tr(R.string.easytier_card_noroom), style = sub, color = muted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { create() }, enabled = !running) { Text(tr(R.string.easytier_room_create)) }
                    OutlinedButton(onClick = { customDialog = true }, enabled = !running) { Text(tr(R.string.easytier_room_join)) }
                }
            } else {
                Text(tr(R.string.easytier_room_network), style = sub, color = muted)
                Text(room.network, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold)
                Text(tr(R.string.easytier_room_secret), style = sub, color = muted)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (showSecret) room.secret else "••••••••••••", Modifier.weight(1f), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = { showSecret = !showSecret }) { Text(if (showSecret) tr(R.string.tunnel_screen_072) else tr(R.string.tunnel_screen_073)) }
                }
                Button(onClick = {
                    copyToClipboard(context, "easytier invite", easyTierInvite(room, serverPort ?: 25565))
                    AppSnackbar.show(tr(R.string.easytier_invite_copied))
                }) { Text(tr(R.string.easytier_copy_invite)) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { confirmRegen = true }, enabled = !running) { Text(tr(R.string.easytier_room_regen)) }
                    OutlinedButton(onClick = { customDialog = true }, enabled = !running) { Text(tr(R.string.easytier_room_join)) }
                }
                if (running) Text(tr(R.string.easytier_room_running_note), style = sub, color = muted)
            }
        }
    }

    Card(Modifier.fillMaxWidth(), colors = card) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = ip, onValueChange = { ip = it.trim(); if (isValidIpv4(ip)) saveEasyTierIp(prefs, ip) },
                singleLine = true, enabled = !running, label = { Text(tr(R.string.easytier_room_ip)) },
                isError = !isValidIpv4(ip), supportingText = { if (!isValidIpv4(ip)) Text(tr(R.string.easytier_room_ip_invalid)) },
                shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = peers, onValueChange = { peers = it; saveEasyTierPeers(prefs, it) },
                enabled = !running, label = { Text(tr(R.string.easytier_room_peers)) },
                supportingText = { Text(tr(R.string.easytier_room_peers_hint)) },
                minLines = 2, maxLines = 5, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
            )
            TextButton(onClick = {
                ip = ET_DEFAULT_IP; peers = ET_DEFAULT_PEERS
                saveEasyTierIp(prefs, ip); saveEasyTierPeers(prefs, peers)
            }, enabled = !running) { Text(tr(R.string.easytier_room_reset)) }
        }
    }

    Card(Modifier.fillMaxWidth(), colors = card) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tr(R.string.easytier_room_howto_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(tr(R.string.easytier_room_howto), style = sub, color = muted)
        }
    }

    if (confirmRegen) AlertDialog(
        onDismissRequest = { confirmRegen = false },
        title = { Text(tr(R.string.easytier_room_regen_title)) },
        text = { Text(tr(R.string.easytier_room_regen_msg)) },
        confirmButton = { TextButton(onClick = { confirmRegen = false; create() }) { Text(tr(R.string.easytier_room_regen)) } },
        dismissButton = { TextButton(onClick = { confirmRegen = false }) { Text(tr(R.string.mod_screens_066)) } }
    )

    if (customDialog) {
        var net by remember { mutableStateOf(room?.network.orEmpty()) }
        var sec by remember { mutableStateOf(room?.secret.orEmpty()) }
        var node by remember { mutableStateOf(peers.lines().firstOrNull().orEmpty()) }
        var vip by remember { mutableStateOf(ip) }
        var paste by remember { mutableStateOf("") }
        fun grab(vararg labels: String) = Regex("(?:" + labels.joinToString("|") + ")\\s*[:：]\\s*(\\S+)", RegexOption.IGNORE_CASE).find(paste)?.groupValues?.get(1)
        AlertDialog(
            onDismissRequest = { customDialog = false },
            title = { Text(tr(R.string.easytier_room_join)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr(R.string.easytier_join_hint), style = sub, color = muted)
                    OutlinedTextField(
                        value = paste, minLines = 2, maxLines = 4, label = { Text(tr(R.string.easytier_join_paste)) }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth(),
                        onValueChange = {
                            paste = it
                            grab("网络名称", "Network name")?.let { v -> net = v }
                            grab("网络密钥", "Network secret")?.let { v -> sec = v }
                            grab("公共节点", "Public node")?.let { v -> node = v }
                        }
                    )
                    OutlinedTextField(value = net, onValueChange = { net = it.trim() }, singleLine = true, label = { Text(tr(R.string.easytier_room_network)) }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = sec, onValueChange = { sec = it.trim() }, singleLine = true, label = { Text(tr(R.string.easytier_room_secret)) },
                        visualTransformation = PasswordVisualTransformation(), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(value = node, onValueChange = { node = it.trim() }, singleLine = true, label = { Text(tr(R.string.easytier_room_peers)) }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = vip, onValueChange = { vip = it.trim() }, singleLine = true, isError = !isValidIpv4(vip), label = { Text(tr(R.string.easytier_room_ip)) }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(enabled = net.isNotBlank() && sec.isNotBlank() && isValidIpv4(vip), onClick = {
                    if (saveEasyTierRoom(prefs, net, sec)) {
                        ip = vip; saveEasyTierIp(prefs, vip)
                        if (node.isNotBlank()) { peers = node; saveEasyTierPeers(prefs, node) }
                        version++; onChanged(); customDialog = false
                    } else AppSnackbar.show(tr(R.string.tunnel_screen_074, tr(R.string.easytier_room_secret)))
                }) { Text(tr(R.string.server_file_tools_185)) }
            },
            dismissButton = { TextButton(onClick = { customDialog = false }) { Text(tr(R.string.mod_screens_066)) } }
        )
    }
}
