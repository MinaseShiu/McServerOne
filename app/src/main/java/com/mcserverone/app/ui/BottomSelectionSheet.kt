package com.mcserverone.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider

/**
 * Bottom-anchored selection panel used instead of ModalBottomSheet.
 *
 * ModalBottomSheet installs a nested-scroll connection that keeps dragging the whole sheet when an
 * inner list reaches its end, which made long lists jitter at the bottom. This panel has no
 * draggable state, so the list scrolls on its own, and [pinnedContent] (for example a search box)
 * stays fixed above the list.
 */
@Composable
internal fun BottomSelectionSheet(
    title: String,
    onDismiss: () -> Unit,
    subtitle: String? = null,
    visible: Boolean = true,
    pinnedContent: @Composable () -> Unit = {},
    listContent: LazyListScope.() -> Unit
) {
    // The sheet owns its lifetime: it slides up on show and slides down on hide, and only leaves the
    // composition once the exit animation has finished (callers keep calling it with visible = false).
    val state = remember { MutableTransitionState(false) }
    state.targetState = visible
    if (!state.currentState && !state.targetState) return
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        // Drop the platform dialog animation so only our own slide/scrim animation is seen.
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setWindowAnimations(0) }
        val scrim by animateFloatAsState(if (state.targetState) 0.32f else 0f, tween(260, easing = FastOutSlowInEasing), label = "sheet-scrim")
        Box(
            modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = scrim)).clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
            contentAlignment = Alignment.BottomCenter
        ) {
            AnimatedVisibility(
                visibleState = state,
                enter = slideInVertically(tween(300, easing = FastOutSlowInEasing)) { it },
                exit = slideOutVertically(tween(240, easing = FastOutSlowInEasing)) { it }
            ) {
                SheetSurface(title, subtitle, onDismiss, pinnedContent, listContent)
            }
        }
    }
}

@Composable
private fun SheetSurface(
    title: String,
    subtitle: String?,
    onDismiss: () -> Unit,
    pinnedContent: @Composable () -> Unit,
    listContent: LazyListScope.() -> Unit
) {
            Surface(
                modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp).clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 3.dp
            ) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            if (subtitle != null) {
                                Text(
                                    subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Filled.Close, contentDescription = "关闭")
                        }
                    }
                    pinnedContent()
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        content = listContent
                    )
                }
            }
}


/** One selectable row inside [BottomSelectionSheet]; shared by every picker so they look the same. */
@Composable
internal fun SelectionOptionRow(label: String, selected: Boolean, fixedGrey: Boolean = false, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = if (fixedGrey) (if (selected) androidx.compose.ui.graphics.Color(0xFFA9A9AF) else androidx.compose.ui.graphics.Color(0xFFBDBDC2))
            else if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        contentColor = if (fixedGrey) androidx.compose.ui.graphics.Color(0xFF1C1C1E) else androidx.compose.material3.contentColorFor(MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else if (fixedGrey) androidx.compose.ui.graphics.Color.Transparent else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
            if (selected) Text("✓", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
    }
}
