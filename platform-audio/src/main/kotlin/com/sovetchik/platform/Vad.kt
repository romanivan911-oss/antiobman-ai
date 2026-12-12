package com.sovetchik.platform

import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt

object Vad {
    fun isSpeech(frame: ShortArray, thresholdDb: Double = -42.0): Boolean {
        if (frame.isEmpty()) return false
        var sumSq = 0.0
        var zcr = 0
        for (i in frame.indices) {
            val v = frame[i].toDouble() / 32768.0
            sumSq += v * v
            if (i > 0 && ((frame[i - 1] >= 0 && frame[i] < 0) || (frame[i - 1] < 0 && frame[i] >= 0))) {
                zcr++
            }
        }
        val rms = sqrt(sumSq / frame.size)
        val db = if (rms > 1e-9) 20.0 * log10(rms) else -100.0
        val zcrRatio = zcr.toDouble() / frame.size
        return db > thresholdDb && zcrRatio in 0.01..0.45 && abs(db) < 100.0
    }
}
