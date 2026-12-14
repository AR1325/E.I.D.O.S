package com.ar1325.eidos.ui
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import com.ar1325.eidos.data.local.*
import kotlinx.coroutines.flow.Flow

@Composable
fun MemoryConnectionsDialog(
    currentMemory: MemoryEntity,
    memoryPagingFlow: Flow<PagingData<MemoryEntity>>,
    relatedMemories: List<MemoryEntity>,
    relationships: List<MemoryRelationshipEntity>,
    errorMessage: String?,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onAddRelationship: (Long, String, String?) -> Unit,
    onReviewRelationship: (String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val memories = memoryPagingFlow.collectAsLazyPagingItems()
    var selectedTargetId by remember(currentMemory.id) { mutableStateOf<Long?>(null) }
    var selectedTargetMemory by remember(currentMemory.id) { mutableStateOf<MemoryEntity?>(null) }
    var selectedType by remember(currentMemory.id) { mutableStateOf(RelationshipTypes.RELATED_TO) }
    var note by remember(currentMemory.id) { mutableStateOf("") }
    var targetMenuExpanded by remember { mutableStateOf(false) }
    var typeMenuExpanded by remember { mutableStateOf(false) }
    val memoryRefreshState = memories.loadState.refresh
    val alreadyExists = selectedTargetId?.let { id -> relationships.any {
        it.fromMemoryId == currentMemory.id && it.toMemoryId == id && it.relationshipType == selectedType
    } } ?: false
    val relatedById = remember(relatedMemories) { relatedMemories.associateBy { it.id } }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Conexiones") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(currentMemory.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
            if (relationships.isEmpty()) Text("Este recuerdo todavía no tiene conexiones.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            else LazyColumn(Modifier.heightIn(max = 190.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(relationships, key = { it.id }) { relationship ->
                    val otherId = if (relationship.fromMemoryId == currentMemory.id) relationship.toMemoryId else relationship.fromMemoryId
                    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.padding(12.dp)) {
                            Text(relatedById[otherId]?.title ?: "Recuerdo #$otherId", style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.size(4.dp))
                            Text(relationship.relationshipType.replace('_',' '), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                            Text(relationship.status.uppercase() + if (relationship.createdBy == "system") " · PROPUESTA" else " · USUARIO", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            relationship.note?.takeIf { it.isNotBlank() }?.let { Spacer(Modifier.size(4.dp)); Text(it, style = MaterialTheme.typography.bodySmall) }
                            if (relationship.status == RelationshipStatuses.PROPOSED) Row {
                                TextButton(onClick = { onReviewRelationship(relationship.id, true) }) { Text("Aceptar") }
                                TextButton(onClick = { onReviewRelationship(relationship.id, false) }) { Text("Rechazar", color = MaterialTheme.colorScheme.error) }
                            }
                        }
                    }
                }
            }
            Text("Nueva conexión", style = MaterialTheme.typography.titleSmall)
            OutlinedTextField(searchQuery, onSearchChange, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Buscar recuerdo") })
            TextButton(onClick = { targetMenuExpanded = true }) { Text(selectedTargetMemory?.title ?: "Seleccionar recuerdo") }
            DropdownMenu(expanded = targetMenuExpanded, onDismissRequest = { targetMenuExpanded = false }) {
                LazyColumn(Modifier.heightIn(max = 260.dp)) {
                    items(memories.itemCount) { index -> memories[index]?.takeIf { it.id != currentMemory.id }?.let { candidate ->
                        DropdownMenuItem(text = { Text(candidate.title) }, onClick = {
                            selectedTargetId = candidate.id
                            selectedTargetMemory = candidate
                            targetMenuExpanded = false
                        })
                    } }
                    if (memories.itemCount == 0 && memoryRefreshState is LoadState.Loading) item {
                        Text("Buscando recuerdos…", Modifier.padding(12.dp))
                    }
                    if (memories.itemCount == 0 && memoryRefreshState is LoadState.Error) item {
                        TextButton(onClick = { memories.retry() }) { Text("No se pudieron cargar los recuerdos · Reintentar") }
                    }
                    if (memories.itemCount == 0 && memoryRefreshState is LoadState.NotLoading && memoryRefreshState.endOfPaginationReached) item {
                        Text("No se encontraron recuerdos.", Modifier.padding(12.dp))
                    }
                    if (memories.loadState.append is LoadState.Loading) item { Text("Cargando más recuerdos…", Modifier.padding(12.dp)) }
                    if (memories.loadState.append is LoadState.Error) item { TextButton(onClick = { memories.retry() }) { Text("Reintentar") } }
                }
            }
            TextButton(onClick = { typeMenuExpanded = true }) { Text(selectedType.replace('_',' ')) }
            DropdownMenu(expanded = typeMenuExpanded, onDismissRequest = { typeMenuExpanded = false }) {
                listOf(RelationshipTypes.RELATED_TO, RelationshipTypes.DERIVED_FROM, RelationshipTypes.SUPPORTS, RelationshipTypes.CONTRADICTS, RelationshipTypes.PART_OF, RelationshipTypes.DEPENDS_ON, RelationshipTypes.CREATED_FROM, RelationshipTypes.EXPERIENCED_BY, RelationshipTypes.APPLIES_TO, RelationshipTypes.EVOLVED_FROM).forEach { type ->
                    DropdownMenuItem(text = { Text(type.replace('_',' ')) }, onClick = { selectedType = type; typeMenuExpanded = false })
                }
            }
            OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Nota (opcional)") })
            if (alreadyExists) Text("Esta conexión ya existe.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            if (!errorMessage.isNullOrBlank()) Text(errorMessage, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }, confirmButton = {
        TextButton(enabled = selectedTargetId != null && !alreadyExists, onClick = {
            val id = selectedTargetId ?: return@TextButton
            onAddRelationship(id, selectedType, note.takeIf { it.isNotBlank() }); note = ""; selectedTargetId = null; selectedTargetMemory = null
        }) { Text("Conectar") }
    }, dismissButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } }, containerColor = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(24.dp))
}
