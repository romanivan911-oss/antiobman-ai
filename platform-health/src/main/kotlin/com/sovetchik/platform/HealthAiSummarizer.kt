package com.sovetchik.platform

import android.content.Context
import com.sovetchik.core.common.EventRecord
import com.sovetchik.core.health.*
import com.sovetchik.core.store.HealthEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

data class HealthSummaryResult(
    val bullets: List<String>,
    val recommendation: String,
    val usedGemma: Boolean = false,
    val isRedFlag: Boolean = false,
    val bannerText: String = ""
)

object HealthAiSummarizer {
    fun checkImmediateRedFlag(
        entry: HealthEntry,
        sysThreshold: Double = 140.0,
        diaThreshold: Double = 90.0
    ): String? {
        val m = Measurement(
            id = entry.id,
            biomarker = Biomarker.BLOOD_PRESSURE,
            value1 = entry.sys.toDouble(),
            value2 = entry.dia.toDouble(),
            recordedAtMs = entry.timestampMs,
            note = entry.note
        )
        val th = UserThreshold(Biomarker.BLOOD_PRESSURE, maxAllowed = sysThreshold, maxSecondary = diaThreshold, labelRu = "${sysThreshold.toInt()}/${diaThreshold.toInt()}")
        val res = RuleEngine.check(m, th)
        return if (res.exceeded) res.messageRu else null
    }

    suspend fun buildPeriodSummary(
        context: Context,
        entries: List<HealthEntry>,
        events: List<EventRecord>,
        days: Int,
        forDoctor: Boolean = false,
        sysThreshold: Double = 140.0,
        diaThreshold: Double = 90.0
    ): HealthSummaryResult = withContext(Dispatchers.IO) {
        val cutoff = System.currentTimeMillis() - days * 24L * 60L * 60L * 1000L
        val measurements = entries.filter { it.timestampMs >= cutoff }.map { e ->
            val hour = Calendar.getInstance().apply { timeInMillis = e.timestampMs }.get(Calendar.HOUR_OF_DAY)
            Measurement(
                id = e.id,
                biomarker = Biomarker.BLOOD_PRESSURE,
                value1 = e.sys.toDouble(),
                value2 = e.dia.toDouble(),
                recordedAtMs = e.timestampMs,
                isEvening = hour >= 18,
                note = e.note
            )
        }
        val th = UserThreshold(Biomarker.BLOOD_PRESSURE, maxAllowed = sysThreshold, maxSecondary = diaThreshold, labelRu = "${sysThreshold.toInt()}/${diaThreshold.toInt()}")
        val facts = FactsBuilder.build(measurements, Biomarker.BLOOD_PRESSURE, "АД", th)
        val safeSummary = SummaryGuard.sanitize(facts.toTemplateText(), facts)
        val splitLine = HypertensionSplitCalculator.calculate(measurements, th).toDoctorSummaryLine()
        val bullets = mutableListOf(safeSummary, splitLine)
        val recentEvents = events.count { it.startedAt >= cutoff }
        if (recentEvents > 0) {
            bullets.add("Записано событий в журнале за период: $recentEvents.")
        }
        HealthSummaryResult(
            bullets = bullets,
            recommendation = "Показываем сводку по вашим записям за $days дн. для лечащего врача.",
            usedGemma = false
        )
    }
}
