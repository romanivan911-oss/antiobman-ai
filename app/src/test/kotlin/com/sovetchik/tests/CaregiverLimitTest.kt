package com.sovetchik.tests

import com.sovetchik.core.store.*
import kotlin.test.*

class CaregiverLimitTest {
    @Test fun enforcesMaxThreeCaregivers() {
        var st = emptyState("inst-1")
        st = addCaregiver(st, "Сын", "+79001111111")
        st = addCaregiver(st, "Дочь", "+79002222222")
        st = addCaregiver(st, "Внук", "+79003333333")
        assertEquals(3, st.caregivers.size)
        assertFalse(canAddCaregiver(st))
        st = addCaregiver(st, "Лишний", "+79004444444")
        assertEquals(3, st.caregivers.size)
    }
}
