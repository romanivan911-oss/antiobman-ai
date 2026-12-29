package com.sovetchik.tests

import com.sovetchik.core.Constants.MAX_TRIGGER_LENGTH
import com.sovetchik.core.policy.builtInCategories
import com.sovetchik.core.policy.match
import com.sovetchik.core.policy.tokens
import org.junit.Assert.*
import org.junit.Test

class DoorstepTriggersTest {
    @Test
    fun `doorstep category exists, is soft, and phrases do not duplicate sales`() {
        val cats = builtInCategories()
        val doorstep = cats.firstOrNull { it.id == "doorstep" }
        assertNotNull(doorstep)
        assertFalse(doorstep!!.isHard)
        assertEquals(30, doorstep.weight)

        val sales = cats.first { it.id == "sales" }
        val overlap = doorstep.proposedTriggers.intersect(sales.proposedTriggers.toSet())
        assertTrue("Overlap with sales: $overlap", overlap.isEmpty())

        doorstep.proposedTriggers.forEach { phrase ->
            assertTrue("Too long: $phrase", phrase.length <= MAX_TRIGGER_LENGTH)
            val hits = match(cats, tokens(phrase), 1_000L)
            assertTrue("Not matched: $phrase", hits.any { it.categoryId == "doorstep" })
        }
    }

    @Test
    fun `benign household speech does not trigger doorstep`() {
        val cats = builtInCategories()
        val hits = match(cats, tokens("здравствуйте сосед зашел спросить как дела погода хорошая"), 1_000L)
        assertTrue(hits.none { it.categoryId == "doorstep" })
    }
}
