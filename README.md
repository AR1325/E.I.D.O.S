# EIDOS

**Engine for Insight, Discovery, Organization and Synthesis**

> Una mente para construir significado. No recordar por recordar: comprender lo que permanece.

EIDOS es una aplicación personal de memoria y conocimiento. Captura, organiza, relaciona, recupera e interpreta información que el usuario decide compartir. Cada recuerdo conserva procedencia, temporalidad, estado epistémico y un historial de revisiones.

No es un chatbot con una base de datos. La memoria local es la fuente de verdad; los modelos son herramientas sustituibles.

## Principios

- **Local-first:** el núcleo funciona sin conexión y no requiere servicios remotos.
- **Control del usuario:** las interpretaciones importantes se proponen, no se convierten silenciosamente en hechos.
- **Trazabilidad:** recuerdos y fragmentos mantienen vínculos con sus fuentes.
- **Privacidad:** los recuerdos y documentos marcados como sensibles se excluyen de búsqueda e indexación semántica.
- **Evolución reversible:** las ediciones crean revisiones.
- **Independencia del modelo:** la memoria no pertenece a un LLM.

## Dispositivo objetivo

Samsung Galaxy A55, 8 GB RAM, Android. La experiencia prioriza fluidez, consumo contenido y funcionamiento offline.

## Estado Android

La aplicación incluye captura y edición de recuerdos, revisiones, relaciones tipadas, importación privada de documentos de texto, biblioteca de fuentes, búsqueda FTS, embeddings locales opcionales y recuperación híbrida léxica-semántica.

- [Guía de desarrollo y ejecución](README-ANDROID.md)
- [Estado de implementación](docs/IMPLEMENTATION_STATUS.md)
- [Hoja de ruta](docs/ROADMAP.md)
- [Seguridad y privacidad](docs/SECURITY.md)

La recuperación híbrida sigue siendo experimental hasta superar las pruebas de calidad, latencia y consumo en el Galaxy A55 físico. El motor generativo local todavía no está integrado.

## Arquitectura y documentación

- [Visión](docs/VISION.md)
- [Arquitectura](docs/ARCHITECTURE.md)
- [Modelo cognitivo](docs/COGNITIVE_MODEL.md)
- [Modelo de datos](docs/DATA_MODEL.md)
- [Política de memoria](docs/MEMORY_POLICY.md)
- [Motor de IA local](docs/AI_ENGINE.md)
- [Hoja de ruta](docs/ROADMAP.md)
- [Registro de decisiones](docs/DECISIONS.md)
- [Benchmark en Galaxy A55](docs/DEVICE_BENCHMARK.md)
- [Benchmark de recuperación semántica](docs/SEMANTIC_RETRIEVAL_BENCHMARK.md)

## Cómo interpretar el estado

La documentación distingue entre **diseñado**, **implementado con pruebas automatizadas** y **validado en el dispositivo físico**. Un check de CI no equivale a una validación en el Galaxy A55.

## Licencia

Pendiente de decisión. No se asume ninguna licencia ni permiso de redistribución.
