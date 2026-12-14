# Estado de implementación

## EIDOS Android · Cognitive Memory Core

**Versión de aplicación:** 0.5.0-alpha09  
**Base de datos:** Room v10  
**Rama de trabajo:** `feature/semantic-engine-robustness`  
**PR activo:** [#9 · Stream semantic retrieval and harden embedding pagination](https://github.com/AR1325/E.I.D.O.S/pull/9)  
**Estado:** núcleo de memoria, ingesta de fuentes, clasificación sensible, embeddings locales opcionales y recuperación híbrida implementados. La recuperación semántica sigue siendo experimental hasta superar las mediciones de calidad y rendimiento en el Galaxy A55 físico.

## Implementado

- Kotlin, Jetpack Compose y Material 3.
- Room/SQLite local. El manifiesto no declara permiso `INTERNET`.
- Captura, edición, búsqueda y eliminación de recuerdos.
- Tipos, estados epistémicos, UUID estable, procedencia, marcas temporales e historial de revisiones.
- Clasificación sensible de recuerdos con exclusión de FTS y embeddings.
- Relaciones tipadas y propuestas con revisión explícita. La aceptación/rechazo registra el veredicto, pero todavía no aplica automáticamente cambios al recuerdo asociado.
- Importación de documentos UTF-8 al almacenamiento privado, hash SHA-256, deduplicación y fragmentación con offsets.
- Clasificación sensible de fuentes; los documentos clasificados quedan excluidos de FTS y embeddings, y no pueden generar nuevos excerpts de evidencia.
- Eliminación de fuentes con purga de evidencias, fragmentos, embeddings y el original privado.
- Reconciliación de archivos huérfanos antiguos al iniciar la aplicación.
- Biblioteca de fuentes y vinculación de fragmentos como evidencia.
- Índices FTS para recuerdos y fragmentos, con fallback FTS4.
- Embeddings versionados para recuerdos y fragmentos; invalidación de vectores cuando cambia contenido o sensibilidad.
- Instalación manual y verificada de multilingual-e5-small ONNX y tokenizer local. Los pesos no se incluyen en Git ni se descargan desde la app.
- Inferencia ONNX Runtime Android con proveedor CPU y tokenizer local.
- Reutilización de un proveedor ONNX a nivel de aplicación; creación/verificación del modelo fuera del hilo principal y descarga bajo presión de memoria.
- Indexación por lotes, cancelable e incremental; omite embeddings vigentes para el contenido y revisión actuales.
- Recuperación híbrida opcional: FTS + candidatos semánticos + fusión por ranking, evidencia y relaciones.
- Recuperación semántica paginada por clave, con memoria acotada y selección global top-K.
- Filtrado de recuerdos y fuentes sensibles durante indexación y recuperación.
- Búsqueda y ranking fuera del dispatcher principal.
- Índices compuestos Room para las consultas keyset.
- Lista principal de recuerdos paginada con 40 elementos por página y ventana máxima de 120 elementos retenidos.
- Biblioteca de fuentes paginada con 24 elementos por página y ventana máxima de 72 elementos retenidos.
- Selectores de destino de conexiones y evidencias con búsqueda FTS y Paging independiente, sin cargar la colección completa de recuerdos.
- Fragmentos de documentos cargados desde Room con Paging por fuente, 24 por página y ventana máxima de 72.
- Relaciones de un recuerdo paginadas con 20 elementos por página y una ventana máxima de 60; el contador y la comprobación de duplicados usan consultas escalares independientes.
- Canvas del grafo limitado a 80 nodos visibles; las relaciones del canvas se consultan solo para esos IDs, aunque las aristas todavía no tienen paginación propia.

## Base de datos y migraciones

La versión actual es Room v10. La cadena de migración implementada es v1→v2→v3→v4→v5→v6→v7→v8→v9→v10.

La migración v9→v10 añade `sources.sensitive`, reconstruye FTS para excluir fuentes sensibles y registra invalidación de embeddings y purga de excerpts/notas de evidencia derivados al cambiar esa clasificación. La migración histórica 6→7 mantiene su implementación compatible con esquemas anteriores a la columna sensible.

La CI exporta y verifica el esquema v10 generado por Room, y conserva el JSON como artefacto de Actions. El esquema generado todavía no se incorpora manualmente al repositorio; nunca debe fabricarse a mano.

## Privacidad: límites reales

La clasificación sensible es una exclusión de búsqueda y procesamiento. No cifra la base Room, los originales ni las revisiones. Exportación/restauración cifrada y protección de campos en reposo siguen pendientes.

La eliminación de fuentes purga los excerpts ligados, los fragmentos y sus derivados indexados. La eliminación física del original ocurre después de la transacción; si el borrado falla, el archivo huérfano se detecta en la reconciliación posterior. La limpieza aplica una antigüedad mínima para no borrar archivos temporales de importaciones concurrentes.

## Recuperación semántica: límites conocidos

- Las lecturas de embeddings utilizan páginas keyset y mantienen un top-K global acotado.
- La búsqueda exacta todavía recorre todos los vectores elegibles: coste O(N) en lectura y cálculo coseno.
- La indexación incremental evita recomputar embeddings vigentes.
- No se ha aprobado HNSW/ANN. Primero debe compararse con exact search para latencia, RAM y Recall@K.
- No hay mediciones de rendimiento ni de calidad en español tomadas en el Galaxy A55 físico.
- La síntesis de respuestas mediante un LLM local todavía no está implementada.
- La lista principal, la biblioteca de fuentes, los selectores, los fragmentos y la lista de relaciones por recuerdo usan Paging de Room.
- El canvas mantiene una ventana de 80 recuerdos recientes, pero las aristas del subgrafo visible aún se consultan en un solo flujo; un grafo muy denso puede producir una lista de relaciones grande.
- Las propuestas pendientes, las revisiones y la evidencia asociada a un recuerdo todavía se observan como listas completas. Son los siguientes candidatos a paginación si las mediciones muestran crecimiento relevante.

## Validación automatizada

El commit `ff7406a6d316615c3acba9a7b48db2e6400cc05e` pasó el workflow [Android CI #49395774256](https://github.com/AR1325/E.I.D.O.S/actions/runs/49395774256): pruebas unitarias, Android Lint, Detekt, compilación del APK debug, exportación/verificación del esquema Room v10, pruebas instrumentadas de migración, instalación y lanzamiento en emulador. Todos los pasos del job terminaron correctamente; se publicaron artefactos de diagnóstico, esquema y APK.

La aprobación de CI no sustituye la validación física. Pendiente en Galaxy A55:
- Carga en frío y tiempo hasta el primer embedding.
- Latencia p50/p95 de embedding y recuperación completa.
- Rendimiento con 100, 1.000, 5.000 y, si es viable, 10.000+ vectores.
- RAM pico y retenida, almacenamiento, temperatura, throttling y batería.
- Calidad en español mediante Recall@5/10, MRR@10 y nDCG@10.
- Verificación de que la sesión ONNX reutilizada se descarga correctamente al recibir presión de memoria.
- Prueba manual de clasificación sensible, eliminación de fuentes y recuperación de archivos huérfanos en el dispositivo.

El protocolo reproducible está en [SEMANTIC_RETRIEVAL_BENCHMARK.md](SEMANTIC_RETRIEVAL_BENCHMARK.md). El protocolo del futuro modelo generativo está en [DEVICE_BENCHMARK.md](DEVICE_BENCHMARK.md).

## Próximas tareas

1. Ejecutar benchmarks controlados y pruebas funcionales de privacidad en el Galaxy A55.
2. Revisar el artefacto JSON de Room v10 generado por CI y decidir si se versiona en Git como referencia de esquema.
3. Paginar aristas del grafo y diseñar carga de vecindarios bajo demanda para grafos grandes; evaluar también propuestas, revisiones y evidencia si crecen.
4. Comparar búsqueda exacta paginada frente a HNSW/ANN sin cambiar el motor por intuición.
5. Endurecer exportación/restauración y cifrado antes de incorporar síntesis generativa.
6. Añadir pruebas end-to-end con el modelo ONNX y tokenizer reales.
7. Completar evaluación de calidad de recuperación en español.
8. Reintroducir CodeQL cuando el extractor Java/Kotlin sea compatible con Kotlin 2.5.0; Detekt y Android Lint no lo sustituyen.

No declarar el motor semántico listo para producción ni iniciar la integración de un LLM generativo hasta superar las pruebas de integridad, privacidad, calidad y rendimiento en el dispositivo objetivo.
