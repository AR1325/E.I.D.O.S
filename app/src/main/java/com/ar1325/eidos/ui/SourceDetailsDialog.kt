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
fun SourceDetailsDialog(
    source: SourceEntity,
    chunkPagingFlow: Flow<PagingData<SourceChunkEntity>>,
    memoryPagingFlow: Flow<PagingData<MemoryEntity>>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    statusMessage: String?,
    errorMessage: String?,
    onAttachEvidence: (Long, SourceChunkEntity) -> Unit,
    onSetSensitive: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val chunks = chunkPagingFlow.collectAsLazyPagingItems()
    val memories = memoryPagingFlow.collectAsLazyPagingItems()
    var selectedMemoryId by remember(source.id) { mutableStateOf<Long?>(null) }
    var selectedMemoryItem by remember(source.id) { mutableStateOf<MemoryEntity?>(null) }
    var memoryMenuExpanded by remember { mutableStateOf(false) }
    var confirmingDelete by remember { mutableStateOf(false) }
    val memoryRefreshState = memories.loadState.refresh
    LaunchedEffect(source.id, memories.itemCount, selectedMemoryId) {
        if (selectedMemoryId == null && memories.itemCount > 0) {
            memories[0]?.let { firstMemory ->
                selectedMemoryId = firstMemory.id
                selectedMemoryItem = firstMemory
            }
        }
    }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(source.displayName) }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Fuente sensible", style = MaterialTheme.typography.bodyMedium)
                    Text("Se excluye de búsqueda e indexación semántica.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = source.sensitive, onCheckedChange = onSetSensitive)
            }
            Text(if (source.sensitive) "Fuente sensible: puedes consultarla aquí, pero no copiar fragmentos como evidencia de otros recuerdos."
                else "Cada fragmento conserva su rango de caracteres dentro del documento. Puedes adjuntarlo a un recuerdo como evidencia sin copiarlo manualmente.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(searchQuery, onSearchChange, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Buscar recuerdo de destino") })
            TextButton(onClick = { memoryMenuExpanded = true }) { Text("Destino · " + (selectedMemoryItem?.title ?: "Seleccionar recuerdo")) }
            DropdownMenu(expanded = memoryMenuExpanded, onDismissRequest = { memoryMenuExpanded = false }) {
                LazyColumn(Modifier.heightIn(max = 240.dp)) {
                    items(memories.itemCount) { index -> memories[index]?.let { memory ->
                        DropdownMenuItem(text = { Text(memory.title) }, onClick = {
                            selectedMemoryId = memory.id
                            selectedMemoryItem = memory
                            memoryMenuExpanded = false
                        })
                    } }
                    if (memories.itemCount == 0 && memoryRefreshState is LoadState.Loading) item {
                        Text("Buscando recuerdos…", Modifier.padding(12.dp))
                    }
                    if (memories.itemCount == 0 && memoryRefreshState is LoadState.Error) item {
                        TextButton(onClick = { memories.retry() }) { Text("No se pudieron cargar los recuerdos · Reintentar") }
                    }
                    if (memories.itemCount == 0 && memoryRefreshState is LoadState.NotLoading && memoryRefreshState.endOfPaginationReached) item {
                        Text("No hay recuerdos disponibles.", Modifier.padding(12.dp))
                    }
                    if (memories.loadState.append is LoadState.Loading) item { Text("Cargando más recuerdos…", Modifier.padding(12.dp)) }
                    if (memories.loadState.append is LoadState.Error) item { TextButton(onClick = { memories.retry() }) { Text("Reintentar") } }
                }
            }
            statusMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            errorMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            if (chunks.itemCount == 0) {
                when (val refresh = chunks.loadState.refresh) {
                    is LoadState.Loading -> Text("Cargando fragmentos…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    is LoadState.Error -> TextButton(onClick = { chunks.retry() }) {
                        Text("No se pudieron cargar los fragmentos · Reintentar")
                    }
                    is LoadState.NotLoading -> {
                        if (refresh.endOfPaginationReached) {
                            Text("Este documento no contiene texto extraíble.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            Text("Cargando fragmentos…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            } else LazyColumn(Modifier.heightIn(max = 340.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(chunks.itemCount) { index -> chunks[index]?.let { chunk ->
                    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Row {
                                Text("FRAGMENTO " + (chunk.chunkIndex + 1), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                                Spacer(Modifier.weight(1f))
                                Text(chunk.charStart.toString() + "–" + chunk.charEnd, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(chunk.content, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 7)
                            TextButton(onClick = { selectedMemoryId?.let { onAttachEvidence(it, chunk) } }, enabled = selectedMemoryId != null && !source.sensitive) { Text("Vincular como evidencia") }
                        }
                    }
                } }
                if (chunks.loadState.append is LoadState.Loading) item { Text("Cargando más fragmentos…", Modifier.padding(12.dp)) }
                if (chunks.loadState.append is LoadState.Error) item { TextButton(onClick = { chunks.retry() }) { Text("Reintentar fragmentos") } }
            }
            Spacer(Modifier.size(2.dp))
        }
    }, confirmButton = {
        Row {
            TextButton(onClick = { confirmingDelete = true }) { Text("Eliminar fuente", color = MaterialTheme.colorScheme.error) }
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        }
    }, containerColor = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(24.dp))
    if (confirmingDelete) AlertDialog(onDismissRequest = { confirmingDelete = false }, title = { Text("Eliminar fuente") },
        text = { Text("Se eliminarán el original privado, fragmentos, evidencias e índices derivados. Esta acción no se puede deshacer.") },
        confirmButton = { TextButton(onClick = { confirmingDelete = false; onDelete() }) { Text("Eliminar definitivamente", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { confirmingDelete = false }) { Text("Cancelar") } })
}
