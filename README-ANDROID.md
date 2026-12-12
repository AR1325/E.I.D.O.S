# EIDOS Android

Aplicación Android local de EIDOS. Incluye captura manual de recuerdos, clasificación epistémica, historial temporal, relaciones tipadas e importación de documentos de texto con Room. No requiere cuenta, API, modelo generativo ni permiso de Internet.

## Requisitos de desarrollo
- Android Studio compatible con Android Gradle Plugin 9.4.0.
- JDK 17.
- Android SDK Platform 37.2.
- Gradle Wrapper 9.6.0 incluido.

## Abrir y ejecutar
Abre la raíz del repositorio en Android Studio y sincroniza Gradle. Selecciona el módulo app y ejecútalo en un dispositivo Android o emulador.

Desde una terminal:

    ./gradlew :app:testDebugUnitTest
    ./gradlew :app:assembleDebug

En Windows usa gradlew.bat con los mismos argumentos.

## Incluido en esta iteración
- Crear, editar, buscar y eliminar recuerdos.
- Tipos de memoria y estados epistémicos explícitos.
- Historial de revisiones con intervalos de validez.
- Relaciones tipadas, revisables y consultables.
- Selector Android de documentos de texto.
- Formatos iniciales: TXT, Markdown, CSV, JSON, XML, HTML y YAML.
- Copia del original al almacenamiento privado de la aplicación.
- SHA-256, metadatos MIME, tamaño, URI de origen y estado de ingesta.
- Extracción UTF-8 local con límite de 4 MiB por documento.
- Fragmentación con solapamiento y offsets exactos hacia el texto extraído.
- Deduplicación por SHA-256.
- Migración Room 1→2→3 con prueba instrumentada.
- Sin permiso INTERNET.

## Limitaciones conocidas
- PDF, DOCX, hojas de cálculo, OCR e imágenes aún no están soportados.
- Las fuentes se pueden importar y listar, pero la interfaz todavía no permite vincular un fragmento a un recuerdo como evidencia.
- La búsqueda FTS5 todavía no está integrada.
- No hay exportación/restauración ni cifrado de campos sensibles a nivel de aplicación.
- La migración y la ingesta deben completar CI y pruebas reales en el Galaxy A55 antes de considerarse validadas.

## Verificación
La CI ejecuta pruebas unitarias, genera el APK debug y ejecuta la prueba instrumentada de migración en emulador. Cuando el workflow termina con éxito, publica el artefacto eidos-debug-apk durante 14 días.
