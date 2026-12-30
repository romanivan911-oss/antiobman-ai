package com.sovetchik.core

import java.util.UUID

const val CONTACT_CALL_ACTION_TAG = "Звонок с контактом (алармы отключены)"

fun decideContactSessionOnIdle(
    endedCtx: CallContext?,
    wasOffhook: Boolean,
    answeredAtMs: Long,
    nowMs: Long,
    id: String = UUID.randomUUID().toString()
): SessionRecord? {
    if (!wasOffhook || endedCtx == null || !endedCtx.isTrustedContact(false)) return null
    val startTs = if (answeredAtMs > 0L) answeredAtMs else endedCtx.startedAt
    val durSec = ((nowMs - startTs) / 1000L).toInt().coerceAtLeast(1)
    return SessionRecord(
        id = id,
        number = endedCtx.number,
        startedAt = startTs,
        durationSec = durSec,
        level = RiskLevel.CALM,
        categoryIds = emptyList(),
        phrases = emptyList(),
        actions = listOf(CONTACT_CALL_ACTION_TAG)
    )
}
