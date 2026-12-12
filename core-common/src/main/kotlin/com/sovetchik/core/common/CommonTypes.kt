package com.sovetchik.core.common

import kotlinx.serialization.Serializable

@Serializable
enum class AlertSeverity(val order: Int) {
    CALM(0),
    ATTENTION(1),
    URGENT(2)
}

@Serializable
data class Caregiver(
    val id: String,
    val name: String,
    val chatId: String,
    val enabled: Boolean = true
)

@Serializable
data class EventRecord(
    val id: String,
    val source: String,
    val startedAt: Long,
    val durationSec: Int,
    val severity: AlertSeverity,
    val tags: List<String> = emptyList(),
    val notes: List<String> = emptyList(),
    val actions: List<String> = emptyList()
)

@Serializable
data class CommonState(
    val caregivers: List<Caregiver> = emptyList(),
    val events: List<EventRecord> = emptyList(),
    val installId: String = "",
    val onboardingDone: Boolean = false,
    val sosEnabled: Boolean = true
)

@Serializable
data class AlertMessage(
    val sessionId: String,
    val severity: AlertSeverity,
    val text: String,
    val createdAt: Long
)

@Serializable
data class AlertDispatchPayload(
    val installId: String,
    val chatIds: List<String>,
    val text: String,
    val severity: AlertSeverity
)
