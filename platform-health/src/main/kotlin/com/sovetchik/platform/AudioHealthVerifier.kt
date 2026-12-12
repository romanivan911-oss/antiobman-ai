package com.sovetchik.platform

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.sqrt

object AudioHealthVerifier {
    suspend fun assessEnvironment(context: Context): String = withContext(Dispatchers.IO) {
        try {
            val capture = AudioCapture()
            if (!capture.start()) return@withContext "Аудиопроверка: микрофон недоступен."
            var activeChunks = 0
            var totalChunks = 0
            val job = launch {
                while (isActive) {
                    delay(500L)
                    val frame = capture.takeWindow(1)
                    if (frame.isNotEmpty()) {
                        totalChunks++
                        var sumSq = 0.0
                        for (s in frame) sumSq += s.toDouble() * s.toDouble()
                        val rms = sqrt(sumSq / frame.size)
                        if (rms > 650.0) activeChunks++
                    }
                }
            }
            delay(7000L)
            job.cancel()
            capture.stop()
            if (totalChunks == 0) return@withContext "Аудиопроверка: данных с микрофона нет."
            val ratio = (activeChunks * 100) / totalChunks
            if (ratio > 15) "Аудиопроверка (7 сек): зафиксирована звуковая активность ($ratio%)."
            else "Аудиопроверка (7 сек): вокруг тихо ($ratio%)."
        } catch (_: Throwable) {
            "Аудиопроверка не выполнена."
        }
    }
}
