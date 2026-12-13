package com.ar1325.eidos.data

import com.ar1325.eidos.data.local.MemoryDao
import com.ar1325.eidos.data.local.SourceChunkDao
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

data class EmbeddingIndexProgress(
    val memoriesProcessed: Int,
    val memoriesTotal: Int,
    val memoriesIndexed: Int,
    val sourceChunksProcessed: Int,
    val sourceChunksTotal: Int,
    val sourceChunksIndexed: Int
) {
    val totalProcessed: Int get() = memoriesProcessed + sourceChunksProcessed
    val totalItems: Int get() = memoriesTotal + sourceChunksTotal
    val totalIndexed: Int get() = memoriesIndexed + sourceChunksIndexed
    val isComplete: Boolean get() = totalProcessed >= totalItems

}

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
        val chunk = sourceChunkDao.findEligibleByIds(listOf(chunkId)).singleOrNull()
            ?: throw IllegalArgumentException("El fragmento no existe, su fuente no está lista o está clasificada como sensible.")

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

    /**
     * Indexes current non-sensitive memories and ready document chunks in small, cancellable batches.
     * A source edit or deletion that happens during inference is detected by EmbeddingStore and skipped.
     */
    suspend fun indexAll(
        batchSize: Int = DEFAULT_INDEX_BATCH_SIZE,
        onProgress: suspend (EmbeddingIndexProgress) -> Unit = {}
    ): EmbeddingIndexProgress {
        require(batchSize in 1..MAX_INDEX_BATCH_SIZE) {
            "El tamaño de lote debe estar entre 1 y $MAX_INDEX_BATCH_SIZE."
        }
        val memoriesTotal = memoryDao.countForEmbedding()
        val chunksTotal = sourceChunkDao.countReadyForEmbedding()
        var memoriesProcessed = 0
        var memoriesIndexed = 0
        var chunksProcessed = 0
        var chunksIndexed = 0

        suspend fun publishProgress() = onProgress(
            EmbeddingIndexProgress(
                memoriesProcessed = memoriesProcessed,
                memoriesTotal = memoriesTotal,
                memoriesIndexed = memoriesIndexed,
                sourceChunksProcessed = chunksProcessed,
                sourceChunksTotal = chunksTotal,
                sourceChunksIndexed = chunksIndexed
            )
        )

        publishProgress()
        var afterMemoryId = 0L
        while (true) {
            currentCoroutineContext().ensureActive()
            val batch = memoryDao.pageForEmbedding(batchSize, afterMemoryId)
            if (batch.isEmpty()) break
            val pending = store.memoriesNeedingEmbedding(batch, model.modelId, model.modelRevision, model.dimension)
            if (pending.isNotEmpty()) {
                val snapshots = pending.map { memory -> memory to EmbeddingText.memory(memory) }
                val vectors = provider.embed(snapshots.map { (_, text) -> model.passagePrefix + text })
                currentCoroutineContext().ensureActive()
                validateBatch(vectors, snapshots.size)
                val drafts = snapshots.mapIndexed { index, (memory, text) ->
                    MemoryEmbeddingDraft(memory.id, text, vectors[index])
                }
                memoriesIndexed += store.indexMemoryBatch(model.modelId, model.modelRevision, drafts)
            }
            memoriesIndexed += batch.size - pending.size
            memoriesProcessed += batch.size
            afterMemoryId = batch.last().id
            publishProgress()
        }

        var afterChunkId = ""
        while (true) {
            currentCoroutineContext().ensureActive()
            val batch = sourceChunkDao.pageReadyForEmbedding(batchSize, afterChunkId)
            if (batch.isEmpty()) break
            val pending = store.sourceChunksNeedingEmbedding(batch, model.modelId, model.modelRevision, model.dimension)
            if (pending.isNotEmpty()) {
                val snapshots = pending.map { chunk -> chunk to EmbeddingText.sourceChunk(chunk) }
                val vectors = provider.embed(snapshots.map { (_, text) -> model.passagePrefix + text })
                currentCoroutineContext().ensureActive()
                validateBatch(vectors, snapshots.size)
                val drafts = snapshots.mapIndexed { index, (chunk, text) ->
                    SourceChunkEmbeddingDraft(chunk.id, text, vectors[index])
                }
                chunksIndexed += store.indexSourceChunkBatch(model.modelId, model.modelRevision, drafts)
            }
            chunksIndexed += batch.size - pending.size
            chunksProcessed += batch.size
            afterChunkId = batch.last().id
            publishProgress()
        }

        currentCoroutineContext().ensureActive()
        return EmbeddingIndexProgress(
            memoriesProcessed, memoriesTotal, memoriesIndexed,
            chunksProcessed, chunksTotal, chunksIndexed
        )
    }

    private fun validateBatch(vectors: List<FloatArray>, expectedCount: Int) {
        check(vectors.size == expectedCount) {
            "El proveedor devolvió ${vectors.size} vectores para $expectedCount entradas."
        }
        vectors.forEach { vector ->
            check(vector.size == model.dimension) {
                "La dimensión devuelta no coincide con la versión del modelo."
            }
            EmbeddingVectorCodec.encode(vector)
            check(vector.any { it != 0f }) { "El proveedor devolvió un vector nulo." }
        }
    }
    suspend fun embedQuery(query: String): FloatArray {
        val normalizedQuery = EmbeddingText.query(query)
        require(normalizedQuery.isNotBlank()) { "La consulta está vacía." }
        return embedSingle(model.queryPrefix + normalizedQuery)
    }

    suspend fun unload() = provider.unload()

    private companion object {
        const val DEFAULT_INDEX_BATCH_SIZE = 16
        const val MAX_INDEX_BATCH_SIZE = 64
    }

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
