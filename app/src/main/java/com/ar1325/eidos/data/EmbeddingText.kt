package com.ar1325.eidos.data

import com.ar1325.eidos.data.local.MemoryEntity
import com.ar1325.eidos.data.local.SourceChunkEntity
import java.text.Normalizer

/** Stable source text used for both embedding input and freshness hashes. */
object EmbeddingText {
    fun memory(memory: MemoryEntity): String = canonical(memory.title + "\n" + memory.content)

    fun sourceChunk(chunk: SourceChunkEntity): String = canonical(chunk.content)

    fun query(value: String): String = canonical(value)

    private fun canonical(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFKC)
            .replace(Regex("\\s+"), " ")
            .trim()
}
