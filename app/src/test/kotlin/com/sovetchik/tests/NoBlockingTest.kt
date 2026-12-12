package com.sovetchik.tests
import java.io.File
import kotlin.test.*
class NoBlockingTest {
    @Test fun callScreenServiceNeverBlocksCalls() {
        val f = File("src/main/kotlin/com/sovetchik/platform/CallScreenService.kt").takeIf { it.exists() } ?: File("app/src/main/kotlin/com/sovetchik/platform/CallScreenService.kt")
        val txt = f.readText()
        assertTrue(txt.contains("setDisallowCall(false)"))
        assertFalse(txt.contains("setDisallowCall(true)"))
        assertFalse(txt.contains("setRejectCall(true)"))
    }
}

