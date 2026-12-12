package com.sovetchik.core.store

import com.sovetchik.core.Types.Caregiver
import com.sovetchik.core.Types.AppState
import com.sovetchik.core.Constants.MAX_CAREGIVERS

fun addCaregiver(state: AppState, name: String, chatId: Long): AppState {
    // Проверка на максимальное количество опекунов
    if (state.caregivers.size >= MAX_CAREGIVERS) {
        return state
    }
    
    // Проверка на непустое имя
    if (name.isBlank()) {
        return state
    }
    
    // Проверка на неотрицательный chatId
    if (chatId < 0) {
        return state
    }
    
    // Создание нового опекуна
    val newCaregiver = Caregiver(
        name = name,
        chatId = chatId,
        enabled = true
    )
    
    // Добавление нового опекуна в список
    val updatedCaregivers = state.caregivers + newCaregiver
    
    // Возвращение обновленного состояния
    return state.copy(
        caregivers = updatedCaregivers
    )
}
