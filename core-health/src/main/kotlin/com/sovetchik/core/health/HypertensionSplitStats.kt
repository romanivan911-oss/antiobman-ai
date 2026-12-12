package com.sovetchik.core.health

data class MorningEveningBpStats(
    val morningCount: Int,
    val morningAvgSys: Int?,
    val morningAvgDia: Int?,
    val eveningCount: Int,
    val eveningAvgSys: Int?,
    val eveningAvgDia: Int?,
    val outOfThresholdCount: Int,
    val thresholdLabelRu: String
) {
    fun toDoctorSummaryLine(): String {
        val mPart = if (morningCount > 0) "утро: ${morningAvgSys}/${morningAvgDia} ($morningCount зам.)" else "утро: нет записей"
        val ePart = if (eveningCount > 0) "вечер: ${eveningAvgSys}/${eveningAvgDia} ($eveningCount зам.)" else "вечер: нет записей"
        return "Раздельно по времени суток — $mPart; $ePart. Выходов за ваш порог ($thresholdLabelRu): $outOfThresholdCount."
    }
}

object HypertensionSplitCalculator {
    fun calculate(measurements: List<Measurement>, threshold: UserThreshold?): MorningEveningBpStats {
        val bp = measurements.filter { it.biomarker == Biomarker.BLOOD_PRESSURE && it.value2 != null }
        val morning = bp.filter { !it.isEvening }
        val evening = bp.filter { it.isEvening }
        val outCount = if (threshold == null) 0 else bp.count { RuleEngine.check(it, threshold).exceeded }

        return MorningEveningBpStats(
            morningCount = morning.size,
            morningAvgSys = if (morning.isEmpty()) null else (morning.sumOf { it.value1 } / morning.size).toInt(),
            morningAvgDia = if (morning.isEmpty()) null else (morning.sumOf { it.value2 ?: 0.0 } / morning.size).toInt(),
            eveningCount = evening.size,
            eveningAvgSys = if (evening.isEmpty()) null else (evening.sumOf { it.value1 } / evening.size).toInt(),
            eveningAvgDia = if (evening.isEmpty()) null else (evening.sumOf { it.value2 ?: 0.0 } / evening.size).toInt(),
            outOfThresholdCount = outCount,
            thresholdLabelRu = threshold?.labelRu ?: "не задан"
        )
    }

    fun isPulseOutOfRange(pulse: Int, minPulse: Int = 50, maxPulse: Int = 100): Boolean =
        pulse !in minPulse..maxPulse
}
