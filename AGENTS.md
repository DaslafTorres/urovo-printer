# Agent notes

## Project shape and naming

- This is one Android application module (`:app`), not a multi-module project. There is no CI workflow or automated test source set.
- The repository/release name is `urovo-printer`, but the Gradle root is `BoletaPrintUrovo` and the Android identity remains `cl.boletaprint.urovo` / **BoletaPrint Urovo**. Do not rename those internals when changing only the repository name.
- The app is Java 8, uses no AndroidX (`android.useAndroidX=false`), and targets a Urovo i9000S/i9100 on Android 8.1. Keep Java 8-compatible code and avoid new dependencies unless justified.

## Build prerequisites and commands

- Use JDK 17+ with Android SDK platform/build-tools 34. A local `local.properties` must point to the SDK and must remain uncommitted.
- The proprietary Urovo SDK is required at exactly `app/libs/platform_sdk_v4.1.0326.jar`. It is intentionally ignored and must never be committed or redistributed. If absent, compilation failing on `android.device.PrinterManager` is expected.
- Focused build: `.\gradlew.bat :app:assembleDebug`
- Focused static check: `.\gradlew.bat :app:lintDebug`
- The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.
- Lint is configured with `abortOnError false` and `checkReleaseBuilds false`, so a successful `lintDebug` exit does not mean the report is clean; inspect `app/build/reports/lint-results-debug.html`.
- There are currently no unit or instrumentation tests, so `test*` tasks are not meaningful verification. Printing changes require the physical-device checklist in `CONTRIBUTING.md`.

## Runtime wiring

- `MainActivity` is the launcher, diagnostics/settings UI, and entry point for Android's `PrintManager` and the overlay.
- `PrintPdfActivity` handles direct `ACTION_SEND`/`ACTION_VIEW` PDF printing; `UrovoPrintService` handles PDFs delivered by Android's print spooler; `OverlayService` drives the floating print button.
- `PdfFinder` locates receipts in legacy external-storage locations. `PdfPrinter` performs the blocking PDF render/trim/split/monochrome pipeline. `PrinterHelper` is the only wrapper around Urovo's native `android.device.PrinterManager` SDK.

## Invariants

- `PdfPrinter.print(...)` blocks and must run off the main thread. Callbacks must return to the main thread before touching UI.
- Every `PrintJob` method (`start`, `complete`, `fail`, `cancel`, `setProgress`, `getDocument`) must run on the main thread; `UrovoPrintService` deliberately marshals work to `mainHandler`.
- Do not remove or bypass `PrinterHelper.PRINT_LOCK`. Native printer access is serialized across the print service, overlay, and UI; `PrinterHelper.Session` holds the lock for the whole print.
- Printer geometry is coupled: 58 mm paper, 203 dpi, 384-dot render width, `setupPage(384, -1)`, and the `Urovo 58 mm` `PrintAttributes` capability. Changing width requires reviewing `UrovoPrintService`, `PdfPrinter`, and `PrinterHelper` together.
- `targetSdk 27` and legacy external storage are deliberate for the tested Urovo firmware. Do not change `targetSdk` without first migrating `PdfFinder` to `MediaStore`/SAF.
- Class/method names are English; UI text and explanatory comments are Spanish.

## Repository and release safety

- Never commit `.env*`, `*.apk`, `*.aab`, signing keys/secrets, `local.properties`, or `app/libs/*.jar`. APKs belong in GitHub Releases, not Git history; follow `docs/PUBLICAR_EN_GITHUB.md`.
- Never use real tax receipts, RUT, names, addresses, or amounts in fixtures, captures, manuals, or issues. The app intentionally has no `INTERNET` permission; adding one requires a privacy review.
- Update `CHANGELOG.md` for release-relevant changes. The source for the manuals is `docs/manual_usuario.html` and `docs/manual_tecnico.html`; keep their corresponding checked-in PDFs synchronized.
