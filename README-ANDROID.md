# EIDOS Android

Aplicación Android local de EIDOS. Incluye captura manual de recuerdos, clasificación epistémica y sensible, historial temporal, relaciones tipadas, importación de documentos de texto, búsqueda FTS y recuperación semántica local opcional.

No requiere cuenta, API, modelo generativo ni permiso de Internet.

## Requisitos de desarrollo

- Android Studio compatible con Android Gradle Plugin 9.4.0.
- JDK 17.
- Android SDK Platform 37.2 y Build Tools 37.0.0.
- Gradle Wrapper 9.6.0 incluido.

## Abrir y ejecutar

Abre la raíz del repositorio en Android Studio y sincroniza Gradle. Selecciona el módulo app y ejecútalo en un dispositivo Android o emulador.

Desde una terminal:

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug
./gradlew :app:detekt
./gradlew :app:assembleDebug
```

En Windows usa `gradlew.bat` con los mismos argumentos.

## Funciones implementadas

- Crear, editar, buscar y eliminar recuerdos, incluida la captura por bloques con clasificación sensible.
- Tipos de memoria y estados epistémicos explícitos.
- Clasificación sensible de recuerdos; excluidos de FTS y embeddings.
- Historial de revisiones con intervalos de validez.
- Relaciones tipadas, revisables y consultables.
- Selector Android de documentos mediante Storage Access Framework.
- Formatos iniciales: TXT, Markdown, CSV, JSON, XML, HTML y YAML.
- Copia del original al almacenamiento privado de la aplicación.
- SHA-256, metadatos MIME, tamaño, URI de origen y estado de ingesta.
- Extracción UTF-8 local con límite de 4 MiB por documento.
- Fragmentación con solapamiento y offsets exactos hacia el texto extraído.
- Deduplicación por SHA-256.
- Clasificación sensible de fuentes, con exclusión de FTS y embeddings.
- Eliminación de fuente con purga de evidencias, fragmentos, embeddings e índices; el original privado se elimina después de la transacción.
- Limpieza de archivos huérfanos antiguos durante el inicio.
- Biblioteca de fuentes y vinculación de fragmentos a recuerdos como evidencia.
- Índices FTS5 con fallback FTS4.
- Almacenamiento de embeddings versionados e invalidación por cambios.
- Instalación manual de modelo ONNX y tokenizer fijados por SHA-256.
- Inferencia ONNX Runtime CPU y tokenizer local.
- Indexación por lotes, cancelable e incremental.
- Recuperación híbrida opcional con fusión por ranking, evidencia y relaciones.
- Paginación keyset para leer vectores con memoria de candidatos acotada.

## Privacidad y límites

La clasificación sensible evita que recuerdos o fuentes aparezcan en búsqueda, recuperación o indexación semántica. No equivale a cifrado: la base Room y los originales siguen dentro del almacenamiento privado normal de la aplicación.

Todavía no existe exportación/restauración verificable ni cifrado de campos sensibles a nivel de aplicación. No importar contraseñas ni documentos de alta sensibilidad en esta alpha.

PDF, DOCX, hojas de cálculo, OCR e imágenes todavía no están soportados. La síntesis de respuestas mediante un LLM local tampoco está implementada.

## Base de datos y migraciones

La versión actual es Room v10. La cadena implementada es v1→v2→v3→v4→v5→v6→v7→v8→v9→v10. La migración v9→v10 añade la clasificación sensible a fuentes y reconstruye los índices FTS para excluir contenido sensible.

## Verificación

La CI ejecuta pruebas unitarias, Android Lint, Detekt (análisis estático Kotlin con informe SARIF; los hallazgos iniciales se publican como artefacto y no bloquean aún el build), compilación del APK debug y pruebas instrumentadas de migración, instalación y lanzamiento en emulador. También verifica la exportación generada del esquema Room v10 y publica diagnósticos, esquema y APK como artefactos.

La CI no sustituye los benchmarks ni las pruebas funcionales en el Galaxy A55 físico.
