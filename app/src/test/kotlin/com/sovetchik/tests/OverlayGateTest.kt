package com.sovetchik.tests
import java.io.File
import kotlin.test.*
class OverlayGateTest {
    @Test fun overlayHasListeningStartedGuard() {
        val f = File("src/main/kotlin/com/sovetchik/platform/OverlayController.kt").takeIf { it.exists() } ?: File("app/src/main/kotlin/com/sovetchik/platform/OverlayController.kt")
        val txt = f.readText()
        assertTrue(txt.contains("var listeningStarted: Boolean = false"))
        assertTrue(txt.contains("if (!listeningStarted"))
    }
}

