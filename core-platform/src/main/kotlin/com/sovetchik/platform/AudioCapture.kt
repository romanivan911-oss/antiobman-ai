package com.sovetchik.platform

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AutomaticGainControl
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean

class AudioCapture {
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

        val sources = intArrayOf(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            MediaRecorder.AudioSource.CAMCORDER,
            MediaRecorder.AudioSource.MIC
        )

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
                        for (i in 0 until read) {
                            val boosted = (chunk[i].toInt() * 3).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                            buffer.add(boosted)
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
