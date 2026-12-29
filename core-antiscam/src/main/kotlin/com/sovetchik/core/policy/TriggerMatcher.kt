package com.sovetchik.core.policy

import com.sovetchik.core.*

private val SINGLE_WORD_ANCHORS = setOf(
    "инвестиц", "портфел", "брокер", "криптовалют", "арбитраж", "дивиденд",
    "энидеск", "тимвьювер", "растдеск", "teamviewer", "anydesk",
    "росфинмониторинг", "прокуратур", "следовател", "оперуполномочен",
    "микрозайм", "коллектор", "рефинансирован", "самозапрет", "банкротств",
    "обнал", "дроп", "переадресац", "деактивац",
    "сививи", "cvv", "пинкод", "пенькод", "пилкод", "пиркод", "бинкот", "биркод",
    "реанимац", "вентиляц", "извещател", "неразглашен", "конфиденциальн",
    "госуслуг", "телеграм", "telegram", "маркетплейс", "marketplace",
    "код", "кот", "пинкут", "котизес", "сивильн", "парол", "смс", "sms",
    "одноразов", "подтвержден", "секретн"
)

fun match(categories: List<Category>, window: List<String>, atMs: Long): List<TriggerHit> {
    if (window.isEmpty()) return emptyList()
    val stemmedWords = window.map { stemRu(it) }
    val stemmedWindow = stemmedWords.joinToString(" ")
    val rawWindow = window.joinToString(" ")
    val compactWindow = window.joinToString("")
    val hits = mutableListOf<TriggerHit>()

    for (cat in categories) {
        if (!cat.enabled) continue
        val disabledSet = cat.disabledTriggers.map { normalize(it) }.toSet()
        val activePhrases = (cat.proposedTriggers + cat.userTriggers)
            .map { it.trim() }
            .filter { it.isNotEmpty() && normalize(it) !in disabledSet }

        for (phrase in activePhrases) {
            val normPhrase = normalize(phrase)
            val phraseStems = tokens(phrase).map { stemRu(it) }
            val stemPhrase = phraseStems.joinToString(" ")
            val compactPhrase = normPhrase.replace(" ", "")

            val fullMatch = normPhrase in rawWindow ||
                (compactPhrase.length >= 6 && compactPhrase in compactWindow) ||
                (stemPhrase.isNotEmpty() && stemPhrase in stemmedWindow)

            val anchorMatch = phraseStems.any { ps ->
                ps.length >= 3 &&
                    SINGLE_WORD_ANCHORS.any { anchor -> ps.startsWith(anchor) } &&
                    stemmedWords.any { sw -> sw.startsWith(ps) || ps.startsWith(sw) && sw.length >= 4 }
            }

            if (fullMatch || anchorMatch) {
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

        // Прямое срабатывание hard_codes на любое упоминание код/кот/cv/смс/пин (включая «назови код», «cv код»)
        if (cat.id == "hard_codes" && disabledSet.isEmpty() && hits.none { it.categoryId == "hard_codes" }) {
            val directHit = window.any { w ->
                w == "cv" || w == "свв" || w == "смс" || w == "sms" ||
                    w.startsWith("код") || w.startsWith("кот") ||
                    w.startsWith("пин") || w.startsWith("сиви") || w.startsWith("парол")
            }
            if (directHit) {
                hits.add(
                    TriggerHit(
                        triggerId = "hard_codes:direct_code_token",
                        categoryId = "hard_codes",
                        phrase = "код / CVV / СМС",
                        kind = TriggerKind.HARD,
                        atMs = atMs
                    )
                )
            }
        }

        // Умная проверка пары слов в окне для hard_codes («код/кот/пароль/цифры» + «смс/сообщение» в любом порядке)
        if (cat.id == "hard_codes" && disabledSet.isEmpty() && hits.none { it.categoryId == "hard_codes" }) {
            val hasCodeWord = window.any { it in setOf("код", "кот", "пароль", "цифры") } || listOf("код", "кот", "парол", "цифр").any { it in rawWindow }
            val hasSmsWord = window.any { it in setOf("смс", "сообщение", "сообщения", "эсэмэс") } || listOf("смс", "sms", "сообщен", "эсэмэс", "семис", "самес", "осмоск").any { it in rawWindow }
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
