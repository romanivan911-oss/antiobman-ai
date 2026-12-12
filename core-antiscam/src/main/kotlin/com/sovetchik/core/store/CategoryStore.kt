package com.sovetchik.core.store

import com.sovetchik.core.AppState
import com.sovetchik.core.Category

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
            val updatedUserTriggers = category.userTriggers - phrase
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
            val updatedDisabledTriggers = category.disabledTriggers + phrase
            category.copy(disabledTriggers = updatedDisabledTriggers)
        } else {
            category
        }
    }
    return state.copy(categories = updatedCategories)
}

fun addCustomCategory(state: com.sovetchik.core.AppState, titleRu: String, weight: Int, triggers: List<String>): com.sovetchik.core.AppState { val cat = com.sovetchik.core.Category("custom_" + System.nanoTime(), titleRu.trim(), emptyList(), triggers, emptyList(), true, weight, false, true); return state.copy(categories = state.categories + cat) }


fun syncBuiltInCategories(state: com.sovetchik.core.AppState): com.sovetchik.core.AppState {
    val builtIns = com.sovetchik.core.policy.builtInCategories()
    val existingMap = state.categories.associateBy { it.id }
    val syncedBuiltIns = builtIns.map { b ->
        val old = existingMap[b.id]
        if (old != null) {
            b.copy(
                enabled = old.enabled,
                userTriggers = old.userTriggers,
                disabledTriggers = old.disabledTriggers
            )
        } else {
            b
        }
    }
    val customCats = state.categories.filter { it.isCustom || it.id.startsWith("custom_") }
    val merged = syncedBuiltIns + customCats
    return if (merged == state.categories) state else state.copy(categories = merged)
}
