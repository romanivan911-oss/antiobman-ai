package com.sovetchik.platform

import com.sovetchik.core.Constants
import com.sovetchik.core.Types.CallContext
import com.sovetchik.core.Types.TriggerHit
import com.sovetchik.core.Types.TriggerKind
import com.sovetchik.core.policy.builtInCategories
import kotlin.math.abs

class Vad {
    private val categories = builtInCategories()
    
    /**
     * Метод для обработки аудио данных и определения наличия триггеров
     */
    fun processAudioData(audioData: FloatArray, callContext: CallContext): List<TriggerHit> {
        // В данном примере возвращаем пустой список триггеров
        // Реальная реализация должна анализировать аудио данные и находить совпадения с триггерами
        
        return emptyList()
    }
    
    /**
     * Метод для проверки наличия триггеров в тексте
     */
    fun checkTextForTriggers(text: String, callContext: CallContext): List<TriggerHit> {
        val hits = mutableListOf<TriggerHit>()
        
        // Проверяем каждый тип триггеров
        categories.forEach { category ->
            if (category.enabled) {
                // Проверяем предложенные триггеры
                category.proposedTriggers.forEach { trigger ->
                    if (text.contains(trigger, ignoreCase = true)) {
                        hits.add(
                            TriggerHit(
                                triggerId = trigger,
                                categoryId = category.id,
                                phrase = trigger,
                                kind = TriggerKind.CATEGORY,
                                atMs = System.currentTimeMillis()
                            )
                        )
                    }
                }
                
                // Проверяем пользовательские триггеры
                category.userTriggers.forEach { trigger ->
                    if (text.contains(trigger, ignoreCase = true)) {
                        hits.add(
                            TriggerHit(
                                triggerId = trigger,
                                categoryId = category.id,
                                phrase = trigger,
                                kind = TriggerKind.CATEGORY,
                                atMs = System.currentTimeMillis()
                            )
                        )
                    }
                }
                
                // Проверяем отключенные триггеры (для демонстрации)
                category.disabledTriggers.forEach { trigger ->
                    if (text.contains(trigger, ignoreCase = true)) {
                        hits.add(
                            TriggerHit(
                                triggerId = trigger,
                                categoryId = category.id,
                                phrase = trigger,
                                kind = TriggerKind.CATEGORY,
                                atMs = System.currentTimeMillis()
                            )
                        )
                    }
                }
            }
        }
        
        return hits
    }
    
    /**
     * Метод для определения уровня риска на основе найденных триггеров
     */
    fun calculateRiskLevel(triggerHits: List<TriggerHit>): Pair<Int, String> {
        var score = 0
        
        triggerHits.forEach { hit ->
            val category = categories.find { it.id == hit.categoryId }
            if (category != null) {
                score += category.weight
            }
        }
        
        // Определяем уровень риска по баллам
        val riskLevel = when {
            score >= 100 -> "HIGH"
            score >= 50 -> "SUSPICIOUS"
            score >= 20 -> "ATTENTION"
            else -> "CALM"
        }
        
        return Pair(score, riskLevel)
    }
    
    /**
     * Метод для проверки наличия жестких триггеров
     */
    fun checkHardTriggers(text: String): List<TriggerHit> {
        val hits = mutableListOf<TriggerHit>()
        
        categories.filter { it.isHard }.forEach { category ->
            if (category.enabled) {
                category.proposedTriggers.forEach { trigger ->
                    if (text.contains(trigger, ignoreCase = true)) {
                        hits.add(
                            TriggerHit(
                                triggerId = trigger,
                                categoryId = category.id,
                                phrase = trigger,
                                kind = TriggerKind.HARD,
                                atMs = System.currentTimeMillis()
                            )
                        )
                    }
                }
            }
        }
        
        return hits
    }
    
    /**
     * Метод для определения времени активности в зависимости от уровня риска
     */
    fun getActiveDuration(riskLevel: String): Long {
        return when (riskLevel) {
            "HIGH" -> Constants.DURATION_SUSPICIOUS_SEC.toLong()
            "SUSPICIOUS" -> Constants.DURATION_SUSPICIOUS_SEC.toLong()
            "ATTENTION" -> Constants.DURATION_ATTENTION_SEC.toLong()
            else -> 0L
        }
    }
}
