# FinVault

FinVault is a privacy-focused Android personal finance manager built with Kotlin, Jetpack Compose, Material 3, and Hilt. It helps users track expenses and income, import bank statements (XLSX/CSV/PDF), manage EMI repayment schedules, monitor budgets, and protect their data with encrypted backups and biometric/PIN app lock.

## Key Features

- **Entries & Statement Import**
  - Add, edit, and delete income and expense entries with search, type filters, notes, tags, payment methods, and manual category overrides.
  - Import bank statements from `.xlsx` / `.csv` files, Google Drive, or directly via the Android Share Sheet.
  - Duplicate detection when merging new imports.
- **EMI & Repayment Schedules**
  - Manual EMI tracking with synchronized monthly/annual nominal interest rates.
  - Import repayment-schedule PDFs with on-device text extraction (PDFBox) and OCR fallback (ML Kit), including password-protected PDF support.
  - Installment confirmation, prepayment simulator, payoff strategies (Snowball / Avalanche), and transaction matching prompts.
- **Budgets, Analytics & Forecasting**
  - Monthly income vs. expense charts, category breakdowns, recurring bill detection, and drill-down from Analysis to Entries.
  - Custom budget cycle start days, spending threshold alerts, Safe-to-Spend forecast, and savings goals.
- **Security & Backups**
  - Account-scoped storage with PBKDF2-hashed credentials, PIN/biometric app lock, wrong-PIN lockout cooldown, `FLAG_SECURE`, and password-verified PIN reset.
  - Password-encrypted JSON backups (AES-GCM + PBKDF2) with Merge or Replace restore modes.
  - CSV and PDF report exports.
- **Adaptive UI & Home Widget**
  - Light, dark, and system themes with Material 3 styling and responsive layouts across phones and tablets.
  - Jetpack Glance home screen summary widget with cold-start persistence loading, manual refresh, and quick-add action.

## Tech Stack

- **Language & UI:** Kotlin 2.5, Jetpack Compose (BOM `2026.12.00`), Material 3, Navigation Compose
- **Architecture:** Single-module MVI (`StateFlow` + buffered effects), Hilt DI (`2.61`), KSP (`2.3.16`)
- **Storage & Background Work:** AndroidX DataStore Preferences, account-scoped JSON files, WorkManager (`2.12.0`)
- **Documents & OCR:** `pdfbox-android` (`2.0.27.0`), ML Kit Text Recognition (`19.0.2`)
- **Security & System Integration:** AndroidX Biometric (`1.4.0`), Jetpack Glance (`1.2.0`), Play Services Auth, Facebook Login SDK

## Project Structure

```text
app/src/main/java/com/example/finvault/
├── core/         # Shared MVI base, logging, and WorkManager workers
├── data/         # DataStore/file repositories, PDF/XLSX parsers, backup/export
├── di/           # Hilt bindings
├── domain/       # Models, repository interfaces, analytics & pure-Kotlin calculators
└── ui/           # Compose screens, ViewModels, contracts, design system, Glance widget
```

See [docs/architecture.md](docs/architecture.md) for architecture details and database status.

## Setup

1. Clone the repository and open it in Android Studio.
2. Ensure JDK 26 (for compile/lint/tests) and Android SDK 37 (`minSdk = 24`, `targetSdk = 37`) are available.
3. Optional: add Facebook Login credentials to `local.properties` (never committed):

   ```properties
   FACEBOOK_APP_ID=your_app_id
   FACEBOOK_CLIENT_TOKEN=your_client_token
   ```

4. Optional: enable Google sign-in and Google Drive import:
   - In the Google Cloud project, configure the OAuth consent screen and enable the Google Drive API.
   - Create an **Android OAuth client** for application ID `com.example.finvault` and the SHA-1
     signing-certificate fingerprint used by the build. Run `./gradlew signingReport` to find
     fingerprints; debug, locally signed release, and Play App Signing builds can use different
     certificates, so register each one you distribute.
   - Put that Android client's ID in `local.properties` (never committed):

   ```properties
   GOOGLE_OAUTH_ANDROID_CLIENT_ID=your_android_client_id.apps.googleusercontent.com
   ```

   This property only enables the Google authorization flow in the app; it does not register the
   package or certificate with Google. If authorization reports `UNREGISTERED_ON_API_CONSOLE`,
   verify that the Cloud Console OAuth client belongs to the project in use and matches both the
   installed app's package ID and signing-certificate SHA-1. Sheet-link import does not use Drive
   sign-in; the Sheet must be shared as “Anyone with the link can view”.

## Build & Test

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
./gradlew :app:assembleDebugAndroidTest
```

Release bundle:

```bash
./gradlew :app:bundleRelease
```
