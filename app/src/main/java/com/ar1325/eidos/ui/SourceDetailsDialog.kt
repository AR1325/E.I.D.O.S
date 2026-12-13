package com.ar1325.eidos.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ar1325.eidos.data.local.MemoryEntity
import com.ar1325.eidos.data.local.SourceChunkEntity
import com.ar1325.eidos.data.local.SourceEntity

@Composable
fun SourceDetailsDialog(
    source: SourceEntity,
    chunks: List<SourceChunkEntity>,
    memories: List<MemoryEntity>,
    statusMessage: String?,
    errorMessage: String?,
    onAttachEvidence: (Long, SourceChunkEntity) -> Unit,
    onSetSensitive: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedMemoryId by remember(source.id) {
        mutableStateOf<Long?>(memories.firstOrNull()?.id)
    }
    var memoryMenuExpanded by remember { mutableStateOf(false) }
    var confirmingDelete by remember { mutableStateOf(false) }
    val selectedMemory = memories.firstOrNull { it.id == selectedMemoryId }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(source.displayName) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Fuente sensible", style = MaterialTheme.typography.bodyMedium)
                        Text("Se excluye de búsqueda e indexación semántica.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = source.sensitive, onCheckedChange = onSetSensitive)
                }
                Text(
                    if (source.sensitive) {
                        "Fuente sensible: puedes consultarla aquí, pero no copiar fragmentos como evidencia de otros recuerdos."
                    } else {
                        "Cada fragmento conserva su rango de caracteres dentro del documento. " +
                            "Puedes adjuntarlo a un recuerdo como evidencia sin copiarlo manualmente."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (memories.isEmpty()) {
                    Text("Primero crea un recuerdo para poder vincular evidencia.")
                } else {
                    TextButton(onClick = { memoryMenuExpanded = true }) {
                        Text("Destino · " + (selectedMemory?.title ?: "Seleccionar recuerdo"))
                    }
                    DropdownMenu(
                        expanded = memoryMenuExpanded,
                        onDismissRequest = { memoryMenuExpanded = false }
                    ) {
                        memories.forEach { memory ->
                            DropdownMenuItem(
                                text = { Text(memory.title) },
                                onClick = {
                                    selectedMemoryId = memory.id
                                    memoryMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                statusMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                errorMessage?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                if (chunks.isEmpty()) {
                    Text(
                        "Este documento no contiene texto extraíble.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 380.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(chunks, key = { it.id }) { chunk ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surface
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(13.dp),
                                    verticalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Row {
                                        Text(
                                            "FRAGMENTO " + (chunk.chunkIndex + 1),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                        Spacer(Modifier.weight(1f))
                                        Text(
                                            chunk.charStart.toString() + "–" + chunk.charEnd,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        chunk.content,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 7
                                    )
                                    TextButton(
                                        onClick = {
                                            selectedMemoryId?.let { onAttachEvidence(it, chunk) }
                                        },
                                        enabled = selectedMemoryId != null && !source.sensitive
                                    ) {
                                        Text("Vincular como evidencia")
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.size(2.dp))
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = { confirmingDelete = true }) { Text("Eliminar fuente", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text("Cerrar") }
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp)
    )
    if (confirmingDelete) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text("Eliminar fuente") },
            text = { Text("Se eliminarán el original privado, fragmentos, evidencias e índices derivados. Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(onClick = { confirmingDelete = false; onDelete() }) {
                    Text("Eliminar definitivamente", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmingDelete = false }) { Text("Cancelar") } }
        )
    }
}
