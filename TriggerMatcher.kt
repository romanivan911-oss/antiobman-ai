package com.sovetchik.core.policy

import com.sovetchik.core.Category
import com.sovetchik.core.TriggerHit
import com.sovetchik.core.TriggerKind
import com.sovetchik.core.Constants

fun match(categories: List<Category>, window: List<String>, atMs: Long): List<TriggerHit> {
    val hits = mutableListOf<TriggerHit>()
    
    for (category in categories) {
        if (!category.enabled) continue
        
        // Собираем триггеры для категории: proposedTriggers - disabledTriggers + userTriggers
        val allTriggers = category.proposedTriggers
            .filter { trigger -> !category.disabledTriggers.contains(trigger) }
            .plus(category.userTriggers)
        
        // Проверяем каждый триггер в окне
        for (trigger in allTriggers) {
            if (window.any { phrase -> 
                // Используем простое сравнение с учетом регистра для упрощения
                // В реальном коде здесь будет более сложная логика с допуском на опечатку
                phrase.contains(trigger, ignoreCase = true)
            }) {
                val kind = if (category.isHard) TriggerKind.HARD else TriggerKind.CATEGORY
                hits.add(TriggerHit(
                    triggerId = trigger,
                    categoryId = category.id,
                    phrase = trigger,
                    kind = kind,
                    atMs = atMs
                ))
            }
        }
    }
    
    return hits
}
