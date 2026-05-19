# Release Guide

This document explains how to sign and publish a release APK for **Nazare Assistant**.

---

## Prerequisites

- JDK 17 (same as CI — Temurin distribution recommended)
- Android SDK (included in Android Studio or via command-line tools)
- `keytool` (bundled with the JDK)

---

## 1. Generate a Release Keystore (one-time)

```bash
keytool -genkey -v \
  -keystore nazare-release.jks \
  -alias nazare \
  -keyalg RSA \
  -keysize 4096 \
  -validity 10000 \
  -storepass <KEYSTORE_PASSWORD> \
  -keypass <KEY_PASSWORD> \
  -dname "CN=Nazare, OU=Mobile, O=Nazare, L=Unknown, ST=Unknown, C=CN"
```

> **Keep the `.jks` file and all passwords in a secure vault. Never commit them to the repository.**

---

## 2. Configure GitHub Secrets

Go to **Settings → Secrets and variables → Actions** in the repository and add:

| Secret name                | Value |
|----------------------------|-------|
| `ANDROID_KEYSTORE_BASE64`  | `base64 -w 0 nazare-release.jks` output |
| `ANDROID_KEYSTORE_PASSWORD` | `<KEYSTORE_PASSWORD>` |
| `ANDROID_KEY_ALIAS`         | `nazare` (or the alias you chose) |
| `ANDROID_KEY_PASSWORD`      | `<KEY_PASSWORD>` |

On macOS/Linux:
```bash
base64 -w 0 nazare-release.jks   # Linux
base64 -i  nazare-release.jks    # macOS
```

---

## 3. Local Signed Build (optional)

Set the four environment variables and run Gradle:

```bash
export ANDROID_KEYSTORE_PATH=/path/to/nazare-release.jks
export ANDROID_KEYSTORE_PASSWORD=<KEYSTORE_PASSWORD>
export ANDROID_KEY_ALIAS=nazare
export ANDROID_KEY_PASSWORD=<KEY_PASSWORD>

./gradlew clean assembleRelease
```

The signed APK will be at `app/build/outputs/apk/release/app-release.apk`.

---

## 4. Publish a GitHub Release

1. Bump `versionCode` **and** `versionName` in `app/build.gradle.kts`:
   ```kotlin
   versionCode = 2          // increment by 1 for every release
   versionName = "0.2.0"    // semver
   ```
2. Add a section to `CHANGELOG.md` for the new version.
3. Commit and push:
   ```bash
   git add app/build.gradle.kts CHANGELOG.md
   git commit -m "chore: bump version to 0.2.0"
   git push origin master
   ```
4. Create and push a tag matching `v<versionName>`:
   ```bash
   git tag v0.2.0
   git push origin v0.2.0
   ```

The **Release APK** workflow (`.github/workflows/release.yml`) will automatically:
- Decode the keystore from `ANDROID_KEYSTORE_BASE64`
- Build the signed release APK
- Generate a SHA-256 checksum
- Publish a GitHub Release with both files attached and auto-generated release notes

---

## 5. Verify the APK Signature

```bash
# requires build-tools in PATH (e.g. $ANDROID_SDK_ROOT/build-tools/<version>)
apksigner verify --verbose app-release.apk
```

Or check with `keytool`:
```bash
keytool -printcert -jarfile app-release.apk
```
