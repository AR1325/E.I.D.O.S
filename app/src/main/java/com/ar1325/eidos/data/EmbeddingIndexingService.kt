package com.ar1325.eidos.data

import com.ar1325.eidos.data.local.MemoryDao
import com.ar1325.eidos.data.local.SourceChunkDao

/** Coordinates local model inference with source freshness and embedding persistence checks. */
class EmbeddingIndexingService(
    private val provider: LocalEmbeddingProvider,
    private val memoryDao: MemoryDao,
    private val sourceChunkDao: SourceChunkDao,
    private val store: EmbeddingStore
) {
    private val model = provider.descriptor

    suspend fun indexMemory(memoryId: Long): Boolean {
        val memory = memoryDao.findById(memoryId)
            ?: throw IllegalArgumentException("El recuerdo ya no existe.")
        if (memory.sensitive) return false

        val sourceSnapshot = EmbeddingText.memory(memory)
        val vector = embedSingle(model.passagePrefix + sourceSnapshot)
        store.indexMemory(
            memoryId = memory.id,
            modelId = model.modelId,
            modelRevision = model.modelRevision,
            sourceTextSnapshot = sourceSnapshot,
            vector = vector
        )
        return true
    }

    suspend fun indexSourceChunk(chunkId: String): Boolean {
        val chunk = sourceChunkDao.findById(chunkId)
            ?: throw IllegalArgumentException("El fragmento de origen ya no existe.")

        val sourceSnapshot = EmbeddingText.sourceChunk(chunk)
        val vector = embedSingle(model.passagePrefix + sourceSnapshot)
        store.indexSourceChunk(
            chunkId = chunk.id,
            modelId = model.modelId,
            modelRevision = model.modelRevision,
            sourceTextSnapshot = sourceSnapshot,
            vector = vector
        )
        return true
    }

    suspend fun embedQuery(query: String): FloatArray {
        val normalizedQuery = EmbeddingText.query(query)
        require(normalizedQuery.isNotBlank()) { "La consulta está vacía." }
        return embedSingle(model.queryPrefix + normalizedQuery)
    }

    suspend fun unload() = provider.unload()

    private suspend fun embedSingle(input: String): FloatArray {
        val output = provider.embed(listOf(input))
        check(output.size == 1) { "El proveedor devolvió una cantidad incorrecta de vectores." }
        val vector = output.single()
        check(vector.size == model.dimension) {
            "La dimensión devuelta no coincide con la versión del modelo."
        }
        EmbeddingVectorCodec.encode(vector)
        check(vector.any { it != 0f }) { "El proveedor devolvió un vector nulo." }
        return vector
    }
}
