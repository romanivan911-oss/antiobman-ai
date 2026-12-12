package com.sovetchik.core.store

import com.sovetchik.core.*
import com.sovetchik.core.Constants.MAX_CAREGIVERS
import java.util.UUID

fun canAddCaregiver(s: AppState): Boolean = MAX_CAREGIVERS > s.caregivers.size

fun normalizeTelegramTarget(raw: String): String {
    val clean = raw.trim()
    if (clean.isEmpty()) return ""
    if (clean.toLongOrNull() != null) return clean
    return if (clean.startsWith("@")) clean else "@$clean"
}

fun addCaregiver(s: AppState, name: String, target: String): AppState {
    val normTarget = normalizeTelegramTarget(target)
    if (!canAddCaregiver(s) || name.isBlank() || normTarget.length < 2) return s
    val item = Caregiver(UUID.randomUUID().toString(), name.trim(), normTarget, true)
    return s.copy(caregivers = s.caregivers + item)
}

fun removeCaregiver(s: AppState, id: String): AppState =
    s.copy(caregivers = s.caregivers.filterNot { it.id == id })

fun toggleCaregiver(s: AppState, id: String): AppState =
    s.copy(caregivers = s.caregivers.map { if (it.id == id) it.copy(enabled = !it.enabled) else it })
