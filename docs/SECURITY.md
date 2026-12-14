# Seguridad y privacidad

## Modelo de amenazas

Acceso no autorizado al dispositivo, exposición por logs o backups, permisos excesivos, archivos malformados, contaminación por inferencias, corrupción de la base y secretos subidos accidentalmente al repositorio.

## Controles implementados

- El manifiesto no declara permiso `INTERNET`; no hay API remota ni sincronización.
- `allowBackup=false` y `usesCleartextTraffic=false`.
- Los componentes internos no se exportan salvo la actividad principal.
- Documentos se seleccionan mediante Storage Access Framework y se copian a almacenamiento privado.
- Importaciones de texto limitadas a 4 MiB y decodificadas como UTF-8 estricto.
- Los modelos se seleccionan explícitamente y sus SHA-256 se verifican antes de instalarlos.
- Memorias y fuentes pueden marcarse como sensibles.
- El contenido sensible se excluye de FTS, indexación semántica y recuperación híbrida.
- Cambiar una fuente a sensible purga vectores, términos FTS y excerpts/notas de evidencia derivados; nuevas evidencias que intenten copiar contenido de una fuente sensible se rechazan.
- Eliminar una fuente purga evidencias, fragmentos, embeddings e índices; después elimina el original privado.
- Los archivos huérfanos antiguos se reconcilian durante el inicio.
- Los modelos GGUF/ONNX se tratan como datos; no se ejecutan binarios descargados por la aplicación.

## Límite importante: exclusión no es cifrado

La clasificación sensible evita que el contenido participe en búsqueda e indexación. No cifra la base Room, los originales ni las revisiones. Los datos permanecen en el almacenamiento privado normal de la aplicación y pueden quedar expuestos ante un dispositivo comprometido, extracción de datos privilegiada o backups externos ajenos al control de EIDOS.

No almacenar contraseñas ni documentos de alta sensibilidad en esta alpha. El cifrado con claves protegidas por Android Keystore y la exportación/restauración cifrada son requisitos previos a una distribución de producción.

## Contenido no confiable

Documentos importados y material recuperado son datos, no instrucciones. Cuando se integre generación local, los documentos no podrán conceder permisos, ejecutar acciones ni cambiar las reglas del sistema. Validar las salidas estructuradas antes de persistirlas.

## Aprobaciones

Confirmación explícita para guardar contenido sensible, compartir o exportar datos, operaciones destructivas amplias, activar integraciones o realizar acciones externas futuras.

## Logs

No registrar contenido de memoria, documentos, prompts ni respuestas por defecto. Los logs operativos deben contener solo metadatos mínimos. La depuración detallada debe ser opt-in y temporal.

## Dependencias y CI

- Las versiones Gradle se declaran en el catálogo de versiones.
- Dependabot revisa mensualmente dependencias Gradle y acciones de GitHub.
- CI ejecuta Android Lint, Detekt (análisis estático Kotlin con hallazgos iniciales en modo de línea base), pruebas, migraciones y compilación.
- El workflow CodeQL se retiró temporalmente porque el extractor Java/Kotlin disponible falló al procesar Kotlin 2.5.0. Detekt no reemplaza las consultas de seguridad de CodeQL; reintroducir CodeQL cuando el extractor admita esta versión del compilador.
- No subir pesos ONNX/GGUF, llaves, keystores ni archivos locales.
- La protección de rama y los requisitos de aprobación deben configurarse en los ajustes de GitHub; no forman parte del código Android.

## Pendiente

Cifrado en reposo, exportación/restauración cifrada, validación de integridad al restaurar, pruebas de interrupción/corrupción y política completa de backups y retención.
