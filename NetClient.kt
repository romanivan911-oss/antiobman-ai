package com.sovetchik.platform

import com.sovetchik.core.AppState
import com.sovetchik.core.Constants
import com.sovetchik.core.Types.Category
import com.sovetchik.core.Types.SessionRecord
import com.sovetchik.core.Types.CallContext
import com.sovetchik.core.Types.RiskState
import com.sovetchik.core.Types.TriggerHit
import kotlinx.coroutines.delay
import java.util.UUID

/**
 * Клиент для работы с сетью и сервером приложения Советник
 */
class NetClient {
    
    /**
     * Получение состояния приложения с сервера
     */
    suspend fun fetchAppState(): AppState {
        // Имитация сетевого запроса
        delay(1000)
        
        // Возвращаем заглушку, так как нет реального API
        return AppState(
            categories = emptyList(),
            caregivers = emptyList(),
            sessions = emptyList(),
            installId = UUID.randomUUID().toString(),
            onboardingDone = false,
            sosEnabled = true
        )
    }
    
    /**
     * Отправка сессии на сервер
     */
    suspend fun sendSession(session: SessionRecord) {
        // Имитация сетевого запроса
        delay(500)
        
        // В реальной реализации здесь будет POST-запрос к API
        println("Отправлена сессия: ${session.id}")
    }
    
    /**
     * Отправка данных о звонке на сервер
     */
    suspend fun sendCallContext(callContext: CallContext) {
        // Имитация сетевого запроса
        delay(500)
        
        // В реальной реализации здесь будет POST-запрос к API
        println("Отправлен контекст звонка: ${callContext.number}")
    }
    
    /**
     * Отправка данных о риске на сервер
     */
    suspend fun sendRiskState(riskState: RiskState) {
        // Имитация сетевого запроса
        delay(500)
        
        // В реальной реализации здесь будет POST-запрос к API
        println("Отправлен риск-статус: ${riskState.level}")
    }
    
    /**
     * Отправка хита триггера на сервер
     */
    suspend fun sendTriggerHit(triggerHit: TriggerHit) {
        // Имитация сетевого запроса
        delay(500)
        
        // В реальной реализации здесь будет POST-запрос к API
        println("Отправлен хит триггера: ${triggerHit.triggerId}")
    }
    
    /**
     * Получение списка категорий с сервера
     */
    suspend fun fetchCategories(): List<Category> {
        // Имитация сетевого запроса
        delay(1000)
        
        // Возвращаем заглушку, так как нет реального API
        return emptyList()
    }
    
    /**
     * Отправка обновленных категорий на сервер
     */
    suspend fun updateCategories(categories: List<Category>) {
        // Имитация сетевого запроса
        delay(500)
        
        // В реальной реализации здесь будет PUT-запрос к API
        println("Обновлены категории")
    }
    
    /**
     * Получение списка опекунов с сервера
     */
    suspend fun fetchCaregivers(): List<com.sovetchik.core.Types.Caregiver> {
        // Имитация сетевого запроса
        delay(1000)
        
        // Возвращаем заглушку, так как нет реального API
        return emptyList()
    }
    
    /**
     * Отправка списка опекунов на сервер
     */
    suspend fun updateCaregivers(caregivers: List<com.sovetchik.core.Types.Caregiver>) {
        // Имитация сетевого запроса
        delay(500)
        
        // В реальной реализации здесь будет PUT-запрос к API
        println("Обновлены опекуны")
    }
}
