package com.ar1325.eidos.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TextChunkerTest {
    @Test
    fun chunksPreserveExactOffsetsAndOverlap() {
        val text = (1..80).joinToString(" ") { "token" + it }
        val chunks = TextChunker.split(text, maxChars = 90, overlapChars = 15)
        assertTrue(chunks.size > 1)
        assertEquals(0, chunks.first().charStart)
        assertEquals(text.length, chunks.last().charEnd)
        chunks.forEachIndexed { index, chunk ->
            assertEquals(index, chunk.chunkIndex)
            assertEquals(text.substring(chunk.charStart, chunk.charEnd), chunk.content)
        }
        chunks.zipWithNext().forEach { (previous, next) ->
            assertTrue(next.charStart < previous.charEnd)
            assertTrue(next.charStart > previous.charStart)
        }
    }

    @Test
    fun blankTextProducesNoChunks() {
        assertTrue(TextChunker.split(" \n\t ").isEmpty())
    }

    @Test
    fun invalidOverlapIsRejected() {
        val error = runCatching {
            TextChunker.split("text", maxChars = 10, overlapChars = 10)
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }
}
