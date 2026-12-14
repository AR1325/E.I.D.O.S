# Registro de decisiones de arquitectura

Este registro separa decisiones acordadas de propuestas todavía experimentales. Las decisiones pueden revisarse mediante una nueva entrada; no se reescribe la historia.

## ADR-001: identidad del proyecto
**Estado:** aceptada.  
EIDOS significa Engine for Insight, Discovery, Organization and Synthesis. El concepto central es una mente personal para construir significado a partir de información conectada y contextualizada.

## ADR-002: memoria cognitiva
**Estado:** aceptada.  
La memoria representa conocimiento, experiencias, proyectos, contexto autorizado, patrones cognitivos y relaciones. No será un archivo plano ni un simple historial de chat.

## ADR-003: autonomía asistida
**Estado:** aceptada.  
EIDOS puede analizar y proponer. El usuario conserva autoridad sobre correcciones y cambios persistentes relevantes.

## ADR-004: representación híbrida
**Estado:** aceptada.  
Combinar jerarquía, grafo tipado y búsqueda semántica. SQLite/Room será la fuente de verdad inicial; el grafo se representa en tablas relacionales.

## ADR-005: evolución temporal y reversible
**Estado:** aceptada.  
Conservar revisiones e intervalos de validez. Las correcciones generan nuevas revisiones y una proyección actual, sin sobrescritura opaca.

## ADR-006: privacidad
**Estado:** aceptada.  
No guardar automáticamente información sensible. Almacenamiento privado, sin telemetría ni sincronización por defecto, cifrado de datos sensibles con claves protegidas por Android Keystore y borrado de derivados.

## ADR-007: plataforma
**Estado:** aceptada como objetivo.  
Android, con Samsung Galaxy A55 de 8 GB como dispositivo de referencia. Kotlin y Jetpack Compose son la dirección de implementación propuesta.

## ADR-008: inferencia local CPU-only
**Estado:** aceptada como dirección; hardware aún por validar.  
No depender de GPU. Runtime candidato llama.cpp, GGUF, Qwen2.5-3B-Instruct Q4_K_M como referencia inicial. Cargar bajo demanda y medir RAM, velocidad, temperatura y batería en el A55.

## ADR-009: modelo desacoplado
**Estado:** aceptada.  
El modelo no es dueño de la memoria ni de las reglas de dominio. Un contrato InferenceEngine permite sustituir runtime y modelo sin migrar recuerdos.

## ADR-010: implementación incremental
**Estado:** aceptada.  
Primero una aplicación offline que capture, persista y recupere texto con procedencia. Añadir procesamiento cognitivo después de tener una base verificable.

## ADR-011: licencia del repositorio
**Estado:** pendiente.  
No añadir una licencia hasta que el propietario decida expresamente. Las licencias de dependencias y modelos se revisan por separado.


## ADR-012: memoria versionada y procedencia
**Estado:** aceptada e implementada inicialmente en Room v2.  
Cada memoria mantiene UUID estable, tipo, estado epistémico, procedencia y marcas temporales. Cada creación o edición genera una revisión numerada con snapshot, autor y motivo. Las relaciones y evidencias se almacenan como tablas tipadas. La migración 1→2 preserva registros anteriores y crea una revisión inicial por registro. El historial no se sobrescribe; restauración y vista de versiones se completarán en iteraciones posteriores.


## ADR-013: relaciones propuestas bajo control del usuario
**Estado:** aceptada e implementada inicialmente.  
Las relaciones creadas directamente por el usuario quedan confirmadas. Las relaciones sugeridas por EIDOS se guardan con estado `proposed` y requieren aceptación o rechazo explícitos. La evidencia solo se vincula si el recuerdo y, cuando existe, la fuente de origen están presentes.

## ADR-014: sensitive content and derived-data lifecycle
**Estado:** aceptada e implementada inicialmente en Room v10.

Los recuerdos y fuentes pueden marcarse como sensibles. El contenido sensible se excluye de FTS, indexación semántica, recuperación híbrida y expansión de resultados. Al cambiar una fuente a sensible, se purgan sus vectores y los excerpts de evidencia derivados. El borrado de una fuente elimina evidencias, fragmentos, embeddings e índices y, tras la transacción, el original privado. La clasificación sensible no equivale a cifrado en reposo; el cifrado y la exportación segura permanecen como requisitos pendientes.

## ADR-015: vida útil del proveedor ONNX
**Estado:** aceptada e implementada inicialmente.

La aplicación reutiliza una única instancia del proveedor ONNX durante la vida útil del proceso para evitar recalcular hashes y reconstruir la sesión en cada búsqueda. La verificación se ejecuta en IO. La sesión puede descargarse al recibir presión de memoria o al sustituir activos del modelo. La latencia, RAM retenida y estabilidad térmica deben medirse en el Galaxy A55 antes de fijar la política definitiva.
