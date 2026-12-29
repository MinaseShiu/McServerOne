package com.mcserverone.app

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** “世界备份 / 实例备份”分段切换（与服务器设置里的难度控件同款：滑动高亮 + 文字渐变）。 */
@Composable
internal fun BackupKindSwitch(selected: Int, labels: List<String>, onSelect: (Int) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
        val segment = maxWidth / labels.size
        val offsetX by animateDpAsState(segment * selected.coerceIn(0, labels.lastIndex), tween(220), label = "backup-kind-offset")
        Box(Modifier.offset(x = offsetX).width(segment).height(40.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primary))
        Row(Modifier.fillMaxWidth()) {
            labels.forEachIndexed { i, label ->
                val on = i == selected
                val textColor by animateColorAsState(if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface, tween(220), label = "backup-kind-text")
                Box(
                    Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(12.dp)).clickable { onSelect(i) },
                    contentAlignment = Alignment.Center
                ) { Text(label, color = textColor, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, maxLines = 1, softWrap = false) }
            }
        }
    }
}

/** “N 个备份 · 大小”，最右侧是导入按钮。 */
@Composable
internal fun BackupCountRow(count: Int, totalBytes: Long, enabled: Boolean, onImport: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            tr(R.string.backup_count_row, count, formatBytes(totalBytes)),
            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
            maxLines = 1, softWrap = false, modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onImport, enabled = enabled) {
            Icon(Icons.Filled.FileUpload, contentDescription = tr(R.string.ib_import))
        }
    }
}

/** 备份条目：标题 + 核心版本/大小标签 + 时间，右侧“⋮”菜单。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun BackupItemCard(
    title: String,
    core: String?,
    size: Long,
    meta: String,
    selected: Boolean = false,
    onClick: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
    showMenu: Boolean = true,
    menu: @Composable ColumnScope.(close: () -> Unit) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    val base = MaterialTheme.colorScheme.surfaceContainerLow
    Card(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f).compositeOver(base) else base)
    ) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (core != null) BackupChip(core, true)
                    BackupChip(formatBytes(size), false)
                }
                Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (showMenu) Box {
                IconButton(onClick = { open = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) { menu { open = false } }
            } else Spacer(Modifier.padding(end = 12.dp))
        }
    }
}

@Composable
private fun BackupChip(text: String, accent: Boolean) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (accent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest
    ) {
        Text(
            text, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false,
            color = if (accent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

/** 带长按说明的图标按钮：长按在按钮下方弹出文字提示，约 1.6 秒后自动消失。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HintIconButton(hint: String, onClick: () -> Unit, enabled: Boolean = true, content: @Composable () -> Unit) {
    var show by remember { mutableStateOf(false) }
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    androidx.compose.runtime.LaunchedEffect(show) {
        if (show) { kotlinx.coroutines.delay(1600); show = false }
    }
    Box(
        Modifier.size(48.dp).clip(androidx.compose.foundation.shape.CircleShape)
            .combinedClickable(
                onClick = { if (enabled) onClick() },
                onLongClick = { show = true; haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress) }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.alpha(if (enabled) 1f else 0.38f)) { content() }
        if (show) {
            androidx.compose.ui.window.Popup(
                alignment = Alignment.BottomEnd,
                offset = androidx.compose.ui.unit.IntOffset(0, with(density) { 48.dp.roundToPx() }),
                onDismissRequest = { show = false }
            ) {
                Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.inverseSurface, shadowElevation = 4.dp) {
                    Text(
                        hint, color = MaterialTheme.colorScheme.inverseOnSurface, style = MaterialTheme.typography.bodySmall,
                        maxLines = 1, softWrap = false, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}
