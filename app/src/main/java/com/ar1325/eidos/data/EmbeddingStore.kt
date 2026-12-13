package com.ar1325.eidos.data

import com.ar1325.eidos.data.local.MemoryDao
import com.ar1325.eidos.data.local.MemoryEmbeddingDao
import com.ar1325.eidos.data.local.MemoryEmbeddingEntity
import com.ar1325.eidos.data.local.MemoryEntity
import com.ar1325.eidos.data.local.SourceChunkDao
import com.ar1325.eidos.data.local.SourceChunkEmbeddingDao
import com.ar1325.eidos.data.local.SourceChunkEmbeddingEntity
import com.ar1325.eidos.data.local.SourceChunkEntity
import java.text.Normalizer

data class CurrentMemoryEmbedding(val memory: MemoryEntity, val vector: FloatArray)
data class CurrentSourceChunkEmbedding(val chunk: SourceChunkEntity, val vector: FloatArray)

/**
 * Stores model-produced vectors and only returns entries whose source text still matches
 * the stored content hash. Sensitive memories are deliberately excluded.
 */
class EmbeddingStore(
    private val memoryDao: MemoryDao,
    private val sourceChunkDao: SourceChunkDao,
    private val memoryEmbeddingDao: MemoryEmbeddingDao,
    private val sourceChunkEmbeddingDao: SourceChunkEmbeddingDao
) {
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
        require(canonicalText(sourceTextSnapshot) == currentText) {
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
        require(canonicalText(sourceTextSnapshot) == currentText) {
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

    suspend fun currentMemoryEmbeddings(modelId: String, modelRevision: String): List<CurrentMemoryEmbedding> {
        validateModelIdentity(modelId, modelRevision)
        return memoryEmbeddingDao.findAllForModel(modelId, modelRevision).mapNotNull { stored ->
            val memory = memoryDao.findById(stored.memoryId) ?: return@mapNotNull null
            if (memory.sensitive) return@mapNotNull null
            if (EmbeddingVectorCodec.sha256(memoryText(memory)) != stored.contentHash) return@mapNotNull null
            val vector = decodeOrSkip(stored.vectorData, stored.dimension) ?: return@mapNotNull null
            CurrentMemoryEmbedding(memory, vector)
        }
    }

    suspend fun currentSourceChunkEmbeddings(modelId: String, modelRevision: String): List<CurrentSourceChunkEmbedding> {
        validateModelIdentity(modelId, modelRevision)
        return sourceChunkEmbeddingDao.findAllForModel(modelId, modelRevision).mapNotNull { stored ->
            val chunk = sourceChunkDao.findById(stored.chunkId) ?: return@mapNotNull null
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

    private fun memoryText(memory: MemoryEntity): String =
        canonicalText(memory.title + "\n" + memory.content)

    private fun chunkText(chunk: SourceChunkEntity): String = canonicalText(chunk.content)

    private fun canonicalText(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFKC)
            .replace(Regex("\\s+"), " ")
            .trim()
}
