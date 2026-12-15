# Contribuir

Gracias por querer mejorar BoletaPrint Urovo. Este documento resume el flujo de
trabajo y las reglas del proyecto.

## Antes de empezar

- Busca en los issues existentes para no duplicar reportes.
- Para cambios grandes, abre primero un issue y describe el caso de uso.
- No adjuntes **boletas reales**, RUT, nombres, direcciones, claves ni el JAR
  propietario de Urovo.

## Entorno

1. Instala JDK 17+ y el Android SDK (plataformas 26, 30 y 34; build-tools 34).
2. Descarga el SDK de Urovo desde
   <https://github.com/urovosamples/SDK_ReleaseforAndroid>.
3. Copia `platform_sdk_v4.1.0326.jar` en `app/libs/`.
4. Compila:

   ```bash
   ./gradlew assembleDebug
   ```

Si el equipo no tiene el JAR, el build fallará con un error de clase no
encontrada: es lo esperado, ya que no se versiona.

## Flujo de trabajo

1. Haz un fork y crea una rama descriptiva:

   ```bash
   git checkout -b fix/recorte-margenes
   git checkout -b feat/selector-de-paginas
   ```

2. Mantén los cambios acotados y con un objetivo claro.
3. Prueba en un equipo real si el cambio afecta la impresión.
4. Abre un pull request usando la plantilla y explica:
   - qué problema resuelve;
   - cómo lo probaste (modelo, versión de Android, tipo de PDF);
   - capturas o fotos del resultado impreso, si aplica.

## Estilo de código

- Java 8, sin AndroidX ni dependencias nuevas salvo justificación.
- Mantén el paquete `cl.boletaprint.urovo` y la estructura existente.
- Nombres de clases y métodos en inglés; comentarios y textos de interfaz en
  español, coherentes con el resto del proyecto.
- No cambies `targetSdk` sin migrar antes el acceso a almacenamiento.
- Todo método de `PrintJob` debe ejecutarse en el hilo principal.
- No elimines el lock de `PrinterHelper`: protege el acceso al SDK nativo.

## Checklist de pruebas

Antes de enviar un pull request que toque la impresión:

- [ ] La página de prueba imprime acentos, números y línea final.
- [ ] El diálogo de Android muestra **Urovo 58 mm**.
- [ ] *Compartir* desde e-Boleta abre **Imprimir Urovo**.
- [ ] El botón flotante imprime el último PDF.
- [ ] El avance final deja papel suficiente para cortar.
- [ ] No se rompe la impresión de PDFs de varias páginas.

## Commits

Usa mensajes claros, en imperativo y con prefijo:

```
feat: agregar selector de rango de páginas
fix: corregir recorte en PDFs con fondo gris
docs: actualizar manual técnico
chore: subir Gradle a 8.4
```

## Licencia

Al contribuir aceptas que tu aporte se distribuya bajo la licencia MIT del
proyecto.
