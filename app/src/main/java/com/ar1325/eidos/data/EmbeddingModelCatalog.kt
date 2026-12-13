package com.ar1325.eidos.data

import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

data class LocalModelAssetSpec(
    val relativePath: String,
    val sha256: String
) {
    init {
        require(relativePath.isNotBlank())
        require(sha256.matches(Regex("[0-9a-f]{64}")))
    }
}

data class LocalEmbeddingModelPackage(
    val descriptor: EmbeddingModelDescriptor,
    val sourceRepository: String,
    val sourceRevision: String,
    val model: LocalModelAssetSpec,
    val tokenizer: LocalModelAssetSpec
)

data class LocalModelAssetVerification(
    val missingFiles: List<String>,
    val checksumMismatches: List<String>
) {
    val isReady: Boolean get() = missingFiles.isEmpty() && checksumMismatches.isEmpty()
}

/** Pinned, separately installed CPU benchmark package for the first multilingual E5 candidate. */
object EmbeddingModelCatalog {
    const val MULTILINGUAL_E5_SMALL_REVISION = "761b726dd34fb83930e26aab4e9ac3899aa1fa78"
    const val MULTILINGUAL_E5_SMALL_MODEL_URL = "https://huggingface.co/Xenova/multilingual-e5-small/resolve/$MULTILINGUAL_E5_SMALL_REVISION/onnx/model_quantized.onnx?download=true"
    const val MULTILINGUAL_E5_SMALL_TOKENIZER_URL = "https://huggingface.co/Xenova/multilingual-e5-small/resolve/$MULTILINGUAL_E5_SMALL_REVISION/tokenizer.json?download=true"

    val multilingualE5Small = LocalEmbeddingModelPackage(
        descriptor = EmbeddingModelDescriptor(
            modelId = "intfloat/multilingual-e5-small",
            modelRevision = "xenova-onnx-int8-${MULTILINGUAL_E5_SMALL_REVISION}",
            dimension = 384,
            maxSequenceTokens = 512,
            queryPrefix = "query: ",
            passagePrefix = "passage: ",
            pooling = EmbeddingPoolingStrategy.MEAN,
            l2Normalized = true,
            outputName = "last_hidden_state",
            // Fallback only; the tokenizer adapter supplies its actual <pad> token ID.
            padTokenId = 0L
        ),
        sourceRepository = "Xenova/multilingual-e5-small",
        sourceRevision = MULTILINGUAL_E5_SMALL_REVISION,
        model = LocalModelAssetSpec(
            relativePath = "onnx/model_quantized.onnx",
            sha256 = "f80102d3f2a1229f387d3c81909990d8945513e347b0eab049f7de3c6f98c193"
        ),
        tokenizer = LocalModelAssetSpec(
            relativePath = "tokenizer.json",
            sha256 = "0b44a9d7b51c3c62626640cda0e2c2f70fdacdc25bbbd68038369d14ebdf4c39"
        )
    )
}

object LocalModelAssetVerifier {
    fun verify(rootDirectory: File, modelPackage: LocalEmbeddingModelPackage): LocalModelAssetVerification {
        val root = rootDirectory.canonicalFile
        val missing = mutableListOf<String>()
        val mismatched = mutableListOf<String>()

        listOf(modelPackage.model, modelPackage.tokenizer).forEach { asset ->
            val file = File(root, asset.relativePath).canonicalFile
            require(file.toPath().startsWith(root.toPath())) {
                "La ruta del recurso sale del directorio local del modelo."
            }
            when {
                !file.isFile || !file.canRead() || file.length() == 0L -> missing += asset.relativePath
                sha256(file) != asset.sha256 -> mismatched += asset.relativePath
            }
        }
        return LocalModelAssetVerification(missing, mismatched)
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).buffered().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { byte ->
            "%02x".format(byte.toInt() and 0xff)
        }
    }
}

/** Builds the E5 provider only after both local assets pass SHA-256 verification. */
object LocalEmbeddingRuntimeFactory {
    fun createMultilingualE5Small(
        modelDirectory: File,
        intraOpThreads: Int = 2,
        maxBatchSize: Int = 4
    ): AndroidOnnxEmbeddingProvider {
        val spec = EmbeddingModelCatalog.multilingualE5Small
        val verification = LocalModelAssetVerifier.verify(modelDirectory, spec)
        check(verification.isReady) {
            buildString {
                append("El paquete local de embeddings no está listo.")
                if (verification.missingFiles.isNotEmpty()) {
                    append(" Archivos ausentes: ")
                    append(verification.missingFiles.joinToString())
                }
                if (verification.checksumMismatches.isNotEmpty()) {
                    append(" Archivos con hash incorrecto: ")
                    append(verification.checksumMismatches.joinToString())
                }
            }
        }

        val modelFile = File(modelDirectory, spec.model.relativePath)
        val tokenizerFile = File(modelDirectory, spec.tokenizer.relativePath)
        return AndroidOnnxEmbeddingProvider(
            modelFile = modelFile,
            descriptor = spec.descriptor,
            tokenizer = HuggingFaceJsonLocalTokenizer(tokenizerFile),
            intraOpThreads = intraOpThreads,
            maxBatchSize = maxBatchSize
        )
    }
}
