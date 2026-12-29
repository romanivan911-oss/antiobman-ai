package com.sovetchik.core.policy

import com.sovetchik.core.Caregiver

fun activePhoneCaregivers(caregivers: List<Caregiver>): List<Caregiver> =
    caregivers.filter { cg ->
        val ph = cg.chatId.trim()
        cg.enabled && ph.isNotEmpty() && !ph.startsWith("@") && ph.any(Char::isDigit)
    }

fun sosCallPlan(caregivers: List<Caregiver>): List<Int> {
    val enabled = activePhoneCaregivers(caregivers)
    return when (enabled.size) {
        0 -> emptyList()
        1 -> listOf(0, 0)
        else -> listOf(0, 0) + (1 until minOf(enabled.size, 3)).toList()
    }
}
