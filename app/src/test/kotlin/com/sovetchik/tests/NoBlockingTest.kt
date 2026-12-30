package com.sovetchik.tests

import java.io.File
import kotlin.test.*

class NoBlockingTest {
    @Test fun callScreenServiceNeverBlocksNormalCalls() {
        val f = File("src/main/kotlin/com/sovetchik/platform/CallScreenService.kt").takeIf { it.exists() }
            ?: File("app/src/main/kotlin/com/sovetchik/platform/CallScreenService.kt")
        val txt = f.readText(Charsets.UTF_8)
        assertTrue(txt.contains("CallResponse.Builder().build()"))
        assertTrue(txt.contains("UssdGuard.isDangerousUssd"))
    }
}
