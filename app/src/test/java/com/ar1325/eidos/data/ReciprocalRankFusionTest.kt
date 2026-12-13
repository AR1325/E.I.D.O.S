package com.ar1325.eidos.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReciprocalRankFusionTest {
    @Test
    fun rewardsCandidatesPresentInBothRankedListsWithoutMixingRawScores() {
        val fused = ReciprocalRankFusion.fuse(
            lexical = listOf("memory-A", "memory-B"),
            semantic = listOf("memory-C", "memory-A")
        )

        assertEquals(listOf("memory-A", "memory-C", "memory-B"), fused.map { it.item })
        assertEquals(1, fused.first().lexicalRank)
        assertEquals(2, fused.first().semanticRank)
        assertTrue(fused.first().score > fused[1].score)
    }

    @Test
    fun duplicateEntriesWithinOneListContributeOnlyTheirBestRank() {
        val fused = ReciprocalRankFusion.fuse(
            lexical = listOf("A", "A", "B"),
            semantic = listOf("B")
        )

        val a = fused.single { it.item == "A" }
        val b = fused.single { it.item == "B" }
        assertEquals(1, a.lexicalRank)
        assertEquals(3, b.lexicalRank)
        assertEquals(1, b.semanticRank)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonPositiveRankConstant() {
        ReciprocalRankFusion.fuse(listOf("A"), emptyList(), rankConstant = 0)
    }
}
