package com.sovetchik.core

import kotlinx.serialization.Serializable

@Serializable
enum class RiskLevel(val emoji: String, val order: Int) {
    CALM("рџџў", 0),
    ATTENTION("рџџЎ", 1),
    SUSPICIOUS("рџџ ", 2),
    HIGH("рџ”ґ", 3)
}

@Serializable
enum class TriggerKind { HARD, CATEGORY, CONTEXT }

@Serializable
data class TriggerHit(
    val triggerId: String,
    val categoryId: String,
    val phrase: String,
    val kind: TriggerKind,
    val atMs: Long
)

@Serializable
data class Category(
    val id: String,
    val titleRu: String,
    val proposedTriggers: List<String>,
    val userTriggers: List<String>,
    val disabledTriggers: List<String>,
    val enabled: Boolean,
    val weight: Int,
    val isHard: Boolean,
    val isCustom: Boolean = false
)

typealias Caregiver = com.sovetchik.core.common.Caregiver

@Serializable
data class CallContext(
    val number: String,
    val isContact: Boolean,
    val contactName: String?,
    val startedAt: Long,
    val durationSec: Int,
    val isBlacklisted: Boolean
)

fun CallContext.isTrustedContact(manual: Boolean = false): Boolean = !manual && isContact && !isBlacklisted

@Serializable
data class RiskState(
    val level: RiskLevel,
    val score: Int,
    val hits: List<TriggerHit>,
    val headlineRu: String,
    val adviceRu: String
)

@Serializable
data class SessionRecord(
    val id: String,
    val number: String,
    val startedAt: Long,
    val durationSec: Int,
    val level: RiskLevel,
    val categoryIds: List<String>,
    val phrases: List<String>,
    val actions: List<String> = emptyList()
)

@Serializable
data class AppState(val categories: List<Category> = emptyList(), val caregivers: List<Caregiver> = emptyList(), val sessions: List<SessionRecord> = emptyList(), val installId: String = "", val onboardingDone: Boolean = false, val sosEnabled: Boolean = false)

@Serializable
data class SummaryBlock(
    val sessionId: String,
    val level: RiskLevel,
    val text: String,
    val createdAt: Long
)

@Serializable
data class AlertPayload(
    val installId: String,
    val chatIds: List<String>,
    val text: String,
    val level: RiskLevel
)

