# Estado de implementación

## EIDOS Android · Cognitive Memory Core

**Versión de aplicación:** 0.5.0-alpha09  
**Base de datos:** Room v9  
**Rama de trabajo:** `feature/semantic-engine-robustness`  
**PR activo:** [#9 · Stream semantic retrieval and harden embedding pagination](https://github.com/AR1325/E.I.D.O.S/pull/9)  
**Estado:** motor de memoria local, ingesta de fuentes, embeddings locales opcionales y recuperación híbrida implementados. La recuperación semántica sigue siendo experimental hasta superar las mediciones de calidad y rendimiento en el Galaxy A55.

## Implementado

- Kotlin, Jetpack Compose y Material 3.
- Room/SQLite local. El manifiesto no declara permiso `INTERNET`.
- Captura, edición, búsqueda y eliminación de recuerdos.
- Tipos y estados epistémicos, UUID estable, procedencia, marcas temporales e historial de revisiones.
- Intervalos de validez por revisión y relaciones tipadas.
- Propuestas de aprendizaje persistentes con revisión explícita.
- Importación de documentos de texto UTF-8 al almacenamiento privado, hash SHA-256, deduplicación y fragmentación con offsets de caracteres.
- Biblioteca de fuentes y vinculación de fragmentos como evidencia.
- Índices FTS para recuerdos y fragmentos de fuentes.
- Almacenamiento de embeddings versionados para recuerdos y fragmentos, con invalidación cuando cambia el contenido o se elimina la entidad.
- Instalación manual y verificada de los archivos locales del modelo multilingual-e5-small. Los pesos no se incluyen en Git ni se descargan automáticamente desde la aplicación.
- Inferencia ONNX Runtime Android con proveedor CPU, tokenizer local, normalización de vectores y liberación explícita de sesión.
- Indexación por lotes iniciada por el usuario, cancelable y con validación de que el contenido no haya cambiado durante la inferencia.
- Recuperación híbrida opcional: búsqueda léxica + candidatos semánticos + fusión por ranking, evidencia y relaciones.
- Recuperación semántica paginada por clave, con memoria acotada y selección global top-K entre recuerdos y fragmentos.
- Ranking de páginas fuera del dispatcher principal mediante `Dispatchers.Default`.
- Filtrado de recuerdos sensibles y de fuentes que no hayan terminado la ingesta.
- Índices compuestos Room para `(modelId, modelRevision, memoryId/chunkId)`, con migración v8→v9.

## Base de datos y migraciones

La versión actual es Room v9. La cadena de migración implementada es v1→v2→v3→v4→v5→v6→v7→v8→v9.

La migración v8→v9 reemplaza los índices de embeddings por índices compuestos que incluyen el identificador de entidad al final, para apoyar la lectura paginada estable. La prueba instrumentada verifica los índices y el filtrado de fuentes no listas.

**Pendiente de mantenimiento:** el repositorio todavía no contiene los JSON exportados de Room en `app/schemas/`, aunque KSP está configurado con `room.schemaLocation`. No se deben fabricar esos archivos a mano. La CI debe comprobar que Room los genere y conservar el resultado como artefacto; después deben incorporarse al control de versiones desde la salida generada real.

## Recuperación semántica: límites conocidos

- La lectura de embeddings está paginada y mantiene en memoria solo los mejores candidatos globales.
- El algoritmo todavía recorre todas las páginas de embeddings. Por tanto, reduce el pico de memoria, pero conserva un coste de lectura y ranking O(N) respecto al número de vectores.
- No se ha aprobado todavía HNSW ni otro índice ANN. Primero se debe comparar la búsqueda exacta con una alternativa aproximada usando el mismo corpus y medir latencia, RAM y Recall@K.
- No hay resultados de rendimiento medidos en el Galaxy A55 físico.
- La síntesis de respuestas mediante un LLM local todavía no está implementada.

## Validación

La CI del PR #9 ejecuta pruebas unitarias, compilación del APK debug, migraciones instrumentadas en emulador, instalación y lanzamiento. El estado debe consultarse en el workflow asociado al HEAD actual; no se debe declarar aprobado mientras siga ejecutándose.

Pendiente de validación física en Galaxy A55:
- Carga en frío y tiempo hasta el primer embedding.
- Latencia p50/p95 de embedding y recuperación completa.
- Rendimiento con 100, 1.000, 5.000 y, si es viable, 10.000+ vectores.
- RAM pico y retenida, almacenamiento, temperatura, throttling y batería.
- Calidad en español mediante Recall@5/10, MRR@10 y nDCG@10.

El protocolo reproducible está en [SEMANTIC_RETRIEVAL_BENCHMARK.md](SEMANTIC_RETRIEVAL_BENCHMARK.md). El protocolo del futuro modelo generativo está en [DEVICE_BENCHMARK.md](DEVICE_BENCHMARK.md).

## Próximas tareas

1. Cerrar la exportación y versionado de esquemas Room generados.
2. Ejecutar benchmarks controlados con corpus sintético y luego con datos de prueba en el Galaxy A55.
3. Comparar búsqueda exacta paginada frente a HNSW/ANN sin cambiar el motor por intuición.
4. Revisar ciclo de vida de borrado de fuentes y recuerdos, incluida la limpieza de originales, fragmentos, evidencias y embeddings.
5. Añadir pruebas end-to-end con el par ONNX + tokenizer real.
6. Diseñar exportación/restauración y protección de datos sensibles antes de incorporar síntesis generativa.

No declarar el motor semántico listo para producción ni iniciar la integración de un LLM generativo hasta superar las pruebas de integridad, privacidad, calidad y rendimiento en el dispositivo objetivo.
