package com.sovetchik.service

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.sovetchik.core.CallContext
import com.sovetchik.platform.*

class AnalysisService : Service() {
    companion object {
        @Volatile var isRunning = false
        private var pipeline: AnalysisPipeline? = null
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "ACTION_STOP_CALL") {
            pipeline?.stopSession()
            pipeline = null
            isRunning = false
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val ch = "sovetchik_guard"
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(NotificationChannel(ch, "Защита разговора", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val notif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, ch)
                .setContentTitle("Оберег защищает разговор")
                .setContentText("Включите динамик во время разговора с незнакомцем")
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this).setContentTitle("Оберег защищает разговор").setSmallIcon(android.R.drawable.ic_btn_speak_now).build()
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            startForeground(101, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(101, notif)
        }

        if (!isRunning) {
            val store = StoreAdapter(applicationContext)
            val p = AnalysisPipeline(
                store = store,
                audioCapture = AudioCapture(),
                primaryAsr = VoskAsr(applicationContext),
                fallbackAsr = SystemAsr(applicationContext),
                overlay = OverlayController(applicationContext),
                netClient = NetClient("https://sovetnik.local", store.getInstallId()),
                enableSpeakerFn = { SpeakerController(applicationContext).enableSpeaker() },
                disableSpeakerFn = { SpeakerController(applicationContext).disableSpeaker() },
                answerCallFn = { true },
                onPushAlert = { block, cgs -> AlertNotifier.showHighAlertPush(applicationContext, block, cgs) }
            )
            val num = intent?.getStringExtra("number") ?: "Неизвестный номер"
            p.startSession(CallRegistry.current() ?: CallContext(num, false, null, System.currentTimeMillis(), 0, false))
            pipeline = p
            isRunning = true
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        pipeline?.stopSession()
        isRunning = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
}
