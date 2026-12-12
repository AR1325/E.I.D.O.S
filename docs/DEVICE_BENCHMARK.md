# Protocolo de benchmark en Galaxy A55

## Objetivo
Validar si los modelos GGUF candidatos pueden ejecutarse de forma estable y útil en el Galaxy A55, exclusivamente por CPU. No declarar soporte basándose solo en tamaño de archivo o resultados de otro teléfono.

## Variables controladas
- Modelo exacto, revisión y hash.
- Cuantización y tamaño del archivo.
- Runtime y versión.
- Longitud de contexto.
- Número de hilos.
- Temperatura inicial del dispositivo.
- Estado de batería y modo de energía.
- Aplicaciones en segundo plano.
- Longitud de prompt y longitud de salida.

## Candidatos
1. Qwen2.5-3B-Instruct Q4_K_M como referencia de calidad cercana al objetivo, con 3.09B parámetros totales. Su licencia Qwen Research es no comercial, para investigación y evaluación.
2. Modelos instruct de 2B–2.7B con licencia compatible, si hay distribución GGUF fiable.
3. Qwen2.5-1.5B-Instruct Q4_K_M como baseline de menor tamaño y licencia Apache 2.0.

No asumir que un modelo anunciado como 2.5B es superior a otro de 3B. La evaluación se basa en tareas y mediciones.

## Configuración inicial
- CPU-only.
- GPU offload desactivado.
- Contexto inicial de prueba: 2,048 tokens.
- Una inferencia a la vez.
- Carga bajo demanda.
- Sin OCR ni indexación simultáneos durante la medición base.

El número de hilos se prueba en una pequeña matriz, no se fija por intuición.

## Pruebas
1. Carga en frío.
2. Prompt corto y respuesta corta.
3. Extracción JSON de entidades.
4. Resumen de texto en español.
5. Pregunta con contexto recuperado.
6. Repetición de 10–20 solicitudes.
7. Sesión prolongada para observar throttling.
8. Liberación del modelo y medición de memoria recuperada.
9. Recuperación ante interrupción o cierre de proceso.

## Métricas
- Tiempo de carga.
- Tokens por segundo de prompt y generación.
- Latencia hasta primer token.
- RAM pico y memoria retenida después de descargar.
- Temperatura y reducción de frecuencia.
- Consumo aproximado de batería.
- Tasa de errores y cierres.
- Calidad de respuesta, fidelidad y validez estructurada.

## Criterios de aceptación
La aplicación no se bloquea ni pierde datos; el modelo puede cancelarse y descargarse; no depende de GPU; la memoria vuelve a un nivel estable; la calidad es suficiente para tareas delimitadas; el comportamiento térmico es aceptable para sesiones normales.

Los umbrales numéricos se definirán tras obtener una línea base real del dispositivo. No inventar un límite de tokens por segundo antes de medir.

## Resultado
Guardar cada ejecución como informe versionado con modelo, runtime, configuración, fecha, métricas y observaciones. No guardar prompts personales en informes compartidos.
\nLa licencia del modelo debe registrarse junto a la versión y el hash. No incluir pesos en el repositorio. La licencia del motor llama.cpp no concede derechos sobre los pesos del modelo.\n
La licencia del modelo debe registrarse junto a la versión y el hash. No incluir pesos en el repositorio. La licencia del motor llama.cpp no concede derechos sobre los pesos del modelo.
