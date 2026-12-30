package com.sovetchik.tests

import com.sovetchik.core.*
import com.sovetchik.core.policy.builtInCategories
import com.sovetchik.core.policy.match
import com.sovetchik.core.policy.tokens
import com.sovetchik.core.score.evaluateState
import kotlin.test.*

class PipelineTrustedContactTest {
    @Test fun trustedContactHelperRespectsManualAndBlacklist() {
        val daughter = CallContext("+79991112233", isContact = true, contactName = "Дочь", startedAt = 1000L, durationSec = 10, isBlacklisted = false)
        assertTrue(daughter.isTrustedContact(manual = false))
        assertFalse(daughter.isTrustedContact(manual = true))

        val blacklistedContact = daughter.copy(isBlacklisted = true)
        assertFalse(blacklistedContact.isTrustedContact(manual = false))

        val stranger = CallContext("+79990000000", isContact = false, contactName = null, startedAt = 1000L, durationSec = 10, isBlacklisted = false)
        assertFalse(stranger.isTrustedContact(manual = false))
    }

    @Test fun trustedContactNeverProducesRiskEvenWithCriticalTriggers() {
        val cats = builtInCategories()
        val daughter = CallContext("+79991112233", isContact = true, contactName = "Дочь", startedAt = 1000L, durationSec = 300, isBlacklisted = false)
        val hits = match(cats, tokens("назовите код из смс срочно переведите деньги на безопасный счёт"), 2000L)
        val risk = evaluateState(daughter, hits, cats)
        assertEquals(RiskLevel.CALM, risk.level)
        assertEquals(0, risk.score)
        assertTrue(risk.hits.isEmpty())
    }
}
