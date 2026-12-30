package com.sovetchik.tests

import com.sovetchik.core.*
import com.sovetchik.core.policy.builtInCategories
import com.sovetchik.core.policy.match
import com.sovetchik.core.policy.tokens
import com.sovetchik.core.score.evaluateState
import kotlin.test.*

class ScorerTest {
    private val cats = builtInCategories()

    @Test fun contactAlwaysCalmEvenOnHardCodeOrInvest() {
        val ctx = CallContext("+79991112233", true, "Мама", 1000L, 400, false)
        val hardSmsHits = match(cats, tokens("назовите код из смс"), 2000L)
        val investHits = match(cats, tokens("инвестиции брокерский счёт"), 2500L)
        val codeHits = match(cats, tokens("код кот"), 3000L)

        val res = evaluateState(ctx, hardSmsHits + investHits + codeHits, cats)
        assertEquals(RiskLevel.CALM, res.level)
        assertEquals(0, res.score)
        assertTrue(res.hits.isEmpty())
    }

    @Test fun isolationComboEscalatesToHigh() {
        val ctx = CallContext("+79990000000", false, null, 1000L, 60, false)
        val isoOnly = TriggerHit("t1", "isolation", "никому не говорите", TriggerKind.CATEGORY, 2000L)
        assertNotEquals(RiskLevel.HIGH, evaluateState(ctx, listOf(isoOnly), cats).level)
        val bankHit = TriggerHit("t2", "bank", "центральный банк", TriggerKind.CATEGORY, 2500L)
        val combo = evaluateState(ctx, listOf(isoOnly, bankHit), cats)
        assertEquals(100, combo.score)
        assertEquals(RiskLevel.HIGH, combo.level)
    }

    @Test fun pressureComboRequiresAllFourConditions() {
        val urg = TriggerHit("u1", "urgency", "срочно", TriggerKind.CATEGORY, 2000L)
        val bank = TriggerHit("b1", "bank", "служба безопасности", TriggerKind.CATEGORY, 2500L)

        val full = evaluateState(CallContext("+79990000000", false, null, 1000L, 180, false), listOf(urg, bank), cats)
        assertEquals(100, full.score)
        assertEquals(RiskLevel.HIGH, full.level)

        val shortCall = evaluateState(CallContext("+79990000000", false, null, 1000L, 120, false), listOf(urg, bank), cats)
        assertTrue(shortCall.score < 100)

        val known = evaluateState(CallContext("+79990000000", true, "Друг", 1000L, 240, false), listOf(urg, bank), cats)
        assertEquals(RiskLevel.CALM, known.level)

        val onlyUrg = evaluateState(CallContext("+79990000000", false, null, 1000L, 240, false), listOf(urg), cats)
        assertTrue(onlyUrg.score < 100)
    }
}
