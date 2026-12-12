package com.sovetchik.core.store

import com.sovetchik.core.Types.AppState
import com.sovetchik.core.Types.Category

fun enableCategory(state: AppState, id: String): AppState {
    val updatedCategories = state.categories.map { category ->
        if (category.id == id) category.copy(enabled = true) else category
    }
    return state.copy(categories = updatedCategories)
}

fun disableCategory(state: AppState, id: String): AppState {
    val updatedCategories = state.categories.map { category ->
        if (category.id == id) category.copy(enabled = false) else category
    }
    return state.copy(categories = updatedCategories)
}

fun removeUserTrigger(state: AppState, id: String, phrase: String): AppState {
    val updatedCategories = state.categories.map { category ->
        if (category.id == id) {
            val updatedUserTriggers = category.userTriggers.toMutableList()
            updatedUserTriggers.remove(phrase)
            category.copy(userTriggers = updatedUserTriggers)
        } else {
            category
        }
    }
    return state.copy(categories = updatedCategories)
}

fun disableProposedTrigger(state: AppState, id: String, phrase: String): AppState {
    val updatedCategories = state.categories.map { category ->
        if (category.id == id) {
            val updatedDisabledTriggers = category.disabledTriggers.toMutableList()
            updatedDisabledTriggers.add(phrase)
            category.copy(disabledTriggers = updatedDisabledTriggers)
        } else {
            category
        }
    }
    return state.copy(categories = updatedCategories)
}
