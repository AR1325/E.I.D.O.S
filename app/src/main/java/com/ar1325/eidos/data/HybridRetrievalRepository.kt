package com.ar1325.eidos.data

import com.ar1325.eidos.data.local.MemoryEntity
import com.ar1325.eidos.data.local.MemoryRelationshipEntity
import com.ar1325.eidos.data.local.RetrievalDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface HybridRetrievalCandidate {
    val stableKey: String

    data class MemoryHit(val memory: MemoryEntity) : HybridRetrievalCandidate {
        override val stableKey: String = "memory:${memory.id}"
    }

    data class SourceHit(val source: RetrievedSourceChunk) : HybridRetrievalCandidate {
        override val stableKey: String = "source:${source.chunk.id}"
    }
}

data class HybridRankedHit(
    val candidate: HybridRetrievalCandidate,
    val fusedScore: Double,
    val lexicalRank: Int?,
    val semanticRank: Int?,
    val cosineSimilarity: Float?
)

data class HybridRetrievalResult(
    val query: String,
    val hits: List<HybridRankedHit>,
    val sourceLinkedMemories: List<MemoryEntity>,
    val relationships: List<MemoryRelationshipEntity>,
    val relatedMemories: List<MemoryEntity>
) {
    val isEmpty: Boolean
        get() = hits.isEmpty() && sourceLinkedMemories.isEmpty() && relatedMemories.isEmpty()
}

/**
 * Optional hybrid path. It keeps the proven lexical repository as its first candidate source,
 * adds locally stored cosine candidates, fuses ranks rather than incomparable raw scores,
 * then performs the same one-hop evidence and graph expansion as the lexical path.
 */
class HybridRetrievalRepository(
    private val lexicalSearch: suspend (String) -> RetrievalResult,
    private val embedQuery: suspend (String) -> FloatArray,
    private val modelId: String,
    private val modelRevision: String,
    private val semanticCandidates: SemanticEmbeddingCandidates,
    private val dao: RetrievalDao,
    private val unloadModel: suspend () -> Unit = {}
) {
    suspend fun unload() = unloadModel()

    suspend fun search(query: String, limit: Int = 12): HybridRetrievalResult {
        val cleanQuery = query.trim()
        require(limit in 1..MAX_LIMIT) { "El límite de resultados debe estar entre 1 y $MAX_LIMIT." }
        require(modelId.isNotBlank() && modelRevision.isNotBlank()) {
            "La identidad de la versión semántica está incompleta."
        }
        if (cleanQuery.isBlank()) return empty(cleanQuery)

        val lexical = lexicalSearch(cleanQuery)
        val queryVector = embedQuery(cleanQuery)
        if (queryVector.isEmpty() || queryVector.none { it != 0f }) {
            throw IllegalArgumentException("El vector de consulta está vacío o es nulo.")
        }

        val semanticLimit = minOf(MAX_SEMANTIC_CANDIDATES, limit * SEMANTIC_OVERSAMPLE)
        val retainedVectors = linkedMapOf<String, FloatArray>()

        fun mergePage(page: List<Pair<String, FloatArray>>) {
            if (page.isEmpty()) return
            val merged = buildList<Pair<String, FloatArray>>(retainedVectors.size + page.size) {
                retainedVectors.forEach { (key, vector) -> add(key to vector) }
                addAll(page)
            }
            val ranked = SemanticVectorSearch.rank(queryVector, merged, semanticLimit)
            val vectorsByKey = merged.associate { it.first to it.second }
            retainedVectors.clear()
            ranked.forEach { match ->
                vectorsByKey[match.item]?.let { retainedVectors[match.item] = it }
            }
        }

        var afterMemoryId = 0L
        while (true) {
            val page = semanticCandidates.currentMemoryEmbeddingsPage(
                modelId, modelRevision, afterMemoryId, CANDIDATE_PAGE_SIZE
            )
            withContext(Dispatchers.Default) {
                mergePage(page.items.map { embedding ->
                    "memory:${embedding.memory.id}" to embedding.vector
                })
            }
            if (!page.hasMore) break
            afterMemoryId = checkNotNull(page.nextAfterId) {
                "La página semántica de recuerdos no devolvió un cursor."
            }
        }

        var afterChunkId = ""
        while (true) {
            val page = semanticCandidates.currentSourceChunkEmbeddingsPage(
                modelId, modelRevision, afterChunkId, CANDIDATE_PAGE_SIZE
            )
            withContext(Dispatchers.Default) {
                mergePage(page.items.map { embedding ->
                    "source:${embedding.chunk.id}" to embedding.vector
                })
            }
            if (!page.hasMore) break
            afterChunkId = checkNotNull(page.nextAfterId) {
                "La página semántica de fuentes no devolvió un cursor."
            }
        }

        val rankedKeys = SemanticVectorSearch.rank(
            queryVector = queryVector,
            candidates = retainedVectors.entries.map { it.key to it.value },
            limit = semanticLimit
        )
        val selectedMemoryIds = rankedKeys.mapNotNull { match ->
            match.item.takeIf { it.startsWith("memory:") }
                ?.removePrefix("memory:")?.toLongOrNull()
        }.distinct()
        val selectedChunkIds = rankedKeys.mapNotNull { match ->
            match.item.takeIf { it.startsWith("source:") }?.removePrefix("source:")
        }.distinct()

        val selectedMemories = selectedMemoryIds.chunked(SQLITE_SAFE_BIND_LIMIT)
            .flatMap { ids -> if (ids.isEmpty()) emptyList() else dao.findMemories(ids) }
            .filterNot { it.sensitive }
            .associateBy { it.id }
        val sourceRows = selectedChunkIds.chunked(SQLITE_SAFE_BIND_LIMIT)
            .flatMap { ids -> if (ids.isEmpty()) emptyList() else dao.findSourceChunks(ids) }
            .associateBy { it.chunk.id }

        val semanticRanked = rankedKeys.mapNotNull { match ->
            when {
                match.item.startsWith("memory:") -> {
                    val id = match.item.removePrefix("memory:").toLongOrNull()
                    val memory = id?.let(selectedMemories::get) ?: return@mapNotNull null
                    SemanticMatch(HybridRetrievalCandidate.MemoryHit(memory), match.similarity)
                }
                match.item.startsWith("source:") -> {
                    val row = sourceRows[match.item.removePrefix("source:")]
                        ?: return@mapNotNull null
                    SemanticMatch(
                        HybridRetrievalCandidate.SourceHit(
                            RetrievedSourceChunk(
                                chunk = row.chunk,
                                sourceName = row.sourceName,
                                sourceMimeType = row.sourceMimeType
                            )
                        ),
                        match.similarity
                    )
                }
                else -> null
            }
        }
        val lexicalMemoryCandidates: List<HybridRetrievalCandidate> =
            lexical.memoryMatches.map { HybridRetrievalCandidate.MemoryHit(it) }
        val lexicalSourceCandidates: List<HybridRetrievalCandidate> =
            lexical.sourceMatches.map { HybridRetrievalCandidate.SourceHit(it) }
        val lexicalFusion = ReciprocalRankFusion.fuse(
            lexical = lexicalMemoryCandidates,
            semantic = lexicalSourceCandidates,
            limit = MAX_LEXICAL_CANDIDATES
        )
        val lexicalRanked: List<HybridRetrievalCandidate> = lexicalFusion.map { it.item }
        val fused = ReciprocalRankFusion.fuse(
            lexical = lexicalRanked,
            semantic = semanticRanked.map { it.item },
            limit = limit
        )
        val cosineByKey = semanticRanked.associate { it.item.stableKey to it.similarity }
        val hits = fused.map { ranked ->
            HybridRankedHit(
                candidate = ranked.item,
                fusedScore = ranked.score,
                lexicalRank = ranked.lexicalRank,
                semanticRank = ranked.semanticRank,
                cosineSimilarity = cosineByKey[ranked.item.stableKey]
            )
        }

        val directMemoryIds = hits.mapNotNull { hit ->
            (hit.candidate as? HybridRetrievalCandidate.MemoryHit)?.memory?.id
        }.distinct()
        val sourceIds = hits.mapNotNull { hit ->
            (hit.candidate as? HybridRetrievalCandidate.SourceHit)?.source?.chunk?.sourceId
        }.distinct()
        val sourceLinkedMemories = sourceIds.chunked(SQLITE_SAFE_BIND_LIMIT)
            .flatMap { ids -> if (ids.isEmpty()) emptyList() else dao.findMemoriesForSources(ids) }
            .filterNot { it.id in directMemoryIds }
            .distinctBy { it.id }

        val seedIds = (directMemoryIds + sourceLinkedMemories.map { it.id }).distinct()
        val relationships = seedIds.chunked(SQLITE_SAFE_BIND_LIMIT)
            .flatMap { ids -> if (ids.isEmpty()) emptyList() else dao.findRelationships(ids) }
            .distinctBy { it.id }
        val relatedIds = relationships
            .flatMap { listOf(it.fromMemoryId, it.toMemoryId) }
            .filterNot { it in seedIds }
            .distinct()
        val relatedMemories = relatedIds.chunked(SQLITE_SAFE_BIND_LIMIT)
            .flatMap { ids -> if (ids.isEmpty()) emptyList() else dao.findMemories(ids) }
            .distinctBy { it.id }

        return HybridRetrievalResult(
            query = cleanQuery,
            hits = hits,
            sourceLinkedMemories = sourceLinkedMemories,
            relationships = relationships,
            relatedMemories = relatedMemories
        )
    }

    private fun empty(query: String) = HybridRetrievalResult(
        query = query,
        hits = emptyList(),
        sourceLinkedMemories = emptyList(),
        relationships = emptyList(),
        relatedMemories = emptyList()
    )

    private companion object {
        const val SQLITE_SAFE_BIND_LIMIT = 900
        const val MAX_LEXICAL_CANDIDATES = 80
        const val SEMANTIC_OVERSAMPLE = 4
        const val MAX_SEMANTIC_CANDIDATES = 100
        const val CANDIDATE_PAGE_SIZE = 64
        const val MAX_LIMIT = 50
    }
}
