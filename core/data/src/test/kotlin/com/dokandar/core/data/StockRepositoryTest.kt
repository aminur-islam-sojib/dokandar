package com.dokandar.core.data

import com.dokandar.core.data.db.entity.UnitEntity
import com.dokandar.core.domain.model.BUILT_IN_UNITS
import com.dokandar.core.domain.model.MoveDirection
import com.dokandar.core.domain.model.StockMove
import com.dokandar.core.domain.model.StockResult
import com.dokandar.core.domain.model.StockState
import com.dokandar.core.domain.rules.replayStock
import kotlin.random.Random
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StockRepositoryTest : DbTest() {
    private suspend fun rice(): String {
        stock.ensureBuiltInUnits(SHOP)
        val kg = stock.observeUnits(SHOP).first().first { it.name == "কেজি" }
        return stock.addProduct(SHOP, "মিনিকেট চাল", kg.id)
    }

    private fun buy(product: String, qty: Long, cost: Long, date: Int) =
        StockMove("", product, MoveDirection.IN, qty, cost, day(date), 0)

    private fun sell(product: String, qty: Long, date: Int) =
        StockMove("", product, MoveDirection.OUT, qty, null, day(date), 0)

    @Test
    fun builtInUnitsAreAddedOnce() = runTest {
        stock.ensureBuiltInUnits(SHOP)
        stock.ensureBuiltInUnits(SHOP)
        val units = stock.observeUnits(SHOP).first()
        assertEquals(BUILT_IN_UNITS, units.map { it.name })
        assertEquals(units.first { it.name == "বস্তা" }.id, stock.addUnit(SHOP, " বস্তা "))
        stock.addUnit(SHOP, "হালি")
        assertEquals("হালি", stock.observeUnits(SHOP).first().last().name)
    }

    @Test
    fun olderShopsGetTheNewUnitsInPickerOrder() = runTest {
        val old = listOf("কেজি", "গ্রাম", "লিটার", "পিস", "প্যাকেট", "বস্তা", "ডজন")
        db.stockDao().insertUnits(
            old.mapIndexed { i, n ->
                UnitEntity("old-$i", SHOP, n, builtIn = true, sortOrder = i)
            },
        )
        stock.addUnit(SHOP, "হালি")
        stock.ensureBuiltInUnits(SHOP)
        val units = stock.observeUnits(SHOP).first()
        assertEquals(BUILT_IN_UNITS + "হালি", units.map { it.name })
        assertEquals("old-5", units.first { it.name == "বস্তা" }.id)
    }

    @Test
    fun productComesBackWithItsUnitAndLatestMove() = runTest {
        val p = rice()
        val kg = stock.observeUnits(SHOP).first().first { it.name == "কেজি" }
        assertEquals(kg.id, stock.getProduct(p)?.unitId)
        assertEquals("কেজি", stock.getProduct(p)?.unitName)
        assertEquals(null, stock.observeProducts(SHOP).first().single().lastMove)

        stock.addMove(SHOP, buy(p, 10_000, 60_000, 3))
        stock.addMove(SHOP, sell(p, 2_000, 5))
        stock.addMove(SHOP, buy(p, 1_000, 6_000, 4)) // backdated: not the latest
        val last = stock.observeProducts(SHOP).first().single().lastMove
        assertEquals(MoveDirection.OUT, last?.direction)
        assertEquals(day(5), last?.date)

        stock.deleteProduct(p)
        assertEquals(null, stock.getProduct(p))
    }

    @Test
    fun quantityAndValueFollowAverageCost() = runTest {
        val p = rice()
        stock.addMove(SHOP, buy(p, 50_000, 300_000, 1)) // 50 kg for ৳3,000
        stock.addMove(SHOP, buy(p, 50_000, 350_000, 2)) // 50 kg for ৳3,500
        val sold = stock.addMove(SHOP, sell(p, 30_000, 3))

        val expected = StockState(qtyMilli = 70_000, valuePaisa = 455_000)
        assertEquals(StockResult.Ok(expected), sold)
        assertEquals(expected, stock.observeProducts(SHOP).first().single().state)
        assertEquals(expected, stock.observeLedger(p).first()!!.state)
        assertEquals(70_000L, db.stockDao().quantity(p))
        assertEquals("কেজি", stock.observeProducts(SHOP).first().single().product.unitName)
    }

    @Test
    fun saleBeyondStockIsRefusedAndNotSaved() = runTest {
        val p = rice()
        stock.addMove(SHOP, buy(p, 10_000, 60_000, 2))

        val tooMuch = stock.addMove(SHOP, sell(p, 12_000, 3))
        val beforePurchase = stock.addMove(SHOP, sell(p, 1_000, 1)) // backdated before any stock

        assertTrue(tooMuch is StockResult.Insufficient)
        assertEquals(10_000L, (tooMuch as StockResult.Insufficient).availableMilli)
        assertEquals(0L, (beforePurchase as StockResult.Insufficient).availableMilli)
        assertEquals(1, stock.observeLedger(p).first()!!.moves.size)
    }

    @Test
    fun editsAndDeletesThatBreakLaterSalesAreRefused() = runTest {
        val p = rice()
        val purchase = (stock.addMove(SHOP, buy(p, 10_000, 60_000, 1)) as StockResult.Ok).let {
            stock.observeLedger(p).first()!!.moves.single()
        }
        stock.addMove(SHOP, sell(p, 8_000, 2))

        assertTrue(stock.deleteMove(purchase.id) is StockResult.Insufficient)
        assertTrue(stock.updateMove(purchase.copy(qtyMilli = 5_000)) is StockResult.Insufficient)
        assertTrue(stock.updateMove(purchase.copy(date = day(3))) is StockResult.Insufficient) // moved after the sale
        assertEquals(2_000L, db.stockDao().quantity(p))

        assertTrue(stock.updateMove(purchase.copy(qtyMilli = 9_000, totalCost = 54_000)) is StockResult.Ok)
        assertEquals(StockState(1_000, 6_000), stock.observeLedger(p).first()!!.state)
        assertEquals(1, db.editLogDao().history("stock_moves", purchase.id).size)
    }

    @Test
    fun sqlQuantityMatchesReplayOnGeneratedData() = runTest {
        val rnd = Random(7)
        val p = rice()
        repeat(80) {
            val move = if (rnd.nextInt(3) == 0) {
                buy(p, rnd.nextLong(1, 20_000), rnd.nextLong(1, 200_000), rnd.nextInt(1, 29))
            } else {
                sell(p, rnd.nextLong(1, 5_000), rnd.nextInt(1, 29))
            }
            stock.addMove(SHOP, move) // refused ones are simply not saved
        }
        val ledger = stock.observeLedger(p).first()!!
        assertTrue(ledger.moves.size > 20)
        assertEquals(StockResult.Ok(ledger.state), replayStock(ledger.moves))
        assertEquals(ledger.state.qtyMilli, db.stockDao().quantity(p))
    }
}
