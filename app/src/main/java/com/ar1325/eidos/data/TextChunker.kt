package com.ar1325.eidos.data

data class TextChunkDraft(
    val chunkIndex: Int,
    val content: String,
    val charStart: Int,
    val charEnd: Int
)

object TextChunker {
    fun split(text: String, maxChars: Int = 1_200, overlapChars: Int = 120): List<TextChunkDraft> {
        require(maxChars > 0) { "maxChars debe ser mayor que cero." }
        require(overlapChars >= 0 && overlapChars < maxChars) {
            "El solapamiento debe ser menor que el tamaño del fragmento."
        }
        if (text.isBlank()) return emptyList()

        val chunks = mutableListOf<TextChunkDraft>()
        var start = 0
        while (start < text.length) {
            val hardEnd = minOf(start + maxChars, text.length)
            var end = hardEnd
            if (hardEnd < text.length) {
                val minimumPreferredEnd = start + (maxChars * 2 / 3)
                val paragraph = text.lastIndexOf("\n\n", hardEnd - 1).takeIf { it >= 0 }?.plus(2)
                val line = text.lastIndexOf('\n', hardEnd - 1).takeIf { it >= 0 }?.plus(1)
                val word = text.lastIndexOf(' ', hardEnd - 1).takeIf { it >= 0 }?.plus(1)
                end = listOfNotNull(paragraph, line, word)
                    .filter { it in minimumPreferredEnd..hardEnd }
                    .maxOrNull() ?: hardEnd
            }
            if (end <= start) end = hardEnd
            chunks += TextChunkDraft(chunks.size, text.substring(start, end), start, end)
            if (end >= text.length) break
            var nextStart = (end - overlapChars).coerceAtLeast(start + 1)
            while (nextStart < end && text[nextStart].isWhitespace()) nextStart++
            start = nextStart
        }
        return chunks
    }
}
