package com.dokandar.core.data.seed

import androidx.room.withTransaction
import com.dokandar.core.data.db.DokandarDatabase
import com.dokandar.core.data.db.entity.CashEntryEntity
import com.dokandar.core.data.db.entity.PartyEntity
import com.dokandar.core.data.db.entity.PartyTxnEntity
import com.dokandar.core.data.db.entity.ProductEntity
import com.dokandar.core.data.db.entity.StockMoveEntity
import com.dokandar.core.data.util.NewId
import com.dokandar.core.domain.format.BnFormat
import com.dokandar.core.domain.model.CashEntry
import com.dokandar.core.domain.model.CashKind
import com.dokandar.core.domain.model.MoveDirection
import com.dokandar.core.domain.model.Party
import com.dokandar.core.domain.model.PartyTxn
import com.dokandar.core.domain.model.PartyType
import com.dokandar.core.domain.model.StockMove
import com.dokandar.core.domain.repository.BusinessRepository
import com.dokandar.core.domain.repository.CashRepository
import com.dokandar.core.domain.repository.PartyRepository
import com.dokandar.core.domain.repository.SettingsRepository
import com.dokandar.core.domain.repository.StockRepository
import com.dokandar.core.domain.util.NowMillis
import javax.inject.Inject
import kotlin.random.Random
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

/** What a seed run added, for the debug screen. */
data class SeedResult(
    val businessId: String,
    val parties: Int,
    val partyEntries: Int,
    val cashEntries: Int,
    val products: Int,
    val stockMoves: Int,
    val millis: Long,
    /** False when the set was already there and was only made active again. */
    val inserted: Boolean = true,
)

/**
 * Debug builds only (tech spec §Seed data). Lives in src/debug, so release builds do not contain it.
 * Each set gets its own shop with a fixed ID; running a set again only makes its shop active.
 */
class DebugSeeder @Inject constructor(
    private val db: DokandarDatabase,
    private val businesses: BusinessRepository,
    private val settings: SettingsRepository,
    private val parties: PartyRepository,
    private val cash: CashRepository,
    private val stock: StockRepository,
    private val now: NowMillis,
    private val newId: NewId,
) {
    /**
     * The report's examples, through the same repositories the screens use:
     * - সজীব স্টোর; supplier প্রাণ: opening দেবো ৳100, then পেলাম ৳1,200 and দিলাম ৳1,000 → দেবো ৳300.
     * - Customer সাদিক: opening পাবো ৳500, then পেলাম ৳200 on 16 Dec → পাবো ৳300.
     * - 15 Dec cashbox: মালিক দিল ৳1,000, Pran's payment ৳1,000 out, ক্যাশ বেচা ৳800
     *   → cash ৳800, sale ৳800, in ৳1,800, out ৳1,000.
     * - Rice: 20 বস্তা for ৳1,200 on 15 Dec, 10 sold on 16 Dec → 10 বস্তা worth ৳600.
     */
    suspend fun seedDemo(): SeedResult {
        val started = System.currentTimeMillis()
        if (db.businessDao().get(DEMO_ID) != null) {
            settings.setActiveBusiness(DEMO_ID)
            return SeedResult(DEMO_ID, 2, 2, 2, 1, 2, 0, inserted = false)
        }
        businesses.create("সজীব স্টোর", phone = null, id = DEMO_ID)

        val pran = parties.addParty(
            DEMO_ID,
            Party("demo-pran", PartyType.SUPPLIER, "প্রাণ", openingAmount = 10_000, openingDate = DEMO_DAY.minus(DAY)),
        )
        parties.addTxn(
            DEMO_ID,
            PartyTxn("", pran, gave = 100_000, got = 120_000, DEMO_DAY, 0, note = "মাল পেলাম, টাকা দিলাম"),
        )

        val sadiq = parties.addParty(
            DEMO_ID,
            Party(
                "demo-sadiq",
                PartyType.CUSTOMER,
                "সাদিক",
                openingAmount = -50_000,
                openingDate = DEMO_DAY.minus(DAY),
            ),
        )
        parties.addTxn(DEMO_ID, PartyTxn("", sadiq, gave = 0, got = 20_000, NEXT_DAY, 0))

        cash.addEntry(DEMO_ID, CashEntry("", CashKind.OWNER_IN, 100_000, DEMO_DAY, 0))
        cash.addEntry(DEMO_ID, CashEntry("", CashKind.CASH_SALE, 80_000, DEMO_DAY, 0))

        val bag = db.stockDao().unitsOnce(DEMO_ID).first { it.name == "বস্তা" }.id
        val rice = stock.addProduct(DEMO_ID, "মিনিকেট চাল", bag)
        stock.addMove(DEMO_ID, StockMove("", rice, MoveDirection.IN, 20_000, 120_000, DEMO_DAY, 0))
        stock.addMove(DEMO_ID, StockMove("", rice, MoveDirection.OUT, 10_000, null, NEXT_DAY, 0))

        return SeedResult(DEMO_ID, 2, 2, 2, 1, 2, System.currentTimeMillis() - started)
    }

    /**
     * Performance set: 1,000 parties, 10,000 party entries, 1,000 cash entries and 200 products with
     * valid stock histories, spread over the year before [today]. Bulk-inserted in one transaction.
     * Phone numbers use the unallocated 0100 prefix, so none can belong to a real person.
     */
    suspend fun seedStress(today: LocalDate, random: Random = Random(2026)): SeedResult {
        val started = System.currentTimeMillis()
        if (db.businessDao().get(STRESS_ID) != null) {
            settings.setActiveBusiness(STRESS_ID)
            return SeedResult(STRESS_ID, PARTIES, PARTY_ENTRIES, CASH_ENTRIES, PRODUCTS, 0, 0, inserted = false)
        }
        businesses.create("স্ট্রেস টেস্ট স্টোর", phone = null, id = STRESS_ID)
        val units = db.stockDao().unitsOnce(STRESS_ID)
        var clock = now()
        fun tick() = clock++
        fun day() = today.minus(DatePeriod(days = random.nextInt(0, 365))).toString()
        fun taka() = random.nextLong(10, 5_000) * 100 + if (random.nextInt(5) == 0) random.nextLong(1, 100) else 0

        val partyRows = List(PARTIES) { i ->
            val type = if (i % 5 == 0) PartyType.SUPPLIER else PartyType.CUSTOMER
            val opening = if (random.nextInt(3) == 0) 0 else taka() * if (type == PartyType.SUPPLIER) 1 else -1
            val at = tick()
            PartyEntity(
                id = newId(),
                businessId = STRESS_ID,
                type = type,
                name = "${FIRST.random(
                    random,
                )} ${LAST.random(random)} ${BnFormat.digits((i + 1).toString(), bangla = true)}",
                phone = if (random.nextBoolean()) {
                    "0100" + random.nextInt(
                        0,
                        10_000_000,
                    ).toString().padStart(7, '0')
                } else {
                    null
                },
                photoPath = null,
                openingAmount = opening,
                openingDate = today.minus(DatePeriod(days = 365)).toString(),
                archived = false,
                createdAt = at,
                updatedAt = at,
                deletedAt = null,
            )
        }
        val txnRows = List(PARTY_ENTRIES) {
            val p = partyRows.random(random)
            val gave = random.nextInt(10) < if (p.type == PartyType.CUSTOMER) 6 else 4
            val at = tick()
            PartyTxnEntity(
                id = newId(),
                businessId = STRESS_ID,
                partyId = p.id,
                gaveAmount = if (gave) taka() else 0,
                gotAmount = if (gave) 0 else taka(),
                note = if (random.nextInt(4) == 0) NOTES.random(random) else null,
                photoPath = null,
                entryDate = day(),
                createdAt = at,
                updatedAt = at,
                deletedAt = null,
            )
        }
        val cashRows = List(CASH_ENTRIES) { i ->
            val kind = if (i == 0) CashKind.OPENING_CASH else CASH_KINDS.random(random)
            val at = tick()
            CashEntryEntity(
                id = newId(),
                businessId = STRESS_ID,
                kind = kind,
                amount = if (i == 0) 5_000_000 else taka(),
                note = null,
                entryDate = if (i == 0) today.minus(DatePeriod(days = 365)).toString() else day(),
                linkedEntryId = null,
                createdAt = at,
                updatedAt = at,
                deletedAt = null,
            )
        }
        val productRows = List(PRODUCTS) { i ->
            val at = tick()
            ProductEntity(
                id = newId(),
                businessId = STRESS_ID,
                name = "${GOODS[i % GOODS.size]} ${BnFormat.digits((i / GOODS.size + 1).toString(), bangla = true)}",
                unitId = units[i % units.size].id,
                archived = false,
                createdAt = at,
                updatedAt = at,
                deletedAt = null,
            )
        }
        val moveRows = productRows.flatMap { product -> stockHistory(product.id, today, random, ::tick) }

        db.withTransaction {
            db.partyDao().insertParties(partyRows)
            db.partyDao().insertTxns(txnRows)
            db.cashDao().insertAll(cashRows)
            db.stockDao().insertProducts(productRows)
            db.stockDao().insertMoves(moveRows)
        }
        return SeedResult(
            STRESS_ID,
            partyRows.size,
            txnRows.size,
            cashRows.size,
            productRows.size,
            moveRows.size,
            System.currentTimeMillis() - started,
        )
    }

    /** 5–15 moves by date, never selling more than is in stock (R-S6). */
    private fun stockHistory(
        productId: String,
        today: LocalDate,
        random: Random,
        tick: () -> Long,
    ): List<StockMoveEntity> {
        val days = List(random.nextInt(5, 16)) { random.nextInt(0, 365) }.sortedDescending()
        var qty = 0L
        return days.mapIndexed { i, ago ->
            val buy = i == 0 || qty == 0L || random.nextInt(3) == 0
            val amount = if (buy) random.nextLong(1, 50) * 1_000 else random.nextLong(1, qty + 1)
            qty += if (buy) amount else -amount
            val at = tick()
            StockMoveEntity(
                id = newId(),
                businessId = STRESS_ID,
                productId = productId,
                direction = if (buy) MoveDirection.IN else MoveDirection.OUT,
                qtyMilli = amount,
                totalCost = if (buy) amount / 1_000 * random.nextLong(40, 120) * 100 else null,
                partyTxnId = null,
                note = null,
                moveDate = today.minus(DatePeriod(days = ago)).toString(),
                createdAt = at,
                updatedAt = at,
                deletedAt = null,
            )
        }
    }

    companion object {
        const val DEMO_ID = "demo"
        const val STRESS_ID = "stress"
        val DEMO_DAY = LocalDate(2026, 12, 15)
        val NEXT_DAY = LocalDate(2026, 12, 16)
        private val DAY = DatePeriod(days = 1)
        const val PARTIES = 1_000
        const val PARTY_ENTRIES = 10_000
        const val CASH_ENTRIES = 1_000
        const val PRODUCTS = 200

        private val FIRST = listOf(
            "রহিম", "করিম", "জামাল", "কামাল", "রফিক", "শফিক", "নাসির", "হাসান", "সুমন", "রুবেল",
            "মনির", "আলম", "জসিম", "ফারুক", "সেলিম", "রাশেদ", "আনোয়ার", "মিজান", "শাহীন", "বাবুল",
        )
        private val LAST = listOf("মিয়া", "হোসেন", "আলী", "উদ্দিন", "শেখ", "সরকার", "মোল্লা", "খান", "চৌধুরী", "ভাই")
        private val GOODS = listOf("চাল", "ডাল", "তেল", "চিনি", "লবণ", "আটা", "ময়দা", "সাবান", "বিস্কুট", "চা পাতা")
        private val NOTES = listOf("বাকি", "মাসের বাজার", "আংশিক শোধ", "নগদ দিল", "মাল ফেরত")
        private val CASH_KINDS =
            listOf(CashKind.CASH_SALE, CashKind.CASH_SALE, CashKind.CASH_SALE, CashKind.EXPENSE, CashKind.CASH_PURCHASE)
    }
}
