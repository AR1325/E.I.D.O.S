# Estado de implementación

## Android Foundation + Cognitive Memory Core

**Rama:** feature/android-foundation  
**Versión preparada:** 0.4.0-alpha05  
**Estado:** ingesta inicial de documentos de texto añadida sobre Room v3. La CI completa y la validación en Galaxy A55 siguen pendientes.

### Implementado
- Kotlin, Jetpack Compose y Material 3.
- Room/SQLite local; el manifiesto no declara permiso INTERNET.
- Gradle Wrapper oficial 9.6.0.
- Captura, edición, búsqueda y eliminación de recuerdos.
- Tipos y estados epistémicos.
- UUID estable, procedencia, marcas temporales e historial de revisiones.
- Intervalos de validez por revisión, cerrados transaccionalmente al editar.
- Relaciones tipadas y propuestas que requieren revisión.
- Entidades de fuentes y evidencias.
- Selector Android OpenDocument para archivos de texto.
- Copia del documento original al almacenamiento privado de la aplicación.
- Metadatos de origen, ruta privada relativa, MIME, tamaño y SHA-256.
- Extracción UTF-8 con rechazo de contenido binario y límite de 4 MiB.
- Fragmentos con índices y offsets de caracteres que apuntan al texto extraído.
- Deduplicación por hash.
- Visor de biblioteca de fuentes.
- Pruebas unitarias del chunker y la deduplicación.

### Formatos de ingesta inicial
TXT, Markdown, CSV, JSON, XML, HTML, YAML, LOG y PROPERTIES cuando el proveedor entrega texto UTF-8. No se intenta interpretar formatos binarios como texto plano.

### Migración
Room v1→v2 conserva los recuerdos y crea revisiones iniciales. Room v2→v3 añade la ruta privada y estado de ingesta a las fuentes, además de source_chunks. La prueba instrumentada recorre la cadena desde v1 hasta el esquema actual. No se declara aprobada hasta que la CI la ejecute correctamente.

### Validación
- Las ejecuciones anteriores confirmaron builds y pruebas unitarias en commits previos.
- La última ejecución de alpha04 estaba en curso en el último chequeo; debe considerarse superada solo si el workflow termina verde.
- Alpha05 necesita su propia ejecución completa de CI.
- Prueba en Galaxy A55 todavía pendiente.

### Pendiente
1. Validar la migración 1→2→3 y la importación en emulador.
2. Probar en Galaxy A55 selección, copia, extracción, deduplicación y persistencia.
3. Vincular fragmentos como evidencia de recuerdos.
4. Añadir extracción de PDF/DOCX y OCR después de contar con pruebas específicas.
5. Incorporar FTS5 y consultas por fuente/fragmento.
6. Añadir eliminación de fuentes con limpieza de originales y fragmentos.
7. Implementar exportación/restauración y cifrado sensible.
8. Añadir LearningProposal y feedback persistente.

### No implementado
- PDF, DOCX, XLSX y OCR.
- FTS5 y búsqueda semántica.
- Embeddings y motor LLM local.
- Flujo de UI para convertir fragmentos en evidencia.
- Cifrado de campos sensibles y exportación/restauración.

No declarar la fase completa hasta superar CI, prueba de migración e instalación en el dispositivo objetivo.
