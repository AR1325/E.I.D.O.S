package com.ar1325.eidos.data

data class SemanticMatch<T>(
    val item: T,
    val similarity: Float
)

/** Deterministic cosine ranking over already validated, same-model vectors. */
object SemanticVectorSearch {
    fun <T> rank(
        queryVector: FloatArray,
        candidates: List<Pair<T, FloatArray>>,
        limit: Int = 10
    ): List<SemanticMatch<T>> {
        require(limit > 0) { "El límite de resultados debe ser positivo." }
        require(queryVector.isNotEmpty() && queryVector.any { it != 0f }) {
            "La consulta debe contener un vector no nulo."
        }
        EmbeddingVectorCodec.encode(queryVector)

        val seen = HashSet<T>()
        return candidates.mapIndexedNotNull { index, candidate ->
            if (!seen.add(candidate.first)) return@mapIndexedNotNull null
            val vector = candidate.second
            if (vector.size != queryVector.size || vector.isEmpty() || vector.none { it != 0f }) {
                null
            } else {
                val score = runCatching {
                    EmbeddingVectorCodec.cosineSimilarity(queryVector, vector)
                }.getOrNull() ?: return@mapIndexedNotNull null
                Triple(index, candidate.first, score)
            }
        }
            .sortedWith(compareByDescending<Triple<Int, T, Float>> { it.third }.thenBy { it.first })
            .take(limit)
            .map { SemanticMatch(it.second, it.third) }
    }
}
