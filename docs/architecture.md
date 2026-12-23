# FinVault Architecture

FinVault is a single-module Android application organized by responsibility:

- `core/`: Shared MVI base (`MviViewModel` with immutable `StateFlow` and buffered one-shot effects), `AppLog` (JVM-safe Android logger guard), and WorkManager background workers (`ExchangeRateRefreshWorker`, `EmiReminderWorker`).
- `domain/`: Pure-Kotlin models, repository interfaces, analytics, categorization, recurring bill detection, EMI payment matching, currency formatting, and CSV export builders.
- `data/`: Account-scoped DataStore preferences, app-private JSON file stores (`LocalImportedTransactionStore`), PDFBox + ML Kit OCR repayment-schedule parser, XLSX/CSV workbook importer, PBKDF2/AES-GCM backup manager, PDF report writer, and authentication store.
- `di/`: Hilt bindings connecting domain interfaces to data implementations.
- `ui/`: Jetpack Compose screens, Navigation Compose graph (`FinVaultNavigation`), design system tokens, ViewModels/contracts, `AppLockOverlay`, and Jetpack Glance home widget (`FinVaultSummaryWidget`).

## Data Storage & Account Scoping

All user data is scoped by the active account ID via `AccountScopeKey`:

- **Room 3 (`FinVaultDatabase`, `finvault.db`):** Uses `androidx.room3` (`3.0.3`) with `AndroidSQLiteDriver()` (smaller APK) and exported schemas under `app/schemas/`. Stores account-scoped `transactions`, `transaction_sessions`, `emi_plans`, `emi_installments` (FK cascade delete), `wallets`, `savings_goals`, `tracked_bill_states`, and `notifications`. Monetary `BigDecimal` values are persisted as exact plain decimal `TEXT` via `RoomConverters`.
- **Legacy Migration Safety:** Each Room repository performs an idempotent, one-time, per-account import guarded by `RoomLegacyMigrationFlags` (`room_migrated_<domain>_<scope>`) from the prior JSON / DataStore stores, leaving the legacy files untouched as safety fallbacks.
- **Auth (`LocalAuthDataStore`):** Stores account records and active account ID in DataStore with PBKDF2-hashed passwords and PINs. Supports password verification for app lock PIN reset.
- **Preferences & Files:** Lightweight settings (theme, currency/FX cache, app lock, notification flags, category rules, budgets, payment methods) remain in DataStore. Original repayment-schedule PDFs remain in `filesDir/repayment_schedule_documents`.
- **Encrypted Backups (`FinVaultBackupManager`):** Serializes transactions, EMI plans, category rules, payment method preferences, notification preferences, budget preferences, wallets, savings goals, tracked bills, currency preferences, and theme mode into a password-encrypted AES-GCM envelope (Backup v2, PBKDF2 `600_000` iterations with v1 fallback) using `kotlin.io.encoding.Base64` (`minSdk = 24` compatible). Supports both Merge and Replace restore modes.

## Security

- **App Lock (`AppLockPreferences` / `AppLockOverlay`):** Supports 4–6 digit PINs, optional strong biometrics (`BiometricPrompt`), configurable auto-lock background timeout, 5-attempt / 30-second lockout cooldown, `FLAG_SECURE` while enabled, and password-verified PIN reset for password-backed accounts.
- **PDF Import:** Enforces size and page limits, handles password-protected PDFs strictly in memory, falls back to bundled ML Kit OCR when selectable text is insufficient, and retains original PDFs in app-private storage.

## UI & Navigation

- Material 3 theme supporting Light, Dark, and System modes.
- Centralized color/string resources and shared spacing/shape tokens in `ui/designsystem/`.
- Navigation Compose manages shell navigation with adaptive bottom bar, rail, or drawer across window sizes.
- Jetpack Glance widget (`FinVaultSummaryWidget`) reads persisted transactions directly via `AuthRepository` + `ImportedTransactionStore.readTransactionsForAccount` (backed by Room 3) so it renders accurate data even after process death.

## Hilt/Kotlin Metadata Compatibility Override

The version catalog pins Hilt to `2.61` and Kotlin/KSP to `2.5.0`/`2.3.16`. `app/build.gradle.kts` forces `org.jetbrains.kotlin:kotlin-metadata-jvm` to Kotlin `2.5.0` and includes it on the KSP processor classpath so `dagger-compiler` reads Kotlin 2.5 metadata cleanly. Remove this override only after a clean KSP/Hilt build passes with a Hilt release that natively supports the active Kotlin metadata version.

## Database Status (Room 3 Active)

- **Room 3 (`androidx.room3:3.0.3`):** Active for all structured account-scoped entities (`FinVaultDatabase`, `AndroidSQLiteDriver()`). Repository interfaces in `domain/` remain database-independent. Switching to `BundledSQLiteDriver()` requires only a one-line change in `di/DatabaseModule.kt` plus adding `androidx.sqlite:sqlite-bundled`.
- **Realm Kotlin:** Not adopted due to upstream Atlas Device SDK deprecation/EOL and incompatibility with Kotlin `2.5.0` / AGP `9.5.3`.
