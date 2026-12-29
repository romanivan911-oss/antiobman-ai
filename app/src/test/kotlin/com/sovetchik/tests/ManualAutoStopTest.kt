package com.sovetchik.tests

import com.sovetchik.core.policy.shouldAutoStopManual
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ManualAutoStopTest {
    @Test
    fun `stops at exact 120000ms threshold when manual`() {
        val base = 1_000_000L
        assertFalse(shouldAutoStopManual(true, base, base + 119_999L, base))
        assertTrue(shouldAutoStopManual(true, base, base + 120_000L, base))
    }

    @Test
    fun `does not stop when manual is false`() {
        val base = 1_000_000L
        assertFalse(shouldAutoStopManual(false, base, base + 300_000L, base))
    }

    @Test
    fun `fresh hit resets idle timer`() {
        val base = 1_000_000L
        assertFalse(shouldAutoStopManual(true, base, base + 125_000L, base + 10_000L))
        assertTrue(shouldAutoStopManual(true, base, base + 130_000L, base + 10_000L))
    }
}
