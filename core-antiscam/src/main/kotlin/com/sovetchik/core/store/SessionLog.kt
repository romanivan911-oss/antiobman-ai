package com.sovetchik.core.store

import com.sovetchik.core.AppState
import com.sovetchik.core.Constants
import com.sovetchik.core.SessionRecord
import com.sovetchik.core.Category
import com.sovetchik.core.RiskLevel

fun appendSession(state: AppState, record: SessionRecord): AppState {
    val updatedSessions = state.sessions + record
    return state.copy(sessions = updatedSessions)
}

fun purgeOld(state: AppState, now: Long): AppState {
    val ttlMs = Constants.LOG_TTL_DAYS * 24L * 60 * 60 * 1000
    val cutoffTime = now - ttlMs
    val updatedSessions = state.sessions.filter { it.startedAt > cutoffTime }
    return state.copy(sessions = updatedSessions)
}
