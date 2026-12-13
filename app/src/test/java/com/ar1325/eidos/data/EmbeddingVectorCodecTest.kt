package com.ar1325.eidos.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EmbeddingVectorCodecTest {
    @Test
    fun encodesAndDecodesLittleEndianFloat32WithoutLoss() {
        val original = floatArrayOf(0.25f, -0.5f, 1f)

        val decoded = EmbeddingVectorCodec.decode(
            EmbeddingVectorCodec.encode(original),
            dimension = original.size
        )

        assertTrue(original.contentEquals(decoded))
    }

    @Test
    fun computesCosineSimilarityForDifferentVectorDirections() {
        val similarity = EmbeddingVectorCodec.cosineSimilarity(
            floatArrayOf(1f, 0f),
            floatArrayOf(1f, 1f)
        )

        assertEquals(0.70710677f, similarity, 0.00001f)
        assertEquals(1f, EmbeddingVectorCodec.cosineSimilarity(floatArrayOf(1f, 2f), floatArrayOf(1f, 2f)), 0.00001f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsBlobWithWrongDimension() {
        EmbeddingVectorCodec.decode(ByteArray(8), dimension = 3)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsZeroVectorsForCosineSimilarity() {
        EmbeddingVectorCodec.cosineSimilarity(floatArrayOf(0f, 0f), floatArrayOf(1f, 0f))
    }

    @Test
    fun sha256IsStableAndProducesAFullDigest() {
        val first = EmbeddingVectorCodec.sha256("EIDOS memoria semántica")
        val second = EmbeddingVectorCodec.sha256("EIDOS memoria semántica")

        assertEquals(first, second)
        assertEquals(64, first.length)
        assertTrue(first.all { it in '0'..'9' || it in 'a'..'f' })
    }
}
