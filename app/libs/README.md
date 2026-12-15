# SDK de Urovo

Esta carpeta debe contener el JAR de la impresora suministrado por Urovo:

```
app/libs/platform_sdk_v4.1.0326.jar
```

El archivo **no se versiona** en este repositorio porque es propiedad de Urovo y
tiene sus propios términos de distribución.

## Cómo obtenerlo

1. Entra a <https://github.com/urovosamples/SDK_ReleaseforAndroid>.
2. Descarga el paquete del SDK para Android.
3. Copia el JAR de la versión usada por el proyecto a esta carpeta.
4. Si cambias de versión, actualiza la ruta en `app/build.gradle`:

   ```gradle
   dependencies {
       implementation files('libs/platform_sdk_v4.1.0326.jar')
   }
   ```

## Verificación

Después de copiarlo, compila:

```bash
./gradlew assembleDebug
```

Si el SDK falta, el build falla con un error de símbolo no encontrado
(`android.device.PrinterManager`). Eso confirma que el JAR no está en la ruta
esperada.
