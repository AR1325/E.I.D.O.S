package com.ar1325.eidos.data

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.nio.LongBuffer

/**
 * ONNX Runtime Android provider configured for CPU only.
 * No execution provider is added, so ORT uses its default CPU execution provider.
 * The model file must already exist in app-private storage; it is never downloaded here.
 */
class AndroidOnnxEmbeddingProvider(
    private val modelFile: File,
    override val descriptor: EmbeddingModelDescriptor,
    private val tokenizer: LocalEmbeddingTokenizer,
    private val intraOpThreads: Int = 2,
    private val maxBatchSize: Int = 4
) : LocalEmbeddingProvider {
    private data class RuntimeState(
        val session: OrtSession,
        val options: OrtSession.SessionOptions,
        val outputName: String,
        val inputNames: Set<String>
    )

    private val mutex = Mutex()
    @Volatile private var runtimeState: RuntimeState? = null

    init {
        require(intraOpThreads > 0) { "El número de hilos CPU debe ser positivo." }
        require(maxBatchSize > 0) { "El tamaño de lote debe ser positivo." }
    }

    override suspend fun embed(inputs: List<String>): List<FloatArray> = withContext(Dispatchers.IO) {
        if (inputs.isEmpty()) return@withContext emptyList()
        require(inputs.none { it.isBlank() }) { "El lote contiene una entrada vacía." }

        mutex.withLock {
            val state = getOrCreateRuntime()
            val coroutineContext = currentCoroutineContext()
            buildList(inputs.size) {
                inputs.chunked(maxBatchSize).forEach { chunk ->
                    val encoded = chunk.map { text ->
                        tokenizer.encode(text, descriptor.maxSequenceTokens).also { tokens ->
                            require(tokens.inputIds.size <= descriptor.maxSequenceTokens) {
                                "El tokenizer excedió el límite de tokens del modelo."
                            }
                        }
                    }
                    val batch = OnnxBatchEncoder.encode(encoded, descriptor.padTokenId)
                    coroutineContext.ensureActive()
                    addAll(runBatch(state, batch))
                    currentCoroutineContext().ensureActive()
                }
            }
        }
    }

    override suspend fun unload() = withContext(Dispatchers.IO) {
        mutex.withLock {
            val current = runtimeState
            runtimeState = null
            if (current != null) {
                try {
                    current.session.close()
                } finally {
                    current.options.close()
                }
            }
        }
    }

    private fun getOrCreateRuntime(): RuntimeState {
        runtimeState?.let { return it }
        require(modelFile.isFile && modelFile.canRead() && modelFile.length() > 0L) {
            "No se encontró un modelo ONNX local legible: ${modelFile.absolutePath}"
        }

        val environment = OrtEnvironment.getEnvironment()
        val options = OrtSession.SessionOptions()
        var createdSession: OrtSession? = null
        try {
            options.setIntraOpNumThreads(intraOpThreads)
            options.setInterOpNumThreads(1)
            options.setExecutionMode(OrtSession.SessionOptions.ExecutionMode.SEQUENTIAL)
            // Intentionally do not add NNAPI, XNNPACK or any GPU execution provider.
            val session = environment.createSession(modelFile.absolutePath, options)
            createdSession = session
            val inputNames = session.inputNames
            require("input_ids" in inputNames && "attention_mask" in inputNames) {
                "El modelo ONNX debe exponer input_ids y attention_mask."
            }
            val supportedInputs = setOf("input_ids", "attention_mask", "token_type_ids")
            require(inputNames.all { it in supportedInputs }) {
                "El modelo requiere entradas todavía no soportadas: ${inputNames - supportedInputs}"
            }
            val outputs = session.outputNames
            val outputName = descriptor.outputName.takeIf { it in outputs }
                ?: outputs.singleOrNull()
                ?: throw IllegalStateException(
                    "No se encontró la salida '${descriptor.outputName}' y el modelo expone varias salidas."
                )
            return RuntimeState(session, options, outputName, inputNames).also { runtimeState = it }
        } catch (error: Throwable) {
            runCatching { createdSession?.close() }
            options.close()
            throw error
        }
    }

    private fun runBatch(state: RuntimeState, batch: PaddedTokenBatch): List<FloatArray> {
        val environment = OrtEnvironment.getEnvironment()
        val shape = longArrayOf(batch.batchSize.toLong(), batch.sequenceLength.toLong())
        val inputTensors = LinkedHashMap<String, OnnxTensor>()
        try {
            inputTensors["input_ids"] = OnnxTensor.createTensor(
                environment, LongBuffer.wrap(batch.inputIds), shape
            )
            inputTensors["attention_mask"] = OnnxTensor.createTensor(
                environment, LongBuffer.wrap(batch.attentionMask), shape
            )
            if ("token_type_ids" in state.inputNames) {
                val tokenTypes = batch.tokenTypeIds
                    ?: LongArray(batch.batchSize * batch.sequenceLength)
                inputTensors["token_type_ids"] = OnnxTensor.createTensor(
                    environment, LongBuffer.wrap(tokenTypes), shape
                )
            }

            val pooled = state.session.run(inputTensors).use { result ->
                val outputValue = result.get(state.outputName).orElseThrow {
                    IllegalStateException("El modelo no devolvió '${state.outputName}'.")
                }
                val output = outputValue as? OnnxTensor
                    ?: throw IllegalStateException("La salida ONNX no es un tensor denso.")
                val outputShape = output.info.shape
                require(outputShape.size == 3 &&
                    outputShape[0] == batch.batchSize.toLong() &&
                    outputShape[1] == batch.sequenceLength.toLong() &&
                    outputShape[2] == descriptor.dimension.toLong()) {
                    "La salida del modelo debe tener forma [lote, secuencia, ${descriptor.dimension}]. " +
                        "Forma recibida: ${outputShape.contentToString()}"
                }
                val values = output.floatBuffer
                    ?: throw IllegalStateException("La salida del modelo no contiene valores float.")
                pool(values, batch)
            }
            return pooled
        } finally {
            inputTensors.values.forEach { tensor -> runCatching { tensor.close() } }
        }
    }

    private fun pool(values: java.nio.FloatBuffer, batch: PaddedTokenBatch): List<FloatArray> {
        val dimension = descriptor.dimension
        val expectedElements = batch.batchSize * batch.sequenceLength * dimension
        require(values.remaining() == expectedElements) {
            "La cantidad de valores de salida no coincide con la forma declarada."
        }

        return List(batch.batchSize) { row ->
            val vector = FloatArray(dimension)
            val rowOffset = row * batch.sequenceLength
            val activeTokens = (0 until batch.sequenceLength).filter { token ->
                batch.attentionMask[rowOffset + token] != 0L
            }
            require(activeTokens.isNotEmpty()) { "Una secuencia no contiene tokens activos." }

            when (descriptor.pooling) {
                EmbeddingPoolingStrategy.CLS -> {
                    val tokenOffset = (rowOffset + activeTokens.first()) * dimension
                    for (column in 0 until dimension) {
                        vector[column] = values.get(tokenOffset + column)
                    }
                }
                EmbeddingPoolingStrategy.MEAN -> {
                    for (token in activeTokens) {
                        val tokenOffset = (rowOffset + token) * dimension
                        for (column in 0 until dimension) {
                            vector[column] += values.get(tokenOffset + column) / activeTokens.size
                        }
                    }
                }
            }

            require(vector.all { it.isFinite() }) { "El modelo generó valores no finitos." }
            if (descriptor.l2Normalized) normalize(vector) else vector
        }
    }

    private fun normalize(vector: FloatArray): FloatArray {
        val norm = kotlin.math.sqrt(vector.sumOf { value -> value.toDouble() * value.toDouble() })
        require(norm > 0.0 && norm.isFinite()) { "El modelo generó un embedding nulo." }
        return FloatArray(vector.size) { index -> (vector[index] / norm).toFloat() }
    }
}
