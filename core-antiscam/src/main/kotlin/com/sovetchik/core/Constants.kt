package com.sovetchik.core

object Constants {
    const val AUDIO_SAMPLE_RATE = 16000
    const val AUDIO_FRAME_MS = 20
    const val RING_BUFFER_SEC = 10
    const val ASR_WINDOW_SEC = 10
    const val DURATION_ATTENTION_SEC = 120
    const val DURATION_SUSPICIOUS_SEC = 300
    const val MAX_CAREGIVERS = 3
    const val MAX_USER_TRIGGERS_PER_CATEGORY = 20
    const val MAX_TRIGGER_LENGTH = 32
    const val LOG_TTL_DAYS = 30
    const val OVERLAY_COLLAPSE_MS = 60000L
    const val SUMMARY_DEDUPE_MS = 120000L
    const val TICK_MS = 500L
    const val MANUAL_IDLE_STOP_MS = 120_000L
    const val SOS_ATTEMPT_TIMEOUT_MS = 25_000L
}
