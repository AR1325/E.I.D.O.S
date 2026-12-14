# Arquitectura

## Restricciones

Android; Galaxy A55 con 8 GB RAM como dispositivo objetivo; funcionamiento esencial offline; inferencia CPU-only; persistencia local; módulos desacoplados; ningún envío del corpus completo al modelo.

## Capas

- Presentación: Kotlin y Jetpack Compose.
- Aplicación: casos de uso y orquestación.
- Dominio: memoria, fuente, afirmación, concepto, entidad, relación, evidencia, revisión y propuesta.
- Datos: SQLite como fuente de verdad, Room como persistencia y FTS4/FTS5 para texto.
- Procesamiento: extracción, fragmentación, embeddings e indexación.
- Inferencia: contrato neutral que separa el dominio del runtime.

## Módulos lógicos

capture, ingestion, memory, knowledge, relations, retrieval, cognition, learning, inference, security y app. Son límites conceptuales; no es obligatorio crear un módulo Gradle por cada uno desde el inicio.

## Flujo de captura e ingesta

1. Recibir contenido o URI compartido.
2. Validar tipo, tamaño y permiso.
3. Permitir clasificación sensible antes de incorporar el documento.
4. Registrar fuente y tarea de ingesta.
5. Extraer texto y metadatos sin modificar el original.
6. Normalizar y fragmentar preservando procedencia.
7. Indexar FTS y, si existe un motor disponible y el contenido no es sensible, embeddings.
8. Proponer conceptos, afirmaciones y relaciones.
9. Solicitar revisión cuando corresponda.

Guardar, listar y buscar texto no depende del LLM.

## Recuperación híbrida

Combinar búsqueda léxica, semántica, relaciones del grafo y filtros temporales. Fusionar candidatos, eliminar duplicados, limitar contexto y conservar referencias de evidencia.

Los filtros de privacidad se aplican en el índice y en las consultas que resuelven candidatos. No depender exclusivamente de ocultar elementos en la interfaz.

## Persistencia y ciclo de vida

SQLite/Room es la fuente de verdad inicial. El grafo usa tablas relacionales tipadas. Los archivos originales viven en almacenamiento privado, fuera de grandes BLOBs de la base de datos.

La eliminación de fuentes purga primero las evidencias y registros; las claves foráneas eliminan fragmentos y embeddings, y los triggers sincronizan FTS. El archivo se retira después de confirmar la transacción. Una reconciliación de archivos huérfanos limpia residuos de interrupciones anteriores.

## Rendimiento

Trabajo de disco y verificación de modelos fuera del hilo principal, lotes acotados, indexación incremental, concurrencia limitada y proveedor ONNX reutilizado. Paging de Room limita la memoria retenida en listas, bibliotecas, selectores, fragmentos y relaciones por recuerdo. El canvas limita a 80 los nodos visibles y consulta relaciones solo para esos IDs, pero sus aristas aún no se paginan. Las propuestas pendientes, revisiones e historial de evidencia todavía se observan como listas completas.

La búsqueda exacta mantiene coste O(N) en vectores elegibles. ANN solo se evaluará si mediciones del A55 justifican la complejidad.

## Independencia

El dominio no depende de Android, llama.cpp, ONNX, un modelo específico ni un formato de salida particular. Los motores pueden sustituirse sin reconstruir la memoria.
