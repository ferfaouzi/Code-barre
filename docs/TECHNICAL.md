# Technical documentation

## Stack
* Kotlin 2.0, Jetpack Compose (BOM 2024.12), Material 3, MVVM (AndroidViewModel + Compose state / Flow)
* CameraX 1.4 + **ML Kit barcode scanning (bundled model, offline)**; ZXing 3.5 for generation, gallery fallback and QR readability check
* Room (history), DataStore (settings), AppCompat per-app languages (`locales_config.xml`)
* minSdk 26 (Android 8.0), target/compile SDK 35; works on Android 8 → 16
* No `INTERNET` / `ACCESS_NETWORK_STATE` permission (removed with `tools:node="remove"`, so no library can add it)

## Modules
| Module | Content |
|---|---|
| `:core` | Pure Kotlin/JVM barcode engine, unit-tested on the JVM: formats, validation & auto-correction (`Validator`), encoders (ZXing + own Code 11 and MSI), GS1 AI parser, QR payload builders (Wi-Fi, vCard, iCal…), content parser, offline link-safety analyser, CSV |
| `:app` | Android app: `data/` (Room, DataStore), `render/` (bitmap renderers, styled QR), `util/` (export PDF/PNG/JPG, share, print, intents, gallery scanner), `ui/` (screens per feature) |

## Main screens (`app/src/main/java/com/smartscan/pro/ui`)
`home/HomeScreen`, `scan/ScannerScreen` (+`ScannerViewModel`, `BarcodeAnalyzer`), `generator/BarcodeScreens` (generator, quick, more formats), `generator/BatchScreen`, `qr/QrGeneratorScreen`, `history/HistoryScreens`, `settings/SettingsScreens`, `result/ResultContent`, navigation in `AppNavHost`.

## Translations
All texts live in `tools/strings_part*.py` (one line per key, 10 languages). Regenerate the XML files with:
```bash
python3 tools/gen_strings.py
```

## Tests
* `./gradlew :core:test` – 28 tests: check digits, Code 11/MSI, validation, GS1, link safety, parsers, CSV, and **round-trip tests**: every ZXing-readable format (EAN-13/8, UPC-A/E, Code 128/39/93, Codabar, ITF, ITF-14, GS1-128, QR with Arabic/Chinese/Japanese/emoji, Data Matrix incl. Unicode, Aztec, PDF417) is generated then decoded by an independent reader.
* Manual test checklist before a release: see `docs/TEST_PLAN.md`.

## CI
`.github/workflows/build.yml` runs the tests, builds the signed release APK and the debug APK, verifies the signature (`apksigner`) and uploads the APKs as artifacts.
