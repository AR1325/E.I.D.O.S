package com.ar1325.eidos.data

data class PaddedTokenBatch(
    val batchSize: Int,
    val sequenceLength: Int,
    val inputIds: LongArray,
    val attentionMask: LongArray,
    val tokenTypeIds: LongArray?
)

/** Pads tokenized inputs into row-major int64 tensors for transformer ONNX models. */
object OnnxBatchEncoder {
    fun encode(sequences: List<TokenizedSequence>, padTokenId: Long): PaddedTokenBatch {
        require(sequences.isNotEmpty()) { "El lote de tokenización está vacío." }

        val hasTokenTypes = sequences.first().tokenTypeIds != null
        sequences.forEach { sequence ->
            require(sequence.inputIds.isNotEmpty()) { "Una secuencia no contiene tokens." }
            require(sequence.inputIds.size == sequence.attentionMask.size) {
                "input_ids y attention_mask tienen longitudes distintas."
            }
            require((sequence.tokenTypeIds != null) == hasTokenTypes &&
                (sequence.tokenTypeIds == null || sequence.tokenTypeIds.size == sequence.inputIds.size)) {
                "token_type_ids debe estar presente en todas las secuencias o en ninguna."
            }
            require(sequence.attentionMask.all { it == 0L || it == 1L }) {
                "attention_mask solo admite ceros y unos."
            }
        }

        val batchSize = sequences.size
        val sequenceLength = sequences.maxOf { it.inputIds.size }
        val elementCount = Math.multiplyExact(batchSize, sequenceLength)
        val inputIds = LongArray(elementCount) { padTokenId }
        val attentionMask = LongArray(elementCount)
        val tokenTypeIds = if (hasTokenTypes) LongArray(elementCount) else null

        sequences.forEachIndexed { row, sequence ->
            val offset = row * sequenceLength
            sequence.inputIds.copyInto(inputIds, destinationOffset = offset)
            sequence.attentionMask.copyInto(attentionMask, destinationOffset = offset)
            if (tokenTypeIds != null) {
                sequence.tokenTypeIds!!.copyInto(tokenTypeIds, destinationOffset = offset)
            }
        }

        return PaddedTokenBatch(batchSize, sequenceLength, inputIds, attentionMask, tokenTypeIds)
    }
}
