package com.ar1325.eidos.ui

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ar1325.eidos.data.local.MemoryEntity
import com.ar1325.eidos.data.local.MemoryRelationshipEntity
import com.ar1325.eidos.data.local.RelationshipStatuses

@Composable
internal fun EidosGraphDialog(
    memories: List<MemoryEntity>,
    relationships: List<MemoryRelationshipEntity>,
    onOpenMemory: (MemoryEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val memoryById = memories.associateBy { it.id }
    val visibleRelationships = relationships.filter {
        it.status != RelationshipStatuses.REJECTED &&
            memoryById.containsKey(it.fromMemoryId) &&
            memoryById.containsKey(it.toMemoryId)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Explorar conexiones")
                Text(
                    memories.size.toString() + " recuerdos · " + visibleRelationships.size + " relaciones",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        },
        text = {
            if (memories.isEmpty()) {
                Text("Todavía no hay recuerdos que explorar.")
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 520.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    items(memories, key = { it.id }) { memory ->
                        val linked = visibleRelationships.filter {
                            it.fromMemoryId == memory.id || it.toMemoryId == memory.id
                        }
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable { onOpenMemory(memory) },
                            shape = RoundedCornerShape(15.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier.padding(13.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                    Surface(modifier = Modifier.size(9.dp), shape = CircleShape, color = MaterialTheme.colorScheme.primary) {}
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(memory.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text(memory.memoryType.replace('_', ' ').uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                    }
                                    Text(linked.size.toString(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                                }
                                if (linked.isEmpty()) {
                                    Text("Sin conexiones registradas", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else {
                                    linked.forEach { relationship ->
                                        val outgoing = relationship.fromMemoryId == memory.id
                                        val otherId = if (outgoing) relationship.toMemoryId else relationship.fromMemoryId
                                        val other = memoryById[otherId]
                                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                            Spacer(Modifier.size(18.dp))
                                            Text(if (outgoing) "↗" else "↙", color = MaterialTheme.colorScheme.primary)
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(other?.title ?: "Recuerdo no disponible", style = MaterialTheme.typography.bodySmall)
                                                Text(relationship.relationshipType.replace('_', ' '), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                            }
                                            if (relationship.status == RelationshipStatuses.PROPOSED) {
                                                Text("PROPUESTA", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp)
    )
}