package com.sovetchik.platform

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class VoiceNoteParsed(val sys: Int?, val dia: Int?, val pulse: Int?, val note: String)

object VoiceNoteHelper {
    suspend fun recordAndParse(context: Context): Result<VoiceNoteParsed> = withContext(Dispatchers.IO) {
        try {
            val vosk = WhisperAsr(context)
            val capture = AudioCapture()
            var transcript = ""
            if (!vosk.start { partial -> if (partial.isNotBlank()) transcript = partial } || !capture.start()) {
                return@withContext Result.failure(IllegalStateException("Не удалось запустить микрофон"))
            }
            val feeder = launch {
                while (isActive) {
                    delay(250L)
                    val frame = capture.takeWindow(1)
                    if (frame.isNotEmpty()) vosk.feed(frame)
                }
            }
            delay(6000L)
            feeder.cancel()
            val tail = capture.takeWindow(1)
            if (tail.isNotEmpty()) vosk.feed(tail)
            capture.stop()
            vosk.stop()

            val clean = transcript.trim()
            if (clean.isBlank()) return@withContext Result.failure(IllegalStateException("Речь не услышана, попробуйте ещё раз"))
            val nums = Regex("[0-9]+").findAll(clean).mapNotNull { it.value.toIntOrNull() }.toList()
            Result.success(
                VoiceNoteParsed(
                    sys = nums.getOrNull(0)?.takeIf { it in 60..260 },
                    dia = nums.getOrNull(1)?.takeIf { it in 30..180 },
                    pulse = nums.getOrNull(2)?.takeIf { it in 30..230 },
                    note = clean
                )
            )
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}
