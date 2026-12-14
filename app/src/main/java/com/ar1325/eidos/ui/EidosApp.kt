package com.ar1325.eidos.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import com.ar1325.eidos.R
import com.ar1325.eidos.ui.theme.EidosPalette
import com.ar1325.eidos.ui.identity.EidosMark
import com.ar1325.eidos.ui.identity.EidosNetworkField
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ar1325.eidos.data.MemoryKnowledgeRepository
import com.ar1325.eidos.data.AndroidLocalEmbeddingModelInstaller
import com.ar1325.eidos.data.EmbeddingIndexingService
import com.ar1325.eidos.data.EmbeddingIndexProgress
import com.ar1325.eidos.data.EmbeddingModelCatalog
import com.ar1325.eidos.data.HybridRetrievalRepository
import com.ar1325.eidos.data.HybridRetrievalResult
import com.ar1325.eidos.data.LocalModelAssetVerification
import com.ar1325.eidos.data.RetrievalRepository
import com.ar1325.eidos.data.RetrievalResult
import com.ar1325.eidos.data.MemoryRepository
import com.ar1325.eidos.data.MemoryDraft
import com.ar1325.eidos.data.parseCaptureBlocks
import com.ar1325.eidos.data.LearningProposalRepository
import com.ar1325.eidos.data.SourceRepository
import com.ar1325.eidos.data.local.EpistemicStatuses
import com.ar1325.eidos.data.local.MemoryEntity
import com.ar1325.eidos.data.local.MemoryEvidenceEntity
import com.ar1325.eidos.data.local.LearningProposalEntity
import com.ar1325.eidos.data.local.ProposalStatuses
import com.ar1325.eidos.data.local.MemoryRelationshipEntity
import com.ar1325.eidos.data.local.MemoryRevisionEntity
import com.ar1325.eidos.data.local.MemoryTypes
import com.ar1325.eidos.data.local.SourceChunkEntity
import com.ar1325.eidos.data.local.SourceEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@Composable
fun EidosApp(
    repository: MemoryRepository,
    knowledgeRepository: MemoryKnowledgeRepository,
    sourceRepository: SourceRepository,
    learningProposalRepository: LearningProposalRepository,
    retrievalRepository: RetrievalRepository,
    localEmbeddingModelInstaller: AndroidLocalEmbeddingModelInstaller,
    createSemanticIndexingService: suspend () -> EmbeddingIndexingService,
    createHybridRetrievalRepository: suspend () -> HybridRetrievalRepository,
    invalidateSemanticProvider: suspend () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var batchCaptureVisible by remember { mutableStateOf(false) }
    var batchCaptureText by remember { mutableStateOf("") }
    var batchCaptureSensitive by remember { mutableStateOf(false) }
    var batchCaptureSaving by remember { mutableStateOf(false) }
    var batchCaptureError by remember { mutableStateOf<String?>(null) }
    var editorVisible by remember { mutableStateOf(false) }
    var historyVisible by remember { mutableStateOf(false) }
    var connectionsVisible by remember { mutableStateOf(false) }
    var graphVisible by remember { mutableStateOf(false) }
    var selectedSource by remember { mutableStateOf<SourceEntity?>(null) }
    var destination by remember { mutableStateOf(EidosDestination.HOME) }
    var editingMemory by remember { mutableStateOf<MemoryEntity?>(null) }
    var connectionError by remember { mutableStateOf<String?>(null) }
    var connectionMemoryQuery by remember { mutableStateOf("") }
    var sourceMemoryQuery by remember { mutableStateOf("") }
    var returnToGraphAfterConnections by remember { mutableStateOf(false) }
    var learningVisible by remember { mutableStateOf(false) }
    var correctionProposalId by remember { mutableStateOf<String?>(null) }
    var correctionNote by remember { mutableStateOf("") }
    var learningError by remember { mutableStateOf<String?>(null) }
    var retrievalQuery by remember { mutableStateOf("") }
    var retrievalLoading by remember { mutableStateOf(false) }
    var retrievalResult by remember { mutableStateOf<RetrievalResult?>(null) }
    var retrievalError by remember { mutableStateOf<String?>(null) }
    var hybridModeEnabled by remember { mutableStateOf(false) }
    var hybridRetrievalResult by remember { mutableStateOf<HybridRetrievalResult?>(null) }

    val revisionsFlow = remember(editingMemory?.id) {
        editingMemory?.let { repository.observeRevisions(it.id) }
    }
    val revisions by (revisionsFlow ?: flowOf<List<MemoryRevisionEntity>>(emptyList()))
        .collectAsState(initial = emptyList())

    val relationshipCountFlow = remember(editingMemory?.id) {
        editingMemory?.let { knowledgeRepository.observeRelationshipCount(it.id) }
    }
    val relationshipCount by (relationshipCountFlow ?: flowOf(0)).collectAsState(initial = 0)
    val memoryEvidenceFlow = remember(editingMemory?.id) {
        editingMemory?.let { knowledgeRepository.observeEvidence(it.id) }
    }
    val memoryEvidence by (memoryEvidenceFlow ?: flowOf<List<MemoryEvidenceEntity>>(emptyList()))
        .collectAsState(initial = emptyList())
    val graphMemoriesFlow = remember {
        repository.observeRecentMemories(MAX_GRAPH_CANVAS_NODES + 1)
    }
    val graphMemoryRows by graphMemoriesFlow.collectAsState(initial = emptyList())
    val graphMemories = graphMemoryRows.take(MAX_GRAPH_CANVAS_NODES)
    val graphHasMoreMemories = graphMemoryRows.size > MAX_GRAPH_CANVAS_NODES
    val graphMemoryIds = remember(graphMemories) { graphMemories.map { it.id } }
    val graphRelationshipsFlow = remember(graphMemoryIds) {
        knowledgeRepository.observeRelationshipsForMemories(graphMemoryIds)
    }
    val graphRelationships by graphRelationshipsFlow.collectAsState(initial = emptyList())

    val memoriesFlow = remember(query) { repository.pagedMemories(query) }
    val pagedMemories = memoriesFlow.collectAsLazyPagingItems()
    val memoryCountFlow = remember(query) { repository.observeMemoryCount(query) }
    val memoryCount by memoryCountFlow.collectAsState(initial = 0)
    val connectionMemoryPagingFlow = remember(connectionMemoryQuery) { repository.pagedMemories(connectionMemoryQuery) }
    val connectionRelationshipsFlow = remember(editingMemory?.id) {
        editingMemory?.let { knowledgeRepository.pagedRelationships(it.id) }
            ?: flowOf(androidx.paging.PagingData.empty())
    }
    val sourceMemoryPagingFlow = remember(sourceMemoryQuery) { repository.pagedMemories(sourceMemoryQuery) }

    val proposalsFlow = remember { learningProposalRepository.observe(ProposalStatuses.PENDING) }
    val pendingProposals by proposalsFlow.collectAsState(initial = emptyList())
    val sourcesFlow = remember { sourceRepository.pagedSources() }
    val pagedSources = sourcesFlow.collectAsLazyPagingItems()
    val sourceCountFlow = remember { sourceRepository.observeSourceCount() }
    val sourceCount by sourceCountFlow.collectAsState(initial = 0)
    var sourceLibraryVisible by remember { mutableStateOf(false) }
    var sourceEvidenceMessage by remember { mutableStateOf<String?>(null) }
    var sourceEvidenceError by remember { mutableStateOf<String?>(null) }
    val sourceChunksFlow = remember(selectedSource?.id) { selectedSource?.let { sourceRepository.pagedChunks(it.id) } }
    var sourceImporting by remember { mutableStateOf(false) }
    var newSourceSensitive by remember { mutableStateOf(false) }
    var sourceStatusMessage by remember { mutableStateOf<String?>(null) }
    var sourceErrorMessage by remember { mutableStateOf<String?>(null) }
    var localModelVerification by remember { mutableStateOf<LocalModelAssetVerification?>(null) }
    var localModelImporting by remember { mutableStateOf(false) }
    var localModelMessage by remember { mutableStateOf<String?>(null) }
    var localModelError by remember { mutableStateOf<String?>(null) }
    var localModelTesting by remember { mutableStateOf(false) }
    var localModelTestMessage by remember { mutableStateOf<String?>(null) }
    var localModelTestError by remember { mutableStateOf<String?>(null) }
    var localModelIndexing by remember { mutableStateOf(false) }
    var localModelIndexProgress by remember { mutableStateOf<EmbeddingIndexProgress?>(null) }
    var localModelIndexJob by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    fun openModelAssetDownload(url: String, assetLabel: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            localModelError = null
            localModelMessage = "Se abrió el navegador para descargar $assetLabel. Al terminar, vuelve aquí y selecciónalo."
        } catch (error: Exception) {
            localModelError = error.message ?: "No se pudo abrir el navegador para $assetLabel."
        }
    }
    LaunchedEffect(localEmbeddingModelInstaller) {
        try {
            localModelVerification = localEmbeddingModelInstaller.verify()
        } catch (error: Exception) {
            localModelError = error.message ?: "No se pudo comprobar el paquete local."
        }
    }
    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                sourceImporting = true
                sourceStatusMessage = null
                sourceErrorMessage = null
                try {
                    val result = sourceRepository.importDocument(uri.toString(), sensitive = newSourceSensitive)
                    sourceStatusMessage = if (result.duplicate) {
                        "Este documento ya existe. No se creó una copia duplicada."
                    } else {
                        "Documento guardado. " + result.chunkCount + " fragmentos creados."
                    }
                } catch (error: Exception) {
                    sourceErrorMessage = error.message ?: "No se pudo importar el documento."
                } finally {
                    sourceImporting = false
                }
            }
        }
    }

    val modelAssetPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                localModelImporting = true
                localModelMessage = null
                localModelError = null
                try {
                    invalidateSemanticProvider()
                    localModelVerification = localEmbeddingModelInstaller.installModel(uri.toString())
                    localModelMessage = if (localModelVerification?.isReady == true) {
                        "Modelo ONNX verificado y guardado en almacenamiento privado."
                    } else {
                        "Modelo recibido. Todavía falta el tokenizer."
                    }
                } catch (error: Exception) {
                    localModelError = error.message ?: "No se pudo instalar el modelo ONNX."
                    localModelVerification = runCatching { localEmbeddingModelInstaller.verify() }.getOrNull()
                } finally {
                    localModelImporting = false
                }
            }
        }
    }

    val tokenizerAssetPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                localModelImporting = true
                localModelMessage = null
                localModelError = null
                try {
                    invalidateSemanticProvider()
                    localModelVerification = localEmbeddingModelInstaller.installTokenizer(uri.toString())
                    localModelMessage = if (localModelVerification?.isReady == true) {
                        "Modelo y tokenizer verificados. El motor ya puede inicializarse localmente."
                    } else {
                        "Tokenizer recibido. Todavía falta el modelo ONNX."
                    }
                } catch (error: Exception) {
                    localModelError = error.message ?: "No se pudo instalar el tokenizer."
                    localModelVerification = runCatching { localEmbeddingModelInstaller.verify() }.getOrNull()
                } finally {
                    localModelImporting = false
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            EidosBottomNavigation(
                selected = destination,
                onSelect = { destination = it }
            )
        },
        floatingActionButton = {
            if (destination == EidosDestination.HOME) {
                FloatingActionButton(
                    onClick = {
                        editingMemory = null
                        editorVisible = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Text("+", style = MaterialTheme.typography.headlineMedium)
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 22.dp)
        ) {
            Spacer(Modifier.size(22.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                EidosMark(modifier = Modifier.size(38.dp))
                Spacer(Modifier.size(11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "EIDOS",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = MaterialTheme.typography.headlineMedium.letterSpacing
                    )
                    Text(
                        "INTELLIGENCE APPLICATION",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        letterSpacing = MaterialTheme.typography.labelSmall.letterSpacing * 1.15f
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        "LOCAL",
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.size(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.weight(1f).clickable { learningVisible = true },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Text(
                        "APRENDIZAJE · " + pendingProposals.size,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 11.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
                Surface(
                    modifier = Modifier.weight(1f).clickable { sourceLibraryVisible = true },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Text(
                        "FUENTES · " + sourceCount,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 11.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }

            if (destination == EidosDestination.HOME) {
            Spacer(Modifier.size(28.dp))
            Text(
                "Un lugar para conectar lo que importa.",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.size(14.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Buscar en tu memoria") },
                shape = RoundedCornerShape(16.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = {
                        batchCaptureText = ""
                        batchCaptureError = null
                        batchCaptureSensitive = false
                        batchCaptureVisible = true
                    }
                ) {
                    Text("Capturar varias ideas")
                }
            }
            Spacer(Modifier.size(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "RECUERDOS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.SemiBold
                )
                TextButton(onClick = { destination = EidosDestination.EXPLORE }) {
                    Text("EXPLORAR")
                }
                Spacer(Modifier.weight(1f))
                Text(
                    memoryCount.toString().padStart(2, '0'),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.size(10.dp))

            if (pagedMemories.itemCount == 0) {
                when (pagedMemories.loadState.refresh) {
                    is LoadState.Loading -> Text(
                        "Cargando recuerdos…",
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    is LoadState.Error -> TextButton(
                        onClick = { pagedMemories.retry() },
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    ) { Text("No se pudieron cargar los recuerdos · Reintentar") }
                    else -> EmptyMemoryState(
                        hasQuery = query.isNotBlank(),
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(pagedMemories.itemCount) { index ->
                        pagedMemories[index]?.let { memory ->
                            MemoryCard(
                                memory = memory,
                                onClick = {
                                    editingMemory = memory
                                    connectionError = null
                                    editorVisible = true
                                }
                            )
                        }
                    }
                    when (pagedMemories.loadState.append) {
                        is LoadState.Loading -> item {
                            Text(
                                "Cargando más recuerdos…",
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        is LoadState.Error -> item {
                            TextButton(onClick = { pagedMemories.retry() }) {
                                Text("No se pudieron cargar más recuerdos · Reintentar")
                            }
                        }
                        else -> Unit
                    }
                    item { Spacer(Modifier.size(82.dp)) }
                }
            }
            } else {
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (destination) {
                    EidosDestination.HOME -> Unit
                    EidosDestination.EXPLORE -> EidosGraphScreen(
                        memories = graphMemories,
                        relationships = graphRelationships,
                        hasMoreMemories = graphHasMoreMemories,
                        onOpenMemory = { memory ->
                            editingMemory = memory
                            returnToGraphAfterConnections = false
                            connectionError = null
                            editorVisible = true
                        },
                        onManageConnections = { memory ->
                            editingMemory = memory
                            returnToGraphAfterConnections = true
                            connectionError = null
                            connectionsVisible = true
                        }
                    )
                    EidosDestination.SOURCES -> EidosSourcesScreen(
                        sources = pagedSources,
                        importing = sourceImporting,
                        importSensitive = newSourceSensitive,
                        onImportSensitiveChange = { newSourceSensitive = it },
                        onImport = {
                            documentPicker.launch(
                                arrayOf("text/*", "application/json", "application/xml", "application/yaml", "application/x-yaml")
                            )
                        },
                        onOpenSource = { source ->
                            selectedSource = source
                            sourceEvidenceMessage = null
                            sourceEvidenceError = null
                        },
                        modelVerification = localModelVerification,
                        modelImporting = localModelImporting,
                        isIndexing = localModelIndexing,
                        indexProgress = localModelIndexProgress,
                        onStartIndexing = {
                            if (localModelVerification?.isReady == true && !localModelIndexing && !localModelTesting) {
                                localModelIndexing = true
                                localModelIndexProgress = null
                                localModelMessage = null
                                localModelError = null
                                val job = scope.launch {
                                    var service: EmbeddingIndexingService? = null
                                    try {
                                        service = createSemanticIndexingService()
                                        val completed = service.indexAll(batchSize = 16) { progress ->
                                            localModelIndexProgress = progress
                                        }
                                        localModelMessage = "Indexación completada: " + completed.memoriesIndexed + " recuerdos y " + completed.sourceChunksIndexed + " fragmentos vectorizados."
                                    } catch (cancelled: CancellationException) {
                                        localModelMessage = "Indexación cancelada. Se conservaron los lotes ya guardados."
                                        throw cancelled
                                    } catch (error: Exception) {
                                        localModelError = error.message ?: "No se pudo completar el indexado local."
                                    } finally {
                                        // The application owns the shared provider and releases it under memory pressure.
                                        localModelIndexing = false
                                        localModelIndexJob = null
                                    }
                                }
                                localModelIndexJob = job
                            }
                        },
                        onCancelIndexing = { localModelIndexJob?.cancel() },
                        modelMessage = localModelMessage,
                        modelError = localModelError,
                        modelTesting = localModelTesting,
                        modelTestMessage = localModelTestMessage,
                        modelTestError = localModelTestError,
                        onTestModel = {
                            if (localModelVerification?.isReady == true && !localModelTesting && !localModelIndexing) {
                                localModelTesting = true
                                localModelTestMessage = null
                                localModelTestError = null
                                scope.launch {
                                    var indexingService: EmbeddingIndexingService? = null
                                    val startNanos = System.nanoTime()
                                    try {
                                        val service = createSemanticIndexingService()
                                        indexingService = service
                                        val vector = service.embedQuery("Prueba local del motor semántico EIDOS")
                                        val elapsedMillis = (System.nanoTime() - startNanos) / 1_000_000L
                                        localModelTestMessage = "Inferencia CPU completada: " + vector.size + " dimensiones · " + elapsedMillis + " ms en la primera consulta."
                                    } catch (error: Exception) {
                                        localModelTestError = error.message ?: "No se pudo ejecutar el motor semántico local."
                                    } finally {
                                        // Keep the shared ONNX session warm for the next local operation.
                                        localModelTesting = false
                                    }
                                }
                            }
                        },
                        onChooseModel = { modelAssetPicker.launch(arrayOf("application/octet-stream", "application/x-onnx", "*/*")) },
                        onChooseTokenizer = { tokenizerAssetPicker.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        onDownloadModel = {
                            openModelAssetDownload(
                                EmbeddingModelCatalog.MULTILINGUAL_E5_SMALL_MODEL_URL,
                                "modelo ONNX multilingual-e5-small"
                            )
                        },
                        onDownloadTokenizer = {
                            openModelAssetDownload(
                                EmbeddingModelCatalog.MULTILINGUAL_E5_SMALL_TOKENIZER_URL,
                                "tokenizer multilingual-e5-small"
                            )
                        }
                    )
                    EidosDestination.LEARNING -> EidosLearningScreen(
                        proposals = pendingProposals,
                        onAccept = { proposal ->
                            scope.launch {
                                runCatching {
                                    learningProposalRepository.review(proposal.id, ProposalStatuses.ACCEPTED)
                                }.onFailure { learningError = it.message ?: "No se pudo aceptar la propuesta." }
                            }
                        },
                        onReject = { proposal ->
                            scope.launch {
                                runCatching {
                                    learningProposalRepository.review(proposal.id, ProposalStatuses.REJECTED)
                                }.onFailure { learningError = it.message ?: "No se pudo rechazar la propuesta." }
                            }
                        },
                        onReviewDetails = { learningVisible = true }
                    )
                    EidosDestination.CONVERSATION -> EidosConversationScreen(
                        query = retrievalQuery,
                        onQueryChange = { value ->
                            retrievalQuery = value
                            retrievalResult = null
                            hybridRetrievalResult = null
                            retrievalError = null
                        },
                        isSearching = retrievalLoading,
                        result = retrievalResult,
                        hybridResult = hybridRetrievalResult,
                        hybridModeEnabled = hybridModeEnabled,
                        hybridAvailable = localModelVerification?.isReady == true,
                        onToggleHybridMode = {
                            hybridModeEnabled = !hybridModeEnabled
                            retrievalResult = null
                            hybridRetrievalResult = null
                            retrievalError = null
                        },
                        errorMessage = retrievalError,
                        onSearch = {
                            val requestedQuery = retrievalQuery.trim()
                            if (requestedQuery.isNotBlank() && !retrievalLoading) {
                                scope.launch {
                                    retrievalLoading = true
                                    retrievalError = null
                                    retrievalResult = null
                                    hybridRetrievalResult = null
                                    var hybridRepository: HybridRetrievalRepository? = null
                                    try {
                                        if (hybridModeEnabled) {
                                            hybridRepository = createHybridRetrievalRepository()
                                            hybridRetrievalResult = hybridRepository.search(requestedQuery)
                                        } else {
                                            retrievalResult = retrievalRepository.search(requestedQuery)
                                        }
                                    } catch (error: Exception) {
                                        retrievalError = error.message ?: "No se pudo buscar en la memoria local."
                                    } finally {
                                        // The application owns and reuses the provider across queries.
                                        retrievalLoading = false
                                    }
                                }
                            }
                        },
                        onOpenMemory = { memory ->
                            editingMemory = memory
                            connectionError = null
                            editorVisible = true
                        },
                        onOpenSource = { sourceId ->
                            scope.launch {
                                try {
                                    selectedSource = sourceRepository.findSource(sourceId)
                                    sourceEvidenceMessage = null
                                    sourceEvidenceError = null
                                } catch (error: Exception) {
                                    sourceErrorMessage = error.message ?: "No se pudo abrir la fuente."
                                }
                            }
                        }
                    )
                    }
                }
            }
        }
    }


    if (graphVisible) {
        EidosGraphDialog(
            memories = graphMemories,
            relationships = graphRelationships,
            onOpenMemory = { memory ->
                graphVisible = false
                editingMemory = memory
                connectionError = null
                editorVisible = true
            },
            onDismiss = { graphVisible = false }
        )
    }

    if (learningVisible) {
        LearningProposalsDialog(
            proposals = pendingProposals,
            correctionProposalId = correctionProposalId,
            correctionNote = correctionNote,
            errorMessage = learningError,
            onCorrectionNoteChange = { correctionNote = it },
            onAccept = { proposal ->
                scope.launch {
                    try {
                        learningProposalRepository.review(proposal.id, ProposalStatuses.ACCEPTED)
                        learningError = null
                    } catch (error: Exception) {
                        learningError = error.message ?: "No se pudo aceptar la propuesta."
                    }
                }
            },
            onReject = { proposal ->
                scope.launch {
                    try {
                        learningProposalRepository.review(proposal.id, ProposalStatuses.REJECTED)
                        learningError = null
                    } catch (error: Exception) {
                        learningError = error.message ?: "No se pudo rechazar la propuesta."
                    }
                }
            },
            onStartCorrection = { proposal ->
                correctionProposalId = proposal.id
                correctionNote = ""
                learningError = null
            },
            onConfirmCorrection = { proposal ->
                scope.launch {
                    try {
                        learningProposalRepository.review(
                            proposal.id,
                            ProposalStatuses.CORRECTED,
                            correctionNote
                        )
                        correctionProposalId = null
                        correctionNote = ""
                        learningError = null
                    } catch (error: Exception) {
                        learningError = error.message ?: "No se pudo guardar la corrección."
                    }
                }
            },
            onDismiss = {
                learningVisible = false
                correctionProposalId = null
                correctionNote = ""
                learningError = null
            }
        )
    }

    if (sourceLibraryVisible) {
        SourceLibraryDialog(
            sources = pagedSources,
            importing = sourceImporting,
            importSensitive = newSourceSensitive,
            onImportSensitiveChange = { newSourceSensitive = it },
            statusMessage = sourceStatusMessage,
            errorMessage = sourceErrorMessage,
            onImport = {
                documentPicker.launch(
                    arrayOf(
                        "text/*",
                        "application/json",
                        "application/xml",
                        "application/yaml",
                        "application/x-yaml"
                    )
                )
            },
            onOpenSource = { source ->
                sourceLibraryVisible = false
                selectedSource = source
                sourceEvidenceMessage = null
                sourceEvidenceError = null
            },
            onDismiss = { sourceLibraryVisible = false }
        )
    }

    if (batchCaptureVisible) {
        CaptureBatchDialog(
            rawText = batchCaptureText,
            onRawTextChange = { batchCaptureText = it },
            sensitive = batchCaptureSensitive,
            onSensitiveChange = { batchCaptureSensitive = it },
            isSaving = batchCaptureSaving,
            errorMessage = batchCaptureError,
            onSave = { blocks, sensitive ->
                scope.launch {
                    batchCaptureSaving = true
                    batchCaptureError = null
                    try {
                        val drafts = blocks.mapIndexed { index, block ->
                            val heading = block.lineSequence().firstOrNull().orEmpty().trim()
                            val title = heading.take(72).ifBlank { "Captura " + (index + 1) }
                            MemoryDraft(title = title, content = block, sensitive = sensitive)
                        }
                        repository.saveBatch(drafts)
                        batchCaptureText = ""
                        batchCaptureVisible = false
                    } catch (error: Exception) {
                        batchCaptureError = error.message ?: "No se pudieron guardar todas las capturas."
                    } finally {
                        batchCaptureSaving = false
                    }
                }
            },
            onDismiss = {
                if (!batchCaptureSaving) {
                    batchCaptureVisible = false
                    batchCaptureError = null
                }
            }
        )
    }
    selectedSource?.let { currentSource ->
        SourceDetailsDialog(
            source = currentSource,
            chunkPagingFlow = sourceChunksFlow ?: flowOf(androidx.paging.PagingData.empty()),
            memoryPagingFlow = sourceMemoryPagingFlow,
            searchQuery = sourceMemoryQuery,
            onSearchChange = { sourceMemoryQuery = it },
            statusMessage = sourceEvidenceMessage,
            errorMessage = sourceEvidenceError,
            onSetSensitive = { sensitive ->
                scope.launch {
                    try {
                        sourceRepository.setSensitive(currentSource.id, sensitive)
                        selectedSource = currentSource.copy(sensitive = sensitive)
                        sourceEvidenceMessage = if (sensitive) {
                            "Fuente protegida: excluida de búsqueda e indexación semántica."
                        } else {
                            "Fuente disponible para búsqueda e indexación local."
                        }
                        sourceEvidenceError = null
                    } catch (error: Exception) {
                        sourceEvidenceError = error.message ?: "No se pudo cambiar la clasificación de privacidad."
                    }
                }
            },
            onDelete = {
                scope.launch {
                    try {
                        sourceRepository.deleteSource(currentSource.id)
                        selectedSource = null
                        sourceMemoryQuery = ""
                        sourceEvidenceMessage = "Fuente y derivados eliminados."
                        sourceEvidenceError = null
                    } catch (error: Exception) {
                        sourceEvidenceError = error.message ?: "No se pudo eliminar completamente la fuente."
                    }
                }
            },
            onAttachEvidence = { memoryId, chunk ->
                scope.launch {
                    try {
                        knowledgeRepository.addEvidence(
                            memoryId = memoryId,
                            sourceId = currentSource.id,
                            evidenceType = "source_chunk",
                            locator = "characters:" + chunk.charStart + "-" + chunk.charEnd,
                            excerpt = chunk.content,
                            note = "Fragmento importado de " + currentSource.displayName,
                            epistemicStatus = EpistemicStatuses.OBSERVED
                        )
                        sourceEvidenceMessage = "Fragmento " + (chunk.chunkIndex + 1) +
                            " vinculado como evidencia."
                        sourceEvidenceError = null
                    } catch (error: Exception) {
                        sourceEvidenceError = error.message ?: "No se pudo vincular el fragmento."
                    }
                }
            },
            onDismiss = { selectedSource = null; sourceMemoryQuery = "" }
        )
    }

    if (editorVisible) {
        MemoryEditorDialog(
            memory = editingMemory,
            revisions = revisions,
            evidence = memoryEvidence,
            relationshipCount = relationshipCount,
            onShowHistory = {
                editorVisible = false
                historyVisible = true
            },
            onShowConnections = {
                editorVisible = false
                connectionError = null
                connectionMemoryQuery = ""
                connectionsVisible = true
            },
            onDismiss = { editorVisible = false },
            onSave = { title, content, memoryType, epistemicStatus, sensitive ->
                scope.launch {
                    repository.save(
                        id = editingMemory?.id,
                        title = title,
                        content = content,
                        createdAt = editingMemory?.createdAt,
                        memoryType = memoryType,
                        epistemicStatus = epistemicStatus,
                        sensitive = sensitive
                    )
                    editorVisible = false
                }
            },
            onSaveAndContinue = { title, content, memoryType, epistemicStatus, sensitive ->
                scope.launch {
                    repository.save(
                        id = null,
                        title = title,
                        content = content,
                        createdAt = null,
                        memoryType = memoryType,
                        epistemicStatus = epistemicStatus,
                        sensitive = sensitive
                    )
                }
            },
            onDelete = editingMemory?.let { memoryToDelete ->
                {
                    scope.launch {
                        repository.delete(memoryToDelete)
                        editorVisible = false
                    }
                }
            }
        )
    }

    if (historyVisible) {
        MemoryHistoryDialog(
            memoryTitle = editingMemory?.title.orEmpty(),
            revisions = revisions,
            onDismiss = {
                historyVisible = false
                editorVisible = editingMemory != null
            }
        )
    }

    if (connectionsVisible) {
        editingMemory?.let { currentMemory ->
            MemoryConnectionsDialog(
                currentMemory = currentMemory,
                memoryPagingFlow = connectionMemoryPagingFlow,
                relationshipPagingFlow = connectionRelationshipsFlow,
                errorMessage = connectionError,
                searchQuery = connectionMemoryQuery,
                onSearchChange = { connectionMemoryQuery = it },
                onFindMemoryTitle = { memoryId ->
                    repository.findMemoriesByIds(listOf(memoryId)).firstOrNull()?.title
                },
                onObserveRelationshipExists = { targetId, type ->
                    knowledgeRepository.observeRelationshipExists(currentMemory.id, targetId, type)
                },
                onAddRelationship = { targetId, type, note ->
                    scope.launch {
                        try {
                            connectionError = null
                            knowledgeRepository.createRelationship(
                                fromMemoryId = currentMemory.id,
                                toMemoryId = targetId,
                                relationshipType = type,
                                note = note
                            )
                        } catch (error: Exception) {
                            connectionError = error.message ?: "No se pudo crear la conexión."
                        }
                    }
                },
                onReviewRelationship = { relationshipId, accepted ->
                    scope.launch {
                        try {
                            knowledgeRepository.reviewRelationship(relationshipId, accepted)
                            connectionError = null
                        } catch (error: Exception) {
                            connectionError = error.message ?: "No se pudo revisar la propuesta."
                        }
                    }
                },
                onDismiss = {
                    connectionsVisible = false
                    connectionMemoryQuery = ""
                    editorVisible = editingMemory != null && !returnToGraphAfterConnections
                    returnToGraphAfterConnections = false
                    connectionError = null
                }
            )
        }
    }
}


@Composable
private fun LearningProposalsDialog(
    proposals: List<LearningProposalEntity>,
    correctionProposalId: String?,
    correctionNote: String,
    errorMessage: String?,
    onCorrectionNoteChange: (String) -> Unit,
    onAccept: (LearningProposalEntity) -> Unit,
    onReject: (LearningProposalEntity) -> Unit,
    onStartCorrection: (LearningProposalEntity) -> Unit,
    onConfirmCorrection: (LearningProposalEntity) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Aprendizaje asistido") },
        text = {
            Column(modifier = Modifier.heightIn(max = 480.dp)) {
                Text(
                    "EIDOS no incorpora estos hallazgos por su cuenta. Aprobar, rechazar o corregir registra tu revisión; no reescribe recuerdos automáticamente.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.size(12.dp))
                if (proposals.isEmpty()) {
                    Text("No hay propuestas pendientes.")
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(proposals, key = { it.id }) { proposal ->
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surface
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        proposal.proposedValue,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        proposal.rationale,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        "Evidencia: " + proposal.evidenceSummary,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    proposal.confidence?.let {
                                        Text(
                                            "Confianza de extracción: " +
                                                (it * 100).toInt() + "%",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                    if (correctionProposalId == proposal.id) {
                                        OutlinedTextField(
                                            value = correctionNote,
                                            onValueChange = onCorrectionNoteChange,
                                            modifier = Modifier.fillMaxWidth(),
                                            label = { Text("Describe la corrección") },
                                            minLines = 2
                                        )
                                        TextButton(
                                            onClick = { onConfirmCorrection(proposal) },
                                            enabled = correctionNote.isNotBlank()
                                        ) { Text("Guardar corrección") }
                                    } else {
                                        Row {
                                            TextButton(onClick = { onAccept(proposal) }) {
                                                Text("Registrar aprobación")
                                            }
                                            TextButton(onClick = { onReject(proposal) }) {
                                                Text("Rechazar")
                                            }
                                            TextButton(onClick = { onStartCorrection(proposal) }) {
                                                Text("Corregir")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (errorMessage != null) {
                    Spacer(Modifier.size(8.dp))
                    Text(
                        errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        }
    )
}

@Composable
private fun MemoryCard(
    memory: MemoryEntity,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = EidosPalette.GlassTint
        ),
        border = BorderStroke(1.dp, EidosPalette.GlassEdge)
    ) {
        Column(modifier = Modifier.padding(17.dp)) {
            Text(
                memory.title,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (memory.content.isNotBlank()) {
                Spacer(Modifier.size(7.dp))
                Text(
                    memory.content,
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 4
                )
            }
            Spacer(Modifier.size(13.dp))
            androidx.compose.foundation.layout.FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    DateFormat.getDateTimeInstance(
                        DateFormat.MEDIUM,
                        DateFormat.SHORT
                    ).format(Date(memory.updatedAt)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text("·", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary)
                Text(
                    memory.memoryType.replace('_', ' ').uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text("·", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary)
                Text(
                    epistemicStatusLabel(memory.epistemicStatus),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                if (memory.sensitive) {
                    Text(
                        "SENSIBLE · EXCLUIDO DE BÚSQUEDA",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
        }
    }
}

@Composable
private fun epistemicStatusLabel(status: String): String = when (status) {
    EpistemicStatuses.ASSERTED -> "DECLARADO"
    EpistemicStatuses.OBSERVED -> "OBSERVADO"
    EpistemicStatuses.INFERRED -> "INFERIDO"
    EpistemicStatuses.VERIFIED -> "VERIFICADO"
    EpistemicStatuses.HYPOTHESIS -> "HIPÓTESIS"
    EpistemicStatuses.DISPUTED -> "DISPUTADO"
    EpistemicStatuses.RETRACTED -> "RETIRADO"
    else -> status.uppercase()
}

@Composable
private fun EmptyMemoryState(
    hasQuery: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            if (hasQuery) "No encontramos coincidencias" else "Todavía no hay recuerdos",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.size(8.dp))
        Text(
            if (hasQuery) "Prueba con otras palabras." else "Guarda una idea, una experiencia o algo que quieras conservar.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CaptureBatchDialog(
    rawText: String,
    onRawTextChange: (String) -> Unit,
    sensitive: Boolean,
    onSensitiveChange: (Boolean) -> Unit,
    isSaving: Boolean,
    errorMessage: String?,
    onSave: (List<String>, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val blocks = remember(rawText) { parseCaptureBlocks(rawText) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Captura por bloques") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 500.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Escribe con libertad. Deja una línea en blanco entre cada idea y EIDOS las guardará como recuerdos separados.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Captura sensible", style = MaterialTheme.typography.bodyMedium)
                        Text("Todos los bloques quedarán excluidos de búsqueda e indexación semántica.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = sensitive, onCheckedChange = onSensitiveChange)
                }
                OutlinedTextField(
                    value = rawText,
                    onValueChange = onRawTextChange,
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 5,
                    maxLines = 10,
                    label = { Text("Tus ideas") },
                    placeholder = { Text("Quiero investigar modelos locales...\n\nTambién tengo una idea para NEXUS...") }
                )
                Text(
                    blocks.size.toString() + if (blocks.size == 1) " bloque detectado" else " bloques detectados",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                blocks.take(5).forEachIndexed { index, block ->
                    Text(
                        (index + 1).toString() + ". " +
                            block.lineSequence().firstOrNull().orEmpty().take(72),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (blocks.size > 5) {
                    Text(
                        "Y " + (blocks.size - 5) + " bloques más…",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(blocks, sensitive) },
                enabled = blocks.isNotEmpty() && !isSaving
            ) {
                Text(
                    if (isSaving) "Guardando…" else "Guardar " + blocks.size +
                        if (blocks.size == 1) " recuerdo" else " recuerdos"
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text("Cancelar")
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp)
    )
}

@Composable
private fun MemoryHistoryDialog(
    memoryTitle: String,
    revisions: List<MemoryRevisionEntity>,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Historial · " + memoryTitle) },
        text = {
            if (revisions.isEmpty()) {
                Text("Todavía no hay revisiones guardadas.")
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(revisions, key = { it.revisionId }) { revision ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            )
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    "VERSIÓN " + revision.revisionNumber,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Spacer(Modifier.size(5.dp))
                                Text(
                                    revision.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Medium
                                )
                                if (revision.content.isNotBlank()) {
                                    Spacer(Modifier.size(5.dp))
                                    Text(
                                        revision.content,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 4
                                    )
                                }
                                Spacer(Modifier.size(8.dp))
                                Text(
                                    (revision.reason ?: "Sin motivo") + " · " +
                                        DateFormat.getDateTimeInstance(
                                            DateFormat.MEDIUM,
                                            DateFormat.SHORT
                                        ).format(Date(revision.recordedAt)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp)
    )
}

@Composable
private fun MemoryEditorDialog(
    memory: MemoryEntity?,
    revisions: List<MemoryRevisionEntity>,
    evidence: List<MemoryEvidenceEntity>,
    relationshipCount: Int,
    onShowHistory: () -> Unit,
    onShowConnections: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, Boolean) -> Unit,
    onSaveAndContinue: (String, String, String, String, Boolean) -> Unit,
    onDelete: (() -> Unit)?
) {
    var title by remember(memory?.id) { mutableStateOf(memory?.title.orEmpty()) }
    var content by remember(memory?.id) { mutableStateOf(memory?.content.orEmpty()) }
    var selectedType by remember(memory?.id) {
        mutableStateOf(memory?.memoryType ?: MemoryTypes.NOTE)
    }
    var selectedStatus by remember(memory?.id) {
        mutableStateOf(memory?.epistemicStatus ?: EpistemicStatuses.ASSERTED)
    }
    var sensitive by remember(memory?.id) { mutableStateOf(memory?.sensitive ?: false) }
    var typeMenuExpanded by remember { mutableStateOf(false) }
    var statusMenuExpanded by remember { mutableStateOf(false) }
    var savedNotice by remember(memory?.id) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (memory == null) "Nuevo recuerdo" else "Editar recuerdo")
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (savedNotice) {
                    Text(
                        "Guardado. Puedes añadir otra idea.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Título") }
                )
                TextButton(onClick = { typeMenuExpanded = true }) {
                    Text("Tipo · " + selectedType.replace('_', ' ').uppercase())
                }
                if (memory != null) {
                    Row {
                        TextButton(onClick = onShowHistory) {
                            Text("Historial · " + revisions.size)
                        }
                        TextButton(onClick = onShowConnections) {
                            Text("Conexiones · " + relationshipCount)
                        }
                    }
                    Text(
                        "EVIDENCIA · " + evidence.size,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    if (evidence.isNotEmpty()) {
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 126.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(evidence, key = { it.id }) { item ->
                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surface
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            item.evidenceType.replace('_', ' ').uppercase() +
                                                " · " + item.epistemicStatus.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                        Text(
                                            item.excerpt ?: item.note ?: item.locator ?: "Evidencia vinculada",
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 3
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Text(
                            "Todavía no hay evidencia vinculada.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                DropdownMenu(
                    expanded = typeMenuExpanded,
                    onDismissRequest = { typeMenuExpanded = false }
                ) {
                    listOf(
                        MemoryTypes.NOTE,
                        MemoryTypes.IDEA,
                        MemoryTypes.EXPERIENCE,
                        MemoryTypes.DECISION,
                        MemoryTypes.OBSERVATION,
                        MemoryTypes.KNOWLEDGE,
                        MemoryTypes.PROJECT_CONTEXT,
                        MemoryTypes.PREFERENCE
                    ).forEach { type ->
                        DropdownMenuItem(
                            text = { Text(type.replace('_', ' ').uppercase()) },
                            onClick = {
                                selectedType = type
                                typeMenuExpanded = false
                            }
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Contenido sensible", style = MaterialTheme.typography.bodyMedium)
                        Text("Se excluye de búsqueda e indexación semántica.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = sensitive, onCheckedChange = { sensitive = it })
                }
                TextButton(onClick = { statusMenuExpanded = true }) {
                    Text("Estado · " + epistemicStatusLabel(selectedStatus))
                }
                DropdownMenu(
                    expanded = statusMenuExpanded,
                    onDismissRequest = { statusMenuExpanded = false }
                ) {
                    listOf(
                        EpistemicStatuses.ASSERTED,
                        EpistemicStatuses.OBSERVED,
                        EpistemicStatuses.INFERRED,
                        EpistemicStatuses.VERIFIED,
                        EpistemicStatuses.HYPOTHESIS,
                        EpistemicStatuses.DISPUTED,
                        EpistemicStatuses.RETRACTED
                    ).forEach { status ->
                        DropdownMenuItem(
                            text = { Text(epistemicStatusLabel(status)) },
                            onClick = {
                                selectedStatus = status
                                statusMenuExpanded = false
                            }
                        )
                    }
                }
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 4,
                    maxLines = 7,
                    label = { Text("¿Qué quieres recordar?") }
                )
            }
        },
        confirmButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (memory == null) {
                    TextButton(
                        onClick = {
                            onSaveAndContinue(title, content, selectedType, selectedStatus, sensitive)
                            title = ""
                            content = ""
                            selectedType = MemoryTypes.NOTE
                            selectedStatus = EpistemicStatuses.ASSERTED
                            savedNotice = true
                        },
                        enabled = title.isNotBlank() || content.isNotBlank()
                    ) {
                        Text("Guardar + otra")
                    }
                }
                TextButton(
                    onClick = { onSave(title, content, selectedType, selectedStatus, sensitive) },
                    enabled = title.isNotBlank() || content.isNotBlank()
                ) {
                    Text("Guardar")
                }
            }
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("Eliminar", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancelar")
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp)
    )
}
