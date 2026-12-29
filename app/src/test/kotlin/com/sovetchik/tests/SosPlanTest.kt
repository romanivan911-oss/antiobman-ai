package com.sovetchik.tests

import com.sovetchik.core.Caregiver
import com.sovetchik.core.policy.sosCallPlan
import org.junit.Assert.assertEquals
import org.junit.Test

class SosPlanTest {
    @Test
    fun `builds retry sequence for 0, 1, 2, 3 enabled caregivers`() {
        val c1 = Caregiver("1", "Дочь", "+79001111111", true)
        val c2 = Caregiver("2", "Сын", "+79002222222", true)
        val c3 = Caregiver("3", "Внук", "+79003333333", true)
        val off = Caregiver("4", "Сосед", "+79004444444", false)
        val tg = Caregiver("5", "Чат", "@my_tg", true)
        assertEquals(emptyList<Int>(), sosCallPlan(emptyList()))
        assertEquals(emptyList<Int>(), sosCallPlan(listOf(off, tg)))
        assertEquals(listOf(0, 0), sosCallPlan(listOf(c1)))
        assertEquals(listOf(0, 0, 1), sosCallPlan(listOf(c1, c2)))
        assertEquals(listOf(0, 0, 1, 2), sosCallPlan(listOf(c1, off, c2, tg, c3)))
    }
}
