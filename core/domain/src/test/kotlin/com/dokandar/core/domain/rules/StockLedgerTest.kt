package com.dokandar.core.domain.rules

import com.dokandar.core.domain.dec
import com.dokandar.core.domain.model.StockState
import com.dokandar.core.domain.stockIn
import com.dokandar.core.domain.stockOut
import com.dokandar.core.domain.tk
import com.dokandar.core.domain.units
import org.junit.Assert.assertEquals
import org.junit.Test

class StockLedgerTest {
    private val buy = stockIn(units(20), tk(1_200), dec(14), id = "buy")
    private val sale = stockOut(units(10), dec(15), id = "sale")

    @Test
    fun `US-20 R-S4 running stock after each move, replayed by date`() {
        val late = stockIn(units(5), tk(400), dec(13), id = "late") // entered last, dated first
        val lines = stockLines(listOf(sale, buy, late))
        assertEquals(listOf("late", "buy", "sale"), lines.map { it.move.id })
        assertEquals(StockState(units(5), tk(400)), lines[0].after)
        assertEquals(StockState(units(25), tk(1_600)), lines[1].after)
        assertEquals(StockState(units(15), tk(960)), lines[2].after) // 10 out at ৳64 (R-S2)
    }

    @Test
    fun `S15 rice demo 20 bought, 10 sold, 10 bags worth 600`() {
        val lines = stockLines(listOf(buy, sale))
        assertEquals(StockState(units(10), tk(600)), lines.last().after)
        assertEquals(StockTotals(boughtMilli = units(20), soldMilli = units(10)), stockTotals(listOf(buy, sale)))
        assertEquals(tk(60), averageCostPerUnit(lines.last().after))
    }

    @Test
    fun `R-S6 selling 11 of 10 bags is too much`() {
        val eleven = stockOut(units(11), dec(16), id = "new")
        assertEquals(MoveCheck.TooMuch(units(10)), checkMove(listOf(buy, sale), eleven))
        val ten = stockOut(units(10), dec(16), id = "new")
        assertEquals(MoveCheck.Ok(StockState(0, 0)), checkMove(listOf(buy, sale), ten))
    }

    @Test
    fun `R-S6 a sale dated before the purchase is too much on its own date`() {
        val early = stockOut(units(1), dec(13), id = "new")
        assertEquals(MoveCheck.TooMuch(0), checkMove(listOf(buy, sale), early))
    }

    @Test
    fun `R-S4 editing a stock-in below what was sold after it is refused`() {
        val smaller = buy.copy(qtyMilli = units(8), totalCost = tk(480))
        assertEquals(MoveCheck.BreaksLaterSale(sale, units(8)), checkMove(listOf(buy, sale), smaller))
        val enough = buy.copy(qtyMilli = units(12), totalCost = tk(720))
        assertEquals(MoveCheck.Ok(StockState(units(2), tk(120))), checkMove(listOf(buy, sale), enough))
    }

    @Test
    fun `R-S4 moving a purchase after the sale it fed is refused`() {
        val moved = buy.copy(date = dec(16))
        assertEquals(MoveCheck.BreaksLaterSale(sale, 0), checkMove(listOf(buy, sale), moved))
    }

    @Test
    fun `R-S4 deleting a purchase that later sales need is refused, deleting the sale is fine`() {
        assertEquals(MoveCheck.BreaksLaterSale(sale, 0), checkMove(listOf(buy, sale), null, deleteId = "buy"))
        assertEquals(
            MoveCheck.Ok(StockState(units(20), tk(1_200))),
            checkMove(listOf(buy, sale), null, deleteId = "sale"),
        )
    }

    @Test
    fun `editing a sale up to the stock is fine, beyond is too much`() {
        assertEquals(MoveCheck.Ok(StockState(0, 0)), checkMove(listOf(buy, sale), sale.copy(qtyMilli = units(20))))
        assertEquals(MoveCheck.TooMuch(units(20)), checkMove(listOf(buy, sale), sale.copy(qtyMilli = units(21))))
    }
}
