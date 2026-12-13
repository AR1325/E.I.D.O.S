package com.ar1325.eidos.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SemanticVectorSearchTest {
    @Test
    fun ranksByCosineSimilarityAndSkipsIncompatibleOrInvalidVectors() {
        val matches = SemanticVectorSearch.rank(
            queryVector = floatArrayOf(1f, 0f),
            candidates = listOf(
                "parallel" to floatArrayOf(1f, 0f),
                "diagonal" to floatArrayOf(1f, 1f),
                "orthogonal" to floatArrayOf(0f, 1f),
                "wrong-dimension" to floatArrayOf(1f, 0f, 0f),
                "zero" to floatArrayOf(0f, 0f)
            )
        )

        assertEquals(listOf("parallel", "diagonal", "orthogonal"), matches.map { it.item })
        assertEquals(1f, matches.first().similarity, 0.00001f)
        assertEquals(0.70710677f, matches[1].similarity, 0.00001f)
        assertEquals(0f, matches[2].similarity, 0.00001f)
    }

    @Test
    fun preservesOriginalOrderForEqualScoresAndHonorsLimit() {
        val matches = SemanticVectorSearch.rank(
            queryVector = floatArrayOf(1f, 0f),
            candidates = listOf("first" to floatArrayOf(0f, 1f), "second" to floatArrayOf(0f, -1f)),
            limit = 1
        )

        assertEquals(1, matches.size)
        assertEquals("first", matches.single().item)
        assertTrue(matches.single().similarity == 0f)
    }
}
