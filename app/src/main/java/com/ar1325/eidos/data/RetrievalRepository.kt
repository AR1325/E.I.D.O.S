package com.ar1325.eidos.data

import androidx.sqlite.db.SimpleSQLiteQuery
import com.ar1325.eidos.data.local.MemoryEntity
import com.ar1325.eidos.data.local.MemoryRelationshipEntity
import com.ar1325.eidos.data.local.RetrievalDao
import com.ar1325.eidos.data.local.SourceChunkEntity
import com.ar1325.eidos.data.local.SourceChunkSearchRow
import java.text.Normalizer
import java.util.Locale

data class RetrievedSourceChunk(
    val chunk: SourceChunkEntity,
    val sourceName: String,
    val sourceMimeType: String?
)

data class RetrievalResult(
    val query: String,
    val memoryMatches: List<MemoryEntity>,
    val sourceMatches: List<RetrievedSourceChunk>,
    val sourceLinkedMemories: List<MemoryEntity>,
    val relationships: List<MemoryRelationshipEntity>,
    val relatedMemories: List<MemoryEntity>
) {
    val isEmpty: Boolean
        get() = memoryMatches.isEmpty() &&
            sourceMatches.isEmpty() &&
            sourceLinkedMemories.isEmpty() &&
            relatedMemories.isEmpty()

    companion object {
        fun empty(query: String) = RetrievalResult(
            query = query,
            memoryMatches = emptyList(),
            sourceMatches = emptyList(),
            sourceLinkedMemories = emptyList(),
            relationships = emptyList(),
            relatedMemories = emptyList()
        )
    }
}

/**
 * Local lexical retrieval across memories and imported source chunks.
 *
 * The result is enriched with explicit evidence links and one-hop knowledge-graph
 * neighbors. It does not generate natural-language answers or infer new relations.
 */
class RetrievalRepository(
    private val dao: RetrievalDao
) {
    suspend fun search(query: String, limitPerKind: Int = DEFAULT_LIMIT): RetrievalResult {
        val cleanQuery = query.trim()
        val expression = ftsExpression(cleanQuery)
        if (expression.isBlank()) return RetrievalResult.empty(cleanQuery)

        val limit = limitPerKind.coerceIn(1, MAX_LIMIT)
        val memoryQuery = SimpleSQLiteQuery(
            MEMORY_SEARCH_SQL,
            arrayOf<Any>(expression, limit)
        )
        val sourceQuery = SimpleSQLiteQuery(
            SOURCE_SEARCH_SQL,
            arrayOf<Any>(expression, limit)
        )

        val memoryMatches = dao.searchMemories(memoryQuery)
        val sourceRows = dao.searchSourceChunks(sourceQuery)
        val sourceMatches = sourceRows.map { row ->
            RetrievedSourceChunk(
                chunk = row.chunk,
                sourceName = row.sourceName,
                sourceMimeType = row.sourceMimeType
            )
        }

        val sourceIds = sourceMatches.map { it.chunk.sourceId }.distinct()
        val directIds = memoryMatches.map { it.id }.toSet()
        val sourceLinkedMemories = if (sourceIds.isEmpty()) {
            emptyList()
        } else {
            dao.findMemoriesForSources(sourceIds)
                .filterNot { it.id in directIds }
        }

        val seedIds = (directIds + sourceLinkedMemories.map { it.id }).toList()
        if (seedIds.isEmpty()) {
            return RetrievalResult(
                query = cleanQuery,
                memoryMatches = memoryMatches,
                sourceMatches = sourceMatches,
                sourceLinkedMemories = sourceLinkedMemories,
                relationships = emptyList(),
                relatedMemories = emptyList()
            )
        }

        val relationships = dao.findRelationships(seedIds)
        val relatedIds = relationships
            .flatMap { listOf(it.fromMemoryId, it.toMemoryId) }
            .filterNot { it in seedIds }
            .distinct()
        val relatedMemories = if (relatedIds.isEmpty()) {
            emptyList()
        } else {
            dao.findMemories(relatedIds)
        }

        return RetrievalResult(
            query = cleanQuery,
            memoryMatches = memoryMatches,
            sourceMatches = sourceMatches,
            sourceLinkedMemories = sourceLinkedMemories,
            relationships = relationships,
            relatedMemories = relatedMemories
        )
    }

    private fun ftsExpression(value: String): String {
        val normalized = Normalizer.normalize(value, Normalizer.Form.NFKC)
            .lowercase(Locale.ROOT)
        val tokens = normalized
            .split(Regex("\\s+"))
            .map { token -> token.replace(Regex("[^\\p{L}\\p{N}_]"), "") }
            .filter { it.isNotBlank() }
            .distinct()

        return tokens.joinToString(" AND ") { token ->
            "\"" + token.replace("\"", "\"\"") + "\"*"
        }
    }

    private companion object {
        const val DEFAULT_LIMIT = 6
        const val MAX_LIMIT = 20

        const val MEMORY_SEARCH_SQL =
            "SELECT * FROM memories " +
                "WHERE deletedAt IS NULL AND sensitive = 0 AND id IN (" +
                "SELECT rowid FROM memories_fts WHERE memories_fts MATCH ?) " +
                "ORDER BY updatedAt DESC LIMIT ?"

        const val SOURCE_SEARCH_SQL =
            "SELECT source_chunks.*, sources.displayName AS sourceName, " +
                "sources.mimeType AS sourceMimeType " +
                "FROM source_chunks INNER JOIN sources ON sources.id = source_chunks.sourceId " +
                "WHERE sources.ingestionStatus = 'ready' AND sources.sensitive = 0 AND source_chunks.rowid IN (" +
                "SELECT rowid FROM source_chunks_fts WHERE source_chunks_fts MATCH ?) " +
                "ORDER BY source_chunks.createdAt DESC, source_chunks.sourceId, source_chunks.chunkIndex " +
                "LIMIT ?"
    }
}
