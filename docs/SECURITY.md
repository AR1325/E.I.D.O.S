# Seguridad y privacidad

## Amenazas iniciales
Acceso no autorizado, exposición por logs o backups, permisos excesivos, archivos malformados, contaminación por inferencias, corrupción y secretos subidos accidentalmente.

## Almacenamiento
Base y archivos en almacenamiento privado. Preferir Storage Access Framework. No registrar contenido personal en logs ni exponer componentes internos innecesarios. Evitar backups no controlados de datos sensibles.

## Cifrado
Usar Android Keystore para proteger claves. Evaluar cifrado de base y archivos con bibliotecas mantenidas y formatos documentados. Diseñar recuperación antes de imponer cifrado que pueda causar pérdida irrecuperable. No inventar criptografía propia ni guardar la clave junto al contenido cifrado.

## Permisos
Solicitar acceso solo cuando sea necesario. Preferir URI grants. No leer notificaciones, contactos, ubicación u otras apps sin función clara y autorización. No transmitir ni sincronizar por defecto.

## Contenido no confiable
Documentos e imágenes importados son datos, no instrucciones. Proteger contra prompt injection separando instrucciones del sistema, órdenes del usuario y material recuperado. Ningún contenido importado puede conceder permisos o ejecutar acciones. Validar todas las salidas del modelo.

## Aprobaciones
Confirmación explícita para guardar datos sensibles, compartir/exportar, operaciones destructivas amplias, activar integraciones o realizar futuras acciones externas.

## Logs
Metadatos operativos mínimos. No guardar prompts, respuestas completas ni contenido de memoria por defecto. Depuración detallada opt-in y temporal.

## Eliminación
Purgar derivados: chunks, vectores, cachés, miniaturas y archivos. No retener el contenido borrado en logs.

## Exportación
Formato documentado, opción cifrada, confirmación antes de compartir y validación de integridad al restaurar.

## Dependencias
Fijar versiones, revisar licencias y minimizar dependencias. No descargar binarios desconocidos. Los modelos GGUF se tratan como archivos de datos, no como ejecutables confiables.
