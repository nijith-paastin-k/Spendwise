# SpendWise architecture foundation

The Android app remains a single Gradle module, organized by responsibility:

- `ui/`: Compose screens, navigation, design system, and presentation contracts/ViewModels.
- `domain/`: app-independent preference models, repository interfaces, and use cases.
- `data/`: preference storage and repository implementations.
- `di/`: Hilt bindings.
- `core/mvi/`: shared immutable `StateFlow` state and one-shot effect support.

The shell uses Navigation Compose. Interactive Home, Entries, EMI, Settings, and application-preference flows are expressed as intents handled by Hilt ViewModels. Their immutable UI states are exposed as read-only StateFlows and collected with `collectAsStateWithLifecycle`. Entries and EMI filtering/form handling are presentation logic in their ViewModels; screens render supplied state. Theme selection and EMI schedules/documents are persisted locally; WorkManager is included for later deferred work but no workers are scheduled in this phase.

Analysis renders imported summary data without interactions and has no ViewModel or empty MVI contract. EMI schedules are separate from EMI-labeled rows in workbook imports: users can enter schedules manually or import a repayment-schedule PDF to prefill the form. Navigation selection is owned by Navigation Compose; theme and quick-action feedback are application-level state/effects. Effects use a buffered channel and are collected in the app shell.

The UI palette and interface copy are centralized in Android color/string resources, with shared Compose spacing, shape, and component dimensions in `ui/designsystem/SpendwiseDimensions.kt`. The bottom destinations use a compact, animated, floating navigation surface; shared cards use theme-aware gradient borders. Settings rows outside appearance open explanatory dialogs and do not imply that planned features are implemented. Entries search and type chips filter only the bundled preview rows.

The current UI contains a small, static preview derived from the user-provided local workbook. It is not a spreadsheet importer: the workbook is not copied, read at runtime, or persisted. Selected amounts and descriptions are embedded in the app source and APK, so do not distribute the build or source as a public demo. The preview covers Aug 1–Dec 12, 2026; workbook descriptions are not normalized categories, and EMI-labeled rows do not provide schedules or future due dates. The Entries screen only filters its small recent sample, not all 642 source rows.

The Entries screen now also offers a local XLSX picker. It parses the first worksheet on-device and displays all recognized dated credit/debit rows, with search and type filtering across the imported rows. Imported data is intentionally held only in the Entries ViewModel's memory for the current process; it is not uploaded, copied into the APK, or persisted. The selected file must be chosen again after the app process ends. The workbook parser supports common date/description/credit/debit headers and XLSX shared or inline strings; it does not support legacy `.xls`, formulas without cached values, or arbitrary workbook layouts. Verify the header mapping against the user's workbook when the file is available.

An Account Access route is a UI-only prototype. Its registration form derives Full Name from First and Last Name, and all entered values remain transient ViewModel state. Login, OTP, PIN, password, fingerprint, and social provider controls do not authenticate, create accounts, send network requests, or save credentials. Do not treat this screen as user-specific access control. A real sign-in flow requires an approved identity provider, secure credential handling, and privacy/data-retention decisions first.

Repayment-schedule PDFs are processed on-device: PDFBox extracts selectable text first, then bundled ML Kit text recognition performs OCR when the extracted text does not contain enough recognized schedule details. For password-protected PDFs, the user can enter the password in the import form; it is used only for that in-memory import attempt and is never persisted or uploaded. OCR uses a temporary decrypted copy when needed, while the original PDF remains stored in app-private storage. Parsed values only prefill the form and must be reviewed before saving. If a valid PDF unlocks but its repayment details cannot be recognized, it is still saved locally and listed as an imported document, with a message to enter the EMI details manually. Unsupported, encrypted without a password, or otherwise inaccessible PDFs are not saved. PDFs are limited to 20 MB; only the first 20 pages are processed.

EMI schedules use the selected first due date as a monthly recurrence anchor. Short months clamp the due date to their last day without changing the original anchor day for later months. Completed installments remain user-confirmed through “Mark 1 paid”; elapsed dates do not automatically count as payments. The form derives pending installments from tenure minus completed installments and keeps monthly/annual interest rates synchronized using nominal conversion (annual = monthly × 12).

## Hilt/Kotlin metadata compatibility override

The version catalog currently pins Hilt to 2.61 and Kotlin/KSP to 2.5.0/2.3.16. `app/build.gradle.kts` forces `org.jetbrains.kotlin:kotlin-metadata-jvm` to Kotlin 2.5.0 and adds it to KSP's processor classpath. `dependencyInsight` confirms Hilt 2.61's `dagger-compiler` requests metadata 2.3.21, which is otherwise selected for the processor. The override aligns the metadata reader with the Kotlin compiler's emitted metadata format; this is a build-time processor dependency, not an app runtime dependency.

The resolution strategy uses `configurations.configureEach`, so the force applies to all app configurations, not only KSP. This is broader than ideal and could affect another processor or runtime library that expects an older metadata reader. Do not remove or narrow it without a compatibility check: run a clean KSP/Hilt generation build and tests with the target Hilt version, verify generated Hilt components, and inspect dependency resolution. Remove it only when the chosen Hilt compiler natively reads Kotlin 2.5 metadata and no other processor requires the override. The current generated Hilt/KSP compilation, debug assembly, and unit tests succeed with the override; it is not evidence that every Hilt feature or minified release build is validated.

## Realm Kotlin status

Realm Kotlin remains the selected database direction for a later data-layer phase. No Realm plugin, SDK dependency, schema, or migration is included yet.

As checked on 2026-12-17:

- MongoDB's Atlas Device SDKs were deprecated in September 2024 and reached end-of-life/removal on September 30, 2025. MongoDB states that the local database continues as an open-source project and points to community branches without Device Sync.
- The Gradle Plugin Portal still lists Realm Kotlin 3.0.0 as latest, created October 3, 2024. The community repository's latest published compatibility row (Realm 2.3.0) requires Kotlin 2.0.20+ but lists Gradle only through 8.5.
- This project uses Kotlin 2.5.0, KSP 2.3.16, AGP 9.5.3, and Gradle 9.9.4. Realm's published matrix does not establish compatibility with Kotlin 2.5/Gradle 9.9, and the last plugin publication is over two years old. Realm remains the selected requirement, but it is not an evidence-backed integration choice for this toolchain today.

### Phase 2 database recommendation (no database added)

Do not silently replace Realm. Ask for approval before changing the product's selected database. If the owner permits a fallback after the Realm gate fails:

1. **Room 2.8.5 is the recommended Android-only pilot.** Android's official Room docs recommend Room over direct SQLite, document KSP code generation, compile-time SQL verification, and schema migration support. Room 2.8.5 is listed stable in the AndroidX release notes (September 9, 2026). The existing KSP 2.3.16 release notes list Gradle 8.13+ and Kotlin Gradle Plugin 2.2.10+ as minimums, which this toolchain exceeds. Neither source publishes an explicit Kotlin 2.5.0 + AGP 9.5.3 + Gradle 9.9.4 compatibility guarantee, so first run an isolated compiler/database/migration spike; these minimums alone do not prove compatibility. Trade-off: relational schema and SQL fit the transaction ledger and preserve explicit migrations, but are less object-graph-oriented than Realm.
2. **Android platform SQLite is the fallback with the least compiler-plugin uncertainty.** It is part of Android and does not add a Kotlin compiler plugin, but schema/query validation, mapping, and migration mechanics become app-maintained work. Android recommends Room instead for non-trivial structured storage, so this is not the first choice.
3. **SQLDelight is a possible SQL-oriented alternative, not a confirmed compatible choice.** Its official project documents generated, type-safe Kotlin APIs from SQL and Android SQLite support; its current plugin artifact is 2.4.1. The reviewed documentation does not publish an explicit Kotlin 2.5.0/AGP 9.5.3/Gradle 9.9.4 matrix. Its Gradle plugin/compiler adds another compatibility surface and requires a spike.

Therefore the near-term recommendation is to **keep Realm deferred**, perform a disposable compatibility spike for Realm 3.0.0/community branch against this exact toolchain, and prepare Room 2.8.5 as the approved fallback only if Realm cannot pass or is not maintainable enough. Domain models and repository interfaces must remain database-independent either way.

Sources:

- [Realm Kotlin repository](https://github.com/realm/realm-kotlin)
- [Realm Kotlin community branch](https://github.com/realm/realm-kotlin/tree/community)
- [Realm Kotlin compatibility matrix](https://github.com/realm/realm-kotlin/blob/community/README.md#version-compatibility-matrix)
- [MongoDB Device SDK deprecation notice](https://www.mongodb.com/docs/atlas/device-sdks/deprecation/)
- [Realm Kotlin Gradle plugin](https://plugins.gradle.org/plugin/io.realm.kotlin)
- [AndroidX Room releases](https://developer.android.com/jetpack/androidx/releases/room)
- [Room local database guidance](https://developer.android.com/training/data-storage/room)
- [KSP releases and toolchain minimums](https://github.com/google/ksp/releases)
- [SQLDelight project](https://github.com/sqldelight/sqldelight)
- [SQLDelight current Gradle plugin artifact](https://central.sonatype.com/artifact/app.cash.sqldelight/app.cash.sqldelight.gradle.plugin)
