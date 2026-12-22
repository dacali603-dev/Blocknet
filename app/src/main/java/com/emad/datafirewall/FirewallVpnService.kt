package com.emad.datafirewall

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor

class FirewallVpnService : VpnService() {

    private var vpnInterface: ParcelFileDescriptor? = null
    private val handler = Handler(Looper.getMainLooper())
    private val stopRunnable = Runnable { stopVpn() }
    private lateinit var manager: FirewallManager

    companion object {
        const val ACTION_START = "ACTION_START"
        const val ACTION_STOP = "ACTION_STOP"
        const val ACTION_REFRESH = "ACTION_REFRESH"
        const val EXTRA_DURATION_MINUTES = "EXTRA_DURATION_MINUTES"
        const val CHANNEL_ID = "firewall_vpn_channel"
        var isRunning = false
    }

    override fun onCreate() {
        super.onCreate()
        manager = FirewallManager(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopVpn()
                return START_NOT_STICKY
            }
            ACTION_REFRESH -> {
                if (isRunning) {
                    startVpn(manager.getDurationMinutes())
                }
            }
            ACTION_START, null -> {
                val duration = intent?.getIntExtra(EXTRA_DURATION_MINUTES, manager.getDurationMinutes())
                    ?: manager.getDurationMinutes()
                startVpn(duration)
            }
        }
        return START_STICKY
    }

    private fun startVpn(durationMinutes: Int) {
        try {
            vpnInterface?.close()
            handler.removeCallbacks(stopRunnable)

            val builder = Builder()
                .setSession("حارس البيانات المحلي")
                .addAddress("10.0.0.2", 32)
                .addRoute("0.0.0.0", 0)
                .setMtu(1500)

            // تطبيق قائمة المسموح (تتجاوز الحجب وتخرج مباشرة للإنترنت)
            for (pkg in manager.getBypassPackagesForVpn()) {
                try {
                    builder.addDisallowedApplication(pkg)
                } catch (_: Exception) { }
            }

            vpnInterface = builder.establish()
            isRunning = vpnInterface != null
            manager.setFirewallEnabled(isRunning)

            if (!isRunning) {
                stopVpn()
                return
            }

            startForeground(1, buildNotification(durationMinutes, manager.getAllowedPackages().size))

            if (durationMinutes > 0) {
                handler.postDelayed(stopRunnable, durationMinutes * 60_000L)
            }
        } catch (_: Exception) {
            stopVpn()
        }
    }

    private fun stopVpn() {
        handler.removeCallbacks(stopRunnable)
        try {
            vpnInterface?.close()
        } catch (_: Exception) { }
        vpnInterface = null
        isRunning = false
        manager.setFirewallEnabled(false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun buildNotification(durationMinutes: Int, allowedCount: Int): Notification {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "حالة حارس البيانات",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }

        val openIntent = Intent(this, MainActivity::class.java)
        val pendingOpen = PendingIntent.getActivity(
            this, 0, openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val text = if (durationMinutes > 0) {
            "مسموح ($allowedCount) • إغلاق تلقائي بعد $durationMinutes د"
        } else {
            "مسموح ($allowedCount) • يعمل المسموح به فقط"
        }

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        return builder
            .setContentTitle("حارس البيانات")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentIntent(pendingOpen)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        stopVpn()
        super.onDestroy()
    }
}
