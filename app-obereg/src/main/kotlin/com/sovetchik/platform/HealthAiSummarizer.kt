package com.sovetchik.platform

import com.sovetchik.screen.settings.AiPromptsStore

import android.content.Context
import com.sovetchik.core.SessionRecord
import com.sovetchik.core.store.HealthEntry
import com.sovetchik.screen.settings.AiModelPrefs
import com.sovetchik.screen.settings.GemmaVariant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class HealthSummaryResult(
    val isRedFlag: Boolean,
    val bannerText: String,
    val bullets: List<String>,
    val recommendation: String,
    val usedGemma: Boolean
)

object HealthAiSummarizer {

    private val criticalTags = listOf("боль в груди", "одышка", "онемение")

    fun checkImmediateRedFlag(entry: HealthEntry): String? {
        val lowNote = entry.note.lowercase()
        val hasCritTag = criticalTags.any { it in lowNote }
        return if (entry.sys >= 180 || entry.dia >= 120 || hasCritTag) {
            "🚨 ВНИМАНИЕ: Зафиксированы критические показатели (${entry.sys}/${entry.dia} мм рт. ст.${if (entry.note.isNotBlank()) ", ${entry.note}" else ""}). При ухудшении самочувствия немедленно обратитесь за скорой медицинской помощью (103 / 112)!"
        } else null
    }

    suspend fun buildPeriodSummary(
        context: Context,
        allEntries: List<HealthEntry>,
        sessions: List<SessionRecord>,
        days: Int,
        clinicalStyle: Boolean = false
    ): HealthSummaryResult = withContext(Dispatchers.IO) {
        val cutoff = System.currentTimeMillis() - days * 24L * 60L * 60L * 1000L
        val entries = allEntries.filter { it.timestampMs >= cutoff }.sortedByDescending { it.timestampMs }
        val recentAlerts = sessions.filter { it.startedAt >= cutoff && it.categoryIds.contains("senior_guard") }

        if (entries.isEmpty()) {
            return@withContext HealthSummaryResult(
                isRedFlag = false,
                bannerText = "",
                bullets = listOf("За последние $days дн. измерений давления и пульса ещё нет."),
                recommendation = "Добавьте несколько утренних и вечерних замеров для анализа динамики.",
                usedGemma = false
            )
        }

        val hasRedFlag = entries.any { checkImmediateRedFlag(it) != null }
        val banner = entries.firstNotNullOfOrNull { checkImmediateRedFlag(it) }.orEmpty()

        val avgSys = entries.map { it.sys }.average().toInt()
        val avgDia = entries.map { it.dia }.average().toInt()
        val minP = entries.minOf { it.pulse }
        val maxP = entries.maxOf { it.pulse }

        val highEntries = entries.filter { it.sys >= 140 || it.dia >= 90 }
        val eveningHigh = highEntries.count {
            val h = Calendar.getInstance().apply { timeInMillis = it.timestampMs }.get(Calendar.HOUR_OF_DAY)
            h in 18..23
        }
        val morningHigh = highEntries.count {
            val h = Calendar.getInstance().apply { timeInMillis = it.timestampMs }.get(Calendar.HOUR_OF_DAY)
            h in 5..11
        }
        val highWithSymptoms = highEntries.filter { it.note.isNotBlank() && it.note != "Норма" }

        val baseBullets = mutableListOf<String>()
        baseBullets.add("Среднее АД: $avgSys/$avgDia мм рт. ст. (${if (avgSys >= 135 || avgDia >= 85) "выше целевого диапазона для домашних измерений" else "в пределах целевых значений"}). ")
        if (highEntries.isNotEmpty()) {
            val timeHint = when {
                eveningHigh > morningHigh && eveningHigh > 0 -> ", преимущественно в вечернее время (18:00–23:00 — $eveningHigh эп.)"
                morningHigh > eveningHigh && morningHigh > 0 -> ", преимущественно в утренние часы (05:00–11:00 — $morningHigh эп.)"
                else -> ""
            }
            baseBullets.add("Эпизоды повышения АД (≥140/90): ${highEntries.size} из ${entries.size} замеров$timeHint.")
        } else {
            baseBullets.add("Эпизодов повышения АД (≥140/90) за период не зафиксировано.")
        }
        if (highWithSymptoms.isNotEmpty()) {
            val tags = highWithSymptoms.map { it.note }.distinct().joinToString(", ")
            baseBullets.add("Связь с самочувствием: подъёмы АД сопровождались отметками «$tags» (${highWithSymptoms.size} сл.).")
        }
        baseBullets.add("ЧСС в покое: $minP–$maxP уд/мин (${if (maxP <= 95 && minP >= 50) "стабильный ритм" else "отмечены колебания пульса"}). ")
        if (recentAlerts.isNotEmpty()) {
            baseBullets.add("События охраны 24/7: зафиксировано ${recentAlerts.size} срабатываний датчиков падения/активности за период.")
        }

        val gemmaBullets = tryRunGemma(context, entries, recentAlerts, days, clinicalStyle)
        val finalBullets = if (gemmaBullets.isNotEmpty()) gemmaBullets else baseBullets
        val rec = if (highEntries.isNotEmpty() || hasRedFlag) {
            "Покажите этот отчёт терапевту или кардиологу — данные помогут врачу оценить суточный профиль давления."
        } else {
            "Показатели стабильны. Продолжайте плановый самоконтроль и передайте отчёт врачу на приёме."
        }

        HealthSummaryResult(
            isRedFlag = hasRedFlag,
            bannerText = banner,
            bullets = finalBullets,
            recommendation = rec,
            usedGemma = gemmaBullets.isNotEmpty()
        )
    }

    private fun tryRunGemma(
        context: Context,
        entries: List<HealthEntry>,
        alerts: List<SessionRecord>,
        days: Int,
        clinicalStyle: Boolean
    ): List<String> {
        val variant = AiModelPrefs.getActive(context)
        if (variant == GemmaVariant.NONE || !AiModelPrefs.isInstalled(context, variant)) return emptyList()
        val path = AiModelPrefs.modelFile(context, variant).absolutePath
        val df = SimpleDateFormat("dd.MM HH:mm", Locale.getDefault())
        val logLines = entries.take(25).joinToString("\n") {
            "- ${df.format(Date(it.timestampMs))}: АД ${it.sys}/${it.dia}, пульс ${it.pulse}${if (it.note.isNotBlank()) ", симптом/заметка: ${it.note}" else ""}"
        }
        val alertLines = if (alerts.isEmpty()) "нет" else alerts.take(5).joinToString("; ") {
            "${df.format(Date(it.startedAt))}: ${it.phrases.joinToString()}"
        }
        val styleRule = if (clinicalStyle) {
            "Стиль: сухой клинический отчёт для врача (без обращений к пациенту)."
        } else {
            "Стиль: понятная карточка итогов для пациента и родственников."
        }

        val sysPrompt = AiPromptsStore.getHealthPrompt(context)
        val prompt = """
            $sysPrompt
            Проанализируй дневник самоконтроля давления и пульса за $days дн.
            $styleRule
            СТРОГИЕ ПРАВИЛА:
            1. КАТЕГОРИЧЕСКИ ЗАПРЕЩЕНО ставить диагнозы (например, «гипертония») и назначать или упоминать названия лекарств.
            2. Пиши только сухие факты, временные паттерны (утро/вечер) и корреляции с симптомами и событиями охраны.
            3. Выдай ровно 3–4 коротких пункта, каждый с новой строки начиная со знака "• ".

            Замеры:
            $logLines

            События датчиков падения/охраны: $alertLines
        """.trimIndent()
        val raw = GemmaAnalyzer.runOneShotSync(context, prompt, 180)
        return raw.lines()
            .map { it.trim() }
            .filter { it.startsWith("•") || it.startsWith("-") || it.startsWith("*") }
            .map { "• " + it.trimStart('•', '-', '*', ' ') }
            .take(4)
    }
}
