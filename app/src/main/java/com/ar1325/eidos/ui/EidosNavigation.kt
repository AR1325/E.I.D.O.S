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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import com.ar1325.eidos.data.RetrievalResult
import com.ar1325.eidos.data.local.LearningProposalEntity
import com.ar1325.eidos.data.local.MemoryEntity
import com.ar1325.eidos.data.local.MemoryRelationshipEntity
import com.ar1325.eidos.data.local.RelationshipStatuses
import com.ar1325.eidos.data.local.SourceEntity
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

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
    onOpenMemory: (MemoryEntity) -> Unit
) {
    val memoryById = memories.associateBy { it.id }
    val edges = relationships.filter {
        it.status != RelationshipStatuses.REJECTED &&
            memoryById.containsKey(it.fromMemoryId) &&
            memoryById.containsKey(it.toMemoryId)
    }
    val confirmedColor = MaterialTheme.colorScheme.primary
    val proposedColor = MaterialTheme.colorScheme.tertiary
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("MAPA COGNITIVO", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
        Text(
            "Una estructura construida con tus recuerdos y sus relaciones.",
            style = MaterialTheme.typography.titleMedium
        )
        Text(
            memories.size.toString() + " nodos · " + edges.size + " conexiones",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary
        )
        if (memories.isEmpty()) {
            Text("Todavía no hay recuerdos para representar.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Box(
                modifier = Modifier.fillMaxWidth().height(260.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val count = memories.size
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val radius = minOf(size.width, size.height) * 0.34f
                    val positions = memories.mapIndexed { index, memory ->
                        if (count == 1) center
                        else {
                            val angle = -PI / 2.0 + (2.0 * PI * index / count)
                            Offset(
                                center.x + cos(angle).toFloat() * radius,
                                center.y + sin(angle).toFloat() * radius
                            )
                        }
                    }
                    val indexById = memories.mapIndexed { index, memory -> memory.id to index }.toMap()
                    edges.forEach { edge ->
                        val from = positions[indexById[edge.fromMemoryId] ?: return@forEach]
                        val to = positions[indexById[edge.toMemoryId] ?: return@forEach]
                        drawLine(
                            color = if (edge.status == RelationshipStatuses.PROPOSED)
                                proposedColor.copy(alpha = 0.65f)
                            else confirmedColor.copy(alpha = 0.72f),
                            start = from,
                            end = to,
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round,
                            pathEffect = if (edge.status == RelationshipStatuses.PROPOSED)
                                PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 5.dp.toPx()))
                            else null
                        )
                    }
                    positions.forEachIndexed { index, point ->
                        drawCircle(
                            color = confirmedColor.copy(alpha = 0.16f),
                            radius = 15.dp.toPx(),
                            center = point
                        )
                        drawCircle(
                            color = confirmedColor,
                            radius = 6.dp.toPx(),
                            center = point
                        )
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
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(memories, key = { it.id }) { memory ->
                    val count = edges.count { it.fromMemoryId == memory.id || it.toMemoryId == memory.id }
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { onOpenMemory(memory) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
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
                if (edges.isNotEmpty()) {
                    item {
                        Text(
                            "RELACIONES REGISTRADAS",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    items(edges, key = { "edge-" + it.id }) { edge ->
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
    sources: List<SourceEntity>,
    importing: Boolean,
    onImport: () -> Unit,
    onOpenSource: (SourceEntity) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("BIBLIOTECA DE FUENTES", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
        Text("Documentos que alimentan tu memoria.", style = MaterialTheme.typography.titleMedium)
        Button(onClick = onImport, enabled = !importing) {
            Text(if (importing) "Importando…" else "Importar documento")
        }
        if (sources.isEmpty()) {
            Text("Todavía no has importado fuentes.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(sources, key = { it.id }) { source ->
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
        if (proposals.isEmpty()) {
            Text("No hay propuestas pendientes.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                items(proposals, key = { it.id }) { proposal ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text(proposal.proposalType.replace('_', ' ').uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            Text(proposal.proposedValue, style = MaterialTheme.typography.titleSmall)
                            Text(proposal.rationale, style = MaterialTheme.typography.bodySmall)
                            Text("Evidencia: " + proposal.evidenceSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { onAccept(proposal) }) { Text("Aceptar") }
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
        Text(
            "La búsqueda combina texto indexado, evidencia documental y conexiones registradas. Todavía no genera respuestas ni recupera sinónimos por significado.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!errorMessage.isNullOrBlank()) {
            Text(errorMessage, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        if (result != null) {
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
