package com.sovetchik.platform

import com.sovetchik.core.CallContext

object CallRegistry {
    private var currentCall: CallContext? = null
    @Volatile var lastCallEndedAt: Long = 0L
    @Volatile var lastCallWasRisky: Boolean = false

    fun startCall(ctx: CallContext) {
        currentCall = ctx
        if (!ctx.isContact) lastCallWasRisky = true
    }

    fun current(): CallContext? = currentCall
    fun updateDuration(sec: Int) { currentCall = currentCall?.copy(durationSec = sec) }

    fun endCall() {
        val cur = currentCall
        if (cur != null) {
            lastCallEndedAt = System.currentTimeMillis()
            if (!cur.isContact) lastCallWasRisky = true
        }
        currentCall = null
    }

    fun isRinging(): Boolean = currentCall != null && currentCall!!.durationSec == 0
    fun markAnswered(at: Long) { currentCall = currentCall?.copy(startedAt = at, durationSec = 0) }

    fun isInRiskWindow(windowMs: Long = 180_000L): Boolean {
        val cur = currentCall
        if (cur != null && !cur.isContact) return true
        if (!lastCallWasRisky || lastCallEndedAt == 0L) return false
        return (System.currentTimeMillis() - lastCallEndedAt) <= windowMs
    }
}
