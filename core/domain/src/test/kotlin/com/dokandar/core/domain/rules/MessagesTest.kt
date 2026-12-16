package com.dokandar.core.domain.rules

import com.dokandar.core.domain.model.PartyType
import com.dokandar.core.domain.rules.ReceiptLine.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MessagesTest {
    private fun line(kind: Kind, amount: Long = 0) = ReceiptLine(kind, amount)

    @Test
    fun customerReceiptReadsFromTheirSide() {
        // We পাবো ৳500, they take ৳200 more and pay ৳300: বাকি ৳400.
        assertEquals(
            listOf(
                line(Kind.PREVIOUS_DUE, 50_000),
                line(Kind.GAVE, 20_000),
                line(Kind.GOT, 30_000),
                line(Kind.BALANCE_DUE, 40_000),
            ),
            receiptLines(PartyType.CUSTOMER, previous = -50_000, gave = 20_000, got = 30_000, balance = -40_000),
        )
    }

    @Test
    fun supplierReceiptPutsGoodsBeforePayment() {
        // The design's প্রাণ: পাবো ৳900, মাল ৳1,200 → their পাওনা ৳300.
        assertEquals(
            listOf(line(Kind.PREVIOUS_ADVANCE, 90_000), line(Kind.GOT, 120_000), line(Kind.BALANCE_DUE, 30_000)),
            receiptLines(PartyType.SUPPLIER, previous = -90_000, gave = 0, got = 120_000, balance = 30_000),
        )
        // The report's প্রাণ: পাওনা ৳100, মাল ৳1,200, টাকা ৳1,000 → ৳300.
        assertEquals(
            listOf(
                line(Kind.PREVIOUS_DUE, 10_000),
                line(Kind.GOT, 120_000),
                line(Kind.GAVE, 100_000),
                line(Kind.BALANCE_DUE, 30_000),
            ),
            receiptLines(PartyType.SUPPLIER, previous = 10_000, gave = 100_000, got = 120_000, balance = 30_000),
        )
    }

    @Test
    fun zeroLinesAreLeftOutButTheBalanceAlwaysShows() {
        // Paying off ৳500 exactly: no দিলাম line, and the balance line says settled.
        assertEquals(
            listOf(line(Kind.PREVIOUS_DUE, 50_000), line(Kind.GOT, 50_000), line(Kind.BALANCE_SETTLED)),
            receiptLines(PartyType.CUSTOMER, previous = -50_000, gave = 0, got = 50_000, balance = 0),
        )
        // Nothing owed before: no previous line; paying ahead leaves a জমা.
        assertEquals(
            listOf(line(Kind.GOT, 50_000), line(Kind.BALANCE_ADVANCE, 50_000)),
            receiptLines(PartyType.CUSTOMER, previous = 0, gave = 0, got = 50_000, balance = 50_000),
        )
    }

    @Test
    fun balanceBeforeUndoesTheEntry() {
        assertEquals(10_000, balanceBefore(30_000, gave = 100_000, got = 120_000))
        assertEquals(-50_000, balanceBefore(-40_000, gave = 20_000, got = 30_000))
    }

    @Test
    fun reminderOnlyForPabo() {
        assertEquals(50_000L, reminderAmount(-50_000))
        assertNull(reminderAmount(0))
        assertNull(reminderAmount(30_000))
    }

    @Test
    fun numbersAreNormalisedForWhatsAppAndSms() {
        assertEquals("8801711000000", whatsAppNumber("01711000000"))
        assertEquals("8801711000000", whatsAppNumber("+৮৮০১৭১১-০০০০০০"))
        assertEquals("01000000000", smsNumber("০১০০০ ০০০০০০"))
        assertNull(whatsAppNumber(null))
        assertNull(whatsAppNumber("12345"))
        assertNull(smsNumber(""))
    }
}
