package com.sovetchik.platform

import android.content.Context
import android.util.Log
import com.sovetchik.platform.audio.WhisperEngine

class WhisperAsr(
    private val context: Context,
    val engine: WhisperEngine = WhisperEngine(context),
    private val autoFreeOnStop: Boolean = true
) : AsrPort {

    private val lock = Any()
    private val vadScratch = ShortArray(FRAME_SAMPLES)
    private var vadFill = 0
    private val preRoll = ShortArray(PRE_ROLL_SAMPLES)
    private var preRollLen = 0
    private var segBuf = ShortArray(MAX_SEGMENT_SAMPLES)
    private var segLen = 0
    private var inSpeech = false
    private var silenceFrames = 0

    @Volatile private var running = false
    @Volatile private var partialCb: ((String) -> Unit)? = null

    override fun start(onPartial: (String) -> Unit): Boolean {
        if (!engine.isModelInstalled()) return false
        synchronized(lock) {
            resetBuffersLocked()
            partialCb = onPartial
            running = true
        }
        Log.i("SovetchikWhisper", "WhisperAsr.start() -> preload"); engine.preload()
        return true
    }

    override fun feed(pcm: ShortArray) {
        if (!running || pcm.isEmpty()) return
        val toDispatch = mutableListOf<ShortArray>()
        synchronized(lock) {
            if (!running) return
            var idx = 0
            while (idx < pcm.size) {
                val take = minOf(FRAME_SAMPLES - vadFill, pcm.size - idx)
                pcm.copyInto(vadScratch, vadFill, idx, idx + take)
                vadFill += take
                idx += take
                if (vadFill == FRAME_SAMPLES) {
                    processFrameLocked(vadScratch, toDispatch)
                    vadFill = 0
                }
            }
        }
        for (seg in toDispatch) dispatchSegment(seg)
    }

    override fun stop() {
        val tail: ShortArray?
        val savedCb: ((String) -> Unit)?
        synchronized(lock) {
            running = false
            savedCb = partialCb
            tail = if (inSpeech && segLen >= MIN_TAIL_SAMPLES) segBuf.copyOf(segLen) else null
            resetBuffersLocked()
            partialCb = null
        }
        if (tail != null) dispatchSegment(tail, savedCb)
        if (autoFreeOnStop) engine.free()
    }

    private fun processFrameLocked(frame: ShortArray, out: MutableList<ShortArray>) {
        val speech = Vad.isSpeech(frame, -46.0)
        if (!inSpeech) {
            if (speech) {
                inSpeech = true
                silenceFrames = 0
                appendSegLocked(preRoll, preRollLen)
                preRollLen = 0
                appendSegLocked(frame, frame.size)
            } else {
                appendPreRollLocked(frame)
            }
            return
        }
        appendSegLocked(frame, frame.size)
        if (speech) {
            silenceFrames = 0
        } else {
            silenceFrames++
        }
        val pauseReached = silenceFrames >= SILENCE_FRAMES_TO_FLUSH && segLen >= MIN_SEGMENT_SAMPLES
        val maxReached = segLen >= MAX_SEGMENT_SAMPLES
        if (pauseReached || maxReached) {
            out.add(segBuf.copyOf(segLen))
            segBuf.fill(0, 0, segLen)
            segLen = 0
            inSpeech = false
            silenceFrames = 0
        }
    }

    private fun appendPreRollLocked(frame: ShortArray) {
        val keep = (preRollLen + frame.size - PRE_ROLL_SAMPLES).coerceAtLeast(0)
        if (keep > 0 && keep < preRollLen) {
            preRoll.copyInto(preRoll, 0, keep, preRollLen)
            preRollLen -= keep
        } else if (keep >= preRollLen) {
            preRollLen = 0
        }
        frame.copyInto(preRoll, preRollLen)
        preRollLen += frame.size
    }

    private fun appendSegLocked(src: ShortArray, count: Int) {
        val n = minOf(count, MAX_SEGMENT_SAMPLES - segLen)
        if (n > 0) {
            src.copyInto(segBuf, segLen, 0, n)
            segLen += n
        }
    }

    private fun resetBuffersLocked() {
        vadScratch.fill(0); vadFill = 0
        preRoll.fill(0); preRollLen = 0
        segBuf.fill(0); segLen = 0
        inSpeech = false; silenceFrames = 0
    }

    private fun dispatchSegment(samples: ShortArray, cbOverride: ((String) -> Unit)? = null) {
        val bytes = ByteArray(samples.size * 2)
        for (i in samples.indices) {
            val v = samples[i].toInt()
            bytes[2 * i] = (v and 0xFF).toByte()
            bytes[2 * i + 1] = ((v ushr 8) and 0xFF).toByte()
        }
        samples.fill(0)
        val cb = cbOverride ?: partialCb ?: return
        Log.i("SovetchikWhisper", "dispatchSegment bytes=${bytes.size}"); engine.transcribe(bytes) { text -> Log.i("SovetchikWhisper", "result='$text'");
            val clean = text.trim()
            if (clean.isNotEmpty()) cb(clean)
        }
    }

    companion object {
        private const val SAMPLE_RATE = 16_000
        private const val FRAME_SAMPLES = SAMPLE_RATE / 50          // 320 (20 мс)
        private const val PRE_ROLL_SAMPLES = FRAME_SAMPLES * 15     // 300 мс
        private const val MIN_TAIL_SAMPLES = FRAME_SAMPLES * 20     // 400 мс
        private const val MIN_SEGMENT_SAMPLES = SAMPLE_RATE * 2     // 2.0 с
        private const val MAX_SEGMENT_SAMPLES = SAMPLE_RATE * 4     // 4.0 с
        private const val SILENCE_FRAMES_TO_FLUSH = 55              // 700 мс паузы
    }
}
