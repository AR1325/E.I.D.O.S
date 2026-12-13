package com.ar1325.eidos.data

import org.junit.Assert.assertEquals
import org.junit.Test

class CaptureBlockParserTest {
    @Test
    fun splitsOnBlankLinesAndPreservesParagraphsInsideEachBlock() {
        val blocks = parseCaptureBlocks(
            "Primera idea\\nContinúa aquí\\n  \\n\\nSegunda idea\\n\\n\\nTercera idea"
        )

        assertEquals(
            listOf(
                "Primera idea\\nContinúa aquí",
                "Segunda idea",
                "Tercera idea"
            ),
            blocks
        )
    }

    @Test
    fun supportsWindowsLineEndingsAndIgnoresEmptyInput() {
        assertEquals(listOf("Uno", "Dos"), parseCaptureBlocks(" Uno\\r\\n\\r\\n Dos "))
        assertEquals(emptyList<String>(), parseCaptureBlocks(" \\n\\t "))
    }
}
