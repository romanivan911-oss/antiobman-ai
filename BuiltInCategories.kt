package com.sovetchik.core.policy

import com.sovetchik.core.Category
import com.sovetchik.core.Constants

fun builtInCategories(): List<Category> {
    return listOf(
        Category(
            id = "hard_codes",
            titleRu = "Коды",
            proposedTriggers = emptyList(),
            userTriggers = emptyList(),
            disabledTriggers = emptyList(),
            enabled = true,
            weight = 100,
            isHard = true,
            isCustom = false
        ),
        Category(
            id = "remote_access",
            titleRu = "Удалённый доступ",
            proposedTriggers = emptyList(),
            userTriggers = emptyList(),
            disabledTriggers = emptyList(),
            enabled = true,
            weight = 100,
            isHard = true,
            isCustom = false
        ),
        Category(
            id = "banking",
            titleRu = "Банк",
            proposedTriggers = listOf("код из смс", "продиктуйте код", "код подтверждения"),
            userTriggers = emptyList(),
            disabledTriggers = emptyList(),
            enabled = true,
            weight = 30,
            isHard = false,
            isCustom = false
        ),
        Category(
            id = "sales",
            titleRu = "Продажи",
            proposedTriggers = listOf("номер карты", "три цифры с обратной стороны"),
            userTriggers = emptyList(),
            disabledTriggers = emptyList(),
            enabled = true,
            weight = 20,
            isHard = false,
            isCustom = false
        ),
        Category(
            id = "identity",
            titleRu = "Личность",
            proposedTriggers = listOf("код домофона", "почтовый индекс", "код города"),
            userTriggers = emptyList(),
            disabledTriggers = emptyList(),
            enabled = true,
            weight = 10,
            isHard = false,
            isCustom = false
        ),
        Category(
            id = "technical",
            titleRu = "Техническая поддержка",
            proposedTriggers = listOf("ваш номер", "номер телефона"),
            userTriggers = emptyList(),
            disabledTriggers = emptyList(),
            enabled = true,
            weight = 15,
            isHard = false,
            isCustom = false
        ),
        Category(
            id = "government",
            titleRu = "Госуслуги",
            proposedTriggers = listOf("номер документа", "серия и номер"),
            userTriggers = emptyList(),
            disabledTriggers = emptyList(),
            enabled = true,
            weight = 12,
            isHard = false,
            isCustom = false
        ),
        Category(
            id = "custom",
            titleRu = "Кредит",
            proposedTriggers = emptyList(),
            userTriggers = emptyList(),
            disabledTriggers = emptyList(),
            enabled = true,
            weight = 0,
            isHard = false,
            isCustom = true
        ),
        Category(
            id = "other",
            titleRu = "Другое",
            proposedTriggers = listOf("какой номер", "номер телефона"),
            userTriggers = emptyList(),
            disabledTriggers = emptyList(),
            enabled = true,
            weight = 5,
            isHard = false,
            isCustom = false
        )
    )
}
