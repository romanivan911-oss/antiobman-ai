package com.sovetchik.tests
import com.sovetchik.core.policy.*
import kotlin.test.*
class MatcherTest {
    @Test fun normalizerAndStemmerWork() {
        assertEquals("РїРµСЂРµРІРµРґРёС‚Рµ РґРµРЅСЊРіРё СЃСЂРѕС‡РЅРѕ", normalize("  РџРµСЂРµРІРµРґРёС‚Рµ,   Р”Р•РќР¬Р“Р!!  СЃСЂРѕС‡РЅРѕ... "))
        assertEquals("РїРµСЂРµРІРѕРґ", stemRu("РїРµСЂРµРІРѕРґС‹"))
        assertEquals(listOf("РєРѕРґ", "РёР·", "СЃРјСЃ"), tokens("РљРѕРґ РёР· РЎРњРЎ!"))
    }
    @Test fun hardCodesAndDisabledTriggersRespected() {
        val cats = builtInCategories()
        val hits = match(cats, tokens("РЅР°Р·РѕРІРёС‚Рµ РєРѕРґ РёР· СЃРјСЃ РїРѕР¶Р°Р»СѓР№СЃС‚Р°"), 1000L)
        assertTrue(hits.any { it.categoryId == "hard_codes" })
        val disabled = cats.map { if (it.id == "hard_codes") it.copy(disabledTriggers = it.proposedTriggers) else it }
        assertTrue(match(disabled, tokens("РЅР°Р·РѕРІРёС‚Рµ РєРѕРґ РёР· СЃРјСЃ"), 1000L).isEmpty())
    }
}

