# Dokandar (দোকানদার)

A free, offline-first Android app for Bangladeshi shopkeepers: party dues (খাতা), a daily cashbox and stock. Bangla first.

Native Android: Kotlin, Jetpack Compose (Material 3), Room with SQLCipher, Hilt. minSdk 24.

## Build

Needs JDK 17 or newer and the Android SDK (platform 37.2).

```bash
./gradlew assembleDebug testDebugUnitTest
```

The debug APK lands in `app/build/outputs/apk/debug/`. Install it on a phone with `adb install` or by copying the file.

## Docs

- `CLAUDE.md`: the rules every change follows
- `docs/`: product requirements, technical spec and design system

## Licences

Hind Siliguri is © Indian Type Foundry, under the SIL Open Font License 1.1 (`core/designsystem/OFL-HindSiliguri.txt`).
