package com.sovetchik.tests
import com.sovetchik.core.store.*
import kotlin.test.*
class CaregiverLimitTest {
    @Test fun enforcesMaxThreeCaregivers() {
        var st = emptyState("inst-1")
        st = addCaregiver(st, "РЎС‹РЅ", 101L)
        st = addCaregiver(st, "РѕС‡СЊ", 102L)
        st = addCaregiver(st, "РЅСѓРє", 103L)
        assertEquals(3, st.caregivers.size)
        assertFalse(canAddCaregiver(st))
        st = addCaregiver(st, "РёС€РЅРёР№", 104L)
        assertEquals(3, st.caregivers.size)
    }
}

