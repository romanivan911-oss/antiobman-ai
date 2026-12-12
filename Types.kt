package com.sovetchik.core

import com.sovetchik.core.Constants

/**
 * Все числа проекта: частота 16000, кадр 20 мс, буфер 10 с, окно распознавания 10 с, лимит опекунов 3,
 * лимит своих слов 20, TTL журнала 30 суток.
 */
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
    const val OVERLAY_COLLAPSE_MS = 60000
    const val SUMMARY_DEDUPE_MS = 120000
    const val TICK_MS = 500
}

enum class RiskLevel(val emoji: String, val order: Int) {
    CALM("🟢", 0),
    ATTENTION("🟡", 1),
    SUSPICIOUS("🟠", 2),
    HIGH("🔴", 3)
}

enum class TriggerKind {
    HARD,
    CATEGORY,
    CONTEXT
}

data class TriggerHit(
    val triggerId: String,
    val categoryId: String,
    val phrase: String,
    val kind: TriggerKind,
    val atMs: Long
)

data class CallContext(
    val number: String,
    val isContact: Boolean,
    val contactName: String?,
    val startedAt: Long,
    val durationSec: Int,
    val isBlacklisted: Boolean
)

data class RiskState(val level: RiskLevel, val score: Int, val hits: List<TriggerHit>, val headlineRu: String, val adviceRu: String)

data class Category(
    val id: String,
    val titleRu: String,
    val proposedTriggers: List<String>,
    val userTriggers: List<String>,
    val disabledTriggers: List<String>,
    val enabled: Boolean,
    val weight: Int,
    val isHard: Boolean,
    val isCustom: Boolean
)

data class SessionRecord(val id: String, val number: String, val startedAt: Long, val durationSec: Int, val level: RiskLevel, val categoryIds: List<String>, val phrases: List<String>)

data class AppState(
    val categories: List<Category>,
    val caregivers: List<Caregiver>,
    val sessions: List<SessionRecord>,
    val installId: String,
    val onboardingDone: Boolean,
    val sosEnabled: Boolean
)

data class Caregiver(
    val id: String,
    val name: String,
    val phone: String,
    val isPrimary: Boolean
)
