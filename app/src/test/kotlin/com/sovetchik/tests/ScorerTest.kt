package com.sovetchik.tests

import com.sovetchik.core.*
import com.sovetchik.core.policy.builtInCategories
import com.sovetchik.core.score.evaluateState
import kotlin.test.*

class ScorerTest {
    private val cats = builtInCategories()

    @Test fun contactAlwaysCalmUnlessHardHit() {
        val ctx = CallContext("+79991112233", true, "Мама", 1000L, 400, false)
        val softHit = TriggerHit("t1", "money", "перевод", TriggerKind.CATEGORY, 2000L)
        assertEquals(RiskLevel.CALM, evaluateState(ctx, listOf(softHit), cats).level)
        val hardHit = TriggerHit("t2", "hard_codes", "код из смс", TriggerKind.HARD, 3000L)
        assertEquals(RiskLevel.HIGH, evaluateState(ctx, listOf(hardHit), cats).level)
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

        // 1. Все 4 условия выполнены -> HIGH (100)
        val full = evaluateState(CallContext("+79990000000", false, null, 1000L, 180, false), listOf(urg, bank), cats)
        assertEquals(100, full.score)
        assertEquals(RiskLevel.HIGH, full.level)

        // 2. Меньше 180 с -> не 100
        val shortCall = evaluateState(CallContext("+79990000000", false, null, 1000L, 120, false), listOf(urg, bank), cats)
        assertTrue(shortCall.score < 100)

        // 3. Контакт из записной книжки -> не срабатывает
        val known = evaluateState(CallContext("+79990000000", true, "Друг", 1000L, 240, false), listOf(urg, bank), cats)
        assertNotEquals(RiskLevel.HIGH, known.level)

        // 4. Только urgency без bank/money/credit/hard_codes -> не 100
        val onlyUrg = evaluateState(CallContext("+79990000000", false, null, 1000L, 240, false), listOf(urg), cats)
        assertTrue(onlyUrg.score < 100)
    }
}
