package com.dokandar.core.domain.rules

import com.dokandar.core.domain.dec
import com.dokandar.core.domain.model.StockResult
import com.dokandar.core.domain.model.StockState
import com.dokandar.core.domain.stockIn
import com.dokandar.core.domain.stockOut
import com.dokandar.core.domain.tk
import com.dokandar.core.domain.units
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StockRulesTest {
    private fun ok(r: StockResult) = (r as StockResult.Ok).state

    @Test
    fun `R-S1 R-S2 R-S3 rice 20 bags for 1200 then 10 out`() {
        val buy = stockIn(units(20), tk(1_200), dec(15))
        val afterIn = ok(replayStock(listOf(buy)))
        assertEquals(tk(60), averageCostPerUnit(afterIn))

        val afterOut = ok(replayStock(listOf(buy, stockOut(units(10), dec(16)))))
        assertEquals(StockState(qtyMilli = units(10), valuePaisa = tk(600)), afterOut)
        assertEquals(tk(60), averageCostPerUnit(afterOut))
    }

    @Test
    fun `R-S1 second purchase moves the average`() {
        val s = ok(replayStock(listOf(stockIn(units(10), tk(600), dec(15)), stockIn(units(10), tk(800), dec(16)))))
        assertEquals(tk(70), averageCostPerUnit(s))
    }

    @Test
    fun `R-S6 selling 11 of 10 is insufficient`() {
        val r = replayStock(listOf(stockIn(units(10), tk(600)), stockOut(units(11))))
        assertTrue(r is StockResult.Insufficient)
        assertEquals(10_000L, (r as StockResult.Insufficient).availableMilli)
    }

    @Test
    fun `R-S6 a sale dated before the purchase is insufficient`() {
        val r = replayStock(listOf(stockIn(units(10), tk(600), dec(16)), stockOut(units(1), dec(15))))
        assertTrue(r is StockResult.Insufficient)
    }

    @Test
    fun `R-S4 editing the purchase down to 5 after selling 10 is rejected`() {
        val buy = stockIn(units(20), tk(1_200), dec(15), id = "buy")
        val moves = listOf(buy, stockOut(units(10), dec(16)))
        val edited = buy.copy(qtyMilli = units(5), totalCost = tk(300))
        val r = replayWithChange(moves, "buy", edited)
        assertTrue(r is StockResult.Insufficient)
        assertEquals(units(5), (r as StockResult.Insufficient).availableMilli)
    }

    @Test
    fun `R-S4 deleting the purchase is rejected, deleting the sale is fine`() {
        val buy = stockIn(units(20), tk(1_200), id = "buy")
        val sell = stockOut(units(10), id = "sell")
        assertTrue(replayWithChange(listOf(buy, sell), "buy", null) is StockResult.Insufficient)
        assertEquals(StockState(units(20), tk(1_200)), ok(replayWithChange(listOf(buy, sell), "sell", null)))
    }

    @Test
    fun `R-S2 rounding stays in whole paisa and sums back to the total`() {
        // 3 units for ৳10.00: each third is 333.33… paisa.
        val buy = stockIn(units(3), 1_000)
        val s1 = ok(replayStock(listOf(buy, stockOut(units(1), dec(16)))))
        assertEquals(667L, s1.valuePaisa)
        val s3 =
            ok(
                replayStock(
                    listOf(buy, stockOut(units(1), dec(16)), stockOut(units(1), dec(17)), stockOut(units(1), dec(18))),
                ),
            )
        assertEquals(StockState(0, 0), s3)
    }

    @Test
    fun `R-S5 fractional quantities`() {
        val s = ok(replayStock(listOf(stockIn(2_500, tk(150)), stockOut(750))))
        assertEquals(1_750L, s.qtyMilli)
        assertEquals(tk(105), s.valuePaisa)
    }

    @Test
    fun `out of stock has no average`() {
        assertNull(averageCostPerUnit(StockState()))
    }

    @Test
    fun `R-S3 total stock value`() {
        assertEquals(tk(900), totalStockValue(listOf(StockState(1, tk(600)), StockState(1, tk(300)))))
    }

    @Test
    fun `mulDiv rounds half away from zero and does not overflow`() {
        assertEquals(3L, mulDivRoundHalfUp(5, 1, 2))
        assertEquals(2L, mulDivRoundHalfUp(7, 1, 4))
        assertEquals(-3L, mulDivRoundHalfUp(-5, 1, 2))
        // ৳10 crore × 1,000,000 units in milli overflows Long when multiplied directly.
        assertEquals(10_000_000_000L, mulDivRoundHalfUp(10_000_000_000L, 1_000_000_000L, 1_000_000_000L))
    }
}
