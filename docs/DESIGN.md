# Dokandar design system

The screen mockups (S01–S20, light and dark) and the design-system boards live in the design canvas:
https://claude.ai/artifact/GpryX3DmP6nw2z7VnWLy1o

The code version of the tokens lives in `core/designsystem/src/main/kotlin/com/dokandar/core/designsystem/theme/`.

## Colour roles

| Role | Light | Dark | Use |
| --- | --- | --- | --- |
| primary (got) | #04765F | #3CC4A6 | পেলাম, দেবো, main actions |
| primaryDark | #035948 | #A6E3D7 | selected tab, text on mintLight |
| onPrimary | #FFFFFF | #0C1A17 | text on primary |
| greenCard / onGreenCard | #04765F / #FFFFFF | #0F5A4A / #E6F4F0 | totals card |
| mint | #67BFB1 | #3E8F82 | secondary |
| mintLight | #A6E3D7 | #1E4A41 | tab indicator, chips |
| mintPale | #DDF5EF | #183129 | soft fills |
| heroFrom → heroTo | #C3F4EC → #E8FDF9 | #123D35 → #13261F | hero header gradient |
| background | #F2FBF8 | #0C1A17 | screens |
| card | #FFFFFF | #13261F | cards, bottom bar |
| line | #E3EFEB | #22392F | dividers, outlines |
| ink | #0F1F1B | #E6F4F0 | main text |
| muted | #4A6A66 | #93B3AC | secondary text |
| gold / onGold | #F6DD82 / #4A3700 | same | highlights |
| guestDot | #E0A91B | same | decoration only |
| negative (gave) | #A85808 | #F0A060 | দিলাম, পাবো |
| off / offTrack | #D3DDDA / #C9D6D2 | #2C403A | disabled, switch tracks |

The amount word (পাবো / দেবো, দিলাম / পেলাম) always goes with the colour; colour alone never carries meaning.

## Type

Hind Siliguri 400/500/600/700 only. Display 28/40, headline 22/32, title 18/26, body large 16/24, body 14/21, label 13/19, caption 12/18 (sp). Line height is about 1.45 × size for Bangla.

## Shape and spacing

Inputs 12 dp, cards 16 dp, sheets 24 dp, buttons fully rounded. Spacing grid 4, 8, 12, 16, 24, 32 dp. Touch targets at least 48 dp.

## Components in code

All in `core/designsystem/.../component/`; icons in `icon/DkIcons.kt`. Every component reads colours through `Dk.colors`.

| Component | Use |
| --- | --- |
| `DkButton`, `DkOutlineButton`, `DkTextButton`, `DkFab` | Primary 52 dp, outline and text 48 dp, extended FAB 56 dp |
| `DkEntryButtons` | দিলাম (gave, left) and পেলাম (got, right) pair with arrows |
| `DkAmount`, `DkAmountInline`, `AmountTone`, `HIDDEN_AMOUNT` | Amount with its direction word; hidden amounts for F14 |
| `DkAvatar`, `initialsOf` | Initials avatar; first written syllable ("প্রাণ" → "প্রা") |
| `DkTotalsCard`, `TotalItem` | Green totals card |
| `DkHeroHeader` | Gradient header with shop badge, date and eye toggle (খাতা and ক্যাশবক্স only) |
| `DkSearchField` | 48 dp search box |
| `DkFilterChip`, `DkSegmented`, `DkTag` | Filters, two-way toggle, small pills |
| `DkBanner`, `BannerKind` | Gold attention banner, mintPale info banner |
| `DkEmptyState` | Open-ledger drawing, title, help line, optional action |
| `DkNavBar`, `DkNavItem` | Four-tab bottom bar |
| `DkTopBar` | 56 dp bar with back arrow (or close cross on S05) and title, an optional subtitle (S07 "সাপ্লায়ার · নতুন লেনদেন") and optional end actions such as S06 edit (S02 onwards) |
| `DkTextField` | Outlined 56 dp field with label on the border, hint or error line, length limit (S02, S05) |
| `DkChoiceCards`, `Choice` | 56 dp radio cards; the chosen one is mint with a primary outline (S01 language) |
| `DkWelcomeIllustration` | S01 shop-and-khata drawing in theme colours |

`catalog/Catalog.kt` shows them all (`DesignSystemCatalog`) and has the Bangla type specimen (`BanglaSpecimen`). Screenshot tests render both, and fail if any text is cut off at 130% font size:

```bash
./gradlew :core:designsystem:testDebugUnitTest -Pscreenshots
```

Still to come with their screens: amount keypad (S07), dialog and undo snackbar (M3.4), receipt card (S08).
