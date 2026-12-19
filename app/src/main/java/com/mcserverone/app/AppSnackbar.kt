package com.mcserverone.app

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collectLatest

/** App-wide short bottom notice. Call [show] from any composable or callback on the main thread. */
internal object AppSnackbar {
    private val events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    fun show(message: String) { if (message.isNotBlank()) events.tryEmit(message) }
    internal suspend fun collect(host: SnackbarHostState) {
        events.collectLatest { text ->
            host.currentSnackbarData?.dismiss()
            host.showSnackbar(text, duration = SnackbarDuration.Short)
        }
    }
}

@Composable
internal fun AppSnackbarHost(modifier: Modifier = Modifier) {
    val host = remember { SnackbarHostState() }
    LaunchedEffect(host) { AppSnackbar.collect(host) }
    // Finished world tasks report through here, wherever the user is when they end.
    LaunchedEffect(WorldTaskState.result, WorldTaskState.running) {
        val r = WorldTaskState.result
        if (r != null && !WorldTaskState.running) {
            AppSnackbar.show(r)
            WorldTaskState.result = null
        }
    }
    LaunchedEffect(TunnelState.problem) {
        if (TunnelState.problem != null) AppSnackbar.show(tr(R.string.app_snackbar_001))
    }
    SnackbarHost(host, modifier)
}
