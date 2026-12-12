package com.sovetchik.tests
import com.sovetchik.core.*
import com.sovetchik.core.policy.builtInCategories
import com.sovetchik.core.score.evaluateState
import kotlin.test.*
class ScorerTest {
    private val cats = builtInCategories()
    @Test fun contactAlwaysCalmUnlessHardHit() {
        val ctx = CallContext("+79991112233", true, "Р°РјР°", 1000L, 400, false)
        val softHit = TriggerHit("t1", "money", "РїРµСЂРµРІРѕРґ", TriggerKind.CATEGORY, 2000L)
        assertEquals(RiskLevel.CALM, evaluateState(ctx, listOf(softHit), cats).level)
        val hardHit = TriggerHit("t2", "hard_codes", "РєРѕРґ РёР· СЃРјСЃ", TriggerKind.HARD, 3000L)
        assertEquals(RiskLevel.HIGH, evaluateState(ctx, listOf(hardHit), cats).level)
    }
    @Test fun unknownCallerScoreEscalates() {
        val ctx = CallContext("+79990000000", false, null, 1000L, 150, true)
        val hit = TriggerHit("t1", "bank", "СЃР»СѓР¶Р±Р° Р±РµР·РѕРїР°СЃРЅРѕСЃС‚Рё", TriggerKind.CATEGORY, 2000L)
        val res = evaluateState(ctx, listOf(hit), cats)
        assertTrue(res.score >= 70)
        assertEquals(RiskLevel.HIGH, res.level)
    }
}

