package com.sovetchik.platform

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.sovetchik.screen.settings.AiModelPrefs
import com.sovetchik.screen.settings.GemmaVariant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

data class ParsedVoiceMeasurement(
    val sys: Int?,
    val dia: Int?,
    val pulse: Int?,
    val note: String
)

object VoiceNoteHelper {

    suspend fun recordAndParse(context: Context): Result<ParsedVoiceMeasurement> = withContext(Dispatchers.IO) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            return@withContext Result.failure(IllegalStateException("Нет разрешения на микрофон"))
        }
        val capture = AudioCapture()
        if (!capture.start()) {
            return@withContext Result.failure(IllegalStateException("Микрофон занят"))
        }
        val asr = WhisperAsr(context)
        var lastText = ""
        val ok = try {
            asr.start { t -> if (t.isNotBlank()) lastText = t }
        } catch (_: Throwable) { false }

        if (!ok) {
            capture.stop()
            return@withContext Result.failure(IllegalStateException("Офлайн-распознаватель речи не готов"))
        }

        try {
            repeat(6) {
                delay(1000L)
                val pcm = capture.takeWindow(1)
                if (pcm.isNotEmpty()) {
                    try { asr.feed(pcm) } catch (_: Throwable) {}
                }
            }
        } finally {
            try { asr.stop() } catch (_: Throwable) {}
            try { capture.stop(); capture.clearBuffer() } catch (_: Throwable) {}
        }

        val raw = lastText.trim()
        if (raw.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Речь не услышана, попробуйте громче"))
        }

        val parsed = parseWithGemmaOrFallback(context, raw)
        Result.success(parsed)
    }

    private fun parseWithGemmaOrFallback(context: Context, rawSpeech: String): ParsedVoiceMeasurement {
        val fallback = parseFallback(rawSpeech)
        val variant = AiModelPrefs.getActive(context)
        if (variant == GemmaVariant.NONE || !AiModelPrefs.isInstalled(context, variant)) return fallback

        val prompt = """
            Извлеки из голосовой фразы пациента верхнее давление (SYS), нижнее давление (DIA), пульс (PULSE) и текстовую заметку о самочувствии.
            Фраза: "$rawSpeech"
            Ответь СТРОГО в 4 строки:
            SYS: число или 0
            DIA: число или 0
            PULSE: число или 0
            NOTE: короткая исправленная заметка без цифр давления или пусто
        """.trimIndent()
        val resp = GemmaAnalyzer.runOneShotSync(context, prompt, 96)
        if (resp.isBlank()) return fallback
        var sys: Int? = null
        var dia: Int? = null
        var pulse: Int? = null
        var note = ""
        for (line in resp.lines()) {
            val t = line.trim()
            when {
                t.startsWith("SYS:", true) -> sys = t.substringAfter(":").trim().filter(Char::isDigit).toIntOrNull()?.takeIf { it in 60..260 }
                t.startsWith("DIA:", true) -> dia = t.substringAfter(":").trim().filter(Char::isDigit).toIntOrNull()?.takeIf { it in 30..180 }
                t.startsWith("PULSE:", true) -> pulse = t.substringAfter(":").trim().filter(Char::isDigit).toIntOrNull()?.takeIf { it in 30..230 }
                t.startsWith("NOTE:", true) -> note = t.substringAfter(":").trim()
            }
        }
        return ParsedVoiceMeasurement(
            sys = sys ?: fallback.sys,
            dia = dia ?: fallback.dia,
            pulse = pulse ?: fallback.pulse,
            note = note.ifBlank { fallback.note }
        )
    }

    private fun parseFallback(raw: String): ParsedVoiceMeasurement {
        val textWithNums = wordsToNumbers(raw.lowercase())
        val nums = Regex("\\d{2,3}").findAll(textWithNums).mapNotNull { it.value.toIntOrNull() }.toList()
        val sys = nums.getOrNull(0)?.takeIf { it in 60..260 }
        val dia = nums.getOrNull(1)?.takeIf { it in 30..180 }
        val pulse = nums.getOrNull(2)?.takeIf { it in 30..230 }
        return ParsedVoiceMeasurement(sys, dia, pulse, raw)
    }

    private fun wordsToNumbers(s: String): String {
        val map = listOf(
            "двести" to 200, "сто" to 100,
            "девяносто" to 90, "восемьдесят" to 80, "семьдесят" to 70, "шестьдесят" to 60,
            "пятьдесят" to 50, "сорок" to 40, "тридцать" to 30, "двадцать" to 20,
            "девятнадцать" to 19, "восемнадцать" to 18, "семнадцать" to 17, "шестнадцать" to 16,
            "пятнадцать" to 15, "четырнадцать" to 14, "тринадцать" to 13, "двенадцать" to 12,
            "одиннадцать" to 11, "десять" to 10,
            "девять" to 9, "восемь" to 8, "семь" to 7, "шесть" to 6, "пять" to 5,
            "четыре" to 4, "три" to 3, "два" to 2, "один" to 1
        )
        val tokens = s.split(Regex("\\s+"))
        val out = mutableListOf<String>()
        var acc = 0
        for (tok in tokens) {
            val found = map.firstOrNull { tok.startsWith(it.first) }?.second
            if (found != null) {
                acc += found
            } else {
                if (acc > 0) { out.add(acc.toString()); acc = 0 }
                out.add(tok)
            }
        }
        if (acc > 0) out.add(acc.toString())
        return out.joinToString(" ")
    }
}
