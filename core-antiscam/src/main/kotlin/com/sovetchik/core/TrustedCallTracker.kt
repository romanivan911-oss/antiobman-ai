package com.sovetchik.core

import java.util.UUID

const val CONTACT_CALL_ACTION_TAG = "contact_call"

fun SessionRecord.isRoutineContactCall(): Boolean = CONTACT_CALL_ACTION_TAG in actions

fun filterLogSessions(sessions: List<SessionRecord>, showAllCalls: Boolean): List<SessionRecord> {
    val base = if (showAllCalls) sessions else sessions.filterNot { it.isRoutineContactCall() }
    return base.reversed()
}

fun decideContactSessionOnIdle(
    endedCtx: CallContext?,
    wasOffhook: Boolean,
    answeredAtMs: Long,
    nowMs: Long,
    id: String = UUID.randomUUID().toString()
): SessionRecord? {
    if (!wasOffhook || answeredAtMs <= 0L || endedCtx == null || !endedCtx.isTrustedContact(false)) return null
    val durSec = ((nowMs - answeredAtMs) / 1000L).toInt().coerceAtLeast(1)
    return SessionRecord(
        id = id,
        number = endedCtx.number,
        startedAt = answeredAtMs,
        durationSec = durSec,
        level = RiskLevel.CALM,
        categoryIds = emptyList(),
        phrases = emptyList(),
        actions = listOf(CONTACT_CALL_ACTION_TAG)
    )
}
