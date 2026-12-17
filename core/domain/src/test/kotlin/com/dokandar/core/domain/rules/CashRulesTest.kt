package com.dokandar.core.domain.rules

import com.dokandar.core.domain.cash
import com.dokandar.core.domain.dec
import com.dokandar.core.domain.model.CashKind
import com.dokandar.core.domain.model.CashRow
import com.dokandar.core.domain.model.CashRowItem
import com.dokandar.core.domain.model.PartyCashEntry
import com.dokandar.core.domain.model.PartyType
import com.dokandar.core.domain.tk
import com.dokandar.core.domain.txn
import org.junit.Assert.assertEquals
import org.junit.Test

class CashRulesTest {
    private val ownerIn = cash(CashKind.OWNER_IN, tk(1_000))
    private val sale = cash(CashKind.CASH_SALE, tk(800))
    private val supplierPayment = PartyType.SUPPLIER to txn(gave = tk(1_000))

    @Test
    fun `R-C1 R-C2 cash in hand is 800, and 0 before the sale`() {
        val all = cashMoves(listOf(ownerIn, sale), listOf(supplierPayment))
        assertEquals(tk(800), cashInHand(all, dec(15)))

        val beforeSale = cashMoves(listOf(ownerIn), listOf(supplierPayment))
        assertEquals(0L, cashInHand(beforeSale, dec(15)))
    }

    @Test
    fun `R-C2 supplier goods on credit touch no cash`() {
        assertEquals(0L, cashEffect(PartyType.SUPPLIER, gave = 0, got = tk(1_200)))
        assertEquals(emptyList<Any>(), cashMoves(emptyList(), listOf(PartyType.SUPPLIER to txn(got = tk(1_200)))))
    }

    @Test
    fun `R-C2 customer credit sale touches no cash, collection is cash in`() {
        assertEquals(0L, cashEffect(PartyType.CUSTOMER, gave = tk(500), got = 0))
        assertEquals(tk(200), cashEffect(PartyType.CUSTOMER, gave = 0, got = tk(200)))
        assertEquals(-tk(300), cashEffect(PartyType.SUPPLIER, gave = tk(300), got = 0))
    }

    @Test
    fun `R-C2 every cash kind`() {
        assertEquals(tk(5), cashEffect(CashKind.CASH_SALE, tk(5)))
        assertEquals(tk(5), cashEffect(CashKind.OWNER_IN, tk(5)))
        assertEquals(tk(5), cashEffect(CashKind.OPENING_CASH, tk(5)))
        assertEquals(-tk(5), cashEffect(CashKind.CASH_PURCHASE, tk(5)))
        assertEquals(-tk(5), cashEffect(CashKind.EXPENSE, tk(5)))
        assertEquals(-tk(5), cashEffect(CashKind.OWNER_OUT, tk(5)))
        assertEquals(-tk(5), cashEffect(CashKind.ADJUSTMENT, -tk(5)))
    }

    @Test
    fun `R-C1 later dates are not counted`() {
        val moves =
            cashMoves(
                listOf(cash(CashKind.CASH_SALE, tk(100), dec(15)), cash(CashKind.CASH_SALE, tk(50), dec(16))),
                emptyList(),
            )
        assertEquals(tk(100), cashInHand(moves, dec(15)))
        assertEquals(tk(150), cashInHand(moves, dec(16)))
    }

    @Test
    fun `R-C3 day sale counts only cash sales`() {
        assertEquals(tk(800), daySale(listOf(sale, ownerIn), dec(15)))
        assertEquals(0L, daySale(listOf(sale), dec(16)))
    }

    @Test
    fun `R-C4 shortfall`() {
        assertEquals(tk(1_000), shortfall(cashAtEndOfEntryDate = 0, outAmount = tk(1_000)))
        assertEquals(tk(400), shortfall(cashAtEndOfEntryDate = tk(600), outAmount = tk(1_000)))
        assertEquals(0L, shortfall(cashAtEndOfEntryDate = tk(1_000), outAmount = tk(1_000)))
        // A drawer already below zero: মালিক দিল brings it back to exactly ৳0.
        assertEquals(tk(1_200), shortfall(cashAtEndOfEntryDate = -tk(200), outAmount = tk(1_000)))
    }

    @Test
    fun `R-C4 only money leaving the drawer is checked`() {
        assertEquals(tk(50), cashOutAmount(CashKind.CASH_PURCHASE, tk(50)))
        assertEquals(tk(50), cashOutAmount(CashKind.EXPENSE, tk(50)))
        assertEquals(tk(50), cashOutAmount(CashKind.OWNER_OUT, tk(50)))
        assertEquals(tk(50), cashOutAmount(CashKind.ADJUSTMENT, -tk(50)))
        assertEquals(0L, cashOutAmount(CashKind.CASH_SALE, tk(50)))
        assertEquals(0L, cashOutAmount(CashKind.OWNER_IN, tk(50)))
        assertEquals(0L, cashOutAmount(CashKind.OPENING_CASH, tk(50)))
        assertEquals(tk(1_000), cashOutAmount(PartyType.SUPPLIER, gave = tk(1_000), got = tk(1_200)))
        assertEquals(0L, cashOutAmount(PartyType.SUPPLIER, gave = 0, got = tk(1_200)))
        assertEquals(0L, cashOutAmount(PartyType.CUSTOMER, gave = tk(500), got = 0))
    }

    @Test
    fun `S10 demo day reads cash 800, sale 800, in 1800, out 1000`() {
        val entries = listOf(ownerIn, sale)
        val day = cashDay(entries, cashMoves(entries, listOf(supplierPayment)), dec(15))
        assertEquals(tk(800), day.cashInHand)
        assertEquals(tk(800), day.sale)
        assertEquals(tk(1_800), day.cashIn)
        assertEquals(tk(1_000), day.cashOut)
    }

    @Test
    fun `US-13 demo day rows add up to in and out`() {
        val entries = listOf(ownerIn, sale)
        val party = listOf(PartyCashEntry(PartyType.SUPPLIER, "প্রাণ", supplierPayment.second))
        val rows = cashRows(entries, party)
        assertEquals(
            mapOf(
                CashRow.OWNER_IN to tk(1_000),
                CashRow.CASH_SALE to tk(800),
                CashRow.SUPPLIER_PAYMENT to tk(1_000),
            ),
            rows,
        )
        val day = cashDay(entries, cashMoves(entries, listOf(supplierPayment)), dec(15))
        assertEquals(day.cashIn, rows.filterKeys { it.cashIn }.values.sum())
        assertEquals(day.cashOut, rows.filterKeys { !it.cashIn }.values.sum())
        assertEquals(mapOf(CashRow.SUPPLIER_PAYMENT to listOf("প্রাণ")), cashRowParties(party))
    }

    @Test
    fun `US-13 every kind lands in its row and adjustments go by sign`() {
        val entries = listOf(
            cash(CashKind.OPENING_CASH, tk(500)),
            cash(CashKind.CASH_PURCHASE, tk(100)),
            cash(CashKind.EXPENSE, tk(50)),
            cash(CashKind.OWNER_OUT, tk(20)),
            cash(CashKind.ADJUSTMENT, tk(30)),
            cash(CashKind.ADJUSTMENT, -tk(10)),
            cash(CashKind.CASH_SALE, tk(5)),
            cash(CashKind.CASH_SALE, tk(7)),
        )
        val party = listOf(
            PartyCashEntry(PartyType.CUSTOMER, "সাদিক", txn(got = tk(200))),
            PartyCashEntry(PartyType.CUSTOMER, "করিম", txn(got = tk(100))),
            PartyCashEntry(PartyType.CUSTOMER, "সাদিক", txn(got = tk(50))),
            // Credit sale and goods on credit touch no cash, so no row and no name.
            PartyCashEntry(PartyType.CUSTOMER, "রহিম", txn(gave = tk(900))),
            PartyCashEntry(PartyType.SUPPLIER, "প্রাণ", txn(got = tk(1_200))),
        )
        val rows = cashRows(entries, party)
        assertEquals(tk(500), rows[CashRow.OPENING])
        assertEquals(tk(12), rows[CashRow.CASH_SALE])
        assertEquals(tk(350), rows[CashRow.DUE_COLLECTED])
        assertEquals(tk(30), rows[CashRow.ADJUST_IN])
        assertEquals(tk(10), rows[CashRow.ADJUST_OUT])
        assertEquals(tk(100), rows[CashRow.CASH_PURCHASE])
        assertEquals(tk(50), rows[CashRow.EXPENSE])
        assertEquals(tk(20), rows[CashRow.OWNER_OUT])
        assertEquals(null, rows[CashRow.SUPPLIER_PAYMENT])
        assertEquals(mapOf(CashRow.DUE_COLLECTED to listOf("সাদিক", "করিম")), cashRowParties(party))

        val moves = cashMoves(entries, party.map { it.type to it.txn })
        val day = cashDay(entries, moves, dec(15))
        assertEquals(day.cashIn, rows.filterKeys { it.cashIn }.values.sum())
        assertEquals(day.cashOut, rows.filterKeys { !it.cashIn }.values.sum())
    }

    @Test
    fun `US-13 drill-down lists each row's entries oldest first`() {
        val sale1 = cash(CashKind.CASH_SALE, tk(5))
        val sadiq = PartyCashEntry(PartyType.CUSTOMER, "সাদিক", txn(got = tk(200)))
        val sale2 = cash(CashKind.CASH_SALE, tk(7))
        val adjOut = cash(CashKind.ADJUSTMENT, -tk(10))
        val pran = PartyCashEntry(PartyType.SUPPLIER, "প্রাণ", txn(gave = tk(1_000), got = tk(1_200)))
        val credit = PartyCashEntry(PartyType.CUSTOMER, "রহিম", txn(gave = tk(900)))

        val items = cashRowItems(listOf(sale2, sale1, adjOut), listOf(pran, sadiq, credit))

        assertEquals(listOf(CashRowItem.Cash(sale1), CashRowItem.Cash(sale2)), items[CashRow.CASH_SALE])
        assertEquals(listOf(CashRowItem.Party(sadiq, tk(200))), items[CashRow.DUE_COLLECTED])
        assertEquals(listOf(CashRowItem.Party(pran, tk(1_000))), items[CashRow.SUPPLIER_PAYMENT])
        assertEquals(tk(10), items[CashRow.ADJUST_OUT]?.single()?.amount)
        // A credit sale is in no row.
        assertEquals(5, items.values.sumOf { it.size })
        // Each row's items add up to the row.
        val rows = cashRows(listOf(sale2, sale1, adjOut), listOf(pran, sadiq, credit))
        items.forEach { (row, list) -> assertEquals(rows[row], list.sumOf { it.amount }) }
    }
}
