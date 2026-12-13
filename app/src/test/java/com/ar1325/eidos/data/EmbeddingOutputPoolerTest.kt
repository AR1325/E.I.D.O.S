package com.ar1325.eidos.data

import java.nio.FloatBuffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EmbeddingOutputPoolerTest {
    @Test
    fun meanPoolingIgnoresPaddingAndNormalizesResult() {
        val descriptor = EmbeddingModelDescriptor(
            modelId = "test", modelRevision = "1", dimension = 2, maxSequenceTokens = 8
        )
        val batch = PaddedTokenBatch(
            batchSize = 1,
            sequenceLength = 3,
            inputIds = longArrayOf(1, 2, 0),
            attentionMask = longArrayOf(1, 1, 0),
            tokenTypeIds = null
        )

        val vector = EmbeddingOutputPooler.pool(
            FloatBuffer.wrap(floatArrayOf(1f, 0f, 0f, 1f, 100f, 100f)),
            batch, descriptor
        ).single()

        assertEquals(0.70710677f, vector[0], 0.00001f)
        assertEquals(0.70710677f, vector[1], 0.00001f)
    }

    @Test
    fun clsPoolingUsesFirstActiveTokenAndCanRemainUnnormalized() {
        val descriptor = EmbeddingModelDescriptor(
            modelId = "test", modelRevision = "1", dimension = 2, maxSequenceTokens = 8,
            pooling = EmbeddingPoolingStrategy.CLS, l2Normalized = false
        )
        val batch = PaddedTokenBatch(
            batchSize = 1, sequenceLength = 2,
            inputIds = longArrayOf(0, 3), attentionMask = longArrayOf(0, 1), tokenTypeIds = null
        )

        val vector = EmbeddingOutputPooler.pool(
            FloatBuffer.wrap(floatArrayOf(99f, 99f, 3f, 4f)), batch, descriptor
        ).single()

        assertTrue(vector.contentEquals(floatArrayOf(3f, 4f)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsSequencesWithNoActiveTokens() {
        val descriptor = EmbeddingModelDescriptor(
            modelId = "test", modelRevision = "1", dimension = 2, maxSequenceTokens = 8
        )
        val batch = PaddedTokenBatch(1, 1, longArrayOf(0), longArrayOf(0), null)
        EmbeddingOutputPooler.pool(FloatBuffer.wrap(floatArrayOf(0f, 0f)), batch, descriptor)
    }
}
