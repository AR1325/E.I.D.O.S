# Estado de implementación

## Android Foundation + Cognitive Memory Core

**Rama:** feature/android-foundation  
**Versión preparada:** 0.4.0-alpha06  
**Estado:** ingesta inicial de documentos de texto, vinculación de fragmentos como evidencia y persistencia de propuestas de aprendizaje implementadas sobre Room v4. La CI del nuevo HEAD y la validación en Galaxy A55 siguen pendientes.

### Implementado
- Kotlin, Jetpack Compose y Material 3.
- Room/SQLite local; el manifiesto no declara permiso INTERNET.
- Gradle Wrapper oficial 9.6.0.
- Captura, edición, búsqueda y eliminación de recuerdos.
- Tipos y estados epistémicos.
- UUID estable, procedencia, marcas temporales e historial de revisiones.
- Intervalos de validez por revisión, cerrados transaccionalmente al editar.
- Relaciones tipadas y propuestas que requieren revisión.
- Selector Android OpenDocument para archivos de texto.
- Copia del documento original al almacenamiento privado de la aplicación.
- Metadatos de origen, ruta privada relativa, MIME, tamaño y SHA-256.
- Extracción UTF-8 con rechazo de contenido binario y límite de 4 MiB.
- Fragmentos con índices y offsets de caracteres que apuntan al texto extraído.
- Deduplicación por hash.
- Biblioteca de fuentes y lectura de fragmentos.
- Vinculación de un fragmento a un recuerdo como evidencia, conservando sourceId y el rango de caracteres.
- Pruebas unitarias del chunker, deduplicación y referencias de evidencia.
- Propuestas de aprendizaje persistentes con tipo, valor sugerido, justificación, resumen de evidencia y confianza opcional.
- Revisión explícita de propuestas: aceptar, rechazar o corregir; las correcciones requieren nota y una propuesta solo puede revisarse una vez.
- Las propuestas asociadas a un recuerdo respetan su ciclo de vida mediante clave foránea con borrado en cascada.

### Formatos de ingesta inicial
TXT, Markdown, CSV, JSON, XML, HTML, YAML, LOG y PROPERTIES cuando el proveedor entrega texto UTF-8. No se intenta interpretar formatos binarios como texto plano.

### Migración
Room v1→v2 conserva los recuerdos y crea revisiones iniciales. Room v2→v3 añade la ruta privada y estado de ingesta a las fuentes, además de source_chunks. Room v3→v4 añade learning_proposals e índices de revisión. La prueba instrumentada recorre la cadena desde v1 a v4 y comprueba recuerdos, fuentes, fragmentos y revisión de una propuesta. No se declara aprobada hasta que la CI la ejecute correctamente.

### Validación
- Las ejecuciones anteriores confirmaron builds y pruebas unitarias en commits previos.
- Alpha05 está pendiente de completar su propia CI, incluida la migración instrumentada.
- Prueba en Galaxy A55 todavía pendiente.

### Pendiente
1. Validar la migración 1→2→3 y la importación en emulador.
2. Probar en Galaxy A55 selección, copia, extracción, deduplicación y persistencia.
3. Añadir extracción de PDF/DOCX y OCR después de contar con pruebas específicas.
4. Incorporar FTS5 y consultas por fuente/fragmento.
5. Añadir eliminación de fuentes con limpieza de originales y fragmentos.
6. Implementar exportación/restauración y cifrado sensible.
7. Añadir interfaz para revisar propuestas y registrar feedback contextual.

### No implementado
- PDF, DOCX, XLSX y OCR.
- FTS5 y búsqueda semántica.
- Embeddings y motor LLM local.
- Cifrado de campos sensibles y exportación/restauración.

No declarar la fase completa hasta superar CI, prueba de migración e instalación en el dispositivo objetivo.
