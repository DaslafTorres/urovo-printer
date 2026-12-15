# BoletaPrint Urovo

[![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)](#requisitos)
[![API](https://img.shields.io/badge/API-26%20%2F%2027-blue)](#requisitos)
[![Java](https://img.shields.io/badge/Java-8-orange)](#compilación)
[![Gradle](https://img.shields.io/badge/Gradle-8.4-02303A?logo=gradle)](#compilación)
[![Licencia](https://img.shields.io/badge/Licencia-MIT-blue)](LICENSE)
[![Release](https://img.shields.io/badge/Release-v1.0.0-success)](https://github.com/DaslafTorres/urovo-printer/releases)

Impresión de boletas electrónicas del **SII** en la impresora térmica interna de
58 mm de los equipos **Urovo i9100 / i9000S**, sin modificar ni reempaquetar
**e-Boleta**.

La app se integra con Android mediante un `PrintService` estándar, un receptor
de PDF (`Compartir` / `Abrir con`) y un botón flotante que imprime el último PDF
descargado con un solo toque.

<p align="center">
  <img src="docs/img/app_principal.png" width="300" alt="Pantalla principal de BoletaPrint Urovo">
  <img src="docs/img/app_ajustes.png" width="300" alt="Ajustes de impresión">
</p>

---

## Tabla de contenido

- [Características](#características)
- [Requisitos](#requisitos)
- [Instalación](#instalación)
- [Uso](#uso)
- [Ajustes de impresión](#ajustes-de-impresión)
- [Cómo funciona](#cómo-funciona)
- [Compilación](#compilación)
- [Estructura del proyecto](#estructura-del-proyecto)
- [Documentación](#documentación)
- [Compatibilidad y limitaciones](#compatibilidad-y-limitaciones)
- [Privacidad](#privacidad)
- [Contribuir](#contribuir)
- [Licencia](#licencia)
- [Aviso legal](#aviso-legal)

---

## Características

- **Servicio de impresión “Urovo 58 mm”**: aparece en el diálogo de impresión de
  Android y se puede usar desde el botón *Imprimir* de e-Boleta.
- **Botón flotante sobre e-Boleta**: círculo arrastrable que imprime el PDF más
  reciente de `Descargas` / `Documentos` con un toque.
- **Compartir / Abrir PDF**: al compartir un PDF desde e-Boleta (o abrirlo con
  otra app) se ofrece **Imprimir Urovo** para imprimirlo directamente.
- **Pantalla de diagnóstico**: estado del hardware, permisos, página de prueba,
  selector de PDF, registro de eventos y ajustes.
- **Ajustes sin recompilar**: umbral de negro, avance entre tiras y avance final
  extra (para dejar papel suficiente antes de cortar).
- **Optimización de papel**: render a 384 px de ancho, recorte automático de
  márgenes blancos y división en tiras para PDFs largos.
- **Sin internet**: la app no declara el permiso `INTERNET` ni envía datos.

## Requisitos

| Elemento | Detalle |
| --- | --- |
| Equipo | Urovo i9100 / i9000S con impresora térmica interna |
| Sistema | Android 8.0 o superior (probado en 8.1.0 / API 27) |
| Papel | Rollo térmico de 58 mm, 203 dpi (384 puntos útiles) |
| e-Boleta | Instalada y con sesión activa (solo para el flujo desde e-Boleta) |
| Permisos | Almacenamiento y “Superponer sobre otras apps” (solo botón flotante) |

## Instalación

### Desde un APK

1. Descarga el APK desde la sección [Releases](https://github.com/DaslafTorres/urovo-printer/releases).
2. Cópialo al equipo Urovo (USB, memoria o descarga directa).
3. Ábrelo desde el administrador de archivos y acepta la instalación.
4. Si Android lo solicita, permite instalar aplicaciones desconocidas para esa
   app de archivos.

O por ADB:

```bash
adb install -r urovo-printer-v1.0.0.apk
adb shell am start -n cl.boletaprint.urovo/.MainActivity
```

> El APK publicado es de **depuración**. Para distribuirlo masivamente conviene
> generar un release firmado con un keystore propio (ver
> [docs/PUBLICAR_EN_GITHUB.md](docs/PUBLICAR_EN_GITHUB.md)).

## Uso

### 1. Diálogo de impresión de Android

1. Abre una boleta en e-Boleta y usa su opción **Imprimir**.
2. Elige la impresora **Urovo 58 mm**.
3. Confirma con **Imprimir**. La primera vez Android puede preguntar
   *“¿Usar BoletaPrint Urovo?”*.

### 2. Compartir desde e-Boleta (recomendado)

1. Abre la boleta y toca **Compartir**.
2. Elige **Imprimir Urovo**.
3. Verifica el nombre del PDF y toca **IMPRIMIR**.

### 3. Botón flotante

1. Abre **BoletaPrint Urovo** y toca **Activar botón flotante sobre e-Boleta**.
2. Concede el permiso de superposición si Android lo pide.
3. Vuelve a e-Boleta: el botón rojo queda en el borde derecho.
4. Arrástralo para moverlo; un toque sin arrastrar imprime el último PDF.
5. Para detenerlo, usa **Detener botón flotante** o la notificación.

### 4. PDF guardado

- **2. Imprimir el último PDF de Descargas** para reimprimir el más reciente.
- **3. Elegir un PDF e imprimir** para seleccionar un archivo concreto.
- O comparte/abre el PDF desde cualquier app y elige **Imprimir Urovo**.

## Ajustes de impresión

| Ajuste | Rango | Default | Descripción |
| --- | --- | --- | --- |
| Umbral de negro | 80–230 | 160 | Luminancia bajo la cual un píxel se imprime negro. Súbelo si el texto sale claro; bájalo si aparecen manchas. |
| Avance de papel | 0–80 | 16 | Puntos entre tiras de una misma página. |
| Avance final extra | 0–400 | 160 | Papel en blanco al terminar (160 puntos ≈ 2 cm). Súbelo si falta espacio para cortar. |
| Avanzar papel después de imprimir | — | activo | Activa o desactiva todos los avances. |

A 203 dpi se cumple **8 puntos = 1 mm**.

## Cómo funciona

```
e-Boleta ──► PrintService "Urovo 58 mm" ─┐
e-Boleta ──► Compartir / Abrir PDF ──────┤
Botón flotante ──► PdfFinder ────────────┼──► PdfPrinter ──► PrinterHelper ──► Impresora
Pantalla principal ──► selector de PDF ──┘     (384 px,       (lock + SDK
                                                recorte,       Urovo)
                                                monocromo)
```

1. El PDF se copia a la caché de la app (funciona con URIs `content://`).
2. `PdfRenderer` lo rasteriza a **384 px** de ancho.
3. Se recortan los márgenes blancos y, si hace falta, se divide en tiras.
4. Cada tira se convierte a monocromo según el umbral configurado.
5. `PrinterManager` imprime y aplica el avance final de papel.

Todo el acceso al hardware está serializado con un `ReentrantLock` estático para
evitar conflictos entre el servicio, el botón flotante y la pantalla principal.

## Compilación

### Requisitos

- Android SDK con plataformas 26, 30 y 34 + build-tools 34
- JDK 17 o superior
- Gradle 8.4 (incluido en el wrapper)

### SDK de Urovo

El JAR de la impresora **no se incluye en el repositorio** por ser propietario.
Descárgalo desde el repositorio oficial de Urovo:

<https://github.com/urovosamples/SDK_ReleaseforAndroid>

y colócalo en:

```
app/libs/platform_sdk_v4.1.0326.jar
```

Si usas otra versión del SDK, actualiza también la ruta en `app/build.gradle`.

### Build

```bash
# Linux / macOS
./gradlew assembleDebug

# Windows
gradlew.bat assembleDebug
```

El APK queda en `app/build/outputs/apk/debug/app-debug.apk`.

También puedes abrir la carpeta con Android Studio y ejecutar la configuración
`app`.

## Estructura del proyecto

```
urovo-printer/
├── app/
│   ├── build.gradle
│   ├── libs/                         # SDK Urovo (no versionado)
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/cl/boletaprint/urovo/
│       │   ├── MainActivity.java      # Diagnóstico, permisos, pruebas y ajustes
│       │   ├── UrovoPrintService.java # PrintService de Android
│       │   ├── PrinterHelper.java     # Envoltorio del SDK, lock y B/N
│       │   ├── PdfPrinter.java        # Render, recorte, tiras y avance
│       │   ├── PdfFinder.java         # Búsqueda del último PDF
│       │   ├── OverlayService.java    # Botón flotante en primer plano
│       │   ├── PrintPdfActivity.java  # ACTION_SEND / ACTION_VIEW
│       │   ├── TestPrintAdapter.java  # PDF de prueba
│       │   └── AppPrefs.java          # Preferencias
│       └── res/
├── docs/                              # Manuales, capturas y guía de publicación
├── gradle/wrapper/
├── build.gradle
├── settings.gradle
└── README.md
```

## Documentación

| Documento | Contenido |
| --- | --- |
| [Manual de usuario (PDF)](docs/Manual_Usuario_BoletaPrint_Urovo.pdf) | Uso diario, ajustes, solución de problemas y preguntas frecuentes. |
| [Manual técnico (PDF)](docs/Manual_Tecnico_BoletaPrint_Urovo.pdf) | Arquitectura, `PrintService`, pipeline PDF, SDK Urovo, pruebas y mantenimiento. |
| [Guía de publicación en GitHub](docs/PUBLICAR_EN_GITHUB.md) | Pasos para publicar el repositorio y una release. |
| [CHANGELOG](CHANGELOG.md) | Historial de versiones. |

Las fuentes HTML de los manuales están en `docs/manual_usuario.html` y
`docs/manual_tecnico.html`; se convierten a PDF con Chrome/Edge en modo headless.

## Compatibilidad y limitaciones

- Probado en **Urovo i9000S** (reportado como `i9100` por `Build.MODEL`),
  Android 8.1.0 / API 27, con `platform_sdk_v4.1.0326`.
- `targetSdk 27` y almacenamiento legado: para Android 10+ habría que migrar
  `PdfFinder` a `MediaStore` / SAF.
- Android no permite fijar una impresora predeterminada desde una app normal;
  por eso existen el botón flotante y el acceso por *Compartir*.
- Un solo perfil de papel (58 mm). Cambiar a 80 mm requiere ajustar
  `PRINT_WIDTH` y el *media size* del servicio.
- El botón flotante debe activarse manualmente tras reiniciar el equipo.

## Privacidad

- La app **no** declara `INTERNET` y no envía información a servidores.
- Los PDF se procesan localmente y la copia temporal en caché se elimina al
  terminar.
- Los archivos originales permanecen en `Descargas` / `Documentos` hasta que el
  usuario los borre.

Las boletas contienen RUT, nombre y dirección: trata el equipo como información
sensible y elimina los PDF antiguos periódicamente.

## Contribuir

Las contribuciones son bienvenidas. Lee [CONTRIBUTING.md](CONTRIBUTING.md) antes
de abrir un issue o un pull request.

- Reporta errores con la plantilla de issues.
- No adjuntes boletas reales, RUT, claves ni el JAR propietario de Urovo.
- Para cambios de impresión, indica el modelo de equipo y la versión de Android.

## Licencia

El código de este proyecto se distribuye bajo la licencia **MIT**. Consulta
[LICENSE](LICENSE).

El SDK de Urovo, la marca **e-Boleta** y los nombres de terceros pertenecen a sus
respectivos titulares y **no** están cubiertos por esta licencia.

## Aviso legal

Este proyecto es una herramienta independiente de impresión. **No** está
afiliado, patrocinado ni respaldado por Urovo, el Servicio de Impuestos Internos
de Chile (SII) ni los responsables de e-Boleta.

BoletaPrint no emite, firma, valida ni envía documentos al SII: solo imprime en
la impresora interna el PDF que otra aplicación genera. La emisión y el
cumplimiento tributario siguen siendo responsabilidad de e-Boleta y del
contribuyente.
