package com.sovetchik.tests
import java.io.File
import kotlin.test.*
class NoAudioPersistTest {
    @Test fun noAudioFileWritersInSources() {
        val srcDir = File("src/main/kotlin").takeIf { it.exists() } ?: File("app/src/main/kotlin")
        val forbidden = listOf(".wav", ".pcm", ".mp3", ".ogg", "MediaRecorder.OutputFormat", "setOutputFile")
        srcDir.walkTopDown().filter { it.extension == "kt" }.forEach { f ->
            val txt = f.readText()
            forbidden.forEach { bad -> assertFalse(txt.contains(bad), "Audio persist token $bad in ${f.name}") }
        }
    }
}

