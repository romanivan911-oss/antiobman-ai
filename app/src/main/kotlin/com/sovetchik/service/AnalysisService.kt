package com.sovetchik.service

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.sovetchik.core.CallContext
import com.sovetchik.core.isTrustedContact
import com.sovetchik.platform.*

object PipelineState {
    var isRunning: Boolean = false
    var isManual: Boolean = false
    var isTrustedContact by mutableStateOf(false)
    @Volatile var liveText: String = ""
}

class AnalysisService : Service() {
    companion object {
        const val ACTION_LISTEN_MANUAL = "ACTION_LISTEN_MANUAL"
        const val ACTION_STOP_MANUAL = "ACTION_STOP_MANUAL"
        const val ACTION_STOP_CALL = "ACTION_STOP_CALL"

        var isRunning: Boolean
            get() = PipelineState.isRunning
            set(value) { PipelineState.isRunning = value }

        private var pipeline: AnalysisPipeline? = null

        fun startManual(ctx: Context) {
            val i = Intent(ctx, AnalysisService::class.java).setAction(ACTION_LISTEN_MANUAL)
            ContextCompat.startForegroundService(ctx, i)
        }

        fun stop(ctx: Context) {
            val i = Intent(ctx, AnalysisService::class.java).setAction(ACTION_STOP_MANUAL)
            ctx.startService(i)
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (PipelineState.isManual) {
            stopInternal()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val act = intent?.action
        if (act == ACTION_STOP_CALL || act == ACTION_STOP_MANUAL) {
            stopInternal()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val isManual = act == ACTION_LISTEN_MANUAL
        val now = System.currentTimeMillis()
        val callCtx = if (isManual) {
            CallContext("Слушать рядом", false, null, now, 0, false)
        } else {
            val num = intent?.getStringExtra("number") ?: "Неизвестный номер"
            CallRegistry.current() ?: CallContext(num, false, null, now, 0, false)
        }
        // Страховка: если сервис всё же запустили через startForegroundService для контакта, соблюдаем контракт FGS до stopSelf()
        val trusted = callCtx.isTrustedContact(isManual)
        if (trusted) {
            PipelineState.isTrustedContact = true
            PipelineState.isManual = false
            PipelineState.liveText = ""
            StoreAdapter(applicationContext).saveCallContext(callCtx)
            val ch = "sovetchik_guard_silent"
            val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                nm.createNotificationChannel(NotificationChannel(ch, "Тихая защита разговора", NotificationManager.IMPORTANCE_LOW).apply { setSound(null, null); enableVibration(false) })
            }
            val n = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Notification.Builder(this, ch).setContentTitle("Звонок от контакта").setSmallIcon(android.R.drawable.ic_btn_speak_now).build()
            } else {
                @Suppress("DEPRECATION") Notification.Builder(this).setContentTitle("Звонок от контакта").setSmallIcon(android.R.drawable.ic_btn_speak_now).build()
            }
            startForeground(101, n)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        val ch = "sovetchik_guard_silent"
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(ch, "Тихая защита разговора", NotificationManager.IMPORTANCE_LOW).apply {
                setSound(null, null)
                enableVibration(false)
            }
            nm.createNotificationChannel(channel)
        }
        val title = when {
            isManual -> "АнтиОбман ИИ: слушаю рядом"
            trusted -> "АнтиОбман ИИ: звонок от контакта"
            else -> "АнтиОбман ИИ защищает разговор"
        }
        val body = when {
            isManual -> "Анализ идёт, запись не ведётся"
            trusted -> "Звонок от контакта — алармы отключены"
            else -> "Включите динамик во время разговора с незнакомцем"
        }
        val notif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, ch)
                .setContentTitle(title)
                .setContentText(body)
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this).setContentTitle(title).setSmallIcon(android.R.drawable.ic_btn_speak_now).build()
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            startForeground(101, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(101, notif)
        }

        if (!PipelineState.isRunning) {
            val ctx = applicationContext
            val store = StoreAdapter(ctx)
            val whisperAsr = WhisperAsr(ctx, autoFreeOnStop = false)
            val systemAsr = SystemAsr(ctx)
            val primary = object : AsrPort {
                override fun start(onPartial: (String) -> Unit): Boolean =
                    if (com.sovetchik.screen.settings.AiModelPrefs.getAsrEngine(ctx) != "SYSTEM") whisperAsr.start(onPartial) else systemAsr.start(onPartial)
                override fun feed(pcm: ShortArray) {
                    if (com.sovetchik.screen.settings.AiModelPrefs.getAsrEngine(ctx) != "SYSTEM") whisperAsr.feed(pcm) else systemAsr.feed(pcm)
                }
                override fun stop() {
                    whisperAsr.stop()
                    systemAsr.stop()
                }
            }
            val p = AnalysisPipeline(
                store = store,
                audioCapture = AudioCapture(if (isManual) AudioCapture.Profile.NEARBY else AudioCapture.Profile.CALL),
                primaryAsr = primary,
                fallbackAsr = systemAsr,
                overlay = OverlayController(ctx),
                netClient = NetClient("https://sovetnik.local", store.getInstallId()),
                enableSpeakerFn = { SpeakerController(ctx).enableSpeaker() },
                disableSpeakerFn = { SpeakerController(ctx).disableSpeaker() },
                answerCallFn = { CallAnswerController(ctx).answerIfRinging() },
                onPushAlert = { block, cgs -> AlertNotifier.showHighAlertPush(ctx, block, cgs) },
                gemmaAnalyzer = GemmaAnalyzer(ctx),
                appContext = ctx,
                onLiveTranscript = { txt -> PipelineState.liveText = txt },
                onTrustedContactChanged = { flag -> PipelineState.isTrustedContact = flag },
                onAutoStop = { onManualAutoStopped() }
            )
            PipelineState.liveText = ""
            PipelineState.isTrustedContact = trusted
            PipelineState.isManual = isManual
            PipelineState.isRunning = true
            p.startSession(callCtx, now, manual = isManual)
            pipeline = p
        }
        return START_NOT_STICKY
    }

    private fun onManualAutoStopped() {
        pipeline = null
        PipelineState.isRunning = false
        PipelineState.isManual = false
        if (CallRegistry.current()?.isContact != true) PipelineState.isTrustedContact = false
        PipelineState.liveText = ""
        try {
            @Suppress("DEPRECATION")
            val vib = getSystemService(VIBRATOR_SERVICE) as? android.os.Vibrator
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib?.vibrate(android.os.VibrationEffect.createOneShot(200L, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vib?.vibrate(200L)
            }
        } catch (_: Throwable) {}
        try {
            val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            val n = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Notification.Builder(this, "sovetchik_guard_silent")
                    .setContentTitle("АнтиОбман ИИ: анализ остановлен")
                    .setContentText("Анализ остановлен: тишина")
                    .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                    .build()
            } else {
                @Suppress("DEPRECATION")
                Notification.Builder(this).setContentTitle("Анализ остановлен: тишина").setSmallIcon(android.R.drawable.ic_btn_speak_now).build()
            }
            nm.notify(102, n)
        } catch (_: Throwable) {}
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun stopInternal() {
        pipeline?.stopSession()
        pipeline = null
        PipelineState.isRunning = false
        PipelineState.isManual = false
        if (CallRegistry.current()?.isContact != true) PipelineState.isTrustedContact = false
        PipelineState.liveText = ""
    }

    override fun onDestroy() {
        stopInternal()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
}
