package com.sovetchik.platform

import kotlin.math.abs
import kotlin.math.sqrt

class DeepfakeVoiceDetector(private val sampleRate: Int = 16000) {
    private var analyzedWindows = 0
    private var syntheticScore = 0
    @Volatile var alertTriggered = false
        private set

    fun reset() {
        analyzedWindows = 0
        syntheticScore = 0
        alertTriggered = false
    }

    fun feedPcm16(samples: ShortArray): String? {
        if (alertTriggered || samples.size < 1600) return null
        val sampleCount = samples.size
        val frameSize = (sampleRate * 0.02).toInt().coerceAtLeast(160)
        val totalFrames = sampleCount / frameSize
        if (totalFrames < 10) return null

        var activeFrames = 0
        var sumCrest = 0.0
        val zcrList = ArrayList<Double>(totalFrames)

        for (f in 0 until totalFrames) {
            val start = f * frameSize
            var sq = 0.0
            var peak = 0
            var zc = 0
            var prev = samples[start].toInt()
            for (j in start until start + frameSize) {
                val v = samples[j].toInt()
                val a = abs(v)
                if (a > peak) peak = a
                sq += v.toDouble() * v.toDouble()
                if ((v >= 0 && prev < 0) || (v < 0 && prev >= 0)) zc++
                prev = v
            }
            val rms = sqrt(sq / frameSize)
            if (rms > 450.0) {
                activeFrames++
                sumCrest += (peak.toDouble() / rms)
                zcrList.add(zc.toDouble() / frameSize)
            }
        }

        if (activeFrames < totalFrames * 0.45) return null
        analyzedWindows++

        val activeRatio = activeFrames.toDouble() / totalFrames
        val avgCrest = sumCrest / activeFrames
        val meanZcr = zcrList.average()
        var zcrVar = 0.0
        for (z in zcrList) zcrVar += (z - meanZcr) * (z - meanZcr)
        zcrVar /= zcrList.size

        var markers = 0
        if (activeRatio > 0.92) markers++
        if (avgCrest >= 1.4 && avgCrest <= 3.15) markers++
        if (zcrVar < 0.0012) markers++

        if (markers >= 2) syntheticScore += 2 else syntheticScore = (syntheticScore - 1).coerceAtLeast(0)

        if (analyzedWindows >= 6 && syntheticScore >= 8) {
            alertTriggered = true
            return "🤖 ВНИМАНИЕ: ВОЗМОЖЕН ДИПФЕЙК (ПОДДЕЛКА ГОЛОСА)! Речь звучит как синтезированная — спросите семейный пароль!"
        }
        return null
    }
}
