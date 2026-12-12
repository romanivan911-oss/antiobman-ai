package com.sovetchik.platform

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build

class SpeakerController(private val context: Context) {
    private val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var hintNeeded = false

    fun enableSpeaker(): Boolean {
        return try {
            if (am.mode != AudioManager.MODE_IN_CALL) {
                am.mode = AudioManager.MODE_IN_COMMUNICATION
            }
            var switched = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val speaker = am.availableCommunicationDevices.firstOrNull {
                    it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                }
                if (speaker != null) {
                    switched = am.setCommunicationDevice(speaker)
                }
            }
            @Suppress("DEPRECATION")
            am.isSpeakerphoneOn = true
            @Suppress("DEPRECATION")
            val ok = switched || am.isSpeakerphoneOn
            hintNeeded = !ok
            ok
        } catch (_: Throwable) {
            hintNeeded = true
            false
        }
    }

    fun disableSpeaker() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                am.clearCommunicationDevice()
            }
            @Suppress("DEPRECATION")
            am.isSpeakerphoneOn = false
        } catch (_: Throwable) {}
    }

    fun speakerHintNeeded(): Boolean = hintNeeded
}
