package com.sovetchik.tests

import com.sovetchik.core.policy.*
import kotlin.test.*

class MatcherTest {
    @Test fun normalizerAndStemmerWork() {
        assertEquals("переведите деньги срочно", normalize("  Переведите,   ДЕНЬГИ !!  срочно... "))
        assertEquals("перевод", stemRu("переводы"))
        assertEquals(listOf("код", "из", "смс"), tokens("Код из СМС!"))
    }

    @Test fun hardCodesAndDisabledTriggersRespected() {
        val cats = builtInCategories()
        val hits = match(cats, tokens("назовите код из смс"), 1000L)
        assertTrue(hits.any { it.categoryId == "hard_codes" })
        val disabled = cats.map { if (it.id == "hard_codes") it.copy(disabledTriggers = it.proposedTriggers) else it }
        assertTrue(match(disabled, tokens("назовите код из смс"), 1000L).isEmpty())
    }

    @Test fun neutralSpeechDoesNotTriggerHardCodes() {
        val cats = builtInCategories()
        val neutralPhrases = listOf(
            "который час",
            "я который день не могу дозвониться",
            "кодовый замок сломался",
            "котик сидит на окне"
        )
        for (phrase in neutralPhrases) {
            val hits = match(cats, tokens(phrase), 1000L)
            assertTrue(hits.none { it.categoryId == "hard_codes" }, "Ложное срабатывание hard_codes на: $phrase -> $hits")
        }
    }
}
