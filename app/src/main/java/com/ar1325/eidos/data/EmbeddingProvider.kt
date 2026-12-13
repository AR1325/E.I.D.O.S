package com.ar1325.eidos.data

enum class EmbeddingPoolingStrategy { MEAN, CLS }

data class EmbeddingModelDescriptor(
    val modelId: String,
    val modelRevision: String,
    val dimension: Int,
    val maxSequenceTokens: Int,
    val queryPrefix: String = "",
    val passagePrefix: String = "",
    val pooling: EmbeddingPoolingStrategy = EmbeddingPoolingStrategy.MEAN,
    val l2Normalized: Boolean = true
) {
    init {
        require(modelId.isNotBlank()) { "El identificador del modelo está vacío." }
        require(modelRevision.isNotBlank()) { "La revisión del modelo está vacía." }
        require(dimension > 0) { "La dimensión del modelo debe ser positiva." }
        require(maxSequenceTokens > 0) { "El límite de tokens debe ser positivo." }
    }
}

/**
 * Contract for an on-device embedding engine. Implementations must load model/tokenizer assets
 * from app-private local storage, perform no network access, and return one finite float vector
 * of [descriptor.dimension] values per input. Pooling and normalization follow the descriptor.
 */
interface LocalEmbeddingProvider {
    val descriptor: EmbeddingModelDescriptor

    suspend fun embed(inputs: List<String>): List<FloatArray>

    /** Releases any loaded ONNX session and native memory while keeping model files untouched. */
    suspend fun unload() = Unit
}
