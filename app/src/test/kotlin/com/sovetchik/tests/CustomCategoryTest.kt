package com.sovetchik.tests
import com.sovetchik.core.policy.*
import com.sovetchik.core.store.*
import kotlin.test.*
class CustomCategoryTest {
    @Test fun customCategoryAndTriggersWork() {
        var st = emptyState("inst-1")
        st = addCustomCategory(st, "РЎС‡С‘С‚С‡РёРєРё", 50, listOf("Р·Р°РјРµРЅР° СЃС‡РµС‚С‡РёРєР°"))
        val custom = st.categories.first { it.isCustom }
        assertTrue(customTriggerAllowed(custom, "РїРѕРІРµСЂРєР° РІРѕРґС‹"))
        assertFalse(customTriggerAllowed(custom, "Р·Р°РјРµРЅР° СЃС‡РµС‚С‡РёРєР°"))
        val hits = match(st.categories, tokens("РЅСѓР¶РЅР° СЃСЂРѕС‡РЅР°СЏ Р·Р°РјРµРЅР° СЃС‡РµС‚С‡РёРєР°"), 1000L)
        assertTrue(hits.any { it.categoryId == custom.id })
    }
}

