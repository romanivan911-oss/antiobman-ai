package com.sovetchik.service

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.sovetchik.platform.SeniorGuardEngine
import com.sovetchik.platform.WearableBridge

class SeniorGuardService : Service() {
    companion object {
        @Volatile var isRunning = false
        @Volatile var pendingReason: String? = null
        @Volatile var pendingAt: Long = 0L
    }

    private var engine: SeniorGuardEngine? = null
    private var wearable: WearableBridge? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "ACTION_STOP_SENIOR") {
            stopSelf()
            return START_NOT_STICKY
        }

        val ch = "sovetchik_senior_247"
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(ch, "Защита от падения и Датчик жизни", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val pi = PendingIntent.getActivity(
            this, 301, (packageManager.getLaunchIntentForPackage(packageName) ?: Intent()),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, ch)
                .setContentTitle("Оберег: охрана 24/7 активна")
                .setContentText("Контроль падений, звонков и активности")
                .setSmallIcon(android.R.drawable.ic_menu_compass)
                .setContentIntent(pi)
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this).setContentTitle("Оберег: охрана 24/7 активна").setSmallIcon(android.R.drawable.ic_menu_compass).build()
        }

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(301, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(301, notif)
            }
        } catch (_: Throwable) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (!isRunning) {
            engine = SeniorGuardEngine(applicationContext) { reason ->
                pendingReason = reason
                pendingAt = System.currentTimeMillis()
                val launch = Intent(applicationContext, (packageManager.getLaunchIntentForPackage(packageName)?.component?.let { Class.forName(it.className) } ?: Any::class.java)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    putExtra("senior_alarm_reason", reason)
                }
                try { startActivity(launch) } catch (_: Throwable) {}
            }.also { it.start() }
            wearable = WearableBridge(applicationContext) { reason ->
                pendingReason = reason
                pendingAt = System.currentTimeMillis()
                val launch = Intent(applicationContext, (packageManager.getLaunchIntentForPackage(packageName)?.component?.let { Class.forName(it.className) } ?: Any::class.java)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    putExtra("senior_alarm_reason", reason)
                }
                try { startActivity(launch) } catch (_: Throwable) {}
            }.also { it.connectSavedIfAny() }
            isRunning = true
        }
        return START_STICKY
    }

    override fun onDestroy() {
        engine?.stop()
        engine = null
        wearable?.disconnect()
        wearable = null
        isRunning = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
}
