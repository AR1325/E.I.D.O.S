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
Guardar autor (user o system), motivo, fecha, contenido versionado y evidencia. Restaurar una versión crea una nueva revisión; nunca reescribe el historial. Al editar una memoria, la revisión vigente anterior cierra su intervalo con el inicio de validez de la nueva; la nueva queda abierta. Un guardado sin cambios no genera una revisión artificial.

## Índices
Índices por workspace, dominio, tipo, estado y fecha; por claves y tipo de relación; FTS5 para texto; vectores locales opcionales y hashes para deduplicación.

## Archivos
Los originales viven en almacenamiento privado, no como grandes BLOBs de SQLite. La base guarda metadatos, hash, MIME, tamaño, ruta relativa y estado de procesamiento.

## Integridad
Cada migración necesita versión, pruebas, preservación de datos, manejo de interrupción y posibilidad de reconstruir índices derivados.

## Primer esquema físico: Room v2
La primera implementación física ya existe en Room:
- `workspaces`: espacios de memoria.
- `sources`: procedencia y metadatos de origen.
- `memories`: proyección actual con UUID estable, tipo, estado epistémico, confianza de interpretación, origen, marcas temporales y sensibilidad.
- `memory_revisions`: snapshots versionados con períodos de validez.
- `memory_relationships`: enlaces tipados entre recuerdos, con estado.
- `memory_evidence`: evidencia y localizadores vinculados a recuerdos y fuentes.
- `app_settings`: configuración local versionable.

La migración 1→2 conserva IDs, títulos, contenidos y fechas de los recuerdos existentes, genera UUIDs y crea una revisión inicial para cada registro. Cada edición posterior añade una revisión y cierra el intervalo de validez de la versión anterior dentro de la misma transacción; el repositorio de conocimiento valida los extremos de las relaciones y las fuentes de evidencia antes de persistirlas. Las relaciones sugeridas permanecen propuestas hasta su revisión. El borrado físico de un recuerdo elimina revisiones, relaciones y evidencias mediante claves foráneas en cascada; las fuentes quedan desvinculadas de forma segura.

Este esquema es una primera base, no el modelo cognitivo completo. Aún faltan fragmentos, conceptos, afirmaciones, propuestas de aprendizaje, feedback, embeddings, FTS5 y herramientas de exportación/restauración.
