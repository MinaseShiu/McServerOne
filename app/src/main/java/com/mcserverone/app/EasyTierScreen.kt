package com.mcserverone.app

import android.content.SharedPreferences
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Content of the EasyTier "房间" page: a plain room or a Terracotta room (switched at the top), its settings, and how friends join. */
@Composable
internal fun EasyTierRoomContent(prefs: SharedPreferences, serverPort: Int?, running: Boolean, onChanged: () -> Unit) {
    val context = LocalContext.current
    var version by remember { mutableStateOf(0) }
    val terracotta = remember(version) { easyTierTerracottaMode(prefs) }
    val plainRoom = remember(version) { loadPlainEasyTierRoom(prefs) }
    val terracottaRoom = remember(version) { loadTerracottaEasyTierRoom(prefs) }
    val room = if (terracotta) terracottaRoom else plainRoom
    var showSecret by remember { mutableStateOf(false) }
    var advanced by remember { mutableStateOf(false) }
    var ip by remember { mutableStateOf(loadEasyTierIp(prefs)) }
    var peers by remember { mutableStateOf(loadEasyTierPeers(prefs)) }
    var terracottaPeers by remember { mutableStateOf(loadScaffoldingPeers(prefs)) }
    var confirmRegen by remember { mutableStateOf(false) }
    var editRoom by remember { mutableStateOf(false) }
    var editNetwork by remember { mutableStateOf("") }
    var editSecret by remember { mutableStateOf("") }
    var codeDialog by remember { mutableStateOf(false) }
    var codeInput by remember { mutableStateOf("") }
    val card = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    val sub = MaterialTheme.typography.bodySmall
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    fun storeFailed() = AppSnackbar.show(tr(R.string.tunnel_screen_074, tr(R.string.easytier_room_secret)))
    fun createPlain() { if (createEasyTierRoom(prefs)) { version++; onChanged() } else storeFailed() }
    fun createTerracotta() { if (createScaffoldingRoom(prefs)) { version++; onChanged() } else storeFailed() }
    fun switchTo(toTerracotta: Boolean) {
        if (toTerracotta == terracotta) return
        if (switchEasyTierMode(prefs, toTerracotta)) { version++; onChanged() } else storeFailed()
    }
    fun openEditor() {
        if (terracotta) { codeInput = ""; codeDialog = true }
        else { editNetwork = room?.network.orEmpty(); editSecret = room?.secret.orEmpty(); editRoom = true }
    }

    @Composable
    fun RoomBody(isT: Boolean) {
        val shown = if (isT) terracottaRoom else plainRoom
        val shownCode = shown?.scaffoldingCode
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    tr(if (isT) R.string.scaffolding_room_title else R.string.easytier_room_nav_title),
                    Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold
                )
                if (shown != null) IconButton(onClick = { openEditor() }, enabled = !running) {
                    Icon(Icons.Filled.Edit, contentDescription = tr(if (isT) R.string.scaffolding_enter_code else R.string.easytier_room_edit))
                }
            }
            if (shown == null) {
                Text(tr(R.string.easytier_card_noroom), style = sub, color = muted)
                Button(onClick = { if (isT) createTerracotta() else createPlain() }, enabled = !running) {
                    Text(tr(if (isT) R.string.scaffolding_create else R.string.easytier_room_create))
                }
            } else {
                if (shownCode != null) {
                    Text(shownCode, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleLarge, maxLines = 1, softWrap = false)
                    Text(tr(R.string.scaffolding_room_hint), style = sub, color = muted)
                } else {
                    Text(tr(R.string.easytier_room_network), style = sub, color = muted)
                    Text(shown.network, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold)
                    Text(tr(R.string.easytier_room_secret), style = sub, color = muted)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (showSecret) shown.secret else "••••••••••••", Modifier.weight(1f), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold)
                        TextButton(onClick = { showSecret = !showSecret }) { Text(if (showSecret) tr(R.string.tunnel_screen_072) else tr(R.string.tunnel_screen_073)) }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        if (shownCode != null) { copyToClipboard(context, "terracotta room code", shownCode); AppSnackbar.show(tr(R.string.scaffolding_code_copied)) }
                        else { copyToClipboard(context, "easytier invite", easyTierInvite(shown, serverPort ?: 25565)); AppSnackbar.show(tr(R.string.easytier_invite_copied)) }
                    }, Modifier.weight(1f)) { Text(tr(if (shownCode != null) R.string.scaffolding_copy_code else R.string.easytier_copy_invite), maxLines = 1, softWrap = false) }
                    IconButton(onClick = { confirmRegen = true }, enabled = !running) {
                        Icon(Icons.Filled.Refresh, contentDescription = tr(R.string.easytier_room_regen))
                    }
                }
                if (running) Text(tr(R.string.easytier_room_running_note), style = sub, color = muted)
            }
        }
    }

    Card(Modifier.fillMaxWidth(), colors = card) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Room type switch: the two kinds of room are kept side by side, so switching never loses the other one.
            RoomTypeSwitch(terracotta, !running) { switchTo(it) }
            // Plain fade between the two bodies; the card's height follows smoothly, with no sliding content.
            androidx.compose.animation.AnimatedContent(
                targetState = terracotta,
                transitionSpec = {
                    (fadeIn(tween(180, delayMillis = 60)) togetherWith fadeOut(tween(100)))
                        .using(androidx.compose.animation.SizeTransform(clip = false) { _, _ -> tween(200) })
                },
                label = "roomType"
            ) { isT -> RoomBody(isT) }
        }
    }

    if (terracotta && running && ScaffoldingState.players.isNotEmpty()) {
        Card(Modifier.fillMaxWidth(), colors = card) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(tr(R.string.scaffolding_players, ScaffoldingState.players.size), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(ScaffoldingState.players.joinToString("、"), style = sub)
            }
        }
    }

    val arrow by animateFloatAsState(if (advanced) 180f else 0f, tween(250), label = "advancedArrow")
    Card(Modifier.fillMaxWidth(), colors = card) {
        Column {
            // The whole header (edge to edge, and the whole card while collapsed) toggles the section.
            Row(Modifier.fillMaxWidth().clickable { advanced = !advanced }.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(tr(R.string.easytier_advanced_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    androidx.compose.animation.AnimatedVisibility(visible = !advanced) {
                        Text(tr(if (terracotta) R.string.scaffolding_advanced_note else R.string.easytier_advanced_hint), style = sub, color = muted)
                    }
                }
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, modifier = Modifier.rotate(arrow))
            }
            androidx.compose.animation.AnimatedVisibility(visible = advanced) {
                Column(Modifier.padding(start = 18.dp, end = 18.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!terracotta) {
                    OutlinedTextField(
                        value = ip, onValueChange = { ip = it.trim(); if (isValidIpv4(ip)) saveEasyTierIp(prefs, ip) },
                        singleLine = true, enabled = !running, label = { Text(tr(R.string.easytier_room_ip)) },
                        isError = !isValidIpv4(ip), supportingText = { if (!isValidIpv4(ip)) Text(tr(R.string.easytier_room_ip_invalid)) },
                        shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
                    )
                } else Text(tr(R.string.scaffolding_advanced_note), style = sub, color = muted)
                OutlinedTextField(
                    value = if (terracotta) terracottaPeers else peers,
                    onValueChange = { if (terracotta) { terracottaPeers = it; saveScaffoldingPeers(prefs, it) } else { peers = it; saveEasyTierPeers(prefs, it) } },
                    enabled = !running, label = { Text(tr(R.string.easytier_room_peers)) },
                    supportingText = { Text(tr(if (terracotta) R.string.scaffolding_peers_hint else R.string.easytier_room_peers_hint)) },
                    minLines = 2, maxLines = 5, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
                )
                if (!terracotta) {
                    var secure by remember { mutableStateOf(loadEasyTierSecure(prefs)) }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(tr(R.string.easytier_secure_title), fontWeight = FontWeight.SemiBold)
                            Text(tr(R.string.easytier_secure_hint), style = sub, color = muted)
                        }
                        androidx.compose.material3.Switch(checked = secure, enabled = !running, onCheckedChange = { secure = it; saveEasyTierSecure(prefs, it) })
                    }
                }
                if (terracotta) {
                    TextButton(onClick = { terracottaPeers = SCAFFOLDING_DEFAULT_PEERS; saveScaffoldingPeers(prefs, terracottaPeers) }, enabled = !running) {
                        Text(tr(R.string.scaffolding_peers_reset))
                    }
                } else {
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
            }
        }
    }

    Card(Modifier.fillMaxWidth(), colors = card) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tr(R.string.easytier_room_howto_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(tr(if (terracotta) R.string.scaffolding_howto else R.string.easytier_room_howto), style = sub, color = muted)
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
                    if (saveEasyTierRoom(prefs, editNetwork, editSecret)) { editRoom = false; version++; onChanged() } else storeFailed()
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
                    if (saveScaffoldingRoom(prefs, parsed!!)) { codeDialog = false; version++; onChanged() } else storeFailed()
                }) { Text(tr(R.string.server_file_tools_185)) }
            },
            dismissButton = { TextButton(onClick = { codeDialog = false }) { Text(tr(R.string.mod_screens_066)) } }
        )
    }

    if (confirmRegen) AlertDialog(
        onDismissRequest = { confirmRegen = false },
        title = { Text(tr(R.string.easytier_room_regen_title)) },
        text = { Text(tr(R.string.easytier_room_regen_msg)) },
        confirmButton = { TextButton(onClick = { confirmRegen = false; if (terracotta) createTerracotta() else createPlain() }) { Text(tr(R.string.easytier_room_regen)) } },
        dismissButton = { TextButton(onClick = { confirmRegen = false }) { Text(tr(R.string.mod_screens_066)) } }
    )
}

/** Two-way switch with a sliding highlight, used to pick between a plain EasyTier room and a Terracotta room. */
@Composable
private fun RoomTypeSwitch(terracotta: Boolean, enabled: Boolean, onSelect: (Boolean) -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    val offsetFraction by animateFloatAsState(if (terracotta) 1f else 0f, tween(220), label = "roomSwitch")
    BoxWithConstraints(
        Modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.6f).clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHighest)
    ) {
        val half = maxWidth / 2
        Box(Modifier.offset(x = half * offsetFraction).width(half).height(40.dp).clip(shape).background(MaterialTheme.colorScheme.primary))
        Row(Modifier.fillMaxWidth()) {
            listOf(false, true).forEach { target ->
                val color by animateColorAsState(
                    if (terracotta == target) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    tween(220), label = "roomSwitchText"
                )
                Box(Modifier.weight(1f).height(40.dp).clip(shape).clickable(enabled = enabled) { onSelect(target) }, contentAlignment = Alignment.Center) {
                    Text(
                        tr(if (target) R.string.easytier_mode_terracotta else R.string.easytier_mode_plain),
                        color = color, fontWeight = if (terracotta == target) FontWeight.Bold else FontWeight.Normal, maxLines = 1, softWrap = false
                    )
                }
            }
        }
    }
}
