package com.sovetchik.core.store

import com.sovetchik.core.Constants
import com.sovetchik.core.Types.SessionRecord
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max

class SessionLog {
    private val sessions = ConcurrentHashMap<String, SessionRecord>()
    
    fun addSession(session: SessionRecord) {
        sessions[session.id] = session
    }
    
    fun getSession(id: String): SessionRecord? {
        return sessions[id]
    }
    
    fun getAllSessions(): List<SessionRecord> {
        return sessions.values.toList()
    }
    
    fun removeOldSessions() {
        val now = System.currentTimeMillis()
        val ttlMs = Constants.LOG_TTL_DAYS * 24L * 60 * 60 * 1000
        
        sessions.entries.removeIf { entry ->
            val session = entry.value
            val sessionAge = now - session.startedAt
            sessionAge > ttlMs
        }
    }
    
    fun getActiveSessions(): List<SessionRecord> {
        return sessions.values.filter { 
            val now = System.currentTimeMillis()
            val sessionAge = now - it.startedAt
            sessionAge < Constants.DURATION_SUSPICIOUS_SEC * 1000L
        }
    }
    
    fun updateSession(id: String, updater: (SessionRecord) -> SessionRecord) {
        sessions[id] = updater(sessions[id]!!)
    }
}
