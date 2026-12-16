package com.dokandar.core.data.seed

import com.dokandar.core.data.DbTest
import com.dokandar.core.data.util.RandomId
import com.dokandar.core.domain.model.BalanceSide
import com.dokandar.core.domain.model.CashDay
import com.dokandar.core.domain.model.HomeTotals
import com.dokandar.core.domain.model.StockResult
import com.dokandar.core.domain.model.StockState
import com.dokandar.core.domain.rules.replayStock
import com.dokandar.core.domain.rules.sideOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** M1.3 done-when: the debug menu inserts both sets, and the demo totals match the report. */
@RunWith(RobolectricTestRunner::class)
class DebugSeederTest : DbTest() {
    private val seeder by lazy { DebugSeeder(db, businesses, settings, parties, cash, stock, now, RandomId) }

    @Test
    fun demoSetMatchesTheReport() = runTest {
        seeder.seedDemo()
        val shop = DebugSeeder.DEMO_ID

        assertEquals("সজীব স্টোর", businesses.observeActive().first()?.name)

        // খাতা home (M2.2): মোট পাবো ৳300 (Sadiq), মোট দেবো ৳300 (Pran).
        assertEquals(HomeTotals(totalPabo = 30_000, totalDebo = 30_000), parties.observeHomeTotals(shop).first())

        // Pran's ledger (M3.1): 100 দেবো → 300 দেবো.
        val pran = parties.observeLedger("demo-pran").first()!!
        assertEquals(10_000L, pran.party.openingAmount)
        assertEquals(listOf(30_000L), pran.rows.map { it.balanceAfter })
        assertEquals(BalanceSide.DEBO, sideOf(pran.balance))
        assertEquals(BalanceSide.PABO, sideOf(parties.observeLedger("demo-sadiq").first()!!.balance))

        // Cashbox on 15 Dec (M4.1): cash ৳800, sale ৳800, in ৳1,800, out ৳1,000.
        assertEquals(
            CashDay(DebugSeeder.DEMO_DAY, cashIn = 180_000, cashOut = 100_000, sale = 80_000, cashInHand = 80_000),
            cash.observeDay(shop, DebugSeeder.DEMO_DAY).first(),
        )

        // Rice (M5.2): 10 বস্তা worth ৳600.
        val rice = stock.observeProducts(shop).first().single()
        assertEquals("বস্তা", rice.product.unitName)
        assertEquals(StockState(qtyMilli = 10_000, valuePaisa = 60_000), rice.state)
    }

    @Test
    fun seedingTwiceOnlyReactivatesTheShop() = runTest {
        seeder.seedDemo()
        settings.setActiveBusiness(SHOP)

        val again = seeder.seedDemo()

        assertFalse(again.inserted)
        assertEquals(DebugSeeder.DEMO_ID, businesses.active()?.id)
        assertEquals(2, parties.observeBalances(DebugSeeder.DEMO_ID).first().size)
    }

    @Test
    fun stressSetHasTheSpecSizesAndValidData() = runTest {
        val result = seeder.seedStress(today = LocalDate(2026, 12, 16))

        assertEquals(1_000, result.parties)
        assertEquals(10_000, result.partyEntries)
        assertEquals(200, result.products)
        val shop = DebugSeeder.STRESS_ID
        val balances = parties.observeBalances(shop).first()
        assertEquals(1_000, balances.size)
        val totals = parties.observeHomeTotals(shop).first()
        assertEquals(balances.filter { it.balance < 0 }.sumOf { -it.balance }, totals.totalPabo)
        assertTrue(totals.totalDebo > 0)

        val products = stock.observeProducts(shop).first()
        assertEquals(200, products.size)
        products.forEach { p ->
            val ledger = stock.observeLedger(p.product.id).first()!!
            assertEquals("${p.product.name} replays", StockResult.Ok(p.state), replayStock(ledger.moves))
        }
        assertEquals(result.stockMoves, products.sumOf { stock.observeLedger(it.product.id).first()!!.moves.size })
        println("Stress seed: ${result.millis} ms")
    }
}
