# Dokandar — instructions for Claude

Free, offline-first Android app for Bangladeshi shopkeepers: party dues (খাতা), cashbox and stock. Bangla first.

## Source of truth
- docs/PRD.md — features F01–F21, screens S01–S20, rules R-…, acceptance criteria
- docs/TECH_SPEC.md — architecture, schema, build plan (task IDs M0.1 … M7.4)
- docs/DESIGN.md — design system tokens and the link to the screen mockups

## Stack
Kotlin 2.x · Jetpack Compose (Material 3) · Room · Hilt (KSP) · Navigation Compose with type-safe routes ·
DataStore · WorkManager · kotlinx-datetime · kotlinx.serialization · OkHttp (Drive REST only).
minSdk 24, compileSdk 37.2, targetSdk 37, JDK 17 bytecode. Core library desugaring on.
Kotlin stays on 2.4.x until Hilt supports Kotlin 2.5 metadata (Hilt 2.61 fails on 2.5.0).
AGP 9 built-in Kotlin: never apply org.jetbrains.kotlin.android.

## Modules
Convention plugins in build-logic/: dokandar.android.application, dokandar.android.library,
dokandar.android.library.compose, dokandar.android.feature, dokandar.hilt, dokandar.jvm.library.
- :app — MainActivity, NavHost, bottom bar, app-lock gate, DI wiring, debug seed menu
- :core:domain — pure Kotlin: models, rules (R-…), use cases, repository interfaces, BnFormat. No Android imports.
- :core:data — Room database, entities, DAOs, repositories, DataStore
- :core:platform — PDF, receipt images, share intents, photos, backup and Drive, workers, biometrics
- :core:designsystem — DokandarTheme, DokandarColors, typography, shared components
- :feature:khata · :feature:cashbox · :feature:stock · :feature:settings (includes onboarding)
Feature modules depend only on :core:domain and :core:designsystem.

## Commands
- Build: ./gradlew assembleDebug
- All unit tests: ./gradlew testDebugUnitTest
- Domain tests only: ./gradlew :core:domain:test
- Data tests (Room in memory under Robolectric): ./gradlew :core:data:testDebugUnitTest
- Encryption test (needs a device or emulator): ./gradlew :core:data:connectedDebugAndroidTest
- Format and lint: ./gradlew spotlessApply lint (ktlint with Compose rules; CI=true makes lint warnings errors, as on GitHub)
- Before every commit: ./gradlew spotlessCheck lint testDebugUnitTest
- Screenshots (Robolectric, no emulator): ./gradlew testDebugUnitTest -Pscreenshots → <module>/build/screenshots/
- Whole-app tests (app/src/test): extend testing/AppTest, annotate @HiltAndroidTest with Config(application = HiltTestApplication::class). TestDatabaseModule swaps SQLCipher for in-memory Room; RecordingLanguageController + applyPendingLanguage() stand in for Android recreating the activity after a language change
- Debug seed data: debug build → মেন্যু → "ডেভেলপার: ডেমো ডাটা" (code in core/data/src/debug and app/src/debug; tests in src/testDebug)
- CI: .github/workflows/ci.yml runs spotlessCheck, lint, testDebugUnitTest and assembleDebug on every PR and push to main

## Rules that must not break
- Money is Long paisa (৳12.50 = 1250). Never Double or Float for money. Stock quantity is Long milli-units.
- Never store balances, cash in hand or stock value as the source of truth. Compute them with the rules in :core:domain. Any cache must be rebuildable.
- The database is encrypted with SQLCipher; never open it without the Keystore-wrapped passphrase, and never write a plain copy anywhere except into a backup zip.
- Soft delete only (deletedAt). Write an edit_log row in the same transaction as every edit or delete (db.withTransaction + logChange).
- SQL totals in DAOs (party_balances, cash in hand, day breakdown, stock quantity) must match the rules in :core:domain; the tests in core/data check them against each other.
- Every Room schema change: bump the version, add a Migration and its test, commit the exported schema. Never use fallbackToDestructiveMigration.
- No hard-coded user-facing text. Strings go in values/strings.xml (Bangla, default) and values-en/strings.xml.
- Colours only through DokandarColors or MaterialTheme, never Color(0x…) in feature code.
  Gave side (দিলাম, পাবো) = colors.gave. Got side (পেলাম, দেবো) = colors.got.
- Font: Hind Siliguri only, through DokandarTypography.
- Numbers, money and dates on screen, receipts and PDFs only through BnFormat (Bangla digits, lakh grouping, ৳).
- No SQL window functions or other features newer than the SQLite on API 24 phones.
- Every change in :core:domain needs unit tests. The report's worked examples must keep passing.
- No network calls except Google Drive backup. No analytics or ads SDKs. No READ_CONTACTS or CAMERA permission in the MVP.

## Workflow
- One task per session (for example M2.3) on branch feat/<task-id>-<slug>.
- UI work: @Preview in light and dark for every new screen; attach screenshots to the PR.
- PR title "<task-id>: <summary>"; the body says what changed and how it was tested.
- If the spec and the code disagree, stop and ask; don't silently pick one.
