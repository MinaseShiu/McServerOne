package com.mcserverone.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/** Helpers for asking Android to stop restricting the app in the background. */
internal object BackgroundAccess {
    /** Set when the user was just sent to the system prompt; the vendor hint dialog is shown once it is granted. */
    var vendorHintPending by androidx.compose.runtime.mutableStateOf(false)

    /** Phone makers whose system adds its own background manager on top of Android's battery optimisation list. */
    fun hasVendorBatteryManager(): Boolean = Build.MANUFACTURER.lowercase() in setOf(
        "oneplus", "oppo", "realme", "vivo", "iqoo", "xiaomi", "redmi", "poco", "huawei", "honor", "meizu", "samsung"
    )

    fun isUnrestricted(context: Context): Boolean =
        context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) == true

    /** Opens the system "allow background activity" prompt; falls back to the battery optimisation list. */
    fun requestUnrestricted(context: Context) {
        vendorHintPending = true
        val direct = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(direct)
        } catch (_: Exception) {
            try {
                context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) {
                openAppDetails(context)
            }
        }
    }

    /** Vendor ROMs hide "auto-start" and "background management" switches behind the app details page. */
    fun openAppDetails(context: Context) {
        try {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
        }
    }
}

/**
 * Foreground service that keeps the process (and the core installers running inside it) alive while
 * downloads are in progress, so the system does not freeze or kill the app after it goes to the background.
 */
class InstallKeepAliveService : Service() {
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            release()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        val count = intent?.getIntExtra(EXTRA_COUNT, 1) ?: 1
        startForeground(NOTIFICATION_ID, notification(count))
        acquire()
        return START_NOT_STICKY
    }

    @Suppress("DEPRECATION")
    private fun acquire() {
        try {
            if (wakeLock == null) {
                wakeLock = getSystemService(PowerManager::class.java)
                    ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "McServerOne:install")
                    ?.apply { setReferenceCounted(false); acquire(6 * 60 * 60 * 1000L) }
            }
        } catch (_: Exception) {
        }
        try {
            if (wifiLock == null) {
                wifiLock = applicationContext.getSystemService(WifiManager::class.java)
                    ?.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "McServerOne:install-wifi")
                    ?.apply { setReferenceCounted(false); acquire() }
            }
        } catch (_: Exception) {
        }
    }

    private fun release() {
        try { wakeLock?.takeIf { it.isHeld }?.release() } catch (_: Exception) {}
        try { wifiLock?.takeIf { it.isHeld }?.release() } catch (_: Exception) {}
        wakeLock = null
        wifiLock = null
    }

    private fun notification(count: Int): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, tr(R.string.background_keep_alive_001), NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("MC Server One")
            .setContentText(tr(R.string.background_keep_alive_002, count))
            .setContentIntent(open)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        release()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "core-install"
        private const val NOTIFICATION_ID = 7312
        private const val ACTION_STOP = "com.mcserverone.action.STOP_INSTALL_KEEPALIVE"
        private const val EXTRA_COUNT = "count"

        fun start(context: Context, count: Int) {
            try {
                context.startForegroundService(Intent(context, InstallKeepAliveService::class.java).putExtra(EXTRA_COUNT, count))
            } catch (_: Exception) {
            }
        }

        fun stop(context: Context) {
            try {
                context.startService(Intent(context, InstallKeepAliveService::class.java).setAction(ACTION_STOP))
            } catch (_: Exception) {
            }
        }
    }
}

/**
 * A 1x1 fully transparent overlay window. Some ROMs freeze network and CPU for background apps in power-saving
 * mode, but keep an app that owns a visible window (a floating window) running normally.
 */
internal object KeepAliveOverlay {
    private var view: android.view.View? = null
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    const val PREF = "keepalive_overlay"

    fun canDraw(context: Context): Boolean = Settings.canDrawOverlays(context)

    fun openPermissionSettings(context: Context) {
        try {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
            BackgroundAccess.openAppDetails(context)
        }
    }

    fun show(context: Context) {
        val app = context.applicationContext
        handler.post {
            if (view != null || !canDraw(app)) return@post
            try {
                val v = android.view.View(app)
                val params = android.view.WindowManager.LayoutParams(
                    1, 1,
                    android.view.WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        android.view.WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    android.graphics.PixelFormat.TRANSLUCENT
                ).apply { gravity = android.view.Gravity.TOP or android.view.Gravity.START; alpha = 0f }
                app.getSystemService(android.view.WindowManager::class.java).addView(v, params)
                view = v
            } catch (_: Exception) {
            }
        }
    }

    fun hide(context: Context) {
        val app = context.applicationContext
        handler.post {
            val v = view ?: return@post
            view = null
            try { app.getSystemService(android.view.WindowManager::class.java).removeView(v) } catch (_: Exception) {}
        }
    }
}
