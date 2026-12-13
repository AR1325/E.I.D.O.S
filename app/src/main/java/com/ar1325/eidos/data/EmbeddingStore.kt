package com.ar1325.eidos.data

import com.ar1325.eidos.data.local.MemoryDao
import com.ar1325.eidos.data.local.MemoryEmbeddingDao
import com.ar1325.eidos.data.local.MemoryEmbeddingEntity
import com.ar1325.eidos.data.local.MemoryEntity
import com.ar1325.eidos.data.local.SourceChunkDao
import com.ar1325.eidos.data.local.SourceChunkEmbeddingDao
import com.ar1325.eidos.data.local.SourceChunkEmbeddingEntity
import com.ar1325.eidos.data.local.SourceChunkEntity

data class CurrentMemoryEmbedding(val memory: MemoryEntity, val vector: FloatArray)
data class CurrentSourceChunkEmbedding(val chunk: SourceChunkEntity, val vector: FloatArray)

data class MemoryEmbeddingCandidatePage(
    val items: List<CurrentMemoryEmbedding>,
    val nextAfterId: Long?,
    val hasMore: Boolean
)

data class SourceChunkEmbeddingCandidatePage(
    val items: List<CurrentSourceChunkEmbedding>,
    val nextAfterId: String?,
    val hasMore: Boolean
)

data class MemoryEmbeddingDraft(
    val memoryId: Long,
    val sourceTextSnapshot: String,
    val vector: FloatArray,
    val embeddedAt: Long = System.currentTimeMillis()
)

data class SourceChunkEmbeddingDraft(
    val chunkId: String,
    val sourceTextSnapshot: String,
    val vector: FloatArray,
    val embeddedAt: Long = System.currentTimeMillis()
)
interface SemanticEmbeddingCandidates {
    suspend fun currentMemoryEmbeddings(modelId: String, modelRevision: String): List<CurrentMemoryEmbedding>
    suspend fun currentSourceChunkEmbeddings(modelId: String, modelRevision: String): List<CurrentSourceChunkEmbedding>

    suspend fun currentMemoryEmbeddingsPage(
        modelId: String,
        modelRevision: String,
        afterMemoryId: Long,
        limit: Int
    ): MemoryEmbeddingCandidatePage

    suspend fun currentSourceChunkEmbeddingsPage(
        modelId: String,
        modelRevision: String,
        afterChunkId: String,
        limit: Int
    ): SourceChunkEmbeddingCandidatePage
}

/** Stores only vectors that still match their canonical source text. */
class EmbeddingStore(
    private val memoryDao: MemoryDao,
    private val sourceChunkDao: SourceChunkDao,
    private val memoryEmbeddingDao: MemoryEmbeddingDao,
    private val sourceChunkEmbeddingDao: SourceChunkEmbeddingDao,
    private val transactionRunner: TransactionRunner = object : TransactionRunner {
        override suspend fun <T> withTransaction(block: suspend () -> T): T = block()
    }
) : SemanticEmbeddingCandidates {
    /** Returns only memories without a valid vector for this exact model revision and content. */
    suspend fun memoriesNeedingEmbedding(
        memories: List<MemoryEntity>,
        modelId: String,
        modelRevision: String,
        dimension: Int
    ): List<MemoryEntity> {
        if (memories.isEmpty()) return emptyList()
        validateModelIdentity(modelId, modelRevision)
        require(dimension > 0)
        val stored = memories.map { it.id }.distinct()
            .chunked(SQLITE_SAFE_BIND_LIMIT)
            .flatMap { ids -> memoryEmbeddingDao.findForMemories(modelId, modelRevision, ids) }
            .associateBy { it.memoryId }
        return memories.filter { memory ->
            if (memory.sensitive || memory.deletedAt != null) return@filter false
            val vector = stored[memory.id] ?: return@filter true
            vector.dimension != dimension ||
                vector.contentHash != EmbeddingVectorCodec.sha256(memoryText(memory)) ||
                decodeOrSkip(vector.vectorData, vector.dimension) == null
        }
    }

    /** Returns only ready, non-sensitive chunks without a valid current embedding. */
    suspend fun sourceChunksNeedingEmbedding(
        chunks: List<SourceChunkEntity>,
        modelId: String,
        modelRevision: String,
        dimension: Int
    ): List<SourceChunkEntity> {
        if (chunks.isEmpty()) return emptyList()
        validateModelIdentity(modelId, modelRevision)
        require(dimension > 0)
        val stored = chunks.map { it.id }.distinct()
            .chunked(SQLITE_SAFE_BIND_LIMIT)
            .flatMap { ids -> sourceChunkEmbeddingDao.findForChunks(modelId, modelRevision, ids) }
            .associateBy { it.chunkId }
        return chunks.filter { chunk ->
            val current = stored[chunk.id] ?: return@filter true
            current.dimension != dimension ||
                current.contentHash != EmbeddingVectorCodec.sha256(chunkText(chunk)) ||
                decodeOrSkip(current.vectorData, current.dimension) == null
        }
    }

    suspend fun indexMemory(
        memoryId: Long,
        modelId: String,
        modelRevision: String,
        sourceTextSnapshot: String,
        vector: FloatArray,
        embeddedAt: Long = System.currentTimeMillis()
    ) {
        val failure = transactionRunner.withTransaction {
            validateModelIdentity(modelId, modelRevision)
            validateVector(vector)
            val memory = memoryDao.findById(memoryId)
            if (memory == null) {
                "El recuerdo ya no existe."
            } else if (memory.sensitive) {
                memoryEmbeddingDao.deleteForMemory(memory.id)
                "Los recuerdos sensibles no se indexan semánticamente."
            } else {
                val currentText = memoryText(memory)
                if (EmbeddingText.canonical(sourceTextSnapshot) != currentText) {
                    memoryEmbeddingDao.deleteForMemory(memory.id)
                    "El recuerdo cambió mientras se generaba el vector. Vuelve a indexarlo."
                } else {
                    memoryEmbeddingDao.upsert(
                        MemoryEmbeddingEntity(
                            memoryId = memory.id,
                            modelId = modelId,
                            modelRevision = modelRevision,
                            dimension = vector.size,
                            vectorData = EmbeddingVectorCodec.encode(vector),
                            contentHash = EmbeddingVectorCodec.sha256(currentText),
                            embeddedAt = embeddedAt
                        )
                    )
                    null
                }
            }
        }
        failure?.let { throw IllegalArgumentException(it) }
    }

    suspend fun indexSourceChunk(
        chunkId: String,
        modelId: String,
        modelRevision: String,
        sourceTextSnapshot: String,
        vector: FloatArray,
        embeddedAt: Long = System.currentTimeMillis()
    ) {
        val failure = transactionRunner.withTransaction {
            validateModelIdentity(modelId, modelRevision)
            validateVector(vector)
            val chunk = sourceChunkDao.findEligibleByIds(listOf(chunkId)).singleOrNull()
            if (chunk == null) {
                "El fragmento de origen ya no existe."
            } else {
                val currentText = chunkText(chunk)
                if (EmbeddingText.canonical(sourceTextSnapshot) != currentText) {
                    sourceChunkEmbeddingDao.deleteForChunk(chunk.id)
                    "El fragmento cambió mientras se generaba el vector. Vuelve a indexarlo."
                } else {
                    sourceChunkEmbeddingDao.upsert(
                        SourceChunkEmbeddingEntity(
                            chunkId = chunk.id,
                            modelId = modelId,
                            modelRevision = modelRevision,
                            dimension = vector.size,
                            vectorData = EmbeddingVectorCodec.encode(vector),
                            contentHash = EmbeddingVectorCodec.sha256(currentText),
                            embeddedAt = embeddedAt
                        )
                    )
                    null
                }
            }
        }
        failure?.let { throw IllegalArgumentException(it) }
    }

    /** Persists only entries whose text snapshot is still current after batch inference. */
    suspend fun indexMemoryBatch(
        modelId: String,
        modelRevision: String,
        drafts: List<MemoryEmbeddingDraft>
    ): Int = transactionRunner.withTransaction {
        validateModelIdentity(modelId, modelRevision)
        if (drafts.isEmpty()) return@withTransaction 0
        drafts.forEach { validateVector(it.vector) }
        val currentMemories = drafts.map { it.memoryId }.distinct()
            .chunked(SQLITE_SAFE_BIND_LIMIT)
            .flatMap { ids -> memoryDao.findByIds(ids) }
            .associateBy { it.id }
        val accepted = drafts.mapNotNull { draft ->
            val memory = currentMemories[draft.memoryId] ?: return@mapNotNull null
            if (memory.sensitive) {
                memoryEmbeddingDao.deleteForMemory(memory.id)
                return@mapNotNull null
            }
            val currentText = memoryText(memory)
            if (EmbeddingText.canonical(draft.sourceTextSnapshot) != currentText) {
                memoryEmbeddingDao.deleteForMemory(memory.id)
                return@mapNotNull null
            }
            MemoryEmbeddingEntity(
                memoryId = memory.id,
                modelId = modelId,
                modelRevision = modelRevision,
                dimension = draft.vector.size,
                vectorData = EmbeddingVectorCodec.encode(draft.vector),
                contentHash = EmbeddingVectorCodec.sha256(currentText),
                embeddedAt = draft.embeddedAt
            )
        }.distinctBy { it.memoryId }
        if (accepted.isNotEmpty()) memoryEmbeddingDao.upsertAll(accepted)
        accepted.size
    }

    suspend fun indexSourceChunkBatch(
        modelId: String,
        modelRevision: String,
        drafts: List<SourceChunkEmbeddingDraft>
    ): Int = transactionRunner.withTransaction {
        validateModelIdentity(modelId, modelRevision)
        if (drafts.isEmpty()) return@withTransaction 0
        drafts.forEach { validateVector(it.vector) }
        val currentChunks = drafts.map { it.chunkId }.distinct()
            .chunked(SQLITE_SAFE_BIND_LIMIT)
            .flatMap { ids -> sourceChunkDao.findEligibleByIds(ids) }
            .associateBy { it.id }
        val accepted = drafts.mapNotNull { draft ->
            val chunk = currentChunks[draft.chunkId] ?: return@mapNotNull null
            val currentText = chunkText(chunk)
            if (EmbeddingText.canonical(draft.sourceTextSnapshot) != currentText) {
                sourceChunkEmbeddingDao.deleteForChunk(chunk.id)
                return@mapNotNull null
            }
            SourceChunkEmbeddingEntity(
                chunkId = chunk.id,
                modelId = modelId,
                modelRevision = modelRevision,
                dimension = draft.vector.size,
                vectorData = EmbeddingVectorCodec.encode(draft.vector),
                contentHash = EmbeddingVectorCodec.sha256(currentText),
                embeddedAt = draft.embeddedAt
            )
        }.distinctBy { it.chunkId }
        if (accepted.isNotEmpty()) sourceChunkEmbeddingDao.upsertAll(accepted)
        accepted.size
    }

    override suspend fun currentMemoryEmbeddings(
        modelId: String,
        modelRevision: String
    ): List<CurrentMemoryEmbedding> = transactionRunner.withTransaction {
        validateModelIdentity(modelId, modelRevision)
        val storedEmbeddings = memoryEmbeddingDao.findAllForModel(modelId, modelRevision)
        if (storedEmbeddings.isEmpty()) return@withTransaction emptyList()
        val memories = storedEmbeddings.map { it.memoryId }.distinct()
            .chunked(SQLITE_SAFE_BIND_LIMIT)
            .flatMap { ids -> memoryDao.findByIds(ids) }
            .associateBy { it.id }

        storedEmbeddings.mapNotNull { stored ->
            val memory = memories[stored.memoryId] ?: return@mapNotNull null
            if (memory.sensitive) {
                memoryEmbeddingDao.deleteForMemory(memory.id)
                return@mapNotNull null
            }
            if (EmbeddingVectorCodec.sha256(memoryText(memory)) != stored.contentHash) {
                memoryEmbeddingDao.deleteForMemory(memory.id)
                return@mapNotNull null
            }
            val vector = decodeOrSkip(stored.vectorData, stored.dimension) ?: return@mapNotNull null
            CurrentMemoryEmbedding(memory, vector)
        }
    }

    override suspend fun currentSourceChunkEmbeddings(
        modelId: String,
        modelRevision: String
    ): List<CurrentSourceChunkEmbedding> = transactionRunner.withTransaction {
        validateModelIdentity(modelId, modelRevision)
        val storedEmbeddings = sourceChunkEmbeddingDao.findAllForModel(modelId, modelRevision)
        if (storedEmbeddings.isEmpty()) return@withTransaction emptyList()
        val chunks = storedEmbeddings.map { it.chunkId }.distinct()
            .chunked(SQLITE_SAFE_BIND_LIMIT)
            .flatMap { ids -> sourceChunkDao.findEligibleByIds(ids) }
            .associateBy { it.id }

        storedEmbeddings.mapNotNull { stored ->
            val chunk = chunks[stored.chunkId] ?: return@mapNotNull null
            if (EmbeddingVectorCodec.sha256(chunkText(chunk)) != stored.contentHash) {
                sourceChunkEmbeddingDao.deleteForChunk(chunk.id)
                return@mapNotNull null
            }
            val vector = decodeOrSkip(stored.vectorData, stored.dimension) ?: return@mapNotNull null
            CurrentSourceChunkEmbedding(chunk, vector)
        }
    }

    override suspend fun currentMemoryEmbeddingsPage(
        modelId: String,
        modelRevision: String,
        afterMemoryId: Long,
        limit: Int
    ): MemoryEmbeddingCandidatePage = transactionRunner.withTransaction {
        validateModelIdentity(modelId, modelRevision)
        require(limit in 1..MAX_CANDIDATE_PAGE_SIZE) {
            "El tamaño de página semántica debe estar entre 1 y $MAX_CANDIDATE_PAGE_SIZE."
        }
        val fetched = memoryEmbeddingDao.findPageForModel(
            modelId, modelRevision, afterMemoryId, limit + 1
        )
        if (fetched.isEmpty()) return@withTransaction MemoryEmbeddingCandidatePage(emptyList(), null, false)
        val stored = fetched.take(limit)
        val memories = stored.map { it.memoryId }.distinct()
            .chunked(SQLITE_SAFE_BIND_LIMIT)
            .flatMap { ids -> memoryDao.findByIds(ids) }
            .associateBy { it.id }

        val items = stored.mapNotNull { embedding ->
            val memory = memories[embedding.memoryId] ?: run {
                memoryEmbeddingDao.deleteForMemory(embedding.memoryId)
                return@mapNotNull null
            }
            if (memory.sensitive) {
                memoryEmbeddingDao.deleteForMemory(memory.id)
                return@mapNotNull null
            }
            if (EmbeddingVectorCodec.sha256(memoryText(memory)) != embedding.contentHash) {
                memoryEmbeddingDao.deleteForMemory(memory.id)
                return@mapNotNull null
            }
            val vector = decodeOrSkip(embedding.vectorData, embedding.dimension)
                ?: return@mapNotNull null
            CurrentMemoryEmbedding(memory, vector)
        }
        MemoryEmbeddingCandidatePage(items, stored.lastOrNull()?.memoryId, fetched.size > limit)
    }

    override suspend fun currentSourceChunkEmbeddingsPage(
        modelId: String,
        modelRevision: String,
        afterChunkId: String,
        limit: Int
    ): SourceChunkEmbeddingCandidatePage = transactionRunner.withTransaction {
        validateModelIdentity(modelId, modelRevision)
        require(limit in 1..MAX_CANDIDATE_PAGE_SIZE) {
            "El tamaño de página semántica debe estar entre 1 y $MAX_CANDIDATE_PAGE_SIZE."
        }
        val fetched = sourceChunkEmbeddingDao.findPageForModel(
            modelId, modelRevision, afterChunkId, limit + 1
        )
        if (fetched.isEmpty()) return@withTransaction SourceChunkEmbeddingCandidatePage(emptyList(), null, false)
        val stored = fetched.take(limit)
        val chunks = stored.map { it.chunkId }.distinct()
            .chunked(SQLITE_SAFE_BIND_LIMIT)
            .flatMap { ids -> sourceChunkDao.findEligibleByIds(ids) }
            .associateBy { it.id }

        val items = stored.mapNotNull { embedding ->
            val chunk = chunks[embedding.chunkId] ?: return@mapNotNull null
            if (EmbeddingVectorCodec.sha256(chunkText(chunk)) != embedding.contentHash) {
                sourceChunkEmbeddingDao.deleteForChunk(chunk.id)
                return@mapNotNull null
            }
            val vector = decodeOrSkip(embedding.vectorData, embedding.dimension)
                ?: return@mapNotNull null
            CurrentSourceChunkEmbedding(chunk, vector)
        }
        SourceChunkEmbeddingCandidatePage(items, stored.lastOrNull()?.chunkId, fetched.size > limit)
    }

    private fun validateModelIdentity(modelId: String, modelRevision: String) {
        require(modelId.isNotBlank()) { "El identificador del modelo está vacío." }
        require(modelRevision.isNotBlank()) { "La revisión del modelo está vacía." }
    }

    private fun validateVector(vector: FloatArray) {
        EmbeddingVectorCodec.encode(vector)
        require(vector.any { it != 0f }) { "No se puede indexar un vector nulo." }
    }

    private fun decodeOrSkip(bytes: ByteArray, dimension: Int): FloatArray? =
        runCatching { EmbeddingVectorCodec.decode(bytes, dimension) }
            .getOrNull()
            ?.takeIf { vector -> vector.any { it != 0f } }

    private fun memoryText(memory: MemoryEntity): String = EmbeddingText.memory(memory)
    private fun chunkText(chunk: SourceChunkEntity): String = EmbeddingText.sourceChunk(chunk)

    private companion object {
        const val SQLITE_SAFE_BIND_LIMIT = 900
        const val MAX_CANDIDATE_PAGE_SIZE = 128
    }
}
