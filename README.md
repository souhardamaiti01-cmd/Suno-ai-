# Sonora — AI Music Studio (Android)

An AI music creation studio built with **Kotlin**, **Jetpack Compose (Material 3)**, **Firebase AI Logic (Gemini)**, **Firestore**, and a real-time multi-track PCM synthesizer engine.

## Build & Download APK via GitHub Actions

This repository includes a ready-to-use workflow at `.github/workflows/build-apk.yml` that builds an installable Android APK automatically on every push to `main`/`master` or when triggered manually.

### Steps to get the APK on your phone
1. Push this project to your GitHub repository.
2. Open the repository on GitHub and go to the **Actions** tab.
3. Click the latest **Build Android APK** run (or click **Run workflow** to start one manually).
4. Wait until the build completes (green checkmark).
5. Under **Artifacts**, download **`Sonora-debug-apk`**.
6. Extract the `.zip` file on your phone (or PC) to get **`Sonora-debug.apk`**.
7. Open **`Sonora-debug.apk`** on your Android phone and allow **Install unknown apps** if prompted.

> **Direct APK Download (No ZIP):** Create and push a version tag like `v1.0` (e.g., `git tag v1.0 && git push origin v1.0`). GitHub Actions will attach **`Sonora-debug.apk`** directly under the **Releases** tab so you can tap and install it straight from your phone browser.

## Firebase & Google Sign-In Notes
- The workflow automatically restores `debug.keystore` from `debug.keystore.base64` (or `DEBUG_KEYSTORE_BASE64` GitHub Secret) so the APK matches the SHA-1 fingerprint already registered in `app/google-services.json`.
- If you delete `debug.keystore.base64` from GitHub, add it as a repository secret named `DEBUG_KEYSTORE_BASE64` (or copy the SHA-1 printed in the GitHub Actions log into **Firebase Console → Project Settings → Your Android app**).
- If Firebase App Check enforcement is enabled, register the debug token printed in Logcat for your phone inside **Firebase Console → App Check**.

## Optional: Signed Release APK
To also build a signed release APK on `v*` tags or manual runs, add these secrets under **GitHub → Settings → Secrets and variables → Actions**:
- `RELEASE_KEYSTORE_BASE64`: Base64-encoded `.jks` upload keystore (alias `upload`).
- `STORE_PASSWORD`: Keystore password.
- `KEY_PASSWORD`: Key alias password.
