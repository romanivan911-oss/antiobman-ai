package com.sovetchik.core.store

import com.sovetchik.core.Types.*

interface StorePort {
    // Методы для работы с категориями
    fun getCategories(): List<Category>
    fun saveCategories(categories: List<Category>)
    
    // Методы для работы с опекунами
    fun getCaregivers(): List<Caregiver>
    fun saveCaregivers(caregivers: List<Caregiver>)
    
    // Методы для работы с записями сессий
    fun getSessions(): List<SessionRecord>
    fun saveSessions(sessions: List<SessionRecord>)
    
    // Методы для работы с состоянием приложения
    fun getAppState(): AppState
    fun saveAppState(state: AppState)
    
    // Методы для работы с идентификатором установки
    fun getInstallId(): String
    fun saveInstallId(installId: String)
    
    // Методы для работы с флагами состояния
    fun isOnboardingDone(): Boolean
    fun setOnboardingDone(done: Boolean)
    
    fun isSosEnabled(): Boolean
    fun setSosEnabled(enabled: Boolean)
    
    // Методы для работы с триггерами
    fun getTriggerHits(): List<TriggerHit>
    fun saveTriggerHits(hits: List<TriggerHit>)
    
    // Методы для работы с контекстом вызова
    fun getCallContext(): CallContext?
    fun saveCallContext(context: CallContext)
    
    // Методы для работы с состоянием риска
    fun getRiskState(): RiskState?
    fun saveRiskState(state: RiskState)
}
