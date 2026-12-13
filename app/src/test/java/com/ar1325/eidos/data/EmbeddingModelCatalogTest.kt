package com.ar1325.eidos.data

import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmbeddingModelCatalogTest {
    @Test
    fun firstE5CandidateIsPinnedToKnownCpuExportArtifacts() {
        val model = EmbeddingModelCatalog.multilingualE5Small

        assertEquals("intfloat/multilingual-e5-small", model.descriptor.modelId)
        assertEquals(384, model.descriptor.dimension)
        assertEquals(512, model.descriptor.maxSequenceTokens)
        assertEquals("query: ", model.descriptor.queryPrefix)
        assertEquals("passage: ", model.descriptor.passagePrefix)
        assertEquals("onnx/model_quantized.onnx", model.model.relativePath)
        assertEquals("tokenizer.json", model.tokenizer.relativePath)
        assertEquals(64, model.model.sha256.length)
        assertEquals(64, model.tokenizer.sha256.length)
    }

    @Test
    fun officialDownloadUrlsUseTheSamePinnedModelRevision() {
        val revision = EmbeddingModelCatalog.MULTILINGUAL_E5_SMALL_REVISION
        assertTrue(EmbeddingModelCatalog.MULTILINGUAL_E5_SMALL_MODEL_URL.contains("/$revision/onnx/model_quantized.onnx"))
        assertTrue(EmbeddingModelCatalog.MULTILINGUAL_E5_SMALL_TOKENIZER_URL.contains("/$revision/tokenizer.json"))
        assertTrue(EmbeddingModelCatalog.MULTILINGUAL_E5_SMALL_MODEL_URL.endsWith("?download=true"))
        assertTrue(EmbeddingModelCatalog.MULTILINGUAL_E5_SMALL_TOKENIZER_URL.endsWith("?download=true"))
    }

    @Test
    fun verifierAcceptsExactFilesAndReportsChecksumMismatch() {
        val root = Files.createTempDirectory("eidos-model-verifier").toFile()
        try {
            val modelBytes = "abc"
            val tokenizerBytes = "abc"
            root.resolve("model.onnx").writeText(modelBytes)
            root.resolve("tokenizer.json").writeText(tokenizerBytes)
            val descriptor = EmbeddingModelDescriptor(
                modelId = "test", modelRevision = "r1", dimension = 2, maxSequenceTokens = 8
            )
            val packageSpec = LocalEmbeddingModelPackage(
                descriptor = descriptor,
                sourceRepository = "test/model",
                sourceRevision = "revision",
                model = LocalModelAssetSpec("model.onnx", "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"),
                tokenizer = LocalModelAssetSpec("tokenizer.json", "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad")
            )

            assertTrue(LocalModelAssetVerifier.verify(root, packageSpec).isReady)
            root.resolve("model.onnx").writeText("modified")
            val result = LocalModelAssetVerifier.verify(root, packageSpec)
            assertFalse(result.isReady)
            assertEquals(listOf("model.onnx"), result.checksumMismatches)
            assertTrue(result.missingFiles.isEmpty())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun verifierRejectsAssetsOutsideTheModelDirectory() {
        val root = Files.createTempDirectory("eidos-model-path").toFile()
        try {
            val descriptor = EmbeddingModelDescriptor(
                modelId = "test", modelRevision = "r1", dimension = 2, maxSequenceTokens = 8
            )
            val packageSpec = LocalEmbeddingModelPackage(
                descriptor = descriptor,
                sourceRepository = "test/model",
                sourceRevision = "revision",
                model = LocalModelAssetSpec("../outside.onnx", "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"),
                tokenizer = LocalModelAssetSpec("tokenizer.json", "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad")
            )
            LocalModelAssetVerifier.verify(root, packageSpec)
        } finally {
            root.deleteRecursively()
        }
    }
}
