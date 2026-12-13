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

interface SemanticEmbeddingCandidates {
    suspend fun currentMemoryEmbeddings(modelId: String, modelRevision: String): List<CurrentMemoryEmbedding>
    suspend fun currentSourceChunkEmbeddings(modelId: String, modelRevision: String): List<CurrentSourceChunkEmbedding>
}

/** Stores only vectors that still match their canonical source text. */
class EmbeddingStore(
    private val memoryDao: MemoryDao,
    private val sourceChunkDao: SourceChunkDao,
    private val memoryEmbeddingDao: MemoryEmbeddingDao,
    private val sourceChunkEmbeddingDao: SourceChunkEmbeddingDao
) : SemanticEmbeddingCandidates {
    suspend fun indexMemory(
        memoryId: Long,
        modelId: String,
        modelRevision: String,
        sourceTextSnapshot: String,
        vector: FloatArray,
        embeddedAt: Long = System.currentTimeMillis()
    ) {
        validateModelIdentity(modelId, modelRevision)
        validateVector(vector)
        val memory = memoryDao.findById(memoryId)
            ?: throw IllegalArgumentException("El recuerdo ya no existe.")
        require(!memory.sensitive) { "Los recuerdos sensibles no se indexan semánticamente." }
        val currentText = memoryText(memory)
        require(EmbeddingText.canonical(sourceTextSnapshot) == currentText) {
            "El recuerdo cambió mientras se generaba el vector. Vuelve a indexarlo."
        }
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
    }

    suspend fun indexSourceChunk(
        chunkId: String,
        modelId: String,
        modelRevision: String,
        sourceTextSnapshot: String,
        vector: FloatArray,
        embeddedAt: Long = System.currentTimeMillis()
    ) {
        validateModelIdentity(modelId, modelRevision)
        validateVector(vector)
        val chunk = sourceChunkDao.findById(chunkId)
            ?: throw IllegalArgumentException("El fragmento de origen ya no existe.")
        val currentText = chunkText(chunk)
        require(EmbeddingText.canonical(sourceTextSnapshot) == currentText) {
            "El fragmento cambió mientras se generaba el vector. Vuelve a indexarlo."
        }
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
    }

    override suspend fun currentMemoryEmbeddings(
        modelId: String,
        modelRevision: String
    ): List<CurrentMemoryEmbedding> {
        validateModelIdentity(modelId, modelRevision)
        val storedEmbeddings = memoryEmbeddingDao.findAllForModel(modelId, modelRevision)
        if (storedEmbeddings.isEmpty()) return emptyList()
        val memories = storedEmbeddings.map { it.memoryId }.distinct()
            .chunked(SQLITE_SAFE_BIND_LIMIT)
            .flatMap { ids -> memoryDao.findByIds(ids) }
            .associateBy { it.id }

        return storedEmbeddings.mapNotNull { stored ->
            val memory = memories[stored.memoryId] ?: return@mapNotNull null
            if (memory.sensitive) return@mapNotNull null
            if (EmbeddingVectorCodec.sha256(memoryText(memory)) != stored.contentHash) return@mapNotNull null
            val vector = decodeOrSkip(stored.vectorData, stored.dimension) ?: return@mapNotNull null
            CurrentMemoryEmbedding(memory, vector)
        }
    }

    override suspend fun currentSourceChunkEmbeddings(
        modelId: String,
        modelRevision: String
    ): List<CurrentSourceChunkEmbedding> {
        validateModelIdentity(modelId, modelRevision)
        val storedEmbeddings = sourceChunkEmbeddingDao.findAllForModel(modelId, modelRevision)
        if (storedEmbeddings.isEmpty()) return emptyList()
        val chunks = storedEmbeddings.map { it.chunkId }.distinct()
            .chunked(SQLITE_SAFE_BIND_LIMIT)
            .flatMap { ids -> sourceChunkDao.findByIds(ids) }
            .associateBy { it.id }

        return storedEmbeddings.mapNotNull { stored ->
            val chunk = chunks[stored.chunkId] ?: return@mapNotNull null
            if (EmbeddingVectorCodec.sha256(chunkText(chunk)) != stored.contentHash) return@mapNotNull null
            val vector = decodeOrSkip(stored.vectorData, stored.dimension) ?: return@mapNotNull null
            CurrentSourceChunkEmbedding(chunk, vector)
        }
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
    }
}
