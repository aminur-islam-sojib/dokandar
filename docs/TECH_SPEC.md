# Dokandar technical spec and build plan

Exported 16 Dec 2026 from the living doc: https://claude.ai/artifact/TnSttiG2enrp69X9GcHtxA

Dokandar is a native Android app in Kotlin and Jetpack Compose, offline-first, with Room on the phone and backups in the owner's Google Drive. This spec turns the MVP product requirements (features F01–F21, screens S01–S20, rules R-…) into an architecture, a schema and a build plan sized for one Claude Code session per task.

## Architecture

*Diagram: Rules live in a pure Kotlin core; Android code stays at the edges (architecture · 4 layers, data flows down and streams back up)*

Screens send events to their ViewModel, which calls use cases in `:core:domain`. The domain holds every money rule and only defines repository interfaces. `:core:data` and `:core:platform` implement those interfaces, and Hilt wires them in. Room returns `Flow`s, so a saved entry updates every screen that shows it without manual refresh. The only network traffic is the backup worker talking to the owner's Google Drive app folder.

## Modules and packages

The project has nine Gradle modules. Feature modules depend only on `:core:domain` and `:core:designsystem`, and Hilt binds the implementations from `:core:data` and `:core:platform`. This keeps business logic testable on the JVM and ready for Kotlin Multiplatform.

| Module | Type | Holds |
| --- | --- | --- |
| `:app` | Android app | `Application` (Hilt), `MainActivity`, `NavHost`, bottom bar, app-lock gate, WorkManager setup, debug seed menu |
| `:core:domain` | Pure Kotlin/JVM | Models, rules (R-…), use cases, repository interfaces, `BnFormat` formatter. No Android imports |
| `:core:data` | Android library | Room database, entities, DAOs, the `party_balances` view, mappers, repository implementations, Preferences DataStore |
| `:core:platform` | Android library (uses `:core:designsystem` fonts and palette) | Statement PDF and receipt images, share intents, contact picker, photo storage, backup zip, Google Drive client, workers, biometrics |
| `:core:designsystem` | Android library | `DokandarTheme`, `DokandarColors`, Hind Siliguri typography, shapes, shared components |
| `:feature:khata` | Android library | S03–S09: home, party form, ledger, entry form, receipt, statement |
| `:feature:cashbox` | Android library | S10–S12: cashbox home, cash entry, low-cash dialog |
| `:feature:stock` | Android library | S13–S16: stock home, product form, product ledger, stock move form |
| `:feature:settings` | Android library | S01–S02 onboarding, S17 menu, S18 backup, S19 app lock, S20 recycle bin |

**Packages.** The root is `com.dokandar` (a placeholder: the application ID cannot change after the first Play release, so fix it once the app name is final). Each module mirrors its path, for example `com.dokandar.core.domain` and `com.dokandar.feature.khata`.

Inside a feature module:

- `ui/` — stateless screen composables and their components
- `<Screen>ViewModel.kt` — one ViewModel per screen
- `navigation/` — the screen's route class and a `NavGraphBuilder` extension

Inside `:core:domain`:

- `model/` — `Party`, `PartyTxn`, `CashEntry`, `Product`, `StockMove`, `Money`
- `rules/` — the R-… functions
- `usecase/` — for example `AddPartyTxn` and `ObservePartyLedger`
- `repository/` — interfaces only
- `format/` — `BnFormat`

A small `build-logic/` folder holds convention plugins (`dokandar.android.library`, `dokandar.android.feature`, `dokandar.jvm.library`), so each module's build file stays a few lines long.

## Data layer

Room stores everything in one SQLite file. The MVP has eight tables plus one view. Money is `Long` paisa, stock quantity is `Long` milli-units (qty × 1000), and dates are `yyyy-MM-dd` strings. Derived values (balances, cash in hand, average cost) are never stored.

```kotlin
@Entity(tableName = "businesses")
data class BusinessEntity(
    @PrimaryKey val id: String,          // UUID
    val name: String,
    val phone: String?,                  // normalised 01XXXXXXXXX
    val address: String?,
    val paymentNumber: String?,          // bKash / Nagad, printed on receipts and reminders
    val logoPath: String?,               // relative to filesDir
    val createdAt: Long,                 // epoch millis
    val updatedAt: Long,
)

enum class PartyType { CUSTOMER, SUPPLIER }

@Entity(
    tableName = "parties",
    foreignKeys = [ForeignKey(BusinessEntity::class, ["id"], ["businessId"])],
    indices = [Index("businessId"), Index("businessId", "phone")],
)
data class PartyEntity(
    @PrimaryKey val id: String,
    val businessId: String,
    val type: PartyType,
    val name: String,
    val phone: String?,
    val photoPath: String?,
    val openingAmount: Long,             // paisa, signed like a balance: > 0 = আমি দেবো, < 0 = আমি পাবো (S05 chip, preset by R-P2)
    val openingDate: String,             // yyyy-MM-dd
    val archived: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
)

@Entity(
    tableName = "party_txns",
    foreignKeys = [ForeignKey(PartyEntity::class, ["id"], ["partyId"])],
    indices = [Index("partyId", "entryDate", "createdAt"), Index("businessId", "entryDate")],
)
data class PartyTxnEntity(
    @PrimaryKey val id: String,
    val businessId: String,
    val partyId: String,
    val gaveAmount: Long,                // দিলাম, paisa
    val gotAmount: Long,                 // পেলাম, paisa
    val note: String?,
    val photoPath: String?,
    val entryDate: String,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
)

enum class CashKind { CASH_SALE, CASH_PURCHASE, EXPENSE, OWNER_IN, OWNER_OUT, OPENING_CASH, ADJUSTMENT }

@Entity(tableName = "cash_entries", indices = [Index("businessId", "entryDate")])
data class CashEntryEntity(
    @PrimaryKey val id: String,
    val businessId: String,
    val kind: CashKind,
    val amount: Long,                    // paisa; > 0, except ADJUSTMENT which is signed
    val note: String?,
    val entryDate: String,
    val linkedEntryId: String?,          // set on an OWNER_IN created by the low-cash prompt (R-C4)
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
)

@Entity(tableName = "units", indices = [Index("businessId", "name", unique = true)])
data class UnitEntity(
    @PrimaryKey val id: String,
    val businessId: String,
    val name: String,                    // কেজি, পিস, বস্তা … or a custom one
    val builtIn: Boolean,
    val sortOrder: Int,
)

@Entity(
    tableName = "products",
    foreignKeys = [ForeignKey(UnitEntity::class, ["id"], ["unitId"])],
    indices = [Index("businessId", "name"), Index("unitId")],
)
data class ProductEntity(
    @PrimaryKey val id: String,
    val businessId: String,
    val name: String,
    val unitId: String,
    val archived: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
)

enum class MoveDirection { IN, OUT }

@Entity(
    tableName = "stock_moves",
    foreignKeys = [ForeignKey(ProductEntity::class, ["id"], ["productId"])],
    indices = [Index("productId", "moveDate", "createdAt")],
)
data class StockMoveEntity(
    @PrimaryKey val id: String,
    val businessId: String,
    val productId: String,
    val direction: MoveDirection,
    val qtyMilli: Long,                  // 2.5 কেজি = 2500
    val totalCost: Long?,                // paisa; required for IN, null for OUT
    val partyTxnId: String?,             // Phase 2 link to a supplier or customer entry
    val note: String?,
    val moveDate: String,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
)

enum class EditAction { EDIT, DELETE, RESTORE }

@Entity(tableName = "edit_log", indices = [Index("tableName", "rowId")])
data class EditLogEntity(
    @PrimaryKey val id: String,
    val tableName: String,
    val rowId: String,
    val action: EditAction,
    val oldValuesJson: String,           // kotlinx.serialization of the row before the change
    val changedAt: Long,
)
```

Room stores enums as their names (TEXT) without a converter. Deleting a party soft-deletes its live entries with the same `deletedAt`, and restoring it brings back exactly those, so balances and cash in hand never count entries of a deleted party (decided in M1.2). The report's `avg_cost_after` column is dropped, because average cost is recomputed from history (R-S4). Phase 2 columns (sale price, low-stock level, barcode) and the `cash_counts` and `notes` tables arrive later through migrations. App settings live in Preferences DataStore, not Room: language, digits mode, theme, PIN hash and salt, biometric flag, auto-backup flag, last backup time and result, Drive account, active business ID, onboarding done, dismissed tips.

### Key queries

A `@DatabaseView` gives every screen the same balance logic (R-P1, R-P2). A positive balance means দেবো and a negative one পাবো.

```sql
CREATE VIEW party_balances AS
SELECT p.id, p.businessId, p.type, p.name, p.phone,
       p.openingAmount
         + COALESCE(SUM(t.gotAmount), 0) - COALESCE(SUM(t.gaveAmount), 0) AS balance,
       MAX(COALESCE(MAX(t.createdAt), 0), p.createdAt) AS lastActivity
FROM parties p
LEFT JOIN party_txns t ON t.partyId = p.id AND t.deletedAt IS NULL
WHERE p.deletedAt IS NULL AND p.archived = 0
GROUP BY p.id;

-- Home totals (R-P3)
SELECT COALESCE(SUM(CASE WHEN balance < 0 THEN -balance END), 0) AS totalPabo,
       COALESCE(SUM(CASE WHEN balance > 0 THEN balance END), 0)  AS totalDebo
FROM party_balances WHERE businessId = :businessId;
```

**Running balance: computed in Kotlin, not SQL.** SQLite added window functions in version 3.25. Android's built-in SQLite is older than that on many API levels inside our `minSdk` 24 range, so a `SUM() OVER (…)` query would crash on older phones. The DAO returns a party's entries ordered by `entryDate, createdAt`, and the domain function `runningBalances()` (R-P4) adds them up. A ledger has hundreds to a few thousand rows, so this costs a few milliseconds. Robolectric's SQLite is newer than old devices', which is one more reason not to rely on newer SQL features.

```sql
-- Ledger rows for one party (R-P4 order)
SELECT * FROM party_txns WHERE partyId = :partyId AND deletedAt IS NULL
ORDER BY entryDate ASC, createdAt ASC;

-- Cash in hand at the end of a date (R-C1, R-C2)
SELECT
  (SELECT COALESCE(SUM(CASE WHEN kind IN ('CASH_SALE','OWNER_IN','OPENING_CASH','ADJUSTMENT')
                            THEN amount ELSE -amount END), 0)
     FROM cash_entries
     WHERE businessId = :b AND entryDate <= :date AND deletedAt IS NULL)
+ (SELECT COALESCE(SUM(CASE WHEN p.type = 'CUSTOMER' THEN t.gotAmount ELSE -t.gaveAmount END), 0)
     FROM party_txns t JOIN parties p ON p.id = t.partyId
     WHERE t.businessId = :b AND t.entryDate <= :date
       AND t.deletedAt IS NULL AND p.deletedAt IS NULL) AS cashInHand;

-- Breakdown rows for one day on S10
SELECT kind, SUM(amount) AS total FROM cash_entries
WHERE businessId = :b AND entryDate = :date AND deletedAt IS NULL GROUP BY kind;

SELECT COALESCE(SUM(CASE WHEN p.type = 'CUSTOMER' THEN t.gotAmount END), 0)  AS duesCollected,
       COALESCE(SUM(CASE WHEN p.type = 'SUPPLIER' THEN t.gaveAmount END), 0) AS supplierPayments
FROM party_txns t JOIN parties p ON p.id = t.partyId
WHERE t.businessId = :b AND t.entryDate = :date AND t.deletedAt IS NULL AND p.deletedAt IS NULL;

-- Stock quantity per product (S13); value comes from replaying moves (R-S1–R-S3)
SELECT pr.id, pr.name, u.name AS unit,
       COALESCE(SUM(CASE WHEN m.direction = 'IN' THEN m.qtyMilli ELSE -m.qtyMilli END), 0) AS qtyMilli
FROM products pr JOIN units u ON u.id = pr.unitId
LEFT JOIN stock_moves m ON m.productId = pr.id AND m.deletedAt IS NULL
WHERE pr.businessId = :b AND pr.deletedAt IS NULL
GROUP BY pr.id;

-- Moves for value replay, all products in one pass
SELECT * FROM stock_moves WHERE businessId = :b AND deletedAt IS NULL
ORDER BY productId, moveDate ASC, createdAt ASC;
```

Entries of a party in the recycle bin are left out of cash too, so restoring the party restores everything together. Stock value replays every move on each change. That is fine for MVP sizes. If a shop passes about 20,000 moves, add a rebuildable `product_stock` cache table.

**Migrations.** `exportSchema = true`, with JSON schemas committed under `core/data/schemas/`. Every version bump ships a `Migration` (or an `AutoMigration` for additive changes) and a `MigrationTestHelper` test. `fallbackToDestructiveMigration()` is never used, because it would wipe a shop's books.

**Encryption (decided for the MVP).** The Room database is encrypted with SQLCipher for Android (`net.zetetic:sqlcipher-android`, latest stable), plugged in through `SupportOpenHelperFactory`. On first launch the app makes a random 32-byte passphrase, wraps it with an AES-256-GCM key held in the Android Keystore, and stores only the wrapped form in a small file in `noBackupFilesDir` (`db_key.bin`). A file, not DataStore, because Room opens the database synchronously and DataStore would need `runBlocking` there (decided in M1.2). Photos stay in app-private storage. The Keystore key never leaves the phone, so a backup cannot carry the encrypted file. Instead, backup exports a plain copy with `sqlcipher_export` into the zip, which goes only to the owner's Drive app folder or a file they pick. On restore, that copy is imported and re-encrypted with the new phone's key. SQLCipher adds native libraries for each CPU type, so check the download stays within the 15 MB target using an App Bundle. This work belongs to task M1 (data layer); restore handling belongs to the backup task in M6.

## Domain rules

Every rule in the PRD is one small, pure Kotlin function in `:core:domain/rules`, with unit tests. Dates use `kotlinx-datetime` `LocalDate`, which keeps the module Multiplatform-ready. On Android it needs core library desugaring for API 24–25.

```kotlin
// R-M1: money is Long paisa everywhere; Money wraps it for type safety in the domain
@JvmInline value class Money(val paisa: Long) {
    operator fun plus(o: Money) = Money(paisa + o.paisa)
    operator fun minus(o: Money) = Money(paisa - o.paisa)
}

// R-P2: S05 presets the opening side by type (customer → আমি পাবো, supplier → আমি দেবো); the owner can flip it.
// openingAmount is stored signed like a balance, so nothing after saving needs the party type.
fun defaultOpeningSign(type: PartyType): Long =
    if (type == PartyType.SUPPLIER) 1 else -1

// R-P1: balance > 0 = দেবো (we owe), < 0 = পাবো (they owe), 0 = settled
fun partyBalance(opening: Long, txns: List<PartyTxn>): Long =
    opening + txns.sumOf { it.got - it.gave }

enum class BalanceSide { PABO, DEBO, SETTLED }
fun sideOf(balance: Long) = when {
    balance > 0 -> BalanceSide.DEBO
    balance < 0 -> BalanceSide.PABO
    else -> BalanceSide.SETTLED
}

// R-P4: order by entry date, then creation time; running balance after each row
fun runningBalances(opening: Long, txns: List<PartyTxn>): List<LedgerRow> {
    var b = opening
    return txns.sortedWith(compareBy({ it.entryDate }, { it.createdAt }))
        .map { b += it.got - it.gave; LedgerRow(it, b) }
}

// R-C2: what a party entry does to cash
fun cashEffect(type: PartyType, gave: Long, got: Long): Long = when (type) {
    PartyType.CUSTOMER -> got      // বাকি আদায় (in); credit sales (gave) touch no cash
    PartyType.SUPPLIER -> -gave    // পেমেন্ট দেয়া (out); goods on credit (got) touch no cash
}

fun cashEffect(kind: CashKind, amount: Long): Long = when (kind) {
    CashKind.CASH_SALE, CashKind.OWNER_IN, CashKind.OPENING_CASH -> amount
    CashKind.CASH_PURCHASE, CashKind.EXPENSE, CashKind.OWNER_OUT -> -amount
    CashKind.ADJUSTMENT -> amount  // signed
}

// R-C1: cash in hand at the end of a date
fun cashInHand(moves: List<CashMove>, onOrBefore: LocalDate): Long =
    moves.filter { it.date <= onOrBefore }.sumOf { it.signed }

// R-C3: today's sale = cash sales of that date
fun daySale(entries: List<CashEntry>, date: LocalDate): Long =
    entries.filter { it.kind == CashKind.CASH_SALE && it.date == date }.sumOf { it.amount }

// R-C4: shortfall that triggers the low-cash prompt (0 = no prompt)
fun shortfall(cashAtEndOfEntryDate: Long, outAmount: Long): Long =
    (outAmount - cashAtEndOfEntryDate).coerceAtLeast(0)

// R-S1 to R-S3: replay moves; integer value tracking avoids floating-point drift
data class StockState(val qtyMilli: Long = 0, val valuePaisa: Long = 0)

sealed interface StockResult {
    data class Ok(val state: StockState) : StockResult
    data class Insufficient(val move: StockMove, val availableMilli: Long) : StockResult  // R-S6
}

fun replayStock(moves: List<StockMove>): StockResult {
    var s = StockState()
    for (m in moves.sortedWith(compareBy({ it.date }, { it.createdAt }))) {
        s = when (m.direction) {
            MoveDirection.IN -> StockState(s.qtyMilli + m.qtyMilli, s.valuePaisa + m.totalCost!!)
            MoveDirection.OUT -> {
                if (m.qtyMilli > s.qtyMilli) return StockResult.Insufficient(m, s.qtyMilli)
                val removed = mulDivRoundHalfUp(s.valuePaisa, m.qtyMilli, s.qtyMilli) // R-S2
                StockState(s.qtyMilli - m.qtyMilli, s.valuePaisa - removed)
            }
        }
    }
    return StockResult.Ok(s)
}
```

`mulDivRoundHalfUp(a, b, c)` computes a × b ÷ c without overflow; on the JVM it uses `BigInteger`, swapped for an `expect`/`actual` if the module goes Multiplatform. Average cost per unit is only displayed (value ÷ quantity) and never stored. R-S4 is the replay itself: any edit, delete or backdated move re-runs `replayStock`, and an edit that turns a later sale into `Insufficient` is rejected.

**The other rules**

- **R-M2 display:** summary cards drop `.00` on whole taka; ledgers, receipts and PDFs always show 2 decimals. Bangla digits unless the user picks English digits. Lakh grouping and `৳` are applied by `BnFormat` (UI layer section).
- **R-P3 home totals:** sum of negative balances = মোট পাবো, sum of positive balances = মোট দেবো, over parties not deleted or archived.
- **R-C5 opening cash:** the first visit to S10 asks for the cash in the drawer and saves one `OPENING_CASH` entry dated today. Later corrections are `ADJUSTMENT` entries.
- **R-S5 quantity precision:** up to 3 decimals, stored ×1000. The input rejects a fourth decimal.
- **R-D1 dates:** `entryDate` ≤ the device's today. The date picker disables future days, and the use case rejects them too.
- **R-D2 soft delete:** delete sets `deletedAt`, restore clears it. The purge worker hard-deletes rows (and their photos) older than 30 days.
- **R-D3 edit history:** every update or delete writes the old row to `edit_log` in the same Room transaction.
- **R-L1 limits:** at most ৳10 crore (10,000,000,000 paisa) per amount; quantity at most 1,000,000 units; names ≤ 60 characters; notes ≤ 200; one photo ≤ 300 KB per entry.

### Unit-test cases

| Rule | Given | Expect |
| --- | --- | --- |
| R-P1, R-P2 | Supplier Pran, opening ৳100, then one entry gave ৳1,000 + got ৳1,200 | Balance +30,000 paisa, side DEBO (দেবো ৳300) |
| R-P2 | Customer, opening ৳500, then got ৳200 | Balance −30,000 paisa, side PABO (পাবো ৳300) |
| R-P4 | Entries on 15 Dec and 17 Dec, then a new one backdated to 16 Dec | New row sits in the middle; the 17 Dec running balance changes |
| R-P3 | Balances +300, −500, −200, 0 | পাবো 700, দেবো 300 |
| R-C1, R-C2 | OWNER\_IN 1,000; supplier gave 1,000; CASH\_SALE 800, all on 15 Dec | Cash in hand 800; before the sale 0 |
| R-C2 | Supplier got ৳1,200 (goods) | Cash effect 0 |
| R-C3 | CASH\_SALE 800 and OWNER\_IN 1,000 on 15 Dec | Day sale 800 |
| R-C4 | Cash at end of date 0, supplier payment 1,000 | Shortfall 1,000 |
| R-S1, R-S2, R-S3 | Rice IN 20 বস্তা for ৳1,200, then OUT 10 | After IN: avg ৳60; after OUT: 10 বস্তা, value ৳600 |
| R-S6 | 10 বস্তা in stock, OUT 11 | `Insufficient`, available 10,000 milli |
| R-S4 | Edit the IN to 5 বস্তা after OUT 10 exists | Rejected |
| R-M2 | 120,000 paisa in a ledger; 1,234,567 taka on a card | "৳১,২০০.০০"; "৳১২,৩৪,৫৬৭" |
| R-D1 | Entry dated tomorrow | Rejected |
| R-L1 | Amount ৳10 crore + 1 paisa | Rejected |

## UI layer

Compose with Material 3, themed by the brand palette through a custom `DokandarColors` object; dynamic colour is off. Hind Siliguri is the only font. Every screen has a stateless composable fed by one ViewModel.

### Colours

```kotlin
@Immutable
data class DokandarColors(
    val primary: Color, val primaryDark: Color, val onPrimary: Color,
    val greenCard: Color, val onGreenCard: Color,
    val mint: Color, val mintLight: Color, val mintPale: Color,
    val heroFrom: Color, val heroTo: Color,
    val background: Color, val card: Color, val line: Color,
    val ink: Color, val muted: Color,
    val gold: Color, val onGold: Color, val guestDot: Color,
    val negative: Color, val off: Color, val offTrack: Color,
) {
    val gave: Color get() = negative   // দিলাম, পাবো
    val got: Color get() = primary     // পেলাম, দেবো
}

val LightDokandarColors = DokandarColors(
    primary = Color(0xFF04765F), primaryDark = Color(0xFF035948), onPrimary = Color(0xFFFFFFFF),
    greenCard = Color(0xFF04765F), onGreenCard = Color(0xFFFFFFFF),
    mint = Color(0xFF67BFB1), mintLight = Color(0xFFA6E3D7), mintPale = Color(0xFFDDF5EF),
    heroFrom = Color(0xFFC3F4EC), heroTo = Color(0xFFE8FDF9),
    background = Color(0xFFF2FBF8), card = Color(0xFFFFFFFF), line = Color(0xFFE3EFEB),
    ink = Color(0xFF0F1F1B), muted = Color(0xFF4A6A66),
    gold = Color(0xFFF6DD82), onGold = Color(0xFF4A3700), guestDot = Color(0xFFE0A91B),
    negative = Color(0xFFA85808), off = Color(0xFFD3DDDA), offTrack = Color(0xFFC9D6D2),
)

val DarkDokandarColors = DokandarColors(
    primary = Color(0xFF3CC4A6), primaryDark = Color(0xFFA6E3D7), onPrimary = Color(0xFF0C1A17),
    greenCard = Color(0xFF0F5A4A), onGreenCard = Color(0xFFE6F4F0),
    mint = Color(0xFF3E8F82), mintLight = Color(0xFF1E4A41), mintPale = Color(0xFF183129),
    heroFrom = Color(0xFF123D35), heroTo = Color(0xFF13261F),
    background = Color(0xFF0C1A17), card = Color(0xFF13261F), line = Color(0xFF22392F),
    ink = Color(0xFFE6F4F0), muted = Color(0xFF93B3AC),
    gold = Color(0xFFF6DD82), onGold = Color(0xFF4A3700), guestDot = Color(0xFFE0A91B),
    negative = Color(0xFFF0A060), off = Color(0xFF2C403A), offTrack = Color(0xFF2C403A),
)

val LocalDokandarColors = staticCompositionLocalOf { LightDokandarColors }

fun DokandarColors.toColorScheme(dark: Boolean): ColorScheme =
    (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = primary, onPrimary = onPrimary,
        primaryContainer = mintLight, onPrimaryContainer = ink,
        secondary = mint, secondaryContainer = mintPale, onSecondaryContainer = ink,
        tertiary = gold, onTertiary = onGold,
        background = background, onBackground = ink,
        surface = card, onSurface = ink, surfaceVariant = mintPale, onSurfaceVariant = muted,
        outline = line, outlineVariant = line,
        error = negative, onError = onPrimary,
    )

@Composable
fun DokandarTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colors = if (darkTheme) DarkDokandarColors else LightDokandarColors
    CompositionLocalProvider(LocalDokandarColors provides colors) {
        MaterialTheme(
            colorScheme = colors.toColorScheme(darkTheme),
            typography = DokandarTypography,
            shapes = DokandarShapes,
            content = content,
        )
    }
}
```

Feature code reads colours as `LocalDokandarColors.current` (wrapped in a `Dk.colors` accessor), never as hex. Text on `greenCard` uses `onGreenCard`, because the palette's dark `onPrimary` (#0C1A17) is too dark on the dark `greenCard` (#0F5A4A). The theme setting (system, light, dark) comes from DataStore and overrides `darkTheme`.

### Type, shapes and spacing

```kotlin
val HindSiliguri = FontFamily(
    Font(R.font.hind_siliguri_regular, FontWeight.Normal),     // 400
    Font(R.font.hind_siliguri_medium, FontWeight.Medium),      // 500
    Font(R.font.hind_siliguri_semibold, FontWeight.SemiBold),  // 600
    Font(R.font.hind_siliguri_bold, FontWeight.Bold),          // 700
)
```

| Token | Material 3 slot | Size / line height (sp) | Weight | Used for |
| --- | --- | --- | --- | --- |
| display | `displaySmall` | 28 / 40 | 600 | Totals on cards |
| headline | `headlineSmall` | 22 / 32 | 600 | Screen titles, ledger balance |
| title | `titleLarge` | 18 / 26 | 600 | Section and card titles |
| bodyLarge | `bodyLarge` | 16 / 24 | 400 | Party names (500), form fields |
| body | `bodyMedium` | 14 / 21 | 400 | List details, notes |
| label | `labelLarge` | 13 / 19 | 500 | Buttons, chips, column heads |
| caption | `bodySmall` | 12 / 18 | 400 | Times, hints |

Line heights are about 1.45 × size, because Bangla vowel signs and conjuncts reach above and below the Latin box. Check that কৃ, দ্রু and শ্রী are not clipped inside fixed-height rows. Spacing uses a 4 dp grid (4, 8, 12, 16, 24, 32). Shapes: inputs 12 dp, cards 16 dp, bottom sheets 24 dp top corners, buttons fully rounded. Touch targets are at least 48 dp.

### Formatting

`BnFormat` lives in `:core:domain/format` (pure Kotlin), so screens, receipts and PDFs format identically. It is hand-written rather than ICU-based: output is then the same on every Android version and testable on the JVM.

```kotlin
object BnFormat {
    private val bn = charArrayOf('০','১','২','৩','৪','৫','৬','৭','৮','৯')
    private val months = listOf("জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন",
        "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর")

    fun digits(s: String, bangla: Boolean): String =
        if (!bangla) s else s.map { if (it in '0'..'9') bn[it - '0'] else it }.joinToString("")

    // 1234567 -> "12,34,567" (lakh grouping)
    fun groupLakh(n: Long): String {
        val s = n.toString()
        if (s.length <= 3) return s
        val head = s.dropLast(3).reversed().chunked(2).joinToString(",").reversed()
        return "$head,${s.takeLast(3)}"
    }

    // Sign is never shown; the পাবো / দেবো label and colour carry it (R-M2)
    fun money(paisa: Long, bangla: Boolean, alwaysDecimals: Boolean): String {
        val abs = kotlin.math.abs(paisa)
        val frac = abs % 100
        val body = groupLakh(abs / 100) +
            if (alwaysDecimals || frac != 0L) "." + frac.toString().padStart(2, '0') else ""
        return "৳" + digits(body, bangla)
    }

    // 2026-12-15 -> "১৫ ডিসেম্বর, ২০২৬"
    fun date(d: LocalDate, bangla: Boolean): String =
        digits("${d.dayOfMonth}", bangla) + " " + months[d.monthNumber - 1] + ", " + digits("${d.year}", bangla)
}
```

Relative time follows the same pattern: "এখন" under 1 minute, "৫ মিনিট আগে", "২ ঘণ্টা আগে", "গতকাল", "৩ দিন আগে", then the full date after 7 days. The English variants come from string resources.

### Navigation

Navigation Compose with type-safe `@Serializable` routes. The bottom bar shows only on the four tab roots.

| Screen | Route | Arguments | Module |
| --- | --- | --- | --- |
| S01 Welcome | `Welcome` | — | settings |
| S02 Shop setup | `ShopSetup` | — | settings |
| S03/S04 খাতা home (tab) | `KhataHome` | — | khata |
| S05 Party form | `PartyForm` | `partyId: String?`, `type: PartyType` | khata |
| S06 Party ledger | `PartyLedger` | `partyId` | khata |
| S07 Entry form | `EntryForm` | `partyId`, `txnId: String?`, `focus: GAVE or GOT` | khata |
| S08 Entry saved | `EntrySaved` | `txnId` | khata |
| S09 Statement | `Statement` | `partyId` | khata |
| S10 ক্যাশবক্স (tab) | `CashboxHome` | `date: String?` | cashbox |
| S11 Cash entry | `CashEntryForm` | `entryId: String?`, `kind: CashKind?`, `date` | cashbox |
| S12 Low-cash dialog | Dialog state inside S07 and S11, not a route | — | cashbox |
| S13 স্টক home (tab) | `StockHome` | — | stock |
| S14 Product form | `ProductForm` | `productId: String?` | stock |
| S15 Product ledger | `ProductLedger` | `productId` | stock |
| S16 Stock move form | `StockMoveForm` | `productId`, `moveId: String?`, `direction` | stock |
| S17 মেন্যু (tab) | `MenuHome` | — | settings |
| S18 Backup | `Backup` | — | settings |
| S19 App lock | `PinSetup`; unlock is an overlay gate in `MainActivity` | — | settings |
| S20 Recycle bin | `RecycleBin` | — | settings |

### State pattern

```kotlin
data class PartyLedgerUiState(
    val loading: Boolean = true,
    val party: PartyUi? = null,
    val rows: List<LedgerRowUi> = emptyList(),
    val balance: Long = 0,
    val hideAmounts: Boolean = false,
)

sealed interface PartyLedgerEvent {
    data object AddGave : PartyLedgerEvent
    data object AddGot : PartyLedgerEvent
    data class OpenEntry(val txnId: String) : PartyLedgerEvent
    data object SendReminder : PartyLedgerEvent
}

@HiltViewModel
class PartyLedgerViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    observeLedger: ObservePartyLedger,
    privacy: PrivacyState,
) : ViewModel() {
    private val partyId = savedStateHandle.toRoute<PartyLedger>().partyId
    val state: StateFlow<PartyLedgerUiState> =
        combine(observeLedger(partyId), privacy.hidden) { ledger, hidden -> ledger.toUi(hidden) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PartyLedgerUiState())
    private val _effects = Channel<PartyLedgerEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()   // navigate, snackbar, share intents
    fun onEvent(e: PartyLedgerEvent) { /* … */ }
}
```

Each screen has a route wrapper (`PartyLedgerRoute`) that gets the ViewModel with `hiltViewModel()`, collects state with `collectAsStateWithLifecycle()` and forwards effects. The stateless `PartyLedgerScreen(state, onEvent)` gets `@Preview`s in light and dark. Hide-amounts (F14) is an app-wide in-memory `PrivacyState` (`StateFlow<Boolean>`). It is not persisted, so it resets when the app process ends. Since M2.2 it lives in `:core:domain` (`repository/PrivacyState`, with `InMemoryPrivacyState`) and `:core:data` provides it as a singleton; `NowMillis` also moved to `:core:domain` (`util/Clock.kt`) so ViewModels can show "৫ মিনিট আগে" with a test-controlled clock.

**M5.2 product ledger and stock move form.** S15 (`ProductLedger(productId)`, `ProductLedgerViewModel`) reads `StockRepository.observeLedger`. The header shows the name, the unit and an edit icon to S14. The summary card shows স্টকে আছে and স্টকের দাম, with a pill line for the average cost per unit (`averageCostPerUnit`), মোট কেনা and মোট বেচা (`stockTotals`). The list shows the moves newest first, each with its running stock after it (`stockLines`, which replays in `stockOrder`: date, then createdAt). A row is labelled with its note, or else with কেনা or বেচা; a purchase adds "· মোট ৳X". The বেচা and কেনা buttons at the bottom open S16 with that direction. S16 (`StockMoveForm(productId, moveId?, direction?)`, `StockMoveFormViewModel`) has the কেনা/বেচা toggle, the quantity with the unit as a suffix, the total cost for a purchase (sales carry no price in the MVP), a note and a date chip (no future dates, R-D1). A purchase shows "প্রতি বস্তা ৳X · স্টকের দাম হবে ৳Y" and a sale shows the stock after it. `checkMove` in `rules/StockRules.kt` replays the moves with the new or changed move (or without a deleted one) using `replayWithChange`. A sale above the stock on its date gives `TooMuch`: the quantity shows "স্টকে আছে ১০ বস্তা" and সেভ is disabled (R-S6). Any other change that leaves a later sale short gives `BreaksLaterSale`: a banner names the sale's date and the stock it would have, and সেভ stays disabled. Deleting a move runs the same check first and, if it breaks a later sale, shows "ডিলিট করা যাবে না" instead of the confirm dialog. The repository checks again inside its transaction (`StockResult.Insufficient`), so a stale screen cannot save a bad change. Edits and deletes are soft and logged, and nothing is stored: S13 and S15 are replayed from the moves each time. S15 offers undo for a deleted move. Not in the design: S14 in edit mode gets a delete icon (a confirm dialog, then back to S13 with undo), and a new product saved in S14 opens its S15. Resource names are app-wide, so the stock module's ledger strings use a `product_ledger_` prefix (khata already has `ledger_back` and `ledger_edit`). S15 does not hide amounts with the eye; the PRD lists the eye on S04, S10 and S13 only.

**M5.1 stock home and product form.** S13 (`StockHome`, `StockHomeViewModel`) reads `StockRepository.observeProducts`: each product with its replayed `StockState` and its latest move (`ProductStock.lastMove`, for "শেষ বেচা ১৫ ডিসে" or "শেষ কেনা …"). মোট স্টকের দাম is `totalStockValue` over every product, whatever the search; rows come from `stockList` (search with `matchesProduct`: any case, Bangla or English digits; sorted by name) in `rules/StockList.kt`. A row shows quantity and unit, with the value under it; a product with nothing in stock shows "স্টক শেষ" with a gold dot and no value (US-20). The eye is the shared `PrivacyState` (F14). With no products S13 shows an empty state instead of the search and list; the tip card always shows. S14 (`ProductForm(productId?)`, `ProductFormViewModel`) has name, unit and, for a new product only, শুরুর স্টক and মোট কেনা দাম as text fields with a decimal keyboard (as in the design, not the keypad). `parseOpeningStock` reads them: both empty is no stock; a quantity needs a cost above zero and a cost needs a quantity (R-S5, R-M1, R-L1). Errors show after the first save and then follow the typing. The opening stock is saved as the product's first stock-in, dated today, in the same `TransactionRunner` transaction as the product. Once both fields are valid the help line shows "প্রতি বস্তা গড়ে ৳৬০" (`averageCostPerUnit`). The same name (trimmed, any case) and unit as another product shows a warning and still saves (`isDuplicateProduct`). The unit picker is a bottom sheet, three to a row, with the 13 built-in units of US-17 (`BUILT_IN_UNITS` in `:core:domain`; M1.2 had seeded 7) and then the shop's own units, plus "নতুন ইউনিট", which asks for a name (up to 20 characters) and adds it for every product, or picks the existing unit of that name. `ensureBuiltInUnits` runs when S14 opens: it adds any missing built-in unit and brings the order up to date, so shops created before M5.1 get the new units without a migration. Built-in units are stored in Bangla and shown in English when the app is in English (`stock_units` string array, same order); custom units are shown as typed. Since M5.2, tapping a product opens S15 and a new product is saved into S15 (see the M5.2 note).

**M4.3 drill-down and deleting cash entries.** Every S10 row is a 48 dp button that opens a bottom sheet (`CASHBOX_SHEET_TAG`, not in the design) with that day's entries of the row, oldest first: `CashDayBreakdown.items`, built by `cashRowItems` in `rules/CashRules.kt` from the same entries as the totals, so a sheet always adds up to its row. শুরুর ক্যাশ and ক্যাশ মিলানো rows appear when they hold any entry, even a ৳০ opening. A cash entry opens S11 in edit mode; a party entry (বাকি আদায়, পেমেন্ট দেয়া) is marked "পার্টির খাতা থেকে বদলান" and opens S07 (`openPartyEntry`). Changing the date closes the sheet. S11 in edit mode has a delete icon (as S07 has since M3.4): it asks, deletes, goes back to S10 and S10 offers আনডু for 5 s (`deleted_cash` and `deleted_cash_owner_in` on S10's `savedStateHandle`). R-C4, F06: deleting an entry that has a linked মালিক দিল (the low-cash prompt's, M4.2) asks with `DkDeleteLinkedDialog`: "দুটোই ডিলিট করুন" deletes both in one `TransactionRunner` transaction, "মালিক দিল রেখে দিন" deletes only the entry and keeps the মালিক দিল as an ordinary cash-in, "বাতিল" does nothing. This works from S07 (supplier দিলাম) and from S11 (খরচ, ক্যাশ কেনা, মালিক নিল). আনডু on S06 or S10 restores both when both went. Both choices keep cash in hand equal to what `cashInHand` computes from the remaining entries (checked in `CashDrillDownTest`). Known gaps: an S07 entry deleted after opening it from S10 offers no আনডু on S10 (it is in the bin); deleting a whole party does not ask about its entries' মালিক দিল, which stay.

**M4.2 cash entry and low-cash prompt.** S10's ক্যাশ এন্ট্রি opens S11 (`CashEntryForm(entryId?, kind?, date?)`, kind as a `CashKind` name and date as ISO text, so the route needs no custom NavType) dated on the day S10 shows. Type chips ক্যাশ বেচা (default), ক্যাশ কেনা, খরচ, মালিক দিল, মালিক নিল carry a + or − and colour the amount card and hint; the opening count and adjustments keep their type and show no chips when opened for editing (M4.3). The keypad is the shared `DkKeypad`; "সেভের পর ক্যাশে থাকবে" sits under the amount card (it is lower in the design, where the keypad would cover it). Saving goes back to S10; cash entries have no receipt. R-C4 (`cashOutAmount`, `shortfall`): before a cash-out entry or a supplier দিলাম is saved (S11 and S07, new or edited), cash in hand at the end of its date without the entry itself (`cashInHand(..., excluding…)`) is compared with the amount; later dates are not checked. If short, `DkLowCashDialog` (S12, in `:core:designsystem` because both features show it) asks. "হ্যাঁ, মালিক দিল" saves the entry and `CashRepository.coverShortfall` in one `TransactionRunner.run` (Room `withTransaction`, which the repositories' own transactions nest in): a মালিক দিল for exactly the shortfall, `linkedEntryId` = the entry. An entry has at most one: when an edited entry comes up short again, its মালিক দিল grows. "না, তবুও সেভ করুন" saves the entry alone and S10 shows cash below zero with "−". Back or a tap outside saves nothing. A drawer already below zero asks for enough to bring it back to ৳0.

**M4.1 cashbox home.** S10 (`CashboxHome`, `CashboxHomeViewModel`) reads `CashRepository.observeBreakdown(shop, date)`: the day's `CashDay` plus an amount for every `CashRow` (`cashRows` in `rules/CashRules.kt`; party entries are joined to their party for the names, `cashRowParties`). The rows always add up to the day's in and out (checked in CashRepositoryTest against generated data). In rows: ক্যাশ বেচা, বাকি আদায়, মালিক দিল; out rows: ক্যাশ কেনা, খরচ, পেমেন্ট দেয়া, মালিক নিল, with ৳০ in muted text. শুরুর ক্যাশ and the two ক্যাশ মিলানো rows (ADJUSTMENT by sign) appear only on days they hold money; they are not in the design. Party rows show up to two names, then "+n". The date switcher shows আজ / গতকাল over "১৫ ডিসেম্বর, মঙ্গলবার" (`BnFormat.dayMonthWeekday`); ▶ is disabled on today, the date opens `DkPastDatePickerDialog`, and the chosen date is kept in the `SavedStateHandle` (not a route argument, so the tab route stays a `data object`). A cash in hand below zero is shown with "−". The eye uses the shared `PrivacyState`. US-12: while the shop has no OPENING_CASH entry, S10 opens with a bottom card over a scrim, "আজ ক্যাশবক্সে কত টাকা আছে?", with the keypad (an empty sum saves ৳0); `setOpeningCash` saves it dated today in a transaction and refuses a second one. "পরে" (and Back) closes it until S10 is next opened; the design has no mockup for this prompt. `DkKeypad` and `DkPastDatePickerDialog` moved to `:core:designsystem` (which now depends on `:core:domain` for BnFormat and Calculator keys). Rows open their entries since M4.3.

**M3.4 edit, delete and recycle bin.** Tapping an S06 entry opens it in S07 (`AddEditEntry(partyId, txnId = …)`); in edit mode S07's top bar has a delete icon (the design shows none, so this was added), which asks first, moves the entry to the bin and goes back to S06, where a snackbar offers আনডু for 5 s (`UNDO_MILLIS`, `SnackbarHostState.showUndo`; Material's own durations are 4 and 10 s). The result is passed back on S06's `savedStateHandle` (`deleted_txn`). The "এডিট করা" tag opens the R-D3 history (`PartyRepository.txnHistory`, read from the EDIT rows of `edit_log`): the values now, then each earlier version with the time it was replaced. A restore no longer touches `updatedAt`, so a restored entry is not tagged as edited. S06 ⋮ ডিলিট asks with the balance when it is not settled (US-09) and goes back to খাতা, which offers আনডু for the party. S20 (`RecycleBin`, in `:feature:settings`, reached from a row on the মেন্যু tab until S17 arrives in M6.5) lists deleted parties (with the entries deleted with them), entries deleted on their own, products, stock moves and cash entries, newest first, each with "আর ২৭ দিন" (`binDaysLeft`: whole days rounded up; gold from 3 days). Entries of a deleted party and moves of a deleted product are not listed on their own: they come back with it. Restoring a stock OUT that would go below zero is refused (`RestoreResult.StockShort`). Restore in S20 offers আনডু, which deletes the item again, so its 30 days start over. "সব স্থায়ীভাবে মুছে ফেলুন" asks, then purges the shop's bin at once. `RecycleBinRepository.purge(before, businessId?)` hard-deletes in one transaction: entries, parties (with all their entries), stock moves, products (with all their moves), cash entries and their `edit_log` rows, and returns the photo paths no remaining row uses; `PhotoStore.delete` removes only files inside `filesDir/photos`. `PurgeWorker` (`@HiltWorker`) runs `BinPurger` daily (unique periodic work, KEEP, scheduled in `DokandarApplication.onCreate`); the app implements `Configuration.Provider` with `HiltWorkerFactory`, and the WorkManager startup initializer is removed from the manifest. WorkManager adds the normal (install-time) permissions WAKE_LOCK, ACCESS_NETWORK_STATE, RECEIVE_BOOT_COMPLETED and FOREGROUND_SERVICE. Snackbars use `DkSnackbarHost` (ink background, mintLight action, as in S20).

**M3.3 receipt and তাগাদা.** Saving S07 opens S08 (`EntrySaved(txnId)`) in place of the form, so closing S08 returns to S06. The receipt's previous balance is `balanceBefore(current, gave, got)`, worked out from the party's current balance, so it always ends on what the party owes now, even for a backdated entry. `rules/Messages.kt` decides which message lines appear (`receiptLines`: zero lines dropped, the party's side, supplier order মাল then টাকা), `reminderAmount` (পাবো only) and the WhatsApp and SMS numbers (`8801…`, `01…`). The words are string resources (`msg_*`, Bangla and English), assembled by `share/PartyMessages.kt` and tested under Robolectric in both languages. The PRD gives no wording for some cases, so these were added: customer "আগের জমা"; supplier "আগের অগ্রিম", "আপনার কাছে আমাদের অগ্রিম" and "হিসাব মিটে গেছে". The bKash/Nagad number stays in English digits so it can be pasted into a payment app. `ShareIntents` names the WhatsApp package (then WhatsApp Business) on the wa.me intent, so a missing WhatsApp throws instead of opening a browser, and falls back to the share sheet with the text. অন্যান্য draws the card with `AndroidReceiptImages` (`ReceiptImages` in `:core:domain`): 1080 px wide, white paper, Hind Siliguri through `StaticLayout`, into `cacheDir/receipts` behind the FileProvider. With no phone, S08 shows "ফোন নম্বর যোগ করুন", which opens the party form and comes back to S08 with the number. S06 WhatsApp opens the party's chat (no phone → party form); তাগাদা opens an editable dialog that sends by WhatsApp or SMS. `:core:platform` now depends on `:core:designsystem` for the fonts and the light palette. Tests: FileProvider caches its paths statically, so Robolectric tests that share files clear `FileProvider.sCache` first; installed fake apps need `CATEGORY_DEFAULT` on their filters, because Robolectric resolves with MATCH_DEFAULT_ONLY.

**M3.2 entry form.** `rules/Calculator.kt` drives the S07 keypad: `press` only builds expressions it can read (no leading or repeated operator, one point and two decimals per number, at most 9 whole-taka digits), and `evaluate` works out paisa with × and ÷ before + and −, as on a phone calculator. The sum is exact (BigDecimal) and rounded half-up to the paisa once, at the end. It refuses negative results, ÷0 (`InputError.DIVIDE_BY_ZERO`) and anything over R-L1. A trailing operator is ignored, so the card shows the result while the owner types. "=" replaces the sum with its result. Route `AddEditEntry(partyId, focusGot, txnId?)`: S06 দিলাম / পেলাম open it on that card. The keypad stays up until the note field takes focus. The preview shows আগে → এখন, where আগে is the balance without the entry being edited and a zero reads "হিসাব মিটে গেছে". The date picker (`PastDatePickerDialog`, shared with S05) disables days after today, and the ViewModel refuses them too (R-D1). Photo: gallery through the Photo Picker; camera through `TakePicture` into `PhotoStore.cameraTarget()`, a FileProvider URI under `cacheDir/camera` (authority `<applicationId>.files`; older captures are cleared). Both go through `PhotoStore.import`, so a saved photo is ≤ 300 KB. Saving opens S08 (M3.3). The R-C4 low-cash prompt (S12) comes with the cashbox in M4. Editing an entry is wired in the ViewModel; S06 gets its entry point in M3.4.

**M3.1 party ledger.** S06 shows the balance with "শেষ লেনদেন" (when the newest entry was saved), কল (ACTION_DIAL, no permission; only with a phone), and WhatsApp / তাগাদা buttons (তাগাদা enabled only on পাবো). The table has date · time (`BnFormat.time`: সকাল/দুপুর/বিকাল/সন্ধ্যা/রাত), note, photo icon, an "এডিট করা" tag (`PartyTxn.edited`, mapped from `updatedAt > createdAt`), দিলাম and পেলাম cells and a running-balance tag. The footer totals include the opening on its side (`PartyLedger.gaveColumn` / `gotColumn`), so পেলাম − দিলাম always equals the balance, as in the design's Pran example (৳1,000 / ৳1,300 → দেবো ৳300). Statement and delete show a "next update" note until M3.4.

**M2.3 party form.** `rules/Validation.kt` gained `parseMoney` (Bangla or English digits, commas and ৳ dropped, at most two decimals, R-L1 limit) and `PartyRules.kt` `defaultOpeningSide` / `signedOpening` (R-P2). S05 reads its route argument with `SavedStateHandle.get("partyId")` instead of `toRoute()` so its ViewModel tests run on the plain JVM. The opening chip follows the party type until the owner taps a chip. A new party opens its S06 in place of the form; an edit returns to S06. S06 in M2.3 is the minimum the flow needs (balance header, lines newest first with the শুরু line last); M3.1 completes it.

**M2.2 খাতা home.** Search, chips, sort and counts are pure functions in `rules/PartyList.kt` (`partyList`, `matchesQuery`, `partyCounts`), unit-tested. Search matches the name (any case, Bangla or English digits) or, for a digits-only query, the phone (spaces, dashes and a leading +88/88 ignored); results follow every keystroke with no debounce. Counts are always the whole khata's, not the filtered list's. The list is one `LazyColumn` (header, controls, then rows keyed by party ID) so the totals scroll away on small phones. "Last activity" is the latest entry's `createdAt`, as in the `party_balances` view, so seed data reads "এখন". The add button and row taps show a "next update" note until S05 (M2.3) and S06 (M2.4) are wired through `khataHome(onAddPartyClick, onPartyClick)`.

## Feature implementation notes

Everything below runs on the phone with Android's own APIs, except Google Drive. Platform code lives in `:core:platform`, behind interfaces declared in `:core:domain`.

### Statement PDF (F07, S09)

- Draw with `android.graphics.pdf.PdfDocument` on A4 pages (595 × 842 pt). Lay out text with `StaticLayout.Builder.obtain(…)` and a `TextPaint` whose typeface is Hind Siliguri, loaded with `ResourcesCompat.getFont()`. Android's own text engine shapes Bangla, so conjuncts such as ক্ষ, স্ট and ন্ত come out joined.
- Layout: a header with shop name, address, phone and bKash/Nagad number; then the party block; then a table of date, note, দিলাম, পেলাম and balance; then a totals row. The footer shows page x of y and the generation date. A new page starts when the next row would cross the bottom margin.
- Write to `cacheDir/statements/`. S09 previews pages with `PdfRenderer`. Share uses `FileProvider`; print uses `PrintManager` with a `PrintDocumentAdapter` that streams the same file.
- Generate on `Dispatchers.Default`. Target: 500 entries in under 3 seconds.

### Sharing and reminders (F08, F09)

- **Number format:** normalise to `01XXXXXXXXX` on save. For WhatsApp, turn it into `8801XXXXXXXXX`.
- **WhatsApp:** `Intent(ACTION_VIEW, Uri.parse("https://wa.me/8801XXXXXXXXX?text=" + Uri.encode(message)))`. If WhatsApp is missing, catch `ActivityNotFoundException` and fall back to the share sheet.
- **SMS:** `Intent(ACTION_SENDTO, Uri.parse("smsto:01XXXXXXXXX")).putExtra("sms_body", message)`.
- **Receipt image:** draw the receipt with the same Canvas helpers as the PDF into a PNG in `cacheDir/receipts/`. Share it with `ACTION_SEND`, type `image/png`, a `FileProvider` URI in `EXTRA_STREAM` and `FLAG_GRANT_READ_URI_PERMISSION`.
- **Messenger and others:** these go through the system share sheet ("অন্যান্য"). Messenger has no reliable intent for pre-filled text.
- Message templates are string resources with placeholders, unit-tested for both languages.

### Contact picker (F02)

Launch `Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)` through `ActivityResultContracts.StartActivityForResult`. The result URI points at one phone row, and the app gets temporary read access to it. Query `DISPLAY_NAME` and `NUMBER` from that URI. The manifest does not declare `READ_CONTACTS`. Implemented in M2.3 as `AndroidContactReader` behind `ContactReader` (`:core:domain`); a picked number that parses as a BD mobile is filled in normalised, anything else as picked for the owner to fix. `ManifestPermissionsTest` checks the merged manifest has no contacts or camera permission.

### Photos (F03)

- Gallery: `ActivityResultContracts.PickVisualMedia(ImageOnly)` (the Photo Picker; Google Play services backports it to older Android versions). Camera: `ActivityResultContracts.TakePicture` into a `FileProvider` URI in `cacheDir`. Don't declare `CAMERA` in the MVP; the camera app handles it.
- Compress: decode with `inSampleSize` to at most 1280 px on the long edge, then save as JPEG, stepping quality from 80 down to 50 until the file is ≤ 300 KB. Save to `filesDir/photos/<uuid>.jpg` and store the relative path.
- A photo file is deleted only when the purge worker removes its entry, never on soft delete.
- M2.3: `AndroidPhotoStore` behind `PhotoStore` does the compression above; images still over 300 KB at quality 50 are scaled down by 0.8 and tried again. The party form (S05) uses the Photo Picker only; the entry form (S07, M3.2) also offers the camera. EXIF rotation is not applied yet.

### Backup file (F18)

One zip, `dokandar-backup-yyyyMMdd-HHmm.zip`, containing:

- `dokandar.db` — copied while writes are paused by a shared `WriteLock` mutex, after `PRAGMA wal_checkpoint(TRUNCATE)`. (`VACUUM INTO` needs a newer SQLite than old phones have.)
- `photos/` — every file under `filesDir/photos`, plus the shop logo
- `manifest.json` — for example: `{"format":1, "schemaVersion":1, "appVersion":"1.0.0", "createdAt":"2026-12-15T21:10:00+06:00", "businessName":"Sojib Store", "counts":{"parties":12, "partyTxns":340, "cashEntries":95, "products":18, "stockMoves":120}}`

The zip is built with `java.util.zip.ZipOutputStream`. "ফাইলে সেভ" writes it through `ACTION_CREATE_DOCUMENT`, so the owner picks the folder.

### Google sign-in and Drive (F18)

- **Sign-in:** Credential Manager (`androidx.credentials`) with the Google ID library's Sign in with Google option. It needs a Web client ID from a Google Cloud project.
- **Authorization:** `Identity.getAuthorizationClient(context).authorize(…)` requesting only `https://www.googleapis.com/auth/drive.appdata`. The result is either an access token or a `PendingIntent` for the consent screen. Check the scope's verification class in the Cloud console before the public release.
- **Drive REST v3 over OkHttp + kotlinx.serialization** (lighter than the Google API client library):
  - upload: `POST /upload/drive/v3/files?uploadType=multipart` with `parents: ["appDataFolder"]`; use `uploadType=resumable` above 5 MB
  - list: `GET /drive/v3/files?spaces=appDataFolder&orderBy=createdTime desc&fields=files(id,name,createdTime,size)`
  - download: `GET /drive/v3/files/{id}?alt=media`
  - after each upload, delete all but the newest 7
- **Background:** the worker re-authorizes silently. If Google needs consent again, it records "needs sign-in", and the menu and home banner ask the owner to tap.

### Workers

- `BackupWorker`: `PeriodicWorkRequestBuilder<BackupWorker>(1, TimeUnit.DAYS)` with `NetworkType.CONNECTED` and battery-not-low constraints, exponential backoff, enqueued as unique work `daily-backup` with `KEEP`. The result and time go to DataStore (`lastBackupAt`, `lastBackupResult`).
- `PurgeWorker`: daily; hard-deletes rows with `deletedAt` older than 30 days and their photos (R-D2).
- Both use `@HiltWorker` with `HiltWorkerFactory`; the default WorkManager initializer is removed from the manifest.

### Restore (F18)

1. Pick a source: a Drive backup from the list, or a zip through `ACTION_OPEN_DOCUMENT`.
2. Unzip to `cacheDir/restore/` and read `manifest.json`. If `schemaVersion` is newer than the app's, stop with "অ্যাপ আপডেট করুন".
3. Show the backup date, shop name and counts. Ask for confirmation twice.
4. Save a safety backup of current data to `filesDir/safety/`.
5. Close Room, replace the database file (delete the `-wal` and `-shm` files), copy photos.
6. Relaunch the app process. Room runs migrations if the backup is older.
7. Compare counts with the manifest. On any mismatch, restore the safety backup and report the failure.

### App lock (F19, S19)

- **PIN:** 4 digits, stored as PBKDF2-HMAC-SHA256 with a 16-byte `SecureRandom` salt in DataStore. Implement PBKDF2 over `Mac.getInstance("HmacSHA256")`, because `SecretKeyFactory` only offers `PBKDF2WithHmacSHA256` from API 26. Tune iterations to about 100 ms on a low-end phone. A 4-digit PIN has only 10,000 values, so the attempt limit does most of the protecting.
- **Attempts:** 5 wrong PINs lock input for 30 seconds. The lockout time is persisted, so killing the app doesn't reset it.
- **Fingerprint:** `BiometricPrompt` with `BIOMETRIC_WEAK`, offered only when `BiometricManager.canAuthenticate(BIOMETRIC_WEAK)` succeeds.
- **Forgot PIN:** confirm with the phone's own screen lock. On API 30+ that is `BiometricPrompt` with `DEVICE_CREDENTIAL`; on API 24–29, `KeyguardManager.createConfirmDeviceCredentialIntent()`. A phone with no screen lock can only reinstall and restore from backup, and the screen says so.
- **When it locks:** on app start, and when the app returns after at least 60 seconds in the background (`ProcessLifecycleOwner`). The unlock gate covers the content in `MainActivity`; it is not a back-stack destination.

## Testing

The rules carry the risk, so they carry most of the tests: every R-… rule has JVM unit tests, and the three money flows each have one end-to-end UI test.

| Layer | Tool | What it covers | Runs |
| --- | --- | --- | --- |
| `:core:domain` | JUnit + kotlin.test | Every R-… rule, including the unit-test cases table above; `BnFormat`; message templates | Every PR |
| `:core:data` DAOs | Room in-memory database on Robolectric | `party_balances`, home totals, cash in hand, day breakdown, stock quantity, soft delete and restore, edit log in the same transaction | Every PR |
| Migrations | `MigrationTestHelper` (instrumented) | Each schema version upgrades without data loss | Before each release |
| UI flows | Compose UI tests with test tags | Add party → entry → receipt shows দেবো ৳300; cash entry that triggers the low-cash prompt; stock in 20, out 10, out 11 blocked | Nightly or before merge of a milestone |
| Screens (optional) | Roborazzi screenshot tests | S04, S06, S10, S13 in light and dark, Bangla and English | When the design changes |
| Manual | A checklist per milestone | 2 GB phone, font scale 130%, dark mode, airplane mode, API 24 and latest emulators | End of each milestone |

**Seed data.** The debug build has a "ডেমো ডাটা" menu that inserts the report's examples: Sojib Store, supplier Pran (দেবো ৳300), customer Sadiq, rice at 10 বস্তা worth ৳600, and the 15 Dec cashbox. A second button inserts a stress set (1,000 parties, 10,000 entries, 200 products) for performance checks. Neither ships in release builds: the seeder lives in `core/data/src/debug` and the screen in `app/src/debug` (reached from a button on the মেন্যু tab), with empty stand-ins in `app/src/release`. Each set gets its own shop with a fixed ID (`demo`, `stress`), so pressing a button again only makes that shop active. In the demo set, Sadiq's পেলাম ৳200 is dated 16 Dec, so the 15 Dec cashbox stays exactly as in the report (decided in M1.3). Stress phone numbers use the unallocated 0100 prefix.

## Tooling and CI

Use the latest stable versions of everything below, pinned in one version catalog. CI checks every pull request before you merge it.

| Area | Choice |
| --- | --- |
| Language and build | Kotlin 2.x with the Compose compiler Gradle plugin (`org.jetbrains.kotlin.plugin.compose`), Android Gradle Plugin, JDK 17 |
| Versions | `gradle/libs.versions.toml`, plus convention plugins in `build-logic/` |
| Code generation | KSP for Room and Hilt (no kapt) |
| Java APIs on old phones | Core library desugaring on, because `kotlinx-datetime` uses `java.time` on Android and API 24–25 lack it |
| Formatting and lint | Spotless with ktlint, plus Android Lint with warnings as errors on CI |
| CI | GitHub Actions on every pull request and push to `main`: `./gradlew spotlessCheck lint testDebugUnitTest assembleDebug` |
| Instrumented tests | Run on a nightly or manual workflow with an emulator, not on every PR |
| Release | `bundleRelease` App Bundle, R8 minify and resource shrinking, Play App Signing. The upload keystore lives in GitHub secrets and is never committed |
| Strings | `values/strings.xml` in Bangla (default) and `values-en/strings.xml`. Per-app language through `AppCompatDelegate.setApplicationLocales` and `locales_config.xml` |
| Fonts | Hind Siliguri TTFs (Regular, Medium, SemiBold, Bold) from Google Fonts in `core/designsystem/src/main/res/font/`, with the OFL licence file kept in the repo |
| Performance | A Baseline Profile module for startup and scrolling |

Because `values/` is Bangla, a phone set to any other language shows Bangla unless the owner picks English. That is intended. A phone set to English would still match `values-en/`, so on first launch, when no app language is chosen yet, `MainActivity` sets বাংলা through `LanguageController.applyDefaultIfUnset()` (decided in M2.1). AGP generates `locales_config.xml` (bn, en) from `res/resources.properties`, so Android 13+ lists both in the system's per-app language settings. Digits follow the language unless set to always English (`DigitsMode.FOLLOW_LANGUAGE` / `ENGLISH`, `useBanglaDigits()`).

## Build plan

The MVP is 27 tasks in 8 milestones. Each task fits one Claude Code session and ends in one pull request with green CI. Do them in order: later tasks build on the data layer and design system from M0–M1.

| Task | What to build | Covers | Done when |
| --- | --- | --- | --- |
| M0.1 | Repo, Gradle skeleton with all nine modules, version catalog, convention plugins, Hilt, Compose, four empty tabs | — | `./gradlew assembleDebug testDebugUnitTest` passes; the app opens on four tabs |
| M0.2 | Design system: `DokandarColors` light and dark, Hind Siliguri fonts, typography, shapes, components (primary button, amount text, avatar, totals card, hero header, empty state, filter chips, bottom bar) | All screens | Previews render in light and dark; a Bangla specimen shows no clipping at 130% font scale |
| M0.3 | GitHub Actions workflow, Spotless with ktlint, Lint config, PR template | — | A test PR runs CI and goes green |
| M1.1 | Domain models and every R-… rule, plus `BnFormat`, with unit tests | R-…, F04, F12, F17, F20 | All cases in the unit-test table pass |
| M1.2 | Room schema v1: entities, `party_balances` view, DAOs, exported schema, mappers, repositories | F01–F17 data | DAO tests pass for balance list, home totals, cash in hand, day breakdown and stock quantity |
| M1.3 | Settings DataStore, business repository, debug seed menu (demo set and stress set) | F20, F21 | The debug menu inserts both sets; demo totals match the report |
| M2.1 | S01 welcome and S02 shop setup, language switch | F20, F21, S01, S02 | A fresh install reaches S03 in airplane mode; switching language changes every visible string |
| M2.2 | S03/S04 খাতা home: hero header, totals card, list, search, filter chips, sort, counts, hide amounts | F04, F05, F14, S03, S04 | UI test: search and filter return the right parties; demo totals read পাবো and দেবো correctly; the stress set scrolls smoothly on a 2 GB phone |
| M2.3 | S05 party form: type toggle, contact picker, phone normalisation, opening due and date, photo, duplicate-phone warning | F01, F02, S05 | UI test: a customer with ৳500 opening due shows পাবো ৳500 and a শুরু row; no `READ_CONTACTS` in the merged manifest |
| M3.1 | S06 party ledger: balance header, rows with running balance, footer totals, call button | F03, F04, S06 | The Pran demo shows 100 → 300 দেবো exactly as in the report |
| M3.2 | S07 entry form: calculator keypad, both amounts, note, date (no future), photo | F03, S07 | Typing 120×5 saves ৳600; a future date can't be picked; a saved photo is ≤ 300 KB |
| M3.3 | S08 receipt, WhatsApp, SMS and share-sheet image; তাগাদা on S06 | F08, F09, S08 | Unit tests cover templates and number normalisation; a manual check opens WhatsApp and SMS with the text filled in |
| M3.4 | Edit and delete entries and parties, edit log, undo snackbar, S20 recycle bin, purge worker | F06, S20 | Delete then undo restores the entry; restore from the bin restores totals; a purge test removes items older than 30 days |
| M4.1 | S10 cashbox home: date switcher, opening-cash prompt, cash in hand, breakdown rows | F12, F13, S10 | The demo day shows cash ৳800, sale ৳800, in ৳1,800, out ৳1,000 |
| M4.2 | S11 cash entry form and S12 low-cash dialog, also triggered by supplier দিলাম on S07 | F10, F11, S11, S12 | UI test: with cash ৳0, a ৳1,000 supplier payment shows the dialog; "হ্যাঁ" adds OWNER\_IN ৳1,000 and cash stays ৳0 |
| M4.3 | Drill-down lists per row, edit and delete cash entries, ask about a linked OWNER\_IN when its entry is deleted | F10, F11, F06 | Deleting the supplier payment asks about its owner-in; both choices leave the cash total consistent |
| M5.1 | S13 stock home and S14 product form with built-in and custom units | F15, F17, S13, S14 | The product list shows quantity, unit and value, and a correct total stock value |
| M5.2 | S15 product ledger and S16 stock move form, the R-S6 block, recompute on edit and delete | F16, F17, S15, S16 | The rice demo shows 10 বস্তা, ৳600; selling 11 is blocked; an edit that breaks a later sale is refused |
| M6.1 | S09 statement PDF: render, preview, share, print | F07, S09 | A 500-entry statement builds in under 3 s on a test phone; Bangla conjuncts are joined in the PDF |
| M6.2 | Backup to file and restore from file: zip, manifest, safety backup, version check | F18, S18 | Backup, uninstall, reinstall, restore gives identical counts and totals |
| M6.3 | Google sign-in, Drive app-folder upload, list and download, keep 7, daily worker, status and banners | F18, S18 | A manual backup restores on a second phone; the worker runs under the WorkManager test helper |
| M6.4 | S19 app lock: PIN setup and unlock gate, fingerprint, lockout, reset with the phone's screen lock | F19, S19 | Unit tests cover hashing and lockout; manual check on API 24 and latest emulators |
| M6.5 | S17 menu, shop profile (address, logo, bKash/Nagad), theme and digits settings | F20, F21, S17 | Profile changes show on the receipt and the PDF; theme and digits switch live |
| M7.1 | Accessibility pass: TalkBack labels, 130% font scale, contrast, touch targets | All screens | Accessibility Scanner reports no errors on S03–S20 |
| M7.2 | Performance: Baseline Profile, R8, startup and size checks | NFRs | Cold start ≤ 2 s on a 2 GB phone and release download ≤ 15 MB, with numbers in the PR |
| M7.3 | Release prep: privacy policy page, store listing in Bangla and English, screenshots, data safety answers, signing | Release | The build is live on the Play closed-testing track |
| M7.4 | Pilot fixes from two weeks of use in a real shop | All | The pilot's bug list is closed; totals matched the paper khata every day |

The milestones map onto the report's roadmap: M0–M5 build the MVP core, M6 completes Phase 1, and M7 is Gate 2 (the shop pilot) and Gate 3 (Play release). The closed-testing rules for new personal Play accounts set the minimum length of M7.3–M7.4.

## Working with Claude

Each session does one build-plan task on its own branch and ends with a pull request that you review. The repo's `CLAUDE.md` and the specs in `docs/` keep every session on the same rules.

1. Start a session with the repo attached and name the task, for example "Do M2.3".
2. Claude reads `CLAUDE.md`, then the PRD stories and this spec's sections for that task.
3. Claude works on branch `feat/m2-3-party-form`, adds tests, and runs `./gradlew spotlessApply lint testDebugUnitTest assembleDebug`.
4. Claude opens a PR titled "M2.3: Party form", saying what changed and how it was tested. UI tasks include light and dark screenshots.
5. You review, try the debug build if needed, and merge. If a task turns out too big, split it and update the table above.

Export the PRD, this spec and the design system link into `docs/` as Markdown when the repo is created. Then every session reads the same source, and spec changes go through PRs like code.

### CLAUDE.md draft

```markdown
# Dokandar — instructions for Claude

Free, offline-first Android app for Bangladeshi shopkeepers: party dues (খাতা), cashbox and stock. Bangla first.

## Source of truth
- docs/PRD.md — features F01–F21, screens S01–S20, rules R-…, acceptance criteria
- docs/TECH_SPEC.md — architecture, schema, build plan (task IDs M0.1 … M7.4)
- docs/DESIGN.md — design system tokens and the link to the screen mockups

## Stack
Kotlin 2.x · Jetpack Compose (Material 3) · Room · Hilt (KSP) · Navigation Compose with type-safe routes ·
DataStore · WorkManager · kotlinx-datetime · kotlinx.serialization · OkHttp (Drive REST only).
minSdk 24, targetSdk latest, JDK 17. Core library desugaring on.

## Modules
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
- Format and lint: ./gradlew spotlessApply lint
- Before every commit: ./gradlew spotlessCheck lint testDebugUnitTest

## Rules that must not break
- Money is Long paisa (৳12.50 = 1250). Never Double or Float for money. Stock quantity is Long milli-units.
- Never store balances, cash in hand or stock value as the source of truth. Compute them with the rules in :core:domain. Any cache must be rebuildable.
- The database is encrypted with SQLCipher; never open it without the Keystore-wrapped passphrase, and never write a plain copy anywhere except into a backup zip.
- Soft delete only (deletedAt). Write an edit_log row in the same transaction as every edit or delete.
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
```
