package com.sovetchik.core.policy

import com.sovetchik.core.*

fun match(categories: List<Category>, window: List<String>, atMs: Long): List<TriggerHit> {
    if (window.isEmpty()) return emptyList()
    val stemmedWords = window.map { stemRu(it) }
    val stemmedWindow = stemmedWords.joinToString(" ")
    val rawWindow = window.joinToString(" ")
    val hits = mutableListOf<TriggerHit>()

    for (cat in categories) {
        if (!cat.enabled) continue
        val disabledSet = cat.disabledTriggers.map { normalize(it) }.toSet()
        val activePhrases = (cat.proposedTriggers + cat.userTriggers)
            .map { it.trim() }
            .filter { it.isNotEmpty() && normalize(it) !in disabledSet }

        for (phrase in activePhrases) {
            val normPhrase = normalize(phrase)
            val stemPhrase = tokens(phrase).map { stemRu(it) }.joinToString(" ")
            if (normPhrase in rawWindow || (stemPhrase.isNotEmpty() && stemPhrase in stemmedWindow)) {
                hits.add(
                    TriggerHit(
                        triggerId = "${cat.id}:$normPhrase",
                        categoryId = cat.id,
                        phrase = phrase,
                        kind = if (cat.isHard) TriggerKind.HARD else TriggerKind.CATEGORY,
                        atMs = atMs
                    )
                )
            }
        }

        // Умная проверка пары слов в окне для hard_codes («код/кот/пароль/цифры» + «смс/сообщение» в любом порядке)
        if (cat.id == "hard_codes" && disabledSet.isEmpty() && hits.none { it.categoryId == "hard_codes" }) {
            val hasCodeWord = window.any { it in setOf("код", "кот", "пароль", "цифры") }
            val hasSmsWord = window.any { it in setOf("смс", "сообщение", "сообщения", "эсэмэс") }
            if (hasCodeWord && hasSmsWord) {
                hits.add(
                    TriggerHit(
                        triggerId = "hard_codes:pair_code_sms",
                        categoryId = "hard_codes",
                        phrase = "код из смс",
                        kind = TriggerKind.HARD,
                        atMs = atMs
                    )
                )
            }
        }
    }
    return hits
}

fun mergeHits(old: List<TriggerHit>, new: List<TriggerHit>): List<TriggerHit> {
    val result = old.toMutableList()
    for (h in new) {
        val dup = result.any { it.triggerId == h.triggerId && (h.atMs - it.atMs) < Constants.SUMMARY_DEDUPE_MS }
        if (!dup) result.add(h)
    }
    return result
}

fun customTriggerAllowed(category: Category, phrase: String): Boolean {
    val norm = normalize(phrase)
    if (norm.length < 2 || norm.length > Constants.MAX_TRIGGER_LENGTH) return false
    if (category.userTriggers.size >= Constants.MAX_USER_TRIGGERS_PER_CATEGORY) return false
    val existing = (category.proposedTriggers + category.userTriggers).map { normalize(it) }
    return norm !in existing
}
