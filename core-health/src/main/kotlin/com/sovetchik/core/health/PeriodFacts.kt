package com.sovetchik.core.health

import kotlinx.serialization.Serializable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Serializable
data class PeriodFacts(
    val biomarkerLabelRu: String,
    val thresholdLabelRu: String,
    val readingsTotal: Int,
    val withinThresholdCount: Int,
    val outOfThresholdCount: Int,
    val outDates: List<String>,
    val outInEveningCount: Int,
    val missedOrRetrospectiveMedCount: Int
) {
    fun toTemplateText(): String {
        if (readingsTotal == 0) return "За выбранный период записей по показателю «$biomarkerLabelRu» нет."
        val datesPart = if (outDates.isNotEmpty()) " Даты выходов за порог: ${outDates.joinToString(", ")}." else ""
        val eveningPart = if (outInEveningCount > 0) " Из них $outInEveningCount пришлись на вечернее время." else ""
        val medPart = if (missedOrRetrospectiveMedCount > 0) " Отмечено пропусков или записей задним числом по препаратам: $missedOrRetrospectiveMedCount." else ""
        return "За период записано измерений ($biomarkerLabelRu): $readingsTotal. " +
            "В пределах вашего порога ($thresholdLabelRu): $withinThresholdCount. " +
            "Выходов за ваш порог: $outOfThresholdCount.$datesPart$eveningPart$medPart Показываю эти записи для вашего врача."
    }
}

object FactsBuilder {
    fun build(
        measurements: List<Measurement>,
        biomarker: Biomarker,
        biomarkerLabelRu: String,
        threshold: UserThreshold?
    ): PeriodFacts {
        val df = SimpleDateFormat("dd.MM HH:mm", Locale("ru"))
        val target = measurements.filter { it.biomarker == biomarker }.sortedBy { it.recordedAtMs }
        val medMisses = measurements.count { it.biomarker == Biomarker.MEDICATION && it.source == MeasurementSource.RETROSPECTIVE }
        var within = 0
        var out = 0
        var eveningOut = 0
        val dates = mutableListOf<String>()
        for (m in target) {
            val res = RuleEngine.check(m, threshold)
            if (res.exceeded) {
                out++
                if (m.isEvening) eveningOut++
                dates.add(df.format(Date(m.recordedAtMs)))
            } else {
                within++
            }
        }
        return PeriodFacts(
            biomarkerLabelRu = biomarkerLabelRu,
            thresholdLabelRu = threshold?.labelRu ?: "не задан",
            readingsTotal = target.size,
            withinThresholdCount = within,
            outOfThresholdCount = out,
            outDates = dates,
            outInEveningCount = eveningOut,
            missedOrRetrospectiveMedCount = medMisses
        )
    }
}

object SummaryGuard {
    private val forbiddenWords = listOf(
        "у вас", "диагноз", "симптом", "признак", "рекомендую", "примите",
        "немедленно", "риск", "прогноз", "норма", "болезнь", "лечение",
        "выявляет", "распознаёт", "диагностирует", "предсказывает", "определяет состояние"
    )

    fun sanitize(candidateText: String, facts: PeriodFacts): String {
        val low = candidateText.lowercase()
        if (forbiddenWords.any { it in low }) return facts.toTemplateText()
        val numRx = Regex("[0-9]+")
        val allowed = mutableSetOf(
            facts.readingsTotal.toString(),
            facts.withinThresholdCount.toString(),
            facts.outOfThresholdCount.toString(),
            facts.outInEveningCount.toString(),
            facts.missedOrRetrospectiveMedCount.toString()
        )
        numRx.findAll(facts.thresholdLabelRu).forEach { allowed.add(it.value) }
        for (d in facts.outDates) { numRx.findAll(d).forEach { allowed.add(it.value) } }
        val found = numRx.findAll(candidateText).map { it.value }.toList()
        if (found.any { it !in allowed }) return facts.toTemplateText()
        return candidateText.trim().ifEmpty { facts.toTemplateText() }
    }
}
