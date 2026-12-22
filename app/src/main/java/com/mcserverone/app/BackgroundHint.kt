package com.mcserverone.app

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay

/**
 * Android's "ignore battery optimisation" prompt only covers the standard setting. Many phones (ColorOS/OxygenOS,
 * MIUI, HarmonyOS, OriginOS...) keep a second, vendor-only background setting ("smart optimisation" and the like)
 * that no app can switch on for itself. After the standard permission is granted this explains where to find it.
 */
@Composable
internal fun BackgroundVendorHint() {
    val context = LocalContext.current
    var show by remember { mutableStateOf(false) }
    LaunchedEffect(BackgroundAccess.vendorHintPending) {
        if (!BackgroundAccess.vendorHintPending) return@LaunchedEffect
        repeat(240) {
            if (BackgroundAccess.isUnrestricted(context)) {
                if (BackgroundAccess.hasVendorBatteryManager()) show = true
                BackgroundAccess.vendorHintPending = false
                return@LaunchedEffect
            }
            delay(500)
        }
        BackgroundAccess.vendorHintPending = false
    }
    if (show) AlertDialog(
        onDismissRequest = { show = false },
        title = { Text(tr(R.string.background_vendor_title)) },
        text = { Text(tr(R.string.background_vendor_message)) },
        confirmButton = { TextButton(onClick = { show = false; BackgroundAccess.openAppDetails(context) }) { Text(tr(R.string.main_activity_007)) } },
        dismissButton = { TextButton(onClick = { show = false }) { Text(tr(R.string.background_vendor_ok)) } }
    )
}
