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
    val l2Normalized: Boolean = true,
    val outputName: String = "last_hidden_state",
    val padTokenId: Long = 0L
) {
    init {
        require(modelId.isNotBlank()) { "El identificador del modelo está vacío." }
        require(modelRevision.isNotBlank()) { "La revisión del modelo está vacía." }
        require(dimension > 0) { "La dimensión del modelo debe ser positiva." }
        require(maxSequenceTokens > 0) { "El límite de tokens debe ser positivo." }
    }
}

data class TokenizedSequence(
    val inputIds: LongArray,
    val attentionMask: LongArray,
    val tokenTypeIds: LongArray? = null
)

/** Tokenizer must add the model's required special tokens and truncate to the requested limit. */
interface LocalEmbeddingTokenizer {
    /** Actual padding token ID from the loaded tokenizer, when it declares one. */
    val padTokenId: Long? get() = null

    fun encode(text: String, maxSequenceTokens: Int): TokenizedSequence
}

/** Contract for on-device embeddings. Implementations must not perform network access. */
interface LocalEmbeddingProvider {
    val descriptor: EmbeddingModelDescriptor
    suspend fun embed(inputs: List<String>): List<FloatArray>
    suspend fun unload() = Unit
}
