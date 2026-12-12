package com.sovetchik.tests
import java.io.File
import kotlin.test.*
class CoreBoundaryTest {
    @Test fun coreHasNoForbiddenImports() {
        val coreDir = File("src/main/kotlin/com/sovetchik/core").takeIf { it.exists() } ?: File("../core/src/main/kotlin/com/sovetchik/core")
        assertTrue(coreDir.exists())
        val forbidden = listOf("import android.", "import androidx.", "import okhttp3.", "import org.vosk.")
        coreDir.walkTopDown().filter { it.extension == "kt" }.forEach { f ->
            val txt = f.readText()
            forbidden.forEach { bad -> assertFalse(txt.contains(bad), "Forbidden $bad in ${f.name}") }
        }
    }
}

