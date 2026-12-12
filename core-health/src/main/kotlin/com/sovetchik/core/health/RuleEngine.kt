package com.sovetchik.core.health

data class ThresholdCheckResult(val exceeded: Boolean, val messageRu: String)

object RuleEngine {
    fun check(m: Measurement, threshold: UserThreshold?): ThresholdCheckResult {
        if (threshold == null) return ThresholdCheckResult(false, "")
        val abovePrimary = threshold.maxAllowed != null && m.value1 > threshold.maxAllowed
        val belowPrimary = threshold.minAllowed != null && m.value1 < threshold.minAllowed
        val aboveSecondary = threshold.maxSecondary != null && (m.value2 ?: 0.0) > threshold.maxSecondary
        if (!abovePrimary && !belowPrimary && !aboveSecondary) return ThresholdCheckResult(false, "")
        val valStr = if (m.value2 != null) "${m.value1.toInt()}/${m.value2.toInt()}" else "${m.value1}"
        return ThresholdCheckResult(
            exceeded = true,
            messageRu = "Записано значение $valStr — выходит за ваш порог (${threshold.labelRu}). Напоминаем перепроверить показатель и сообщить врачу."
        )
    }

    fun messageContradictsMeasurement(messageText: String, recentExceed: ThresholdCheckResult?): Boolean {
        if (recentExceed == null || !recentExceed.exceeded) return false
        val low = messageText.lowercase()
        val reassuring = listOf("всё нормально", "все нормально", "всё хорошо", "все хорошо", "в порядке")
        return reassuring.any { it in low }
    }
}
