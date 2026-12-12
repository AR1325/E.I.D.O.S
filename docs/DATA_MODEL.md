# Modelo de datos

Contrato conceptual y evolución del esquema físico Room. El esquema se amplía mediante migraciones pequeñas y verificables.

## Principios
UUIDs, fechas UTC, claves foráneas, transacciones, procedencia preservada, contenido original separado de índices derivados y eliminación real cuando se solicite. Evitar duplicar innecesariamente texto sensible.

## Grupos de entidades
**Organización:** workspace, profile, domain, project.

**Fuente y memoria:** source, source_chunk, memory, memory_revision.

**Conocimiento:** concept, entity, claim, claim_evidence.

**Grafo:** node, relationship, relationship_evidence.

**Experiencia y cognición:** experience, decision, observation, cognitive_pattern, profile_fact, learning_proposal, learning_feedback.

**Inferencia e integridad:** embedding, model_registry, inference_log, approval, audit_log, data_export, app_settings.

## Contrato esencial de Memory
id, workspace_id, memory_type, title, content_ref o contenido textual, normalized_content, source_id, epistemic_status, interpretation_confidence, created_at, recorded_at, valid_from, valid_to, current_revision_id y estado de eliminación cuando aplique.

interpretation_confidence expresa confianza en la extracción o interpretación, nunca probabilidad de verdad.

## Fuentes y fragmentos
La tabla sources conserva identidad, nombre visible, MIME, tamaño, URI de procedencia, SHA-256, ruta relativa privada y estado de ingesta. El original se copia al almacenamiento privado de la aplicación; no se guarda como BLOB de SQLite.

source_chunks conserva fragmentos extraídos con orden, contenido, offsets de caracteres dentro del texto extraído y fecha de creación. Cada fragmento pertenece a una fuente mediante clave foránea con borrado en cascada. El solapamiento entre fragmentos mejora el contexto local sin perder offsets rastreables.

Cada fragmento puede vincularse a un recuerdo mediante memory_evidence. El registro conserva sourceId, tipo de evidencia, excerpt y locator con el rango de caracteres, de forma que una respuesta futura pueda mostrar el pasaje y su documento original.

En la ingesta inicial solo se aceptan documentos de texto UTF-8 hasta 4 MiB. Los originales binarios (PDF/DOCX/imagen) requieren extractores específicos y no deben decodificarse como texto plano.

## Temporalidad bitemporal
Distinguir tiempo válido y tiempo de registro. Así puede consultarse qué se consideraba vigente en una fecha y cuándo EIDOS conoció una corrección.

## Revisiones
Guardar autor, motivo, fecha, contenido versionado y evidencia. Al editar, la revisión anterior cierra su intervalo con el inicio de validez de la nueva. Un guardado sin cambios no crea una revisión artificial.

## Integridad
Cada migración necesita versión, pruebas, preservación de datos, manejo de interrupción y posibilidad de reconstruir índices derivados.

## Esquema físico
- Room v2: workspaces, sources, memories, memory_revisions, memory_relationships, memory_evidence y app_settings.
- Room v3: añade sources.privatePath, sources.ingestionStatus y source_chunks.

La migración 1→2 preserva recuerdos antiguos, genera UUIDs y crea una revisión inicial. La migración 2→3 conserva fuentes existentes y las marca como pendientes de ingesta, dado que las fuentes anteriores no tenían una copia privada ni texto extraído.

## Pendiente
Conceptos, afirmaciones independientes, propuestas de aprendizaje y feedback, FTS5, exportación/restauración, borrado verificable de todos los derivados, cifrado sensible y embeddings locales.
