package com.sovetchik.platform

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AutomaticGainControl
import android.os.Build
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean

class AudioCapture(private val profile: Profile = Profile.CALL) {
    enum class Profile { CALL, NEARBY }

    fun vadThresholdDb(): Double = if (profile == Profile.NEARBY) -50.0 else -42.0
    private val sampleRate = 16000
    private val buffer = ConcurrentLinkedQueue<Short>()
    private val running = AtomicBoolean(false)
    private var recordThread: Thread? = null

    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        if (running.get()) return true
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(3200)

        val sources = if (profile == Profile.NEARBY) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                intArrayOf(
                    MediaRecorder.AudioSource.UNPROCESSED,
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    MediaRecorder.AudioSource.CAMCORDER,
                    MediaRecorder.AudioSource.MIC
                )
            } else {
                intArrayOf(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    MediaRecorder.AudioSource.CAMCORDER,
                    MediaRecorder.AudioSource.MIC
                )
            }
        } else {
            intArrayOf(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                MediaRecorder.AudioSource.CAMCORDER,
                MediaRecorder.AudioSource.MIC
            )
        }

        var recorder: AudioRecord? = null
        for (src in sources) {
            try {
                val r = AudioRecord(
                    src,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf * 2
                )
                if (r.state == AudioRecord.STATE_INITIALIZED) {
                    r.startRecording()
                    if (r.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                        recorder = r
                        break
                    }
                }
                r.release()
            } catch (_: Throwable) {}
        }

        val activeRecorder = recorder ?: return false
        try { if (AutomaticGainControl.isAvailable()) AutomaticGainControl.create(activeRecorder.audioSessionId)?.enabled = true } catch (_: Throwable) {}

        running.set(true)
        recordThread = Thread {
            val chunk = ShortArray(1600)
            try {
                while (running.get()) {
                    val read = activeRecorder.read(chunk, 0, chunk.size)
                    if (read > 0) {
                        val gain = if (profile == Profile.NEARBY) 2 else 1
                        for (i in 0 until read) {
                            val s = (chunk[i].toInt() * gain).coerceIn(-32768, 32767).toShort()
                            buffer.add(s)
                        }
                        while (buffer.size > sampleRate * 10) buffer.poll()
                    }
                }
            } finally {
                try { activeRecorder.stop() } catch (_: Throwable) {}
                activeRecorder.release()
            }
        }.apply { isDaemon = true; start() }
        return true
    }

    fun takeWindow(seconds: Int): ShortArray {
        val count = buffer.size.coerceAtMost(sampleRate * seconds)
        if (count <= 0) return ShortArray(0)
        val out = ShortArray(count)
        for (i in 0 until count) {
            out[i] = buffer.poll() ?: 0
        }
        return out
    }

    fun clearBuffer() {
        buffer.clear()
    }

    fun stop() {
        running.set(false)
        recordThread?.interrupt()
        recordThread = null
    }
}
