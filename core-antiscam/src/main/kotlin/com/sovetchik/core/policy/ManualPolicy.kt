package com.sovetchik.core.policy

import com.sovetchik.core.Constants.MANUAL_IDLE_STOP_MS

fun shouldAutoStopManual(
    manual: Boolean,
    lastSpeechAtMs: Long,
    now: Long,
    lastHitAtMs: Long
): Boolean = manual && (now - lastSpeechAtMs >= MANUAL_IDLE_STOP_MS) && (now - lastHitAtMs >= MANUAL_IDLE_STOP_MS)
