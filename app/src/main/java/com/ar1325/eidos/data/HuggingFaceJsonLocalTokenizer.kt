package com.ar1325.eidos.data

import sk.ainet.frontend.text.Tokenizer
import sk.ainet.frontend.tokenizer.TextFrontEnds
import java.io.File

/**
 * Reads a local Hugging Face tokenizer.json through SKaiNET's text front end.
 * This adapter has no network client and never fetches tokenizer assets.
 */
class HuggingFaceJsonLocalTokenizer(
    private val tokenizerJsonFile: File,
    private val tokenizerConfigFile: File? = null
) : LocalEmbeddingTokenizer {
    private val tokenizer: Tokenizer by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        require(tokenizerJsonFile.isFile && tokenizerJsonFile.canRead()) {
            "No se encontró tokenizer.json local: ${tokenizerJsonFile.absolutePath}"
        }
        val tokenizerJson = tokenizerJsonFile.readText(Charsets.UTF_8)
        val tokenizerConfig = tokenizerConfigFile?.let { file ->
            require(file.isFile && file.canRead()) {
                "No se encontró la configuración del tokenizer: ${file.absolutePath}"
            }
            file.readText(Charsets.UTF_8)
        }
        TextFrontEnds.fromTokenizerJson(tokenizerJson, tokenizerConfig)
    }

    override val padTokenId: Long by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        tokenizer.specialTokens.pad?.toLong()
            ?: throw IllegalStateException("El tokenizer local no define un token de padding.")
    }

    override fun encode(text: String, maxSequenceTokens: Int): TokenizedSequence {
        require(text.isNotBlank()) { "El texto para tokenizar está vacío." }
        require(maxSequenceTokens > 0) { "El límite de tokens debe ser positivo." }

        val encoded = tokenizer.encode(text, true)
        require(encoded.isNotEmpty()) { "El tokenizer no devolvió tokens." }

        val ids = if (encoded.size <= maxSequenceTokens) {
            encoded
        } else {
            encoded.copyOf(maxSequenceTokens).also { truncated ->
                val policy = tokenizer.specialTokens
                val eos = policy.eos
                if (policy.addEos && eos != null && encoded.lastOrNull() == eos) {
                    truncated[truncated.lastIndex] = eos
                }
            }
        }

        return TokenizedSequence(
            inputIds = LongArray(ids.size) { ids[it].toLong() },
            attentionMask = LongArray(ids.size) { 1L },
            tokenTypeIds = null
        )
    }
}
