package com.dokandar.core.domain.rules

import com.dokandar.core.domain.dec
import com.dokandar.core.domain.tk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ValidationTest {
    private val today = dec(15)

    @Test
    fun `R-D1 an entry dated tomorrow is rejected`() {
        assertEquals(InputError.FUTURE_DATE, validatePartyTxn(tk(10), 0, dec(16), today))
        assertEquals(InputError.FUTURE_DATE, validateCashEntry(tk(10), dec(16), today))
        assertNull(validatePartyTxn(tk(10), 0, today, today))
        assertNull(validatePartyTxn(tk(10), 0, dec(1), today))
    }

    @Test
    fun `R-L1 ten crore is allowed, one paisa more is rejected`() {
        assertNull(checkAmount(Limits.MAX_AMOUNT_PAISA))
        assertEquals(InputError.AMOUNT_TOO_LARGE, checkAmount(Limits.MAX_AMOUNT_PAISA + 1))
        assertEquals(InputError.AMOUNT_TOO_LARGE, validatePartyTxn(Limits.MAX_AMOUNT_PAISA + 1, 0, today, today))
    }

    @Test
    fun `entry with both amounts zero is refused`() {
        assertEquals(InputError.BOTH_AMOUNTS_ZERO, validatePartyTxn(0, 0, today, today))
    }

    @Test
    fun `R-L1 names and notes`() {
        assertEquals(InputError.NAME_EMPTY, checkName("  "))
        assertNull(checkName("ক".repeat(60)))
        assertEquals(InputError.NAME_TOO_LONG, checkName("ক".repeat(61)))
        assertNull(checkNote(null))
        assertEquals(InputError.NOTE_TOO_LONG, validatePartyTxn(1, 0, today, today, note = "x".repeat(201)))
    }

    @Test
    fun `cash entries`() {
        assertEquals(InputError.AMOUNT_ZERO, validateCashEntry(0, today, today))
        assertEquals(InputError.AMOUNT_NEGATIVE, validateCashEntry(-5, today, today))
        assertNull(validateCashEntry(-5, today, today, signed = true))
        // R-C5: the opening count may be ৳0.
        assertNull(validateCashEntry(0, today, today, zeroAllowed = true))
    }

    @Test
    fun `stock moves`() {
        assertEquals(
            InputError.COST_MISSING,
            validateStockMove(1_000, isIn = true, totalCost = null, date = today, today = today),
        )
        assertNull(validateStockMove(1_000, isIn = false, totalCost = null, date = today, today = today))
        assertEquals(
            InputError.QTY_ZERO,
            validateStockMove(0, isIn = false, totalCost = null, date = today, today = today),
        )
        assertEquals(
            InputError.QTY_TOO_LARGE,
            validateStockMove(Limits.MAX_QTY_MILLI + 1, isIn = false, totalCost = null, date = today, today = today),
        )
    }

    @Test
    fun `R-S5 quantity parsing`() {
        assertEquals(QtyParse.Ok(2_500), parseQuantity("2.5"))
        assertEquals(QtyParse.Ok(2_500), parseQuantity("২.৫"))
        assertEquals(QtyParse.Ok(10_000), parseQuantity("10"))
        assertEquals(QtyParse.Ok(1_234), parseQuantity("1.234"))
        assertEquals(QtyParse.Ok(500), parseQuantity(".5"))
        assertEquals(QtyParse.Ok(3_000), parseQuantity("3."))
        assertEquals(QtyParse.Error(InputError.QTY_TOO_MANY_DECIMALS), parseQuantity("1.2345"))
        assertEquals(QtyParse.Error(InputError.QTY_ZERO), parseQuantity("0.000"))
        assertEquals(QtyParse.Error(InputError.QTY_INVALID), parseQuantity("-1"))
        assertEquals(QtyParse.Error(InputError.QTY_INVALID), parseQuantity("1,000"))
        assertEquals(QtyParse.Error(InputError.QTY_INVALID), parseQuantity(""))
        assertEquals(QtyParse.Ok(1_000_000_000), parseQuantity("1000000"))
        assertEquals(QtyParse.Error(InputError.QTY_TOO_LARGE), parseQuantity("1000000.001"))
        assertEquals(QtyParse.Error(InputError.QTY_TOO_LARGE), parseQuantity("99999999999999999999"))
    }
}
