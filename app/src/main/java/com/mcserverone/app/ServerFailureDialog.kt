package com.mcserverone.app

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/** Explains in plain language why the server stopped by itself, with a shortcut to copy the log for a bug report. */
@Composable
internal fun ServerFailureDialog() {
    val context = LocalContext.current
    val message = ServerRuntimeState.failure ?: return
    AlertDialog(
        onDismissRequest = { ServerRuntimeState.failure = null },
        title = { Text(tr(R.string.diag_title)) },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = { ServerRuntimeState.failure = null }) { Text(tr(R.string.background_vendor_ok)) } },
        dismissButton = {
            TextButton(onClick = {
                copyToClipboard(context, "server log", ServerRuntimeState.logs.takeLast(300).joinToString("\n"))
                AppSnackbar.show(tr(R.string.diag_copied))
            }) { Text(tr(R.string.diag_copy)) }
        }
    )
}
