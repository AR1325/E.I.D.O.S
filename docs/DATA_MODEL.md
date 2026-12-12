# Modelo de datos

Contrato conceptual inicial; no representa migraciones implementadas. El esquema físico se dividirá en migraciones pequeñas y verificables.

## Principios
UUIDs, fechas UTC, claves foráneas, transacciones, procedencia preservada, contenido original separado de índices derivados y eliminación real cuando se solicite. Evitar duplicar innecesariamente texto sensible.

## Grupos de entidades
**Organización:** workspace, profile, domain, project.

**Fuente y memoria:** source, memory, memory_revision, memory_chunk.

**Conocimiento:** concept, entity, claim, claim_evidence.

**Grafo:** node, relationship, relationship_evidence.

**Experiencia y cognición:** experience, decision, observation, cognitive_pattern, profile_fact, learning_proposal, learning_feedback.

**Inferencia e integridad:** embedding, model_registry, inference_log, approval, audit_log, data_export, app_settings.

## Contrato esencial de Memory
id, workspace_id, memory_type, title, content_ref o contenido textual, normalized_content, source_id, epistemic_status, interpretation_confidence, created_at, recorded_at, valid_from, valid_to, current_revision_id y estado de eliminación cuando aplique.

interpretation_confidence expresa confianza en la extracción o interpretación, nunca probabilidad de verdad.

## Temporalidad bitemporal
Distinguir tiempo válido y tiempo de registro. Así puede consultarse qué se consideraba vigente en una fecha y cuándo EIDOS conoció una corrección.

## Revisiones
Guardar autor (user o system), motivo, fecha, contenido versionado y evidencia. Restaurar una versión crea una nueva revisión; nunca reescribe el historial.

## Índices
Índices por workspace, dominio, tipo, estado y fecha; por claves y tipo de relación; FTS5 para texto; vectores locales opcionales y hashes para deduplicación.

## Archivos
Los originales viven en almacenamiento privado, no como grandes BLOBs de SQLite. La base guarda metadatos, hash, MIME, tamaño, ruta relativa y estado de procesamiento.

## Integridad
Cada migración necesita versión, pruebas, preservación de datos, manejo de interrupción y posibilidad de reconstruir índices derivados.

## Primer esquema físico
Empezar solo con workspace, source, memory, memory_revision, memory_chunk y app_settings. Añadir conceptos, claims y relaciones cuando un flujo real los utilice. El resto es mapa de evolución, no obligación inmediata.
