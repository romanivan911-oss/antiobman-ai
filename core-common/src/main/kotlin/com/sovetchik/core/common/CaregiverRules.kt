package com.sovetchik.core.common

import java.util.UUID

object CaregiverRules {
    fun canAdd(caregivers: List<Caregiver>): Boolean = CommonConstants.MAX_CAREGIVERS > caregivers.size

    fun normalizeTarget(raw: String): String {
        val clean = raw.trim()
        if (clean.isEmpty()) return ""
        if (clean.toLongOrNull() != null) return clean
        return if (clean.startsWith("@")) clean else "@$clean"
    }

    fun add(caregivers: List<Caregiver>, name: String, target: String): List<Caregiver> {
        val norm = normalizeTarget(target)
        if (!canAdd(caregivers) || name.isBlank() || norm.length < 2) return caregivers
        return caregivers + Caregiver(UUID.randomUUID().toString(), name.trim(), norm, true)
    }

    fun remove(caregivers: List<Caregiver>, id: String): List<Caregiver> =
        caregivers.filterNot { it.id == id }

    fun toggle(caregivers: List<Caregiver>, id: String): List<Caregiver> =
        caregivers.map { if (it.id == id) it.copy(enabled = !it.enabled) else it }
}
