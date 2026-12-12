package com.sovetchik.platform

import com.sovetchik.screen.settings.AiPromptsStore

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.sovetchik.screen.settings.AiModelPrefs
import com.sovetchik.screen.settings.GemmaVariant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.abs

object AudioHealthVerifier {

    private val distressWords = listOf(
        "помогите", "помощь", "больно", "плохо", "сердце", "голова",
        "кружится", "упал", "упала", "встать", "скорую", "врача",
        "дышать", "тяжело", "спасите", "вода", "воды", "таблетки"
    )

    suspend fun assessEnvironment(context: Context): String = withContext(Dispatchers.IO) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            return@withContext "Аудиопроверка: нет разрешения на микрофон"
        }

        val capture = AudioCapture()
        if (!capture.start()) {
            return@withContext "Аудиопроверка: микрофон занят другим приложением"
        }

        val asr = VoskAsr(context)
        var lastTranscript = ""
        val asrOk = try {
            asr.start { text -> if (text.isNotBlank()) lastTranscript = text }
        } catch (_: Throwable) { false }

        var maxPeak = 0
        var sumAmp = 0L
        var samplesCount = 0L

        try {
            repeat(7) {
                delay(1000L)
                val pcm = capture.takeWindow(1)
                if (pcm.isNotEmpty()) {
                    for (s in pcm) {
                        val a = abs(s.toInt())
                        if (a > maxPeak) maxPeak = a
                        sumAmp += a
                        samplesCount++
                    }
                    if (asrOk) {
                        try { asr.feed(pcm) } catch (_: Throwable) {}
                    }
                }
            }
        } finally {
            try { if (asrOk) asr.stop() } catch (_: Throwable) {}
            try { capture.stop(); capture.clearBuffer() } catch (_: Throwable) {}
        }

        val avgAmp = if (samplesCount > 0) (sumAmp / samplesCount).toInt() else 0
        val cleanText = lastTranscript.trim()
        val lower = cleanText.lowercase()
        val foundKeywords = distressWords.filter { it in lower }

        val acousticStatus = when {
            maxPeak < 450 && avgAmp < 120 -> "В комнате полная тишина (ответа на голос нет)"
            maxPeak > 9000 && cleanText.isBlank() -> "Слышны громкие невнятные звуки / стоны / шум"
            foundKeywords.isNotEmpty() -> "Услышаны тревожные слова: «${foundKeywords.joinToString(", ")}»"
            cleanText.isNotBlank() -> "Услышана речь: «${cleanText.take(80)}»"
            else -> "Фоновый шум без разборчивой речи (уровень $avgAmp)"
        }

        val aiNote = runGemmaSummaryIfInstalled(context, acousticStatus, cleanText)
        if (aiNote.isNotBlank()) "$acousticStatus. ИИ: $aiNote" else acousticStatus
    }

    private fun runGemmaSummaryIfInstalled(context: Context, acousticStatus: String, transcript: String): String {
        val sysPrompt = AiPromptsStore.getFallPrompt(context)
        val prompt = """
            $sysPrompt
            Датчик зафиксировал падение или отсутствие активности пожилого человека.
            За 7 секунд микрофон зафиксировал: "$acousticStatus". Распознанная речь: "$transcript".
            Сформулируй ОДНО короткое предложение на русском языке для родственников о состоянии человека (без воды).
        """.trimIndent()
        return GemmaAnalyzer.runOneShotSync(context, prompt, 64).replace("\n", " ").take(140)
    }
}
