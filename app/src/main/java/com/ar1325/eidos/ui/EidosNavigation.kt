package com.ar1325.eidos.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.paging.LoadState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import com.ar1325.eidos.data.RetrievalResult
import com.ar1325.eidos.data.HybridRetrievalResult
import com.ar1325.eidos.data.HybridRetrievalCandidate
import com.ar1325.eidos.data.LocalModelAssetVerification
import com.ar1325.eidos.data.EmbeddingIndexProgress
import com.ar1325.eidos.data.local.LearningProposalEntity
import com.ar1325.eidos.data.local.MemoryEntity
import com.ar1325.eidos.data.local.MemoryRelationshipEntity
import com.ar1325.eidos.data.local.RelationshipStatuses
import com.ar1325.eidos.data.local.SourceEntity
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal const val MAX_GRAPH_CANVAS_NODES = 80

internal enum class EidosDestination(val label: String, val marker: String) {
    HOME("Inicio", "⌂"),
    EXPLORE("Explorar", "◌"),
    SOURCES("Fuentes", "▤"),
    LEARNING("Aprendizaje", "✳"),
    CONVERSATION("Conversar", "···")
}

@Composable
internal fun EidosBottomNavigation(
    selected: EidosDestination,
    onSelect: (EidosDestination) -> Unit
) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        EidosDestination.entries.forEach { destination ->
            NavigationBarItem(
                selected = selected == destination,
                onClick = { onSelect(destination) },
                icon = { Text(destination.marker, style = MaterialTheme.typography.titleMedium) },
                label = { Text(destination.label, style = MaterialTheme.typography.labelSmall) }
            )
        }
    }
}

@Composable
internal fun EidosGraphScreen(
    memories: List<MemoryEntity>,
    relationships: List<MemoryRelationshipEntity>,
    hasMoreMemories: Boolean,
    onOpenMemory: (MemoryEntity) -> Unit,
    onManageConnections: (MemoryEntity) -> Unit
) {
    val graphMemories = remember(memories) { memories.filterNot { it.sensitive } }
    val visibleMemories = remember(graphMemories) { graphMemories.take(MAX_GRAPH_CANVAS_NODES) }
    val memoryById = graphMemories.associateBy { it.id }
    val visibleMemoryIds = remember(visibleMemories) { visibleMemories.map { it.id }.toSet() }
    val allEdges = relationships.filter {
        it.status != RelationshipStatuses.REJECTED &&
            memoryById.containsKey(it.fromMemoryId) &&
            memoryById.containsKey(it.toMemoryId)
    }
    val edges = remember(allEdges, visibleMemoryIds) {
        allEdges.filter { it.fromMemoryId in visibleMemoryIds && it.toMemoryId in visibleMemoryIds }
    }
    val confirmedColor = MaterialTheme.colorScheme.primary
    val proposedColor = MaterialTheme.colorScheme.tertiary
    var selectedMemoryId by remember(memories) { mutableStateOf<Long?>(null) }
    var zoom by remember(memories) { mutableFloatStateOf(1f) }
    var panOffset by remember(memories) { mutableStateOf(Offset.Zero) }
    val selectedMemory = graphMemories.firstOrNull { it.id == selectedMemoryId }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("MAPA COGNITIVO", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
        Text(
            "Explora tus recuerdos y las relaciones que los conectan.",
            style = MaterialTheme.typography.titleMedium
        )
        Text(
            graphMemories.size.toString() + " nodos · " + allEdges.size + " conexiones",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary
        )
        if (graphMemories.isEmpty()) {
            Text("Todavía no hay recuerdos para representar.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Surface(
                modifier = Modifier.fillMaxWidth().height(280.dp),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(visibleMemories) {
                            detectTapGestures { tap ->
                                val center = Offset(size.width / 2f, size.height / 2f)
                                val radius = minOf(size.width, size.height) * 0.34f
                                val positions = visibleMemories.mapIndexed { index, _ ->
                                    if (visibleMemories.size == 1) center
                                    else {
                                        val angle = -PI / 2.0 + (2.0 * PI * index / visibleMemories.size)
                                        Offset(
                                            center.x + cos(angle).toFloat() * radius,
                                            center.y + sin(angle).toFloat() * radius
                                        )
                                    }
                                }
                                val nearest = visibleMemories.indices.minByOrNull { index ->
                                    val point = positions[index]
                                    val transformed = Offset(
                                        center.x + (point.x - center.x) * zoom + panOffset.x,
                                        center.y + (point.y - center.y) * zoom + panOffset.y
                                    )
                                    (transformed - tap).getDistance()
                                }
                                if (nearest != null) {
                                    val point = positions[nearest]
                                    val transformed = Offset(
                                        center.x + (point.x - center.x) * zoom + panOffset.x,
                                        center.y + (point.y - center.y) * zoom + panOffset.y
                                    )
                                    if ((transformed - tap).getDistance() <= 30.dp.toPx()) {
                                        selectedMemoryId = visibleMemories[nearest].id
                                    }
                                }
                            }
                        }
                        .pointerInput(visibleMemories) {
                            detectTransformGestures { _, panChange, zoomChange, _ ->
                                zoom = (zoom * zoomChange).coerceIn(0.7f, 3f)
                                panOffset += panChange
                            }
                        }
                ) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val radius = minOf(size.width, size.height) * 0.34f
                    val positions = visibleMemories.mapIndexed { index, _ ->
                        if (visibleMemories.size == 1) center
                        else {
                            val angle = -PI / 2.0 + (2.0 * PI * index / visibleMemories.size)
                            Offset(
                                center.x + cos(angle).toFloat() * radius,
                                center.y + sin(angle).toFloat() * radius
                            )
                        }
                    }
                    fun transformed(point: Offset) = Offset(
                        center.x + (point.x - center.x) * zoom + panOffset.x,
                        center.y + (point.y - center.y) * zoom + panOffset.y
                    )
                    val indexById = visibleMemories.mapIndexed { index, memory -> memory.id to index }.toMap()
                    edges.forEach { edge ->
                        val from = positions[indexById[edge.fromMemoryId] ?: return@forEach]
                        val to = positions[indexById[edge.toMemoryId] ?: return@forEach]
                        drawLine(
                            color = if (edge.status == RelationshipStatuses.PROPOSED)
                                proposedColor.copy(alpha = 0.72f)
                            else confirmedColor.copy(alpha = 0.78f),
                            start = transformed(from),
                            end = transformed(to),
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round,
                            pathEffect = if (edge.status == RelationshipStatuses.PROPOSED)
                                PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 5.dp.toPx()))
                            else null
                        )
                    }
                    positions.forEachIndexed { index, point ->
                        val selected = visibleMemories[index].id == selectedMemoryId
                        val location = transformed(point)
                        if (selected) {
                            drawCircle(
                                color = confirmedColor.copy(alpha = 0.22f),
                                radius = 22.dp.toPx(),
                                center = location
                            )
                            drawCircle(
                                color = confirmedColor.copy(alpha = 0.95f),
                                radius = 11.dp.toPx(),
                                center = location,
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx())
                            )
                        } else {
                            drawCircle(
                                color = confirmedColor.copy(alpha = 0.16f),
                                radius = 15.dp.toPx(),
                                center = location
                            )
                        }
                        drawCircle(
                            color = confirmedColor,
                            radius = if (selected) 7.dp.toPx() else 6.dp.toPx(),
                            center = location
                        )
                    }
                }
            }
            if (hasMoreMemories) {
                Text(
                    "El mapa muestra los ${MAX_GRAPH_CANVAS_NODES} recuerdos no sensibles más recientes. " +
                        "Los demás siguen disponibles en Inicio.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Pellizca para ampliar · arrastra para mover · toca un nodo",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "${(zoom * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        zoom = 1f
                        panOffset = Offset.Zero
                    },
                    enabled = zoom != 1f || panOffset != Offset.Zero
                ) {
                    Text("Centrar mapa")
                }
                OutlinedButton(
                    onClick = { selectedMemoryId = null },
                    enabled = selectedMemory != null
                ) {
                    Text("Quitar selección")
                }
            }
            if (selectedMemory != null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Text("RECUERDO SELECCIONADO", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        Text(selectedMemory.title, style = MaterialTheme.typography.titleMedium)
                        if (selectedMemory.content.isNotBlank()) {
                            Text(
                                selectedMemory.content,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3
                            )
                        }
                        Text(
                            allEdges.count { it.fromMemoryId == selectedMemory.id || it.toMemoryId == selectedMemory.id }.toString() + " conexiones",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Button(onClick = { onManageConnections(selectedMemory) }) {
                            Text("Gestionar conexiones")
                        }
                        OutlinedButton(onClick = { onOpenMemory(selectedMemory) }) {
                            Text("Abrir recuerdo")
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Surface(Modifier.size(8.dp), shape = CircleShape, color = MaterialTheme.colorScheme.primary) {}
                    Text("Confirmada", style = MaterialTheme.typography.labelSmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Surface(Modifier.size(8.dp), shape = CircleShape, color = MaterialTheme.colorScheme.tertiary) {}
                    Text("Propuesta", style = MaterialTheme.typography.labelSmall)
                }
            }
            Text("RECUERDOS", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(graphMemories, key = { it.id }) { memory ->
                    val count = allEdges.count { it.fromMemoryId == memory.id || it.toMemoryId == memory.id }
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable {
                            selectedMemoryId = memory.id
                        },
                        colors = CardDefaults.cardColors(
                            containerColor = if (memory.id == selectedMemoryId)
                                MaterialTheme.colorScheme.surfaceVariant
                            else MaterialTheme.colorScheme.surface
                        )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(13.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(memory.title, style = MaterialTheme.typography.titleSmall)
                                Text(memory.memoryType.replace('_', ' ').uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            }
                            Text("$count vínculos", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
                if (allEdges.isNotEmpty()) {
                    item {
                        Text(
                            "RELACIONES REGISTRADAS",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    items(allEdges, key = { "edge-" + it.id }) { edge ->
                        val from = memoryById[edge.fromMemoryId]
                        val to = memoryById[edge.toMemoryId]
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                Modifier.fillMaxWidth().padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    (from?.title ?: "Recuerdo") + " → " + (to?.title ?: "Recuerdo"),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    edge.relationshipType.replace('_', ' ').lowercase() +
                                        if (edge.status == RelationshipStatuses.PROPOSED) " · PROPUESTA" else " · CONFIRMADA",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun EidosSourcesScreen(
    sources: androidx.paging.compose.LazyPagingItems<SourceEntity>,
    importing: Boolean,
    importSensitive: Boolean,
    onImportSensitiveChange: (Boolean) -> Unit,
    onImport: () -> Unit,
    onOpenSource: (SourceEntity) -> Unit,
    modelVerification: LocalModelAssetVerification?,
    modelImporting: Boolean,
    isIndexing: Boolean,
    indexProgress: EmbeddingIndexProgress?,
    onStartIndexing: () -> Unit,
    onCancelIndexing: () -> Unit,
    modelMessage: String?,
    modelError: String?,
    modelTesting: Boolean,
    modelTestMessage: String?,
    modelTestError: String?,
    onTestModel: () -> Unit,
    onChooseModel: () -> Unit,
    onChooseTokenizer: () -> Unit,
    onDownloadModel: () -> Unit,
    onDownloadTokenizer: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("BIBLIOTECA DE FUENTES", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
        Text("Documentos que alimentan tu memoria.", style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Importar como sensible", style = MaterialTheme.typography.bodyMedium)
                Text("No aparecerá en búsqueda ni en embeddings.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = importSensitive, onCheckedChange = onImportSensitiveChange)
        }
        Button(onClick = onImport, enabled = !importing) {
            Text(if (importing) "Importando…" else "Importar documento")
        }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("MOTOR SEMÁNTICO LOCAL", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                Text("Modelo y tokenizer instalados en el almacenamiento privado de EIDOS.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    when {
                        modelVerification?.isReady == true -> "Paquete verificado · listo para inicializar"
                        modelVerification == null -> "Comprobando archivos locales…"
                        else -> "Faltan archivos o alguno no coincide con su hash."
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (modelVerification?.isReady == true) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (modelVerification != null && !modelVerification.isReady) {
                    val missing = modelVerification.missingFiles
                    val mismatched = modelVerification.checksumMismatches
                    Text(
                        buildString {
                            if (missing.isNotEmpty()) append("Faltan: " + missing.joinToString() + ". ")
                            if (mismatched.isNotEmpty()) append("Hash incorrecto: " + mismatched.joinToString() + ".")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text("DESCARGA OFICIAL · ARCHIVOS FIJADOS POR REVISIÓN", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onDownloadModel, enabled = !modelImporting && !isIndexing) {
                        Text("Descargar ONNX · 118 MB")
                    }
                    OutlinedButton(onClick = onDownloadTokenizer, enabled = !modelImporting && !isIndexing) {
                        Text("Tokenizer · 17 MB")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onChooseModel, enabled = !modelImporting && !isIndexing) {
                        Text("Seleccionar ONNX")
                    }
                    OutlinedButton(onClick = onChooseTokenizer, enabled = !modelImporting && !isIndexing) {
                        Text("Seleccionar tokenizer")
                    }
                }
                if (modelVerification?.isReady == true && !isIndexing) {
                    Button(onClick = onStartIndexing, enabled = !modelImporting && !modelTesting) {
                        Text("Indexar recuerdos y documentos")
                    }
                }
                if (isIndexing) {
                    val progress = indexProgress
                    Text("Indexando en lotes pequeños…", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    if (progress != null) {
                        Text(
                            progress.memoriesIndexed.toString() + "/" + progress.memoriesTotal + " recuerdos · " +
                                progress.sourceChunksIndexed + "/" + progress.sourceChunksTotal + " fragmentos de documentos",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            progress.totalProcessed.toString() + "/" + progress.totalItems + " elementos procesados",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    OutlinedButton(onClick = onCancelIndexing) { Text("Cancelar indexado") }
                }
                if (modelImporting) {
                    Text("Verificando e instalando archivo…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                }
                if (!modelMessage.isNullOrBlank()) {
                    Text(modelMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                if (!modelError.isNullOrBlank()) {
                    Text(modelError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                if (modelVerification?.isReady == true) {
                    OutlinedButton(onClick = onTestModel, enabled = !modelImporting && !modelTesting && !isIndexing) {
                        Text(if (modelTesting) "Probando motor CPU…" else "Probar motor CPU")
                    }
                }
                if (!modelTestMessage.isNullOrBlank()) {
                    Text(modelTestMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                if (!modelTestError.isNullOrBlank()) {
                    Text(modelTestError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                Text(
                    "Las descargas se abren en el navegador del sistema desde la revisión oficial fijada. Al terminar, vuelve aquí, selecciona cada archivo desde Descargas y EIDOS verificará su SHA-256 antes de copiarlo al almacenamiento privado. La app no descarga archivos ni solicita permiso de Internet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (sources.itemCount == 0 && sources.loadState.refresh is LoadState.Loading) {
            Text("Cargando fuentes…", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else if (sources.itemCount == 0 && sources.loadState.refresh is LoadState.Error) {
            TextButton(onClick = { sources.retry() }) { Text("No se pudieron cargar las fuentes · Reintentar") }
        } else if (sources.itemCount == 0) {
            Text("Todavía no has importado fuentes.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(sources.itemCount) { index ->
                    sources[index]?.let { source ->
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable { onOpenSource(source) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(source.displayName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    source.ingestionStatus.uppercase() + " · " + (source.mimeType ?: source.sourceType),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                }
                when (sources.loadState.append) {
                    is LoadState.Loading -> item { Text("Cargando más fuentes…", modifier = Modifier.padding(12.dp)) }
                    is LoadState.Error -> item {
                        TextButton(onClick = { sources.retry() }) { Text("Reintentar carga de fuentes") }
                    }
                    else -> Unit
                }
            }
        }
    }
}

@Composable
internal fun EidosLearningScreen(
    proposals: List<LearningProposalEntity>,
    onAccept: (LearningProposalEntity) -> Unit,
    onReject: (LearningProposalEntity) -> Unit,
    onReviewDetails: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("APRENDIZAJE ASISTIDO", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
        Text("EIDOS propone. Tú decides.", style = MaterialTheme.typography.titleMedium)
        Text(
            "Aprobar o rechazar registra tu revisión; todavía no modifica automáticamente los recuerdos. La aplicación versionada de propuestas llegará en una fase posterior.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (proposals.isEmpty()) {
            Text("No hay propuestas pendientes.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                items(proposals, key = { it.id }) { proposal ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text(proposal.proposalType.replace('_', ' ').uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            Text(proposal.proposedValue, style = MaterialTheme.typography.titleSmall)
                            Text(proposal.rationale, style = MaterialTheme.typography.bodySmall)
                            Text("Evidencia: " + proposal.evidenceSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { onAccept(proposal) }) { Text("Registrar aprobación") }
                                OutlinedButton(onClick = { onReject(proposal) }) { Text("Rechazar") }
                            }
                        }
                    }
                }
            }
        }
        OutlinedButton(onClick = onReviewDetails) { Text("Revisar con opciones avanzadas") }
    }
}

@Composable
internal fun EidosConversationScreen(
    query: String,
    onQueryChange: (String) -> Unit,
    isSearching: Boolean,
    result: RetrievalResult?,
    hybridResult: HybridRetrievalResult?,
    hybridModeEnabled: Boolean,
    hybridAvailable: Boolean,
    onToggleHybridMode: () -> Unit,
    errorMessage: String?,
    onSearch: () -> Unit,
    onOpenMemory: (MemoryEntity) -> Unit,
    onOpenSource: (String) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("RECUPERACIÓN LOCAL", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
        Text("Encuentra recuerdos y fuentes conectadas.", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Buscar en tu memoria") },
            placeholder = { Text("Una idea, proyecto o palabra clave") },
            minLines = 1,
            maxLines = 2,
            shape = RoundedCornerShape(16.dp)
        )
        Button(
            onClick = onSearch,
            enabled = query.isNotBlank() && !isSearching,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (isSearching) "Buscando…" else "Buscar contexto")
        }
        if (hybridAvailable) {
            OutlinedButton(onClick = onToggleHybridMode, enabled = !isSearching) {
                Text(if (hybridModeEnabled) "Desactivar búsqueda híbrida" else "Probar búsqueda híbrida local")
            }
        }
        Text(
            if (hybridModeEnabled) {
                "Modo experimental: combina coincidencias FTS y embeddings locales mediante fusión de rankings. Conserva la evidencia y las fuentes; no genera respuestas."
            } else {
                "La búsqueda combina texto indexado, evidencia documental y conexiones registradas. Todavía no recupera sinónimos por significado."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!errorMessage.isNullOrBlank()) {
            Text(errorMessage, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        if (hybridResult != null) {
            Text(
                hybridResult.hits.size.toString() + " resultados fusionados · " +
                    hybridResult.sourceLinkedMemories.size + " evidencias · " +
                    hybridResult.relatedMemories.size + " conexiones",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )
            if (hybridResult.isEmpty) {
                Text("No encontramos coincidencias lexicales ni semánticas en el índice local.")
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    item {
                        Text("RESULTADOS HÍBRIDOS · RRF", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    }
                    items(hybridResult.hits, key = { it.candidate.stableKey }) { hit ->
                        when (val candidate = hit.candidate) {
                            is HybridRetrievalCandidate.MemoryHit -> {
                                Card(
                                    modifier = Modifier.fillMaxWidth().clickable { onOpenMemory(candidate.memory) },
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Text(candidate.memory.title, style = MaterialTheme.typography.titleSmall)
                                        Text(candidate.memory.content, style = MaterialTheme.typography.bodySmall, maxLines = 4, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(
                                            candidate.memory.memoryType.replace('_', ' ').uppercase() + " · " + candidate.memory.epistemicStatus.uppercase(),
                                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary
                                        )
                                        Text(
                                            "RRF " + "%.4f".format(hit.fusedScore) +
                                                " · " + (hit.lexicalRank?.let { "FTS #$it" } ?: "sin FTS") +
                                                " · " + (hit.semanticRank?.let { "SEM #$it" } ?: "sin SEM") +
                                                " · cos " + (hit.cosineSimilarity?.let { "%.3f".format(it) } ?: "—"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                            }
                            is HybridRetrievalCandidate.SourceHit -> {
                                Card(
                                    modifier = Modifier.fillMaxWidth().clickable { onOpenSource(candidate.source.chunk.sourceId) },
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Text(candidate.source.sourceName, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "FRAGMENTO " + (candidate.source.chunk.chunkIndex + 1) + " · CARACTERES " +
                                                candidate.source.chunk.charStart + "–" + candidate.source.chunk.charEnd,
                                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary
                                        )
                                        Text(candidate.source.chunk.content, style = MaterialTheme.typography.bodySmall, maxLines = 5)
                                        Text(
                                            "RRF " + "%.4f".format(hit.fusedScore) +
                                                " · " + (hit.lexicalRank?.let { "FTS #$it" } ?: "sin FTS") +
                                                " · " + (hit.semanticRank?.let { "SEM #$it" } ?: "sin SEM") +
                                                " · cos " + (hit.cosineSimilarity?.let { "%.3f".format(it) } ?: "—"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                        Text("Abrir fuente", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                    if (hybridResult.sourceLinkedMemories.isNotEmpty()) {
                        item { Text("RECUERDOS RESPALDADOS", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary) }
                        items(hybridResult.sourceLinkedMemories, key = { "hybrid-evidence-" + it.id }) { memory ->
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable { onOpenMemory(memory) },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) { Column(Modifier.padding(12.dp)) { Text(memory.title, style = MaterialTheme.typography.titleSmall) } }
                        }
                    }
                    if (hybridResult.relatedMemories.isNotEmpty()) {
                        item { Text("CONTEXTO DEL GRAFO", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary) }
                        items(hybridResult.relatedMemories, key = { "hybrid-related-" + it.id }) { memory ->
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable { onOpenMemory(memory) },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) { Column(Modifier.padding(12.dp)) { Text(memory.title, style = MaterialTheme.typography.titleSmall) } }
                        }
                    }
                    if (hybridResult.relationships.isNotEmpty()) {
                        item { Text("RELACIONES REGISTRADAS", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary) }
                        items(hybridResult.relationships, key = { "hybrid-edge-" + it.id }) { relationship ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        relationship.relationshipType.replace('_', ' ').lowercase() + " · " + relationship.status.uppercase(),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else if (result != null) {
            Text(
                result.memoryMatches.size.toString() + " recuerdos · " +
                    result.sourceMatches.size + " fragmentos · " +
                    result.relatedMemories.size + " conexiones",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )
            if (result.isEmpty) {
                Text("No encontramos coincidencias locales para esta búsqueda.")
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    if (result.memoryMatches.isNotEmpty()) {
                        item {
                            Text("RECUERDOS COINCIDENTES", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                        }
                        items(result.memoryMatches, key = { "memory-" + it.id }) { memory ->
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable { onOpenMemory(memory) },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text(memory.title, style = MaterialTheme.typography.titleSmall)
                                    if (memory.content.isNotBlank()) {
                                        Text(memory.content, style = MaterialTheme.typography.bodySmall, maxLines = 4, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(
                                        memory.memoryType.replace('_', ' ').uppercase() + " · " + memory.epistemicStatus.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }
                    }
                    if (result.sourceMatches.isNotEmpty()) {
                        item {
                            Text("FRAGMENTOS DE DOCUMENTOS", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                        }
                        items(result.sourceMatches, key = { "chunk-" + it.chunk.id }) { hit ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(hit.sourceName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "FRAGMENTO " + (hit.chunk.chunkIndex + 1) + " · CARACTERES " +
                                            hit.chunk.charStart + "–" + hit.chunk.charEnd,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                    Text(hit.chunk.content, style = MaterialTheme.typography.bodySmall, maxLines = 5)
                                    OutlinedButton(onClick = { onOpenSource(hit.chunk.sourceId) }) {
                                        Text("Abrir fuente")
                                    }
                                }
                            }
                        }
                    }
                    if (result.sourceLinkedMemories.isNotEmpty()) {
                        item {
                            Text("RECUERDOS RESPALDADOS POR ESTAS FUENTES", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                        }
                        items(result.sourceLinkedMemories, key = { "source-linked-" + it.id }) { memory ->
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable { onOpenMemory(memory) },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(memory.title, style = MaterialTheme.typography.titleSmall)
                                    Text("Vinculado mediante evidencia guardada", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                }
                            }
                        }
                    }
                    if (result.relatedMemories.isNotEmpty()) {
                        item {
                            Text("CONTEXTO DEL GRAFO", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                        }
                        items(result.relatedMemories, key = { "related-" + it.id }) { memory ->
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable { onOpenMemory(memory) },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(memory.title, style = MaterialTheme.typography.titleSmall)
                                    Text(memory.memoryType.replace('_', ' ').uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                }
                            }
                        }
                    }
                    if (result.relationships.isNotEmpty()) {
                        item {
                            Text("RELACIONES RECUPERADAS", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                        }
                        val titles = (result.memoryMatches + result.sourceLinkedMemories + result.relatedMemories).associateBy { it.id }
                        items(result.relationships, key = { "retrieval-edge-" + it.id }) { relationship ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        (titles[relationship.fromMemoryId]?.title ?: "Recuerdo") + " → " +
                                            (titles[relationship.toMemoryId]?.title ?: "Recuerdo"),
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        relationship.relationshipType.replace('_', ' ').lowercase() +
                                            " · " + relationship.status.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
