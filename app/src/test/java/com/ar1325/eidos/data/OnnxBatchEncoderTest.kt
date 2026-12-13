package com.ar1325.eidos.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Test

class OnnxBatchEncoderTest {
    @Test
    fun padsRowsAndBuildsAlignedAttentionMask() {
        val batch = OnnxBatchEncoder.encode(
            listOf(
                TokenizedSequence(longArrayOf(0, 5, 2), longArrayOf(1, 1, 1)),
                TokenizedSequence(longArrayOf(0, 8), longArrayOf(1, 1))
            ),
            padTokenId = 1L
        )

        assertArrayEquals(longArrayOf(0, 5, 2, 0, 8, 1), batch.inputIds)
        assertArrayEquals(longArrayOf(1, 1, 1, 1, 1, 0), batch.attentionMask)
        assertNull(batch.tokenTypeIds)
    }

    @Test
    fun padsTokenTypeIdsWhenEverySequenceProvidesThem() {
        val batch = OnnxBatchEncoder.encode(
            listOf(
                TokenizedSequence(longArrayOf(1, 2), longArrayOf(1, 1), longArrayOf(0, 0)),
                TokenizedSequence(longArrayOf(1), longArrayOf(1), longArrayOf(1))
            ),
            padTokenId = 0L
        )

        assertNotNull(batch.tokenTypeIds)
        assertArrayEquals(longArrayOf(0, 0, 1, 0), batch.tokenTypeIds)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsMixedPresenceOfTokenTypeIds() {
        OnnxBatchEncoder.encode(
            listOf(
                TokenizedSequence(longArrayOf(1), longArrayOf(1)),
                TokenizedSequence(longArrayOf(1), longArrayOf(1), longArrayOf(0))
            ),
            padTokenId = 0L
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsMisalignedAttentionMask() {
        OnnxBatchEncoder.encode(
            listOf(TokenizedSequence(longArrayOf(1, 2), longArrayOf(1))),
            padTokenId = 0L
        )
    }
}
