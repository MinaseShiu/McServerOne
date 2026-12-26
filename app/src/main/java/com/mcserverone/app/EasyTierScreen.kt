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
    var editRoom by remember { mutableStateOf(false) }
    val code = room?.scaffoldingCode
    var codeDialog by remember { mutableStateOf(false) }
    var codeInput by remember { mutableStateOf("") }
    var editNetwork by remember { mutableStateOf("") }
    var editSecret by remember { mutableStateOf("") }
    fun openEditor() { editNetwork = room?.network.orEmpty(); editSecret = room?.secret.orEmpty(); editRoom = true }
    val card = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    val sub = MaterialTheme.typography.bodySmall
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    fun createTerracotta() {
        if (createScaffoldingRoom(prefs)) { version++; onChanged() }
        else AppSnackbar.show(tr(R.string.tunnel_screen_074, tr(R.string.easytier_room_secret)))
    }
    fun create() {
        if (createEasyTierRoom(prefs)) { version++; onChanged() }
        else AppSnackbar.show(tr(R.string.tunnel_screen_074, tr(R.string.easytier_room_secret)))
    }

    Card(Modifier.fillMaxWidth(), colors = card) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(tr(R.string.easytier_room_nav_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (room == null) {
                Text(tr(R.string.easytier_card_noroom), style = sub, color = muted)
                Button(onClick = { create() }, enabled = !running) { Text(tr(R.string.easytier_room_create)) }
                OutlinedButton(onClick = { createTerracotta() }, enabled = !running) { Text(tr(R.string.scaffolding_create)) }
                OutlinedButton(onClick = { codeInput = ""; codeDialog = true }, enabled = !running) { Text(tr(R.string.scaffolding_enter_code)) }
                OutlinedButton(onClick = { openEditor() }, enabled = !running) { Text(tr(R.string.easytier_room_edit)) }
            } else if (code != null) {
                Text(tr(R.string.scaffolding_room_title), style = sub, color = muted)
                Text(code, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleLarge)
                Text(tr(R.string.scaffolding_room_hint), style = sub, color = muted)
                Button(onClick = {
                    copyToClipboard(context, "terracotta room code", code)
                    AppSnackbar.show(tr(R.string.scaffolding_code_copied))
                }) { Text(tr(R.string.scaffolding_copy_code)) }
                if (running && ScaffoldingState.players.isNotEmpty()) {
                    Text(tr(R.string.scaffolding_players, ScaffoldingState.players.size), style = sub, color = muted)
                    Text(ScaffoldingState.players.joinToString("、"), style = sub)
                }
                OutlinedButton(onClick = { createTerracotta() }, enabled = !running) { Text(tr(R.string.scaffolding_new_code)) }
                OutlinedButton(onClick = { codeInput = ""; codeDialog = true }, enabled = !running) { Text(tr(R.string.scaffolding_enter_code)) }
                OutlinedButton(onClick = { create() }, enabled = !running) { Text(tr(R.string.scaffolding_switch_plain)) }
                if (running) Text(tr(R.string.easytier_room_running_note), style = sub, color = muted)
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
                OutlinedButton(onClick = { openEditor() }, enabled = !running) { Text(tr(R.string.easytier_room_edit)) }
                OutlinedButton(onClick = { confirmRegen = true }, enabled = !running) { Text(tr(R.string.easytier_room_regen)) }
                OutlinedButton(onClick = { createTerracotta() }, enabled = !running) { Text(tr(R.string.scaffolding_create)) }
                OutlinedButton(onClick = { codeInput = ""; codeDialog = true }, enabled = !running) { Text(tr(R.string.scaffolding_enter_code)) }
                if (running) Text(tr(R.string.easytier_room_running_note), style = sub, color = muted)
            }
        }
    }

    if (code == null) Card(Modifier.fillMaxWidth(), colors = card) {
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
            var secure by remember { mutableStateOf(loadEasyTierSecure(prefs)) }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(tr(R.string.easytier_secure_title), fontWeight = FontWeight.SemiBold)
                    Text(tr(R.string.easytier_secure_hint), style = sub, color = muted)
                }
                androidx.compose.material3.Switch(checked = secure, enabled = !running, onCheckedChange = { secure = it; saveEasyTierSecure(prefs, it) })
            }
            TextButton(onClick = {
                val lines = peers.lines().map { it.trim() }.filter { it.isNotEmpty() }
                if (ET_COMMUNITY_PEER !in lines) { peers = (lines + ET_COMMUNITY_PEER).joinToString("\n"); saveEasyTierPeers(prefs, peers) }
            }, enabled = !running) { Text(tr(R.string.easytier_room_add_community), maxLines = 1, softWrap = false) }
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

    if (editRoom) {
        val nameOk = isValidEasyTierNetwork(editNetwork)
        val secretOk = isValidEasyTierSecret(editSecret)
        AlertDialog(
            onDismissRequest = { editRoom = false },
            title = { Text(tr(R.string.easytier_room_edit)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editNetwork, onValueChange = { editNetwork = it.trim() }, singleLine = true,
                        label = { Text(tr(R.string.easytier_room_network)) }, isError = !nameOk,
                        supportingText = { if (!nameOk) Text(tr(R.string.easytier_room_name_invalid)) },
                        shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editSecret, onValueChange = { editSecret = it.trim() }, singleLine = true,
                        label = { Text(tr(R.string.easytier_room_secret)) }, isError = !secretOk,
                        supportingText = { Text(tr(if (secretOk) R.string.easytier_room_secret_hint else R.string.easytier_room_secret_invalid)) },
                        shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(enabled = nameOk && secretOk, onClick = {
                    if (saveEasyTierRoom(prefs, editNetwork, editSecret)) { editRoom = false; version++; onChanged() }
                    else AppSnackbar.show(tr(R.string.tunnel_screen_074, tr(R.string.easytier_room_secret)))
                }) { Text(tr(R.string.server_file_tools_185)) }
            },
            dismissButton = { TextButton(onClick = { editRoom = false }) { Text(tr(R.string.mod_screens_066)) } }
        )
    }

    if (codeDialog) {
        val parsed = ScaffoldingRoom.parseChars(codeInput)
        AlertDialog(
            onDismissRequest = { codeDialog = false },
            title = { Text(tr(R.string.scaffolding_enter_code)) },
            text = {
                OutlinedTextField(
                    value = codeInput, onValueChange = { codeInput = it.trim() }, singleLine = true,
                    label = { Text(tr(R.string.scaffolding_room_title)) }, placeholder = { Text("U/XXXX-XXXX-XXXX-XXXX") },
                    isError = codeInput.isNotEmpty() && parsed == null,
                    supportingText = { if (codeInput.isNotEmpty() && parsed == null) Text(tr(R.string.scaffolding_code_invalid)) },
                    shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(enabled = parsed != null, onClick = {
                    if (saveScaffoldingRoom(prefs, parsed!!)) { codeDialog = false; version++; onChanged() }
                    else AppSnackbar.show(tr(R.string.tunnel_screen_074, tr(R.string.easytier_room_secret)))
                }) { Text(tr(R.string.server_file_tools_185)) }
            },
            dismissButton = { TextButton(onClick = { codeDialog = false }) { Text(tr(R.string.mod_screens_066)) } }
        )
    }

    if (confirmRegen) AlertDialog(
        onDismissRequest = { confirmRegen = false },
        title = { Text(tr(R.string.easytier_room_regen_title)) },
        text = { Text(tr(R.string.easytier_room_regen_msg)) },
        confirmButton = { TextButton(onClick = { confirmRegen = false; create() }) { Text(tr(R.string.easytier_room_regen)) } },
        dismissButton = { TextButton(onClick = { confirmRegen = false }) { Text(tr(R.string.mod_screens_066)) } }
    )
}
