# Arquitectura

## Restricciones
Android; Galaxy A55 con 8 GB RAM como dispositivo objetivo; funcionamiento esencial offline; inferencia CPU-only; persistencia local; módulos desacoplados; ningún envío del corpus completo al modelo.

## Capas
- Presentación: Kotlin y Jetpack Compose.
- Aplicación: casos de uso y orquestación.
- Dominio: memoria, fuente, afirmación, concepto, entidad, relación, evidencia, revisión y propuesta.
- Datos: SQLite como fuente de verdad, Room como persistencia y FTS5 para texto.
- Procesamiento: extracción, OCR, fragmentación, embeddings e indexación.
- Inferencia: contrato neutral que separa el dominio del runtime.

## Módulos lógicos
capture, ingestion, memory, knowledge, relations, retrieval, cognition, learning, inference, security y app. Son límites conceptuales; no es obligatorio crear un módulo Gradle por cada uno desde el inicio.

## Flujo de captura
1. Recibir contenido o URI compartido.
2. Validar tipo, tamaño y permiso.
3. Registrar fuente y tarea de ingesta.
4. Extraer texto y metadatos sin modificar el original.
5. Normalizar y fragmentar preservando procedencia.
6. Indexar texto y, si existe motor disponible, embeddings.
7. Proponer conceptos, afirmaciones y relaciones.
8. Solicitar revisión cuando corresponda.
9. Hacer disponible la memoria confirmada.

Guardar, listar y buscar texto no debe depender del LLM.

## Recuperación híbrida
Combinar búsqueda léxica, semántica, relaciones del grafo y filtros temporales. Fusionar candidatos, eliminar duplicados, limitar contexto y conservar referencias de evidencia. El modelo recibe solo el contexto seleccionado.

## Persistencia
SQLite/Room es la fuente de verdad inicial. El grafo usa tablas relacionales tipadas, no una base especializada separada en la primera versión. Una base de grafos solo se evaluará si mediciones reales justifican el coste.

## Temporalidad
Distinguir tiempo válido (cuándo describe la realidad) y tiempo de registro (cuándo EIDOS lo conoció). Las revisiones no se sobrescriben; la vista actual se deriva del historial.

## Rendimiento
Trabajo fuera del hilo principal, lotes acotados, concurrencia limitada, carga del modelo bajo demanda, cancelación ante presión de memoria y medición de latencia, RAM, temperatura y batería en el dispositivo real.

## Independencia
El dominio no depende de Android, llama.cpp, un modelo específico ni un formato de salida particular. Los motores pueden sustituirse sin reconstruir la memoria.
