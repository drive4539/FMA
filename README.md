# FMA — Personal Finance Manager (Android)

**FMA** is a local-first, bilingual (**English** & **বাংলা**) Personal Finance Manager built natively for Android using **Kotlin**, **Jetpack Compose (Material 3)**, **Room**, **DataStore**, and **Firebase AI Logic (Gemini)**.

> **Project Architecture Note:** This project is already a native Android Kotlin/Jetpack Compose Gradle project (`com.aistudio.fmafinance.kmpzxq`) rather than a browser/Node.js bundle, so Capacitor is not needed—APKs are built directly with Gradle and GitHub Actions.

---

## Key Features

- **Offline-First Room Database (14 Entities):** Wallets (Cash, Bank, bKash/Nagad/Rocket MFS, Credit Cards), Transactions, Categories, Quick Entry Actions, Budgets, Loans & Repayments, Savings Goals & Contributions, Deposit Plans (DPS / Fixed Deposits) & Installments, Recurring Rules, Reminders, and Backup Metadata.
- **Bilingual & Regional Support:** Instant **English** and **বাংলা** switching, default **BDT (৳)** currency with customizable symbol, `DD/MM/YYYY` / `MM/DD/YYYY` / `YYYY-MM-DD`, 12-hour/24-hour time, and `Asia/Dhaka` defaults.
- **AI Finance Tools (Firebase AI Logic):**
  - Smart SMS Transaction Parser (parses bKash, Nagad, Rocket, and bank SMS alerts with duplicate reference checks).
  - AI Receipt Scanner (Photo Picker or Camera capture).
  - AI Budget Suggestions.
- **Security & Privacy:** 4-digit salted SHA-256 PIN lock, Biometric unlock (`BiometricPrompt`), auto-lock timer, and Privacy Mode balance masking.
- **Encrypted Backup & Exports:** AES-256-GCM `.fmaenc` local backup & restore, optional Google Drive appDataFolder sync, plain JSON export/import, and **PDF / XLSX / CSV** financial statements.
- **Native Android Polish:** Custom adaptive launcher icon, branded emerald launch splash screen, dynamic light/dark edge-to-edge system bars, Android back-button navigation, and responsive layouts (`Compact`, `Medium`, `Expanded`).

---

## Tech Stack

- **Language:** Kotlin (JVM 11)
- **UI:** Jetpack Compose + Material Design 3
- **Database & Preferences:** Room (KSP) + Jetpack DataStore
- **AI:** Firebase AI Logic (`com.google.firebase:firebase-ai`) + Firebase App Check
- **Build System:** Android Gradle Plugin `9.1.1`, Gradle `9.3.1`, `compileSdk 36`, `targetSdk 36`, `minSdk 26` (Universal ABIs: `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`)

---

## Building & Testing Locally

Because the repository uses Gradle `9.3.1` directly via `gradle/wrapper/gradle-wrapper.properties` (without checked-in wrapper binaries), install or use Gradle `9.3.1` with JDK 21 (required by Robolectric `4.16.1` for Android SDK 36):

```bash
# 1. Decode the debug keystore (first time only)
base64 -d debug.keystore.base64 > debug.keystore

# 2. Run unit and Robolectric tests
gradle :app:testDebugUnitTest

# 3. Build a Debug APK
gradle :app:assembleDebug
```

Generated Debug APK path:
`app/build/outputs/apk/debug/app-debug.apk`

---

## Automated APK Builds via GitHub Actions

This repository includes two GitHub Actions workflows in `.github/workflows/`:

### 1. Automatic Debug APK CI & Release (`.github/workflows/android-ci.yml`)
- **Triggers:** Every push or pull request to `main`, or manual trigger (`workflow_dispatch`).
- **Actions:** Runs `:app:testDebugUnitTest`, builds `:app:assembleDebug`, and uploads `fma-debug-apk` (`app-debug.apk`) as a downloadable workflow artifact.
- **Automatic GitHub Release (`main` branch only):** Whenever a push to `main` (or manual run on `main`) passes all tests and builds the APK, the workflow automatically creates and publishes a GitHub Release tagged `v1.0.<run_number>` with `app-debug.apk` attached directly on the **Releases** page.

### 2. Tag-Based & Signed Release APK (`.github/workflows/android-release.yml`)
- **Triggers:** Pushing any custom version tag matching `v*` (such as `v2.0.0`), or manual trigger (`workflow_dispatch` with an optional `tag_name`).
- **Behavior:** Runs `:app:testDebugUnitTest`, builds `:app:assembleDebug`, uploads `fma-debug-apk` as a workflow artifact, and publishes a **GitHub Release** with `app-debug.apk` attached directly as a downloadable APK.
- **Optional Signed Release APK Secrets** (*Repository Settings -> Secrets and variables -> Actions*):
  If all three secrets below are configured, the workflow will also build and attach a signed `app-release.apk` alongside `app-debug.apk`:
  - `KEYSTORE_BASE64`: Base64-encoded `.jks` release keystore (must contain key alias **`upload`**).
  - `STORE_PASSWORD`: Keystore password.
  - `KEY_PASSWORD`: Key password for the `upload` key alias.

Create and push a version tag to publish a release:

```bash
git tag v1.0.0
git push origin v1.0.0
```

GitHub Actions will automatically build, verify, and attach `app-debug.apk` (and `app-release.apk` if signing secrets exist) to your **GitHub Releases** page.

---

## Installing the APK on an Android Phone

1. Download `app-debug.apk` (from **Actions -> workflow run -> Artifacts -> fma-debug-apk**) or `app-release.apk` (from **Releases**).
2. Transfer or download the `.apk` file onto your Android phone.
3. Tap the `.apk` file in your phone's **Files** or **Downloads** app.
4. If prompted, tap **Settings** and enable **Allow from this source** (*Install unknown apps*).
5. Tap **Install**, then **Open** to launch **FMA**.
