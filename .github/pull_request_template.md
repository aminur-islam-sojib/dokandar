## Task

<!-- Build-plan task ID and title, for example "M2.3: Party form". -->

## What changed

-

## How it was tested

- [ ] `./gradlew spotlessCheck lint testDebugUnitTest assembleDebug` passes
- [ ] New domain code has unit tests (CLAUDE.md)
- [ ] UI changes: screenshots in light and dark attached below

## Screenshots

<!-- Light and dark, for any screen this PR adds or changes. -->

## Checklist

- [ ] Money is Long paisa; no Double or Float for money
- [ ] No hard-coded user-facing text; Bangla in values/, English in values-en/
- [ ] Colours only through Dk.colors or MaterialTheme
- [ ] Room schema change: version bumped, migration and its test added, schema exported
