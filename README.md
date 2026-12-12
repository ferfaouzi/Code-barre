# SMART SCAN PRO – WORLDWIDE

Professional **barcode & QR code scanner and generator** for Android, 100 % offline.
Kotlin · Jetpack Compose · Material 3 · CameraX · ML Kit (bundled) · ZXing · Room · MVVM.

> No inventory / stock management. No account, no subscription, no API key, no server, no Internet permission.

See [docs/USER_GUIDE.md](docs/USER_GUIDE.md), [docs/TECHNICAL.md](docs/TECHNICAL.md) and [docs/SIGNING.md](docs/SIGNING.md).

## Build

```bash
./gradlew :core:test            # barcode engine unit tests (pure JVM)
./gradlew :app:assembleRelease  # signed APK if signing is configured, see docs/SIGNING.md
```

Every push to `main` builds the signed release APK with GitHub Actions (tab **Actions** → latest run → artifact `SmartScanPro-release-apk`).
