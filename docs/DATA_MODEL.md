# Modelo de datos

Contrato conceptual y evolución del esquema físico Room. Las migraciones deben ser pequeñas, explícitas y verificables.

## Principios

UUIDs estables, fechas UTC, claves foráneas, transacciones, procedencia preservada, contenido original separado de índices derivados y eliminación real cuando se solicite.

La clasificación sensible es una política de exclusión de procesamiento, no un sustituto del cifrado en reposo.

## Grupos de entidades

**Organización:** workspace, profile, domain, project.

**Fuente y memoria:** source, source_chunk, memory, memory_revision.

**Conocimiento:** concept, entity, claim, claim_evidence.

**Grafo:** node, relationship, relationship_evidence.

**Experiencia y cognición:** experience, decision, observation, cognitive_pattern, profile_fact, learning_proposal, learning_feedback.

**Inferencia e integridad:** embedding, model_registry, inference_log, approval, audit_log, data_export, app_settings.

## Memorias

Cada recuerdo conserva identificador estable, workspace, tipo, título, contenido normalizado, procedencia, estado epistémico, confianza de interpretación, tiempos de registro y validez, revisión actual, estado de eliminación y clasificación sensible.

La clasificación sensible excluye el recuerdo de:
- índices FTS;
- indexación y recuperación semántica;
- resultados de recuperación híbrida;
- expansión de recuerdos vinculados y vecinos del grafo.

La lista general de recuerdos sigue mostrando los registros al propietario para que pueda revisar y cambiar su clasificación.

## Fuentes y fragmentos

La tabla `sources` conserva nombre visible, MIME, tamaño, URI de procedencia, SHA-256, ruta relativa privada, estado de ingesta y clasificación sensible. Los originales se copian al almacenamiento privado; no se guardan como BLOBs de SQLite.

Los fragmentos se guardan con orden, contenido y offsets de caracteres dentro del texto extraído. Los registros de embeddings se invalidan al cambiar el contenido o al clasificar una fuente como sensible.

Las fuentes sensibles no se incorporan a FTS ni a la recuperación semántica. Si una fuente ya indexada se marca como sensible, se eliminan sus vectores y entradas FTS; también se limpian los excerpts de evidencia derivados de esa fuente.

## Eliminación de fuentes

La eliminación ejecuta dentro de una transacción:
1. Purgar evidencias que contienen excerpts de la fuente.
2. Eliminar el registro de la fuente.
3. Dejar que las claves foráneas eliminen fragmentos y embeddings asociados, y que los triggers retiren las entradas FTS.

Después de confirmar la transacción se elimina el original privado. Si la eliminación física falla, el archivo queda sin registro y la reconciliación de archivos huérfanos puede retirarlo más adelante.

Las relaciones de recuerdos y las memorias independientes no se eliminan por borrar una fuente.

## Revisiones y temporalidad

Distinguir tiempo válido y tiempo de registro. Las ediciones crean revisiones; la versión anterior cierra su intervalo de validez. Un guardado sin cambios no crea una revisión artificial.

## Esquema físico

- Room v2: workspace, sources, memories, revisions, relationships, evidence y settings.
- Room v3: rutas privadas, estado de ingesta y source_chunks.
- Room v4: learning_proposals.
- Room v5–v7: búsqueda FTS de recuerdos y fragmentos, con compatibilidad FTS4.
- Room v8: embeddings versionados para recuerdos y fragmentos e invalidación por triggers.
- Room v9: índices compuestos para lecturas paginadas de embeddings.
- Room v10: clasificación sensible de fuentes, reconstrucción de FTS sin contenido sensible e invalidación de embeddings de fuentes sensibles.

La cadena de migración v1→v10 preserva los recuerdos preexistentes y añade los nuevos campos con valores predeterminados compatibles.

## Pendiente

Conceptos y afirmaciones independientes, exportación/restauración, cifrado sensible en reposo, borrado verificable de copias exportadas y validación de integridad ante corrupción o interrupción.
