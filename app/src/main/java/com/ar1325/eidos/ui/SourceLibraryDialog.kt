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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ar1325.eidos.data.local.SourceEntity
import java.text.DateFormat
import java.util.Date

@Composable
fun SourceLibraryDialog(
    sources: LazyPagingItems<SourceEntity>,
    importing: Boolean,
    importSensitive: Boolean,
    onImportSensitiveChange: (Boolean) -> Unit,
    statusMessage: String?,
    errorMessage: String?,
    onImport: () -> Unit,
    onOpenSource: (SourceEntity) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Fuentes") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Los documentos se copian al almacenamiento privado de EIDOS. " +
                        "Toca una fuente para revisar sus fragmentos y vincularlos a recuerdos.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Importar como sensible", style = MaterialTheme.typography.bodySmall)
                        Text("Excluye el documento de búsqueda e indexación.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = importSensitive, onCheckedChange = onImportSensitiveChange)
                }
                TextButton(onClick = onImport, enabled = !importing) {
                    Text(if (importing) "Importando…" else "Importar documento")
                }
                statusMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                errorMessage?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (sources.itemCount == 0 && sources.loadState.refresh is LoadState.Loading) {
                    Text("Cargando fuentes…", style = MaterialTheme.typography.bodyMedium)
                } else if (sources.itemCount == 0 && sources.loadState.refresh is LoadState.Error) {
                    TextButton(onClick = { sources.retry() }) { Text("No se pudieron cargar las fuentes · Reintentar") }
                } else if (sources.itemCount == 0) {
                    Text(
                        "Todavía no hay documentos importados.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 330.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(sources.itemCount) { index ->
                            val source = sources[index] ?: return@items
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenSource(source) },
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surface
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(13.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(source.displayName, style = MaterialTheme.typography.titleSmall)
                                    if (source.sensitive) {
                                        Text("SENSIBLE · EXCLUIDA DE BÚSQUEDA", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                                    }
                                    Text(
                                        listOfNotNull(
                                            source.mimeType,
                                            source.sizeBytes?.let(::formatBytes),
                                            DateFormat.getDateInstance(DateFormat.MEDIUM)
                                                .format(Date(source.createdAt))
                                        ).joinToString(" · "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row {
                                        Text(
                                            if (source.ingestionStatus == "ready") {
                                                "TEXTO EXTRAÍDO"
                                            } else {
                                                "SIN TEXTO EXTRAÍBLE"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                when (sources.loadState.append) {
                    is LoadState.Loading -> Text("Cargando más fuentes…", style = MaterialTheme.typography.labelSmall)
                    is LoadState.Error -> TextButton(onClick = { sources.retry() }) { Text("Reintentar carga de fuentes") }
                    else -> Unit
                }
                Spacer(Modifier.size(2.dp))
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp)
    )
}

private fun formatBytes(bytes: Long): String = when {
    bytes < 1_024L -> bytes.toString() + " B"
    bytes < 1_048_576L -> String.format("%.1f KB", bytes / 1_024.0)
    else -> String.format("%.2f MB", bytes / 1_048_576.0)
}
