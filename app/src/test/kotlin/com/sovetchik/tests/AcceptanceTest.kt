package com.sovetchik.tests
import com.sovetchik.core.*
import com.sovetchik.core.policy.*
import com.sovetchik.core.score.evaluateState
import com.sovetchik.core.store.*
import com.sovetchik.core.summary.SummaryBuilder
import kotlin.test.*
class AcceptanceTest {
    @Test fun fullScamScenarioProducesHighRiskAndSummary() {
        var st = emptyState("install-test")
        st = addCaregiver(st, "РњР°СЂРёСЏ", "555777")
        val ctx = CallContext("+79001112233", false, null, 1_700_000_000_000L, 45, false)
        val hits = match(st.categories, tokens("РїСЂРѕРґРёРєС‚СѓР№С‚Рµ РєРѕРґ РёР· СЃРјСЃ РґР»СЏ Р±РµР·РѕРїР°СЃРЅРѕСЃС‚Рё"), 1_700_000_045_000L)
        val risk = evaluateState(ctx, hits, st.categories)
        assertEquals(RiskLevel.HIGH, risk.level)
        val summary = SummaryBuilder.buildIfNeeded(ctx, risk, st.categories, 1_700_000_045_000L)
        assertNotNull(summary)
        assertTrue(summary.text.contains("РњР°СЂРёСЏ") || summary.text.contains("+79001112233"))
        val rec = SessionRecord("s1", ctx.number, ctx.startedAt, ctx.durationSec, risk.level, hits.map { it.categoryId }, hits.map { it.phrase })
        st = appendSession(st, rec)
        assertEquals(1, st.sessions.size)
    }
}

