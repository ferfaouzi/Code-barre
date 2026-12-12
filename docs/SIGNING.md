# Signing the release APK

Google Play and Android updates require **the same key for every version**.

## GitHub Actions (recommended)
Add 4 repository secrets (*Settings → Secrets and variables → Actions → New repository secret*):

| Secret | Value |
|---|---|
| `SIGNING_KEYSTORE_BASE64` | `base64 -w0 smartscanpro-release.jks` |
| `SIGNING_STORE_PASSWORD` | keystore password |
| `SIGNING_KEY_ALIAS` | `smartscanpro` |
| `SIGNING_KEY_PASSWORD` | key password |

Without these secrets the workflow still produces a signed, installable APK, but with a **temporary key**
that changes on each build (you would have to uninstall before installing a new build).

## Create a keystore
```bash
keytool -genkeypair -v -keystore smartscanpro-release.jks -alias smartscanpro \
  -keyalg RSA -keysize 4096 -validity 10000
```
Keep the `.jks` file and its passwords safe (never commit them). If it is lost, the app can no longer be updated
(Google Play App Signing lets you reset only the *upload* key).

## Local build
Create `keystore.properties` at the project root (ignored by git):
```
storeFile=/absolute/path/smartscanpro-release.jks
storePassword=...
keyAlias=smartscanpro
keyPassword=...
```
then `./gradlew :app:assembleRelease` → `app/build/outputs/apk/release/app-release.apk`.
