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
        val hard = evaluateState(ctx, listOf(TriggerHit("h1", "hard_codes", "код из смс", TriggerKind.HARD, 1000L)), cats)
        val block = SummaryBuilder.buildIfNeeded(ctx, hard, cats, 1_700_000_095_000L)
        assertNotNull(block)
        assertTrue(block.text.contains("+79991234567"))
        assertTrue(block.text.contains("код из смс"))
    }
}
