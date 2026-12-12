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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ar1325.eidos.data.local.MemoryEntity
import com.ar1325.eidos.data.local.MemoryRelationshipEntity
import com.ar1325.eidos.data.local.RelationshipStatuses
import com.ar1325.eidos.data.local.RelationshipTypes

@Composable
fun MemoryConnectionsDialog(
    currentMemory: MemoryEntity,
    memories: List<MemoryEntity>,
    relationships: List<MemoryRelationshipEntity>,
    errorMessage: String?,
    onAddRelationship: (Long, String, String?) -> Unit,
    onReviewRelationship: (String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTargetId by remember(currentMemory.id) { mutableStateOf<Long?>(null) }
    var selectedType by remember(currentMemory.id) {
        mutableStateOf(RelationshipTypes.RELATED_TO)
    }
    var note by remember(currentMemory.id) { mutableStateOf("") }
    var targetMenuExpanded by remember { mutableStateOf(false) }
    var typeMenuExpanded by remember { mutableStateOf(false) }

    val candidates = memories.filter { it.id != currentMemory.id }
    val selectedTarget = candidates.firstOrNull { it.id == selectedTargetId }
    val alreadyExists = selectedTargetId?.let { targetId ->
        relationships.any {
            it.fromMemoryId == currentMemory.id &&
                it.toMemoryId == targetId &&
                it.relationshipType == selectedType
        }
    } ?: false

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Conexiones") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    currentMemory.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.secondary
                )

                if (relationships.isEmpty()) {
                    Text(
                        "Este recuerdo todavía no tiene conexiones.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 220.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(relationships, key = { it.id }) { relationship ->
                            val otherId = if (relationship.fromMemoryId == currentMemory.id) {
                                relationship.toMemoryId
                            } else {
                                relationship.fromMemoryId
                            }
                            val otherMemory = memories.firstOrNull { it.id == otherId }
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surface
                                )
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        otherMemory?.title ?: "Recuerdo no disponible",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Spacer(Modifier.size(4.dp))
                                    Text(
                                        relationship.relationshipType.replace('_', ' '),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                    Text(
                                        relationship.status.uppercase() +
                                            if (relationship.createdBy == "system") " · PROPUESTA" else " · USUARIO",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    relationship.note?.takeIf { it.isNotBlank() }?.let {
                                        Spacer(Modifier.size(4.dp))
                                        Text(it, style = MaterialTheme.typography.bodySmall)
                                    }
                                    if (relationship.status == RelationshipStatuses.PROPOSED) {
                                        Row {
                                            TextButton(
                                                onClick = {
                                                    onReviewRelationship(relationship.id, true)
                                                }
                                            ) { Text("Aceptar") }
                                            TextButton(
                                                onClick = {
                                                    onReviewRelationship(relationship.id, false)
                                                }
                                            ) {
                                                Text(
                                                    "Rechazar",
                                                    color = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Text("Nueva conexión", style = MaterialTheme.typography.titleSmall)
                TextButton(onClick = { targetMenuExpanded = true }) {
                    Text(selectedTarget?.title ?: "Seleccionar recuerdo")
                }
                DropdownMenu(
                    expanded = targetMenuExpanded,
                    onDismissRequest = { targetMenuExpanded = false }
                ) {
                    candidates.forEach { candidate ->
                        DropdownMenuItem(
                            text = { Text(candidate.title) },
                            onClick = {
                                selectedTargetId = candidate.id
                                targetMenuExpanded = false
                            }
                        )
                    }
                }

                TextButton(onClick = { typeMenuExpanded = true }) {
                    Text(selectedType.replace('_', ' '))
                }
                DropdownMenu(
                    expanded = typeMenuExpanded,
                    onDismissRequest = { typeMenuExpanded = false }
                ) {
                    listOf(
                        RelationshipTypes.RELATED_TO,
                        RelationshipTypes.DERIVED_FROM,
                        RelationshipTypes.SUPPORTS,
                        RelationshipTypes.CONTRADICTS,
                        RelationshipTypes.PART_OF,
                        RelationshipTypes.DEPENDS_ON,
                        RelationshipTypes.CREATED_FROM,
                        RelationshipTypes.EXPERIENCED_BY,
                        RelationshipTypes.APPLIES_TO,
                        RelationshipTypes.EVOLVED_FROM
                    ).forEach { type ->
                        DropdownMenuItem(
                            text = { Text(type.replace('_', ' ')) },
                            onClick = {
                                selectedType = type
                                typeMenuExpanded = false
                            }
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Nota (opcional)") }
                )

                if (alreadyExists) {
                    Text(
                        "Esta conexión ya existe.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = selectedTargetId != null && !alreadyExists,
                onClick = {
                    val targetId = selectedTargetId ?: return@TextButton
                    onAddRelationship(targetId, selectedType, note.takeIf { it.isNotBlank() })
                    note = ""
                    selectedTargetId = null
                }
            ) {
                Text("Conectar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp)
    )
}
