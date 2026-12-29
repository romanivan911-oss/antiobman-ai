package com.sovetchik.platform

import com.sovetchik.core.CallContext
import com.sovetchik.core.RiskLevel

object CallRegistry {
    private var currentCall: CallContext? = null
    @Volatile var lastCallEndedAt: Long = 0L
    @Volatile var lastRiskLevel: RiskLevel = RiskLevel.CALM
    val lastCallWasRisky: Boolean get() = lastRiskLevel == RiskLevel.SUSPICIOUS || lastRiskLevel == RiskLevel.HIGH

    fun startCall(ctx: CallContext) {
        currentCall = ctx
        lastRiskLevel = RiskLevel.CALM
    }

    fun recordRiskLevel(level: RiskLevel) {
        if (level.ordinal > lastRiskLevel.ordinal) {
            lastRiskLevel = level
        }
    }

    fun current(): CallContext? = currentCall
    fun updateDuration(sec: Int) { currentCall = currentCall?.copy(durationSec = sec) }

    fun endCall() {
        if (currentCall != null) {
            lastCallEndedAt = System.currentTimeMillis()
        }
        currentCall = null
    }

    fun isRinging(): Boolean = currentCall != null && currentCall!!.durationSec == 0
    fun markAnswered(at: Long) { currentCall = currentCall?.copy(startedAt = at, durationSec = 0) }

    fun isInRiskWindow(customWindowMs: Long? = null): Boolean {
        if (currentCall != null) return false
        val winMs = customWindowMs ?: when (lastRiskLevel) {
            RiskLevel.HIGH -> 900_000L
            RiskLevel.SUSPICIOUS -> 300_000L
            else -> return false
        }
        if (lastCallEndedAt == 0L) return false
        return (System.currentTimeMillis() - lastCallEndedAt) <= winMs
    }
}
