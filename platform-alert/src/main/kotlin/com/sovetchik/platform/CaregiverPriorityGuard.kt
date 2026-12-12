package com.sovetchik.platform

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.sovetchik.core.common.Caregiver

object CaregiverPriorityGuard {
    private const val PRIORITY_WINDOW_MS = 15 * 60 * 1000L
    @Volatile private var lastHighAlertAt = 0L
    @Volatile private var alarmPlayer: MediaPlayer? = null

    fun markHighAlertTriggered(context: Context) {
        lastHighAlertAt = System.currentTimeMillis()
        context.getSharedPreferences("sovetchik_family", Context.MODE_PRIVATE)
            .edit().putLong("last_high_alert_at", lastHighAlertAt).apply()
    }

    fun isPriorityWindowActive(context: Context): Boolean {
        val ts = if (lastHighAlertAt > 0L) lastHighAlertAt else
            context.getSharedPreferences("sovetchik_family", Context.MODE_PRIVATE).getLong("last_high_alert_at", 0L)
        if (ts == 0L) return false
        return (System.currentTimeMillis() - ts) <= PRIORITY_WINDOW_MS
    }

    private fun last10(raw: String): String = raw.filter { it.isDigit() }.takeLast(10)

    fun findMatchingCaregiver(incomingNumber: String, caregivers: List<Caregiver>): Caregiver? {
        val target = last10(incomingNumber)
        if (target.length < 7) return null
        return caregivers.firstOrNull { it.enabled && last10(it.chatId) == target }
    }

    fun onIncomingCallFromCaregiverIfUrgent(context: Context, incomingNumber: String, caregivers: List<Caregiver>): Boolean {
        if (!isPriorityWindowActive(context)) return false
        val cg = findMatchingCaregiver(incomingNumber, caregivers) ?: return false
        startLoudBreakthrough(context, cg.name)
        return true
    }

    fun startLoudBreakthrough(context: Context, caregiverName: String) {
        stopLoudBreakthrough()
        try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            if (am != null) {
                try { am.ringerMode = AudioManager.RINGER_MODE_NORMAL } catch (_: Throwable) {}
                val maxRing = am.getStreamMaxVolume(AudioManager.STREAM_RING)
                try { am.setStreamVolume(AudioManager.STREAM_RING, maxRing, 0) } catch (_: Throwable) {}
                val maxAlarm = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
                try { am.setStreamVolume(AudioManager.STREAM_ALARM, maxAlarm, 0) } catch (_: Throwable) {}
            }
        } catch (_: Throwable) {}

        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            if (uri != null) {
                val mp = MediaPlayer().apply {
                    setDataSource(context, uri)
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    isLooping = true
                    prepare()
                    start()
                }
                alarmPlayer = mp
            }
        } catch (_: Throwable) {}

        try {
            val pattern = longArrayOf(0, 600, 200, 600, 200, 800)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
            } else {
                @Suppress("DEPRECATION") val v = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) v?.vibrate(VibrationEffect.createWaveform(pattern, 0))
                else @Suppress("DEPRECATION") v?.vibrate(2000L)
            }
        } catch (_: Throwable) {}
    }

    fun stopLoudBreakthrough() {
        try {
            alarmPlayer?.stop()
            alarmPlayer?.release()
        } catch (_: Throwable) {}
        alarmPlayer = null
    }
}
