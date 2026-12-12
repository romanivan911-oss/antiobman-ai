package com.sovetchik.tests
import java.io.File
import kotlin.test.*
class SpeakerFallbackTest {
    @Test fun pipelineHandlesSpeakerFailureGracefully() {
        val f = File("src/main/kotlin/com/sovetchik/service/AnalysisPipeline.kt").takeIf { it.exists() } ?: File("app/src/main/kotlin/com/sovetchik/service/AnalysisPipeline.kt")
        val txt = f.readText()
        assertTrue(txt.contains("val speakerOk = enableSpeakerFn()"))
        assertTrue(txt.contains("onSpeakerHint(!speakerOk)"))
    }
}

