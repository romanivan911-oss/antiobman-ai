package com.sovetchik.core.health

data class SeniorMonitorState(
    val morningPromptSentAtMs: Long? = null,
    val morningAnsweredTodayKey: String = "",
    val lowBatteryAlertedInCycle: Boolean = false
)

enum class SeniorTriggerAction {
    NONE,
    SHOW_MORNING_PROMPT,
    ALERT_CAREGIVERS_MISSED_CHECKIN,
    ALERT_CAREGIVERS_LOW_BATTERY
}

object SeniorCheckInPolicy {
    const val CHECKIN_TIMEOUT_MS = 20 * 60 * 1000L
    const val LOW_BATTERY_THRESHOLD_PCT = 15

    fun evaluateCheckIn(
        activeProfiles: Set<HealthProfile>,
        state: SeniorMonitorState,
        nowMs: Long,
        hourOfDay: Int,
        todayKey: String
    ): SeniorTriggerAction {
        if (!HealthProfileCatalog.canSendAutoAlert(activeProfiles, CaregiverAlertType.MISSED_MORNING_CHECKIN)) {
            return SeniorTriggerAction.NONE
        }
        if (state.morningAnsweredTodayKey == todayKey) return SeniorTriggerAction.NONE
        val promptedAt = state.morningPromptSentAtMs
        if (promptedAt == null) {
            return if (hourOfDay in 8..11) SeniorTriggerAction.SHOW_MORNING_PROMPT else SeniorTriggerAction.NONE
        }
        return if (nowMs - promptedAt >= CHECKIN_TIMEOUT_MS) {
            SeniorTriggerAction.ALERT_CAREGIVERS_MISSED_CHECKIN
        } else {
            SeniorTriggerAction.NONE
        }
    }

    fun evaluateBattery(
        activeProfiles: Set<HealthProfile>,
        state: SeniorMonitorState,
        batteryPct: Int,
        isCharging: Boolean
    ): SeniorTriggerAction {
        if (!HealthProfileCatalog.canSendAutoAlert(activeProfiles, CaregiverAlertType.LOW_BATTERY_15)) {
            return SeniorTriggerAction.NONE
        }
        if (isCharging || batteryPct > LOW_BATTERY_THRESHOLD_PCT) return SeniorTriggerAction.NONE
        return if (!state.lowBatteryAlertedInCycle) {
            SeniorTriggerAction.ALERT_CAREGIVERS_LOW_BATTERY
        } else {
            SeniorTriggerAction.NONE
        }
    }
}
