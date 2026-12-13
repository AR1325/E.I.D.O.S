package com.ar1325.eidos.data

data class FusedRetrievalMatch<T>(
    val item: T,
    val score: Double,
    val lexicalRank: Int?,
    val semanticRank: Int?
)

/**
 * Combines ranked lexical and semantic candidate lists using reciprocal rank fusion.
 * Raw FTS scores and cosine similarities are never added directly.
 */
object ReciprocalRankFusion {
    private data class Accumulator<T>(
        val item: T,
        val firstSeen: Int,
        var score: Double = 0.0,
        var lexicalRank: Int? = null,
        var semanticRank: Int? = null
    )

    fun <T> fuse(
        lexical: List<T>,
        semantic: List<T>,
        limit: Int = 20,
        rankConstant: Int = 60
    ): List<FusedRetrievalMatch<T>> {
        require(limit > 0) { "El límite de resultados debe ser positivo." }
        require(rankConstant > 0) { "La constante RRF debe ser positiva." }

        val fused = LinkedHashMap<T, Accumulator<T>>()
        var sequence = 0

        val lexicalSeen = HashSet<T>()
        lexical.forEachIndexed { index, item ->
            if (!lexicalSeen.add(item)) return@forEachIndexed
            val entry = fused.getOrPut(item) { Accumulator(item, sequence++) }
            val rank = index + 1
            entry.lexicalRank = rank
            entry.score += 1.0 / (rankConstant + rank)
        }

        val semanticSeen = HashSet<T>()
        semantic.forEachIndexed { index, item ->
            if (!semanticSeen.add(item)) return@forEachIndexed
            val entry = fused.getOrPut(item) { Accumulator(item, sequence++) }
            val rank = index + 1
            entry.semanticRank = rank
            entry.score += 1.0 / (rankConstant + rank)
        }

        return fused.values
            .sortedWith(
                compareByDescending<Accumulator<T>> { it.score }
                    .thenBy { minOf(it.lexicalRank ?: Int.MAX_VALUE, it.semanticRank ?: Int.MAX_VALUE) }
                    .thenBy { it.firstSeen }
            )
            .take(limit)
            .map {
                FusedRetrievalMatch(
                    item = it.item,
                    score = it.score,
                    lexicalRank = it.lexicalRank,
                    semanticRank = it.semanticRank
                )
            }
    }
}
