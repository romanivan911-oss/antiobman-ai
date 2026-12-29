package com.sovetchik.platform

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.speech.tts.TextToSpeech
import java.util.Locale

object VoiceGuard {
    private const val PHRASE = "Внимание. Не переводите деньги по диктовке. Положите трубку и позвоните близким."
    private const val MIN_INTERVAL_MS = 35_000L
    private const val MAX_PER_CALL = 3

    @Volatile private var tts: TextToSpeech? = null
    @Volatile private var ready = false
    @Volatile private var supported = false
    @Volatile private var lastSpokenAt = 0L
    @Volatile private var callSpokenCount = 0

    fun resetCall() {
        callSpokenCount = 0
        lastSpokenAt = 0L
    }

    fun warmup(context: Context) {
        if (tts != null) return
        val app = context.applicationContext
        tts = TextToSpeech(app) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts ?: return@TextToSpeech
                val res = engine.setLanguage(Locale("ru", "RU"))
                supported = res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED
                if (supported) {
                    engine.setSpeechRate(0.95f)
                    engine.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                }
                ready = true
            }
        }
    }

    fun maybeSpeak(context: Context, isInCall: Boolean = true): Boolean {
        val now = System.currentTimeMillis()
        if (isInCall && callSpokenCount >= MAX_PER_CALL) return false
        if (now - lastSpokenAt < MIN_INTERVAL_MS) return false
        warmup(context)
        lastSpokenAt = now
        if (isInCall) callSpokenCount++
        if (ready && supported && tts != null) {
            val params = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f) }
            tts?.speak(PHRASE, TextToSpeech.QUEUE_FLUSH, params, "sovetchik_guard_$now")
            return true
        }
        vibrateFallback(context)
        return false
    }

    private fun vibrateFallback(context: Context) {
        runCatching {
            @Suppress("DEPRECATION")
            val vib = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 250, 150, 250, 150, 350), -1))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(longArrayOf(0, 250, 150, 250, 150, 350), -1)
            }
        }
    }
}
