# Publicar el proyecto en GitHub

Guía paso a paso para subir **BoletaPrint Urovo** a GitHub y publicar la primera
release. Los comandos están pensados para PowerShell en Windows, pero equivalen
a Bash.

> Ajusta el nombre de usuario y el nombre del repositorio antes de ejecutar los
> comandos. En esta guía se usa `DaslafTorres` y `urovo-printer`.

---

## 0. Requisitos en el equipo

En este equipo **Git y GitHub CLI están instalados y autenticados**. Si realizas
esta publicación en otro equipo, comprueba primero que estén disponibles:

```powershell
winget install --id Git.Git -e --source winget
```

Opcional, para crear el repositorio y las releases desde la terminal:

```powershell
winget install --id GitHub.cli -e --source winget
gh auth login
```

Cierra y vuelve a abrir PowerShell después de instalar para que el `PATH` se
actualice. Verifica:

```powershell
git --version
gh --version
```

Si no quieres instalar GitHub CLI, puedes crear el repositorio y la release
desde la web; los comandos equivalentes están indicados en cada sección.

---

## 1. Antes de subir: revisión de archivos sensibles

El repositorio **no debe contener**:

| Archivo | Motivo |
| --- | --- |
| `local.properties` | Contiene la ruta local del Android SDK. |
| `app/libs/platform_sdk_v4.1.0326.jar` | SDK propietario de Urovo; no se redistribuye. |
| `*.apk`, `*.aab` | Binarios generados; se publican en *Releases*. |
| `*.jks`, `*.keystore`, `keystore.properties` | Claves de firma. |
| `.gradle/`, `build/`, `.idea/` | Caché y configuración local. |
| Boletas o capturas con datos reales | Información tributaria y datos personales. |

El archivo [`.gitignore`](../.gitignore) ya excluye todo lo anterior. Verifica
que no haya quedado nada rastreado:

```powershell
git status --ignored
```

Comprueba también que las capturas de `docs/img/` y los manuales no muestren
RUT, nombres ni montos reales. Las incluidas usan una página de prueba.

---

## 2. Inicializar el repositorio

```powershell
cd C:\Users\Graphics\Desktop\save-me

git init
git branch -M main

git add .
git status
```

Revisa la lista de archivos antes de confirmar. Deberían aparecer el código, la
documentación, las capturas y los PDF de los manuales, pero **no** el JAR ni el
APK.

```powershell
git commit -m "feat: versión inicial de BoletaPrint Urovo"
```

### Si el JAR ya quedó rastreado

```powershell
git rm --cached app/libs/platform_sdk_v4.1.0326.jar
git commit -m "chore: excluir SDK propietario de Urovo"
```

---

## 3. Crear el repositorio remoto

### Opción A: GitHub CLI

```powershell
gh auth login
gh repo create urovo-printer --public --source . --remote origin --push `
  --description "Impresión de boletas SII en la impresora interna de equipos Urovo"
```

### Opción B: desde la web

1. Entra a <https://github.com/new>.
2. Nombre: `urovo-printer`.
3. Visibilidad: **Public** (o Private si aún no quieres difundirlo).
4. **No** marques “Add a README”, “Add .gitignore” ni “Choose a license”: ya
   existen en el proyecto.
5. Crea el repositorio y conecta el remoto:

```powershell
git remote add origin https://github.com/DaslafTorres/urovo-printer.git
git push -u origin main
```

Si usas SSH:

```powershell
git remote add origin git@github.com:DaslafTorres/urovo-printer.git
git push -u origin main
```

---

## 4. Configurar el repositorio

En **Settings** del repositorio:

- **Description**:
  `Impresión de boletas electrónicas del SII en la impresora térmica de 58 mm de equipos Urovo i9100/i9000S.`
- **Website**: déjalo vacío o apunta a la release.
- **Topics**:
  `android`, `urovo`, `thermal-printer`, `escpos`, `sii`, `eboleta`, `chile`,
  `printservice`, `pdf`, `point-of-sale`.
- **Features**: activa *Issues* y *Discussions* si quieres centralizar soporte.
- **Social preview**: sube `docs/img/app_principal.png` o una composición con el
  equipo y la boleta impresa.

Las plantillas de `.github/ISSUE_TEMPLATE/config.yml` ya apuntan a los
manuales de este repositorio mediante URLs absolutas.

GitHub detecta la licencia MIT automáticamente desde `LICENSE`.

---

## 5. Preparar una release con el APK

El APK no se versiona; se adjunta a una release.

### Build limpio

```powershell
.\gradlew.bat clean assembleDebug
```

El archivo queda en `app\build\outputs\apk\debug\app-debug.apk`. Cópialo con un
nombre claro:

```powershell
Copy-Item app\build\outputs\apk\debug\app-debug.apk `
  .\urovo-printer-v1.0.0.apk -Force
```

### Crear la release

Con GitHub CLI:

```powershell
git tag -a v1.0.0 -m "BoletaPrint Urovo 1.0.0"
git push origin v1.0.0

gh release create v1.0.0 .\urovo-printer-v1.0.0.apk `
  --title "urovo-printer v1.0.0" `
  --notes-file CHANGELOG.md
```

O desde la web: **Releases → Draft a new release**, elige el tag `v1.0.0`,
adjunta el APK y usa el contenido de `CHANGELOG.md` como notas.

> El APK de depuración sirve para probar, pero Android muestra una advertencia
> de origen desconocido y no es apto para Play Store. Para distribución formal,
> crea un keystore y firma un release:

```powershell
keytool -genkeypair -v -keystore boletaprint-release.jks `
  -alias boletaprint -keyalg RSA -keysize 2048 -validity 10000
```

Configura `signingConfigs` en `app/build.gradle` usando variables de entorno o
un archivo `keystore.properties` **excluido** del repositorio, y ejecuta
`assembleRelease`.

---

## 6. Verificación posterior

- [ ] El README se ve correctamente y las imágenes cargan.
- [ ] Los enlaces a los PDF de `docs/` funcionan.
- [ ] No aparece el JAR, ningún APK ni `local.properties` en el árbol.
- [ ] No hay claves ni datos de boletas reales en el historial.
- [ ] La release incluye el APK y las notas de versión.
- [ ] La licencia se muestra como MIT.
- [ ] Los issues usan las plantillas de `.github/ISSUE_TEMPLATE/`.

---

## 7. Actualizaciones futuras

```powershell
git checkout -b feat/nueva-funcion
# ... cambios ...
git add .
git commit -m "feat: describir el cambio"
git push -u origin feat/nueva-funcion
```

Abre un pull request, actualiza `CHANGELOG.md` y, al publicar, crea un nuevo tag
(`v1.1.0`) con su release.

---

## Nota sobre el SDK de Urovo

El repositorio oficial del SDK es:

<https://github.com/urovosamples/SDK_ReleaseforAndroid>

Cada persona que clone el proyecto debe descargarlo y copiar
`platform_sdk_v4.1.0326.jar` en `app/libs/`. Esto mantiene el repositorio
liviano y respeta la distribución original del fabricante.
