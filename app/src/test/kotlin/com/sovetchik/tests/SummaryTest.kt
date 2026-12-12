package com.sovetchik.tests
import com.sovetchik.core.*
import com.sovetchik.core.policy.builtInCategories
import com.sovetchik.core.score.evaluateState
import com.sovetchik.core.summary.SummaryBuilder
import kotlin.test.*
class SummaryTest {
    private val cats = builtInCategories()
    @Test fun summaryBuiltOnlyForSuspiciousAndHigh() {
        val ctx = CallContext("+79991234567", false, null, 1_700_000_000_000L, 95, false)
        val calm = evaluateState(ctx, emptyList(), cats)
        assertNull(SummaryBuilder.buildIfNeeded(ctx, calm, cats, 1_700_000_095_000L))
        val hard = evaluateState(ctx, listOf(TriggerHit("h1", "hard_codes", "РєРѕРґ РёР· СЃРјСЃ", TriggerKind.HARD, 1000L)), cats)
        val block = SummaryBuilder.buildIfNeeded(ctx, hard, cats, 1_700_000_095_000L)
        assertNotNull(block)
        assertTrue(block.text.contains("+79991234567"))
        assertTrue(block.text.contains("РєРѕРґ РёР· СЃРјСЃ"))
    }
    @Test fun safePolishRejectsBrokenOutput() {
        val draft = "вљ пёЏ РѕРґРѕР·СЂРёС‚РµР»СЊРЅС‹Р№ Р·РІРѕРЅРѕРє\nРѕРјРµСЂ: +79991234567 (РЅРµ РІ РєРѕРЅС‚Р°РєС‚Р°С…)"
        assertEquals(draft, SummaryBuilder.safePolish(draft) { "С‚РµРєСЃС‚ Р±РµР· РЅРѕРјРµСЂР°" })
        assertEquals("РѕРјРµСЂ: +79991234567 РѕРє", SummaryBuilder.safePolish(draft) { "РѕРјРµСЂ: +79991234567 РѕРє" })
    }
}

