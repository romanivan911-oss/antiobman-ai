package com.sovetchik.screen

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import com.sovetchik.core.Constants
import com.sovetchik.core.Types
import com.sovetchik.core.policy.builtInCategories

class Accessibility : AccessibilityService() {
    
    private val categories = builtInCategories()
    
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Обработка событий доступности
        event?.let { 
            when (it.eventType) {
                AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED -> {
                    // Обработка изменений текста в полях ввода
                    handleTextChanged(it)
                }
                AccessibilityEvent.TYPE_VIEW_CLICKED -> {
                    // Обработка нажатий на элементы
                    handleViewClicked(it)
                }
            }
        }
    }
    
    private fun handleTextChanged(event: AccessibilityEvent) {
        // Проверка текстовых полей на наличие триггеров
        val text = event.text?.joinToString(" ") ?: return
        
        // Поиск совпадений с триггерами
        for (category in categories) {
            if (!category.enabled) continue
            
            val triggers = category.userTriggers + category.proposedTriggers
            for (trigger in triggers) {
                if (text.contains(trigger, ignoreCase = true)) {
                    // Создание записи о совпадении триггера
                    val triggerHit = Types.TriggerHit(
                        triggerId = trigger,
                        categoryId = category.id,
                        phrase = trigger,
                        kind = Types.TriggerKind.HARD,
                        atMs = System.currentTimeMillis()
                    )
                    
                    // Обработка совпадения (логирование, уведомление и т.д.)
                    processTriggerHit(triggerHit)
                }
            }
        }
    }
    
    private fun handleViewClicked(event: AccessibilityEvent) {
        // Логика обработки нажатий на элементы
        // Может включать проверку на кнопки, которые могут быть связаны с триггерами
    }
    
    private fun processTriggerHit(triggerHit: Types.TriggerHit) {
        // Обработка найденного совпадения триггера
        // Здесь может быть логика уведомлений, сохранения в журнал и т.д.
        
        // Пример: создание рискового состояния
        val riskState = createRiskState(triggerHit)
        
        // Отправка уведомления или сохранение данных
        notifyAboutRisk(riskState)
    }
    
    private fun createRiskState(triggerHit: Types.TriggerHit): Types.RiskState {
        // Создание рискового состояния на основе найденного триггера
        val level = when (triggerHit.kind) {
            Types.TriggerKind.HARD -> Types.RiskLevel.HIGH
            Types.TriggerKind.CATEGORY -> Types.RiskLevel.SUSPICIOUS
            Types.TriggerKind.CONTEXT -> Types.RiskLevel.ATTENTION
        }
        
        return Types.RiskState(
            level = level,
            score = calculateScore(triggerHit),
            hits = listOf(triggerHit),
            headlineRu = "Обнаружен потенциальный риск",
            adviceRu = "Пожалуйста, проверьте информацию и действуйте осторожно"
        )
    }
    
    private fun calculateScore(triggerHit: Types.TriggerHit): Int {
        // Расчет балла риска на основе триггера
        return when (triggerHit.kind) {
            Types.TriggerKind.HARD -> 100
            Types.TriggerKind.CATEGORY -> 50
            Types.TriggerKind.CONTEXT -> 25
        }
    }
    
    private fun notifyAboutRisk(riskState: Types.RiskState) {
        // Логика уведомления пользователя о риске
        // Может включать отображение уведомлений, запись в журнал и т.д.
    }
    
    override fun onInterrupt() {
        // Обработка прерывания сервиса
    }
    
    companion object {
        const val TAG = "SovetchikAccessibility"
    }
}
