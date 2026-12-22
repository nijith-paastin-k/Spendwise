# SpendWise Architecture

SpendWise is a single-module Android application organized by responsibility:

- `core/`: Shared MVI base (`MviViewModel` with immutable `StateFlow` and buffered one-shot effects), `AppLog` (JVM-safe Android logger guard), and WorkManager background workers (`ExchangeRateRefreshWorker`, `EmiReminderWorker`).
- `domain/`: Pure-Kotlin models, repository interfaces, analytics, categorization, recurring bill detection, EMI payment matching, currency formatting, and CSV export builders.
- `data/`: Account-scoped DataStore preferences, app-private JSON file stores (`LocalImportedTransactionStore`), PDFBox + ML Kit OCR repayment-schedule parser, XLSX/CSV workbook importer, PBKDF2/AES-GCM backup manager, PDF report writer, and authentication store.
- `di/`: Hilt bindings connecting domain interfaces to data implementations.
- `ui/`: Jetpack Compose screens, Navigation Compose graph (`SpendwiseNavigation`), design system tokens, ViewModels/contracts, `AppLockOverlay`, and Jetpack Glance home widget (`SpendwiseSummaryWidget`).

## Data Storage & Account Scoping

All user data is scoped by the active account ID via `AccountScopeKey`:

- **Auth (`LocalAuthDataStore`):** Stores account records and active account ID in DataStore with PBKDF2-hashed passwords and PINs. Supports password verification for app lock PIN reset.
- **Transactions (`LocalImportedTransactionStore`):** Persists imported and manually entered transactions in per-account JSON files under `filesDir`, with atomic temp-file writes and cold-start read support (`readTransactionsForAccount`) for the Glance widget.
- **EMIs, Documents, Notifications, Budgets, Categories:** Persisted in account-scoped DataStore/app-private storage with one-time legacy owner migration guards so switching accounts never leaks data from another profile.
- **Encrypted Backups (`SpendwiseBackupManager`):** Serializes transactions, EMI plans, category rules, payment method preferences, notification preferences, and budget preferences into a password-encrypted AES-GCM envelope using PBKDF2 key derivation and `kotlin.io.encoding.Base64` (`minSdk = 24` compatible). Supports both Merge and Replace restore modes.

## Security

- **App Lock (`AppLockPreferences` / `AppLockOverlay`):** Supports 4–6 digit PINs, optional strong biometrics (`BiometricPrompt`), configurable auto-lock background timeout, 5-attempt / 30-second lockout cooldown, `FLAG_SECURE` while enabled, and password-verified PIN reset for password-backed accounts.
- **PDF Import:** Enforces size and page limits, handles password-protected PDFs strictly in memory, falls back to bundled ML Kit OCR when selectable text is insufficient, and retains original PDFs in app-private storage.

## UI & Navigation

- Material 3 theme supporting Light, Dark, and System modes.
- Centralized color/string resources and shared spacing/shape tokens in `ui/designsystem/`.
- Navigation Compose manages shell navigation with adaptive bottom bar, rail, or drawer across window sizes.
- Jetpack Glance widget (`SpendwiseSummaryWidget`) reads persisted transactions directly via `AuthRepository` + `ImportedTransactionStore.readTransactionsForAccount` so it renders accurate data even after process death.

## Hilt/Kotlin Metadata Compatibility Override

The version catalog pins Hilt to `2.61` and Kotlin/KSP to `2.5.0`/`2.3.16`. `app/build.gradle.kts` forces `org.jetbrains.kotlin:kotlin-metadata-jvm` to Kotlin `2.5.0` and includes it on the KSP processor classpath so `dagger-compiler` reads Kotlin 2.5 metadata cleanly. Remove this override only after a clean KSP/Hilt build passes with a Hilt release that natively supports the active Kotlin metadata version.

## Database Migration Status (Realm / Room Deferred)

No relational database plugin (Room or Realm) is currently added to Gradle. Domain models and repository interfaces (`ImportedTransactionStore`, `EmiRepository`, `AuthRepository`, and preference repositories) remain database-independent so a future migration can swap implementations without altering UI or domain code.

- **Realm Kotlin:** Still deferred due to upstream Atlas Device SDK deprecation and lack of published compatibility with Kotlin 2.5 / AGP 9.5 / Gradle 9.9.
- **Room:** Recommended Android fallback when explicit dependency approval is given, after running an isolated KSP/compiler compatibility spike against the active toolchain.
