# Changelog

Todos los cambios relevantes de este proyecto se documentan en este archivo.

El formato sigue [Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/)
y el versionado usa [Semantic Versioning](https://semver.org/lang/es/).

## [1.0.0] - 2026-11-04

### Añadido

- `PrintService` de Android publicado como **Urovo 58 mm** para imprimir desde
  el diálogo del sistema y desde e-Boleta.
- Receptor de PDF por `ACTION_SEND` y `ACTION_VIEW` (**Compartir → Imprimir
  Urovo**).
- Botón flotante sobre e-Boleta mediante servicio en primer plano y permiso
  `SYSTEM_ALERT_WINDOW`, con posición persistente y arrastre.
- Pantalla de diagnóstico con estado del hardware, permisos, página de prueba,
  impresión del último PDF, selector de archivos y registro.
- Pipeline de impresión: render a 384 px, recorte automático de márgenes
  blancos, división en tiras de hasta 1800 px, conversión a monocromo y avance
  de papel.
- Ajustes persistentes: umbral de negro (80–230), avance entre tiras (0–80) y
  avance final extra (0–400, por defecto 160 puntos ≈ 2 cm).
- Serialización de todo el acceso al SDK Urovo con un `ReentrantLock` estático.
- Manual de usuario (12 páginas) y manual técnico (21 páginas) en PDF.
- Guía de publicación en GitHub, plantillas de issues y pull request.

### Corregido

- `IllegalAccessError: must be called from the main thread` en
  `PrintJob.start()`: los métodos del `PrintJob` se ejecutan ahora en el hilo
  principal y solo el renderizado corre en segundo plano.

### Notas

- Requiere el SDK propietario de Urovo, que no se distribuye en este
  repositorio (ver `app/libs/README.md`).
- Compilado con AGP 8.2.2, Gradle 8.4, Java 8, `minSdk 26` y `targetSdk 27`.
- Verificado en un Urovo i9000S con Android 8.1.0.
