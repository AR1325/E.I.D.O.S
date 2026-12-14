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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import com.ar1325.eidos.data.local.MemoryEntity
import com.ar1325.eidos.data.local.MemoryRelationshipEntity
import com.ar1325.eidos.data.local.RelationshipStatuses
import com.ar1325.eidos.data.local.RelationshipTypes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow

@Composable
fun MemoryConnectionsDialog(
    currentMemory: MemoryEntity,
    memoryPagingFlow: Flow<PagingData<MemoryEntity>>,
    relationshipPagingFlow: Flow<PagingData<MemoryRelationshipEntity>>,
    errorMessage: String?,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onFindMemoryTitle: suspend (Long) -> String?,
    onRelationshipExists: suspend (Long, String) -> Boolean,
    onAddRelationship: (Long, String, String?) -> Unit,
    onReviewRelationship: (String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val memories = memoryPagingFlow.collectAsLazyPagingItems()
    val relationships = relationshipPagingFlow.collectAsLazyPagingItems()
    var selectedTargetId by remember(currentMemory.id) { mutableStateOf<Long?>(null) }
    var selectedTargetMemory by remember(currentMemory.id) { mutableStateOf<MemoryEntity?>(null) }
    var selectedType by remember(currentMemory.id) { mutableStateOf(RelationshipTypes.RELATED_TO) }
    var note by remember(currentMemory.id) { mutableStateOf("") }
    var targetMenuExpanded by remember { mutableStateOf(false) }
    var typeMenuExpanded by remember { mutableStateOf(false) }
    var relationshipExists by remember(currentMemory.id) { mutableStateOf(false) }
    var checkingRelationship by remember(currentMemory.id) { mutableStateOf(false) }
    var relationshipCheckError by remember(currentMemory.id) { mutableStateOf<String?>(null) }
    var relationshipCheckAttempt by remember(currentMemory.id) { mutableStateOf(0) }

    LaunchedEffect(selectedTargetId, selectedType, currentMemory.id, relationshipCheckAttempt) {
        val targetId = selectedTargetId
        if (targetId == null) {
            relationshipExists = false
            checkingRelationship = false
            relationshipCheckError = null
        } else {
            relationshipExists = false
            checkingRelationship = true
            relationshipCheckError = null
            try {
                relationshipExists = onRelationshipExists(targetId, selectedType)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                relationshipCheckError = error.message ?: "No se pudo comprobar si la conexión existe."
            } finally {
                checkingRelationship = false
            }
        }
    }

    val alreadyExists = selectedTargetId != null && relationshipExists
    val memoryRefreshState = memories.loadState.refresh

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

                when {
                    relationships.itemCount > 0 -> {
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 190.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(
                                count = relationships.itemCount,
                                key = { index ->
                                    relationships.peek(index)?.id ?: "relationship-placeholder-$index"
                                }
                            ) { index ->
                                relationships[index]?.let { relationship ->
                                    MemoryRelationshipCard(
                                        currentMemoryId = currentMemory.id,
                                        relationship = relationship,
                                        onFindMemoryTitle = onFindMemoryTitle,
                                        onReviewRelationship = onReviewRelationship
                                    )
                                }
                            }
                            if (relationships.loadState.append is LoadState.Loading) {
                                item { Text("Cargando más conexiones…", modifier = Modifier.padding(12.dp)) }
                            }
                            if (relationships.loadState.append is LoadState.Error) {
                                item {
                                    TextButton(onClick = { relationships.retry() }) {
                                        Text("Reintentar conexiones")
                                    }
                                }
                            }
                        }
                    }
                    relationships.loadState.refresh is LoadState.Loading -> {
                        Text("Cargando conexiones…", style = MaterialTheme.typography.bodyMedium)
                    }
                    relationships.loadState.refresh is LoadState.Error -> {
                        TextButton(onClick = { relationships.retry() }) {
                            Text("No se pudieron cargar las conexiones · Reintentar")
                        }
                    }
                    relationships.loadState.refresh is LoadState.NotLoading -> {
                        if (relationships.loadState.refresh.endOfPaginationReached) {
                            Text(
                                "Este recuerdo todavía no tiene conexiones.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text("Cargando conexiones…", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                Text("Nueva conexión", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Buscar recuerdo") }
                )
                TextButton(onClick = { targetMenuExpanded = true }) {
                    Text(selectedTargetMemory?.title ?: "Seleccionar recuerdo")
                }
                DropdownMenu(
                    expanded = targetMenuExpanded,
                    onDismissRequest = { targetMenuExpanded = false }
                ) {
                    LazyColumn(modifier = Modifier.heightIn(max = 260.dp)) {
                        items(
                            count = memories.itemCount,
                            key = { index -> memories.peek(index)?.id ?: "memory-placeholder-$index" }
                        ) { index ->
                            memories[index]?.takeIf { it.id != currentMemory.id }?.let { candidate ->
                                DropdownMenuItem(
                                    text = { Text(candidate.title) },
                                    onClick = {
                                        selectedTargetId = candidate.id
                                        selectedTargetMemory = candidate
                                        relationshipExists = false
                                        checkingRelationship = true
                                        relationshipCheckError = null
                                        targetMenuExpanded = false
                                    }
                                )
                            }
                        }
                        if (memories.itemCount == 0 && memoryRefreshState is LoadState.Loading) {
                            item { Text("Buscando recuerdos…", modifier = Modifier.padding(12.dp)) }
                        }
                        if (memories.itemCount == 0 && memoryRefreshState is LoadState.Error) {
                            item {
                                TextButton(onClick = { memories.retry() }) {
                                    Text("No se pudieron cargar los recuerdos · Reintentar")
                                }
                            }
                        }
                        if (memories.itemCount == 0 &&
                            memoryRefreshState is LoadState.NotLoading &&
                            memoryRefreshState.endOfPaginationReached
                        ) {
                            item { Text("No se encontraron recuerdos.", modifier = Modifier.padding(12.dp)) }
                        }
                        if (memories.itemCount == 1 &&
                            memories.peek(0)?.id == currentMemory.id &&
                            memoryRefreshState is LoadState.NotLoading &&
                            memoryRefreshState.endOfPaginationReached
                        ) {
                            item { Text("No hay otros recuerdos que coincidan.", modifier = Modifier.padding(12.dp)) }
                        }
                        if (memories.loadState.append is LoadState.Loading) {
                            item { Text("Cargando más recuerdos…", modifier = Modifier.padding(12.dp)) }
                        }
                        if (memories.loadState.append is LoadState.Error) {
                            item {
                                TextButton(onClick = { memories.retry() }) {
                                    Text("Reintentar")
                                }
                            }
                        }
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
                                relationshipExists = false
                                checkingRelationship = selectedTargetId != null
                                relationshipCheckError = null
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
                if (checkingRelationship) {
                    Text("Comprobando conexión…", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (alreadyExists) {
                    Text("Esta conexión ya existe.", color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall)
                }
                relationshipCheckError?.let {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = { relationshipCheckAttempt += 1 }) { Text("Reintentar") }
                    }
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
                enabled = selectedTargetId != null && !relationshipExists &&
                    !checkingRelationship && relationshipCheckError == null,
                onClick = {
                    val targetId = selectedTargetId ?: return@TextButton
                    onAddRelationship(targetId, selectedType, note.takeIf { it.isNotBlank() })
                    note = ""
                    selectedTargetId = null
                    selectedTargetMemory = null
                }
            ) {
                Text("Conectar")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp)
    )
}

@Composable
private fun MemoryRelationshipCard(
    currentMemoryId: Long,
    relationship: MemoryRelationshipEntity,
    onFindMemoryTitle: suspend (Long) -> String?,
    onReviewRelationship: (String, Boolean) -> Unit
) {
    val otherMemoryId = if (relationship.fromMemoryId == currentMemoryId) {
        relationship.toMemoryId
    } else {
        relationship.fromMemoryId
    }
    var otherMemoryTitle by remember(relationship.id, otherMemoryId) { mutableStateOf<String?>(null) }

    LaunchedEffect(relationship.id, otherMemoryId) {
        try {
            otherMemoryTitle = onFindMemoryTitle(otherMemoryId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            otherMemoryTitle = null
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                otherMemoryTitle ?: "Recuerdo #$otherMemoryId",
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
                    TextButton(onClick = { onReviewRelationship(relationship.id, true) }) {
                        Text("Aceptar")
                    }
                    TextButton(onClick = { onReviewRelationship(relationship.id, false) }) {
                        Text("Rechazar", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
