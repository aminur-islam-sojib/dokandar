package com.dokandar.core.data

import com.dokandar.core.domain.model.CashDay
import com.dokandar.core.domain.model.CashEntry
import com.dokandar.core.domain.model.CashKind
import com.dokandar.core.domain.model.CashRow
import com.dokandar.core.domain.model.Party
import com.dokandar.core.domain.model.PartyTxn
import com.dokandar.core.domain.model.PartyType
import com.dokandar.core.domain.rules.cashDay
import com.dokandar.core.domain.rules.cashInHand
import com.dokandar.core.domain.rules.cashMoves
import kotlin.random.Random
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CashRepositoryTest : DbTest() {
    private suspend fun entry(kind: CashKind, amount: Long, date: Int) =
        cash.addEntry(SHOP, CashEntry("", kind, amount, day(date), createdAt = 0))

    @Test
    fun cashInHandAndDayBreakdownByHand() = runTest {
        val customer = parties.addParty(SHOP, Party("", PartyType.CUSTOMER, "রহিম", openingDate = day(1)))
        val supplier = parties.addParty(SHOP, Party("", PartyType.SUPPLIER, "আলম", openingDate = day(1)))
        entry(CashKind.OPENING_CASH, 500_000, 1)
        entry(CashKind.CASH_SALE, 120_000, 2)
        entry(CashKind.EXPENSE, 20_000, 2)
        parties.addTxn(SHOP, PartyTxn("", customer, gave = 0, got = 30_000, day(2), 0)) // বাকি আদায়: in
        parties.addTxn(SHOP, PartyTxn("", customer, gave = 80_000, got = 0, day(2), 0)) // credit sale: no cash
        parties.addTxn(SHOP, PartyTxn("", supplier, gave = 100_000, got = 0, day(2), 0)) // payment: out
        parties.addTxn(SHOP, PartyTxn("", supplier, gave = 0, got = 300_000, day(2), 0)) // goods on credit: no cash
        entry(CashKind.ADJUSTMENT, -5_000, 3)

        assertEquals(500_000L, cash.cashInHand(SHOP, day(1)))
        assertEquals(
            CashDay(day(2), cashIn = 150_000, cashOut = 120_000, sale = 120_000, cashInHand = 530_000),
            cash.observeDay(SHOP, day(2)).first(),
        )
        assertEquals(
            CashDay(day(3), cashIn = 0, cashOut = 5_000, sale = 0, cashInHand = 525_000),
            cash.observeDay(SHOP, day(3)).first(),
        )
        assertEquals(CashDay(day(4), 0, 0, 0, 525_000), cash.observeDay(SHOP, day(4)).first())
    }

    @Test
    fun sqlMatchesDomainRulesOnGeneratedData() = runTest {
        val rnd = Random(42)
        val customer = parties.addParty(SHOP, Party("", PartyType.CUSTOMER, "ক", openingDate = day(1)))
        val supplier = parties.addParty(SHOP, Party("", PartyType.SUPPLIER, "খ", openingDate = day(1)))
        repeat(120) {
            val date = rnd.nextInt(1, 29)
            when (rnd.nextInt(3)) {
                0 -> {
                    val kind = CashKind.entries.random(rnd)
                    val amount = rnd.nextLong(1, 1_000_000).let {
                        if (kind == CashKind.ADJUSTMENT &&
                            rnd.nextBoolean()
                        ) {
                            -it
                        } else {
                            it
                        }
                    }
                    val id = entry(kind, amount, date)
                    if (rnd.nextInt(8) == 0) cash.deleteEntry(id)
                }

                else -> {
                    val gave = if (rnd.nextBoolean()) rnd.nextLong(1, 500_000) else 0
                    val got = if (gave == 0L) rnd.nextLong(1, 500_000) else 0
                    val id = parties.addTxn(
                        SHOP,
                        PartyTxn("", if (rnd.nextBoolean()) customer else supplier, gave, got, day(date), 0),
                    )
                    if (rnd.nextInt(8) == 0) parties.deleteTxn(id)
                }
            }
        }

        val entries = (1..28).flatMap { cash.observeEntries(SHOP, day(it)).first() }
        val txns = listOf(PartyType.CUSTOMER to customer, PartyType.SUPPLIER to supplier).flatMap { (type, id) ->
            parties.observeLedger(id).first()!!.rows.map { type to it.txn }
        }
        val moves = cashMoves(entries, txns)

        for (d in 1..28) {
            assertEquals("cash in hand on $d", cashInHand(moves, day(d)), cash.cashInHand(SHOP, day(d)))
            assertEquals("day $d", cashDay(entries, moves, day(d)), cash.observeDay(SHOP, day(d)).first())
            // S10 rows add up to the SQL in and out.
            val b = cash.observeBreakdown(SHOP, day(d)).first()
            assertEquals("in on $d", b.day.cashIn, b.rows.filterKeys { it.cashIn }.values.sum())
            assertEquals("out on $d", b.day.cashOut, b.rows.filterKeys { !it.cashIn }.values.sum())
        }
    }

    @Test
    fun cashInHandCanLeaveOutTheEntryBeingEdited() = runTest {
        entry(CashKind.OPENING_CASH, 10_000, 1)
        val expense = entry(CashKind.EXPENSE, 4_000, 2)
        val customer = parties.addParty(SHOP, Party("", PartyType.CUSTOMER, "রহিম", openingDate = day(1)))
        val got = parties.addTxn(SHOP, PartyTxn("", customer, 0, 1_000, day(2), 0))

        assertEquals(7_000L, cash.cashInHand(SHOP, day(2)))
        assertEquals(11_000L, cash.cashInHand(SHOP, day(2), excludingCashEntryId = expense))
        assertEquals(6_000L, cash.cashInHand(SHOP, day(2), excludingPartyTxnId = got))
    }

    @Test
    fun openingCashAndLinkedOwnerIn() = runTest {
        assertFalse(cash.hasOpeningCash(SHOP))
        entry(CashKind.OPENING_CASH, 1_000, 1)
        assertTrue(cash.hasOpeningCash(SHOP))

        val purchase = entry(CashKind.CASH_PURCHASE, 5_000, 2)
        val ownerIn = cash.addEntry(SHOP, CashEntry("", CashKind.OWNER_IN, 4_000, day(2), 0, linkedEntryId = purchase))
        assertEquals(ownerIn, cash.linkedOwnerIn(purchase)?.id)
    }

    @Test
    fun breakdownByRowWithPartyNames() = runTest {
        val sadiq = parties.addParty(SHOP, Party("", PartyType.CUSTOMER, "সাদিক", openingDate = day(1)))
        val karim = parties.addParty(SHOP, Party("", PartyType.CUSTOMER, "করিম", openingDate = day(1)))
        val pran = parties.addParty(SHOP, Party("", PartyType.SUPPLIER, "প্রাণ", openingDate = day(1)))
        entry(CashKind.OWNER_IN, 100_000, 2)
        entry(CashKind.CASH_SALE, 80_000, 2)
        parties.addTxn(SHOP, PartyTxn("", pran, gave = 100_000, got = 120_000, day(2), 0))
        parties.addTxn(SHOP, PartyTxn("", karim, gave = 0, got = 5_000, day(2), 0))
        parties.addTxn(SHOP, PartyTxn("", sadiq, gave = 0, got = 2_000, day(2), 0))
        parties.addTxn(SHOP, PartyTxn("", karim, gave = 0, got = 1_000, day(2), 0))
        parties.addTxn(SHOP, PartyTxn("", sadiq, gave = 0, got = 9_000, day(3), 0)) // another day

        val b = cash.observeBreakdown(SHOP, day(2)).first()

        assertEquals(CashDay(day(2), cashIn = 188_000, cashOut = 100_000, sale = 80_000, cashInHand = 88_000), b.day)
        assertEquals(100_000L, b.amount(CashRow.OWNER_IN))
        assertEquals(80_000L, b.amount(CashRow.CASH_SALE))
        assertEquals(8_000L, b.amount(CashRow.DUE_COLLECTED))
        assertEquals(100_000L, b.amount(CashRow.SUPPLIER_PAYMENT))
        assertEquals(0L, b.amount(CashRow.EXPENSE))
        assertEquals(listOf("করিম", "সাদিক"), b.partyNames[CashRow.DUE_COLLECTED])
        assertEquals(listOf("প্রাণ"), b.partyNames[CashRow.SUPPLIER_PAYMENT])
    }

    @Test
    fun openingCashIsSavedOnce() = runTest {
        assertTrue(cash.setOpeningCash(SHOP, 0, day(5)))
        assertTrue(cash.hasOpeningCash(SHOP))
        assertFalse(cash.setOpeningCash(SHOP, 50_000, day(6)))
        assertEquals(0L, cash.cashInHand(SHOP, day(6)))
        assertEquals(CashKind.OPENING_CASH, cash.observeEntries(SHOP, day(5)).first().single().kind)
    }

    @Test
    fun coverShortfallAddsOneLinkedOwnerInAndGrowsIt() = runTest {
        val pran = parties.addParty(SHOP, Party("", PartyType.SUPPLIER, "প্রাণ", openingDate = day(1)))
        val payment = parties.addTxn(SHOP, PartyTxn("", pran, gave = 100_000, got = 0, day(2), 0))
        val first = cash.coverShortfall(SHOP, payment, 100_000, day(2))
        assertEquals(0L, cash.cashInHand(SHOP, day(2)))
        assertEquals(
            CashEntry(first, CashKind.OWNER_IN, 100_000, day(2), 0, linkedEntryId = payment),
            cash.linkedOwnerIn(payment)?.copy(createdAt = 0),
        )

        // The payment is edited up to ৳1,500 and comes up ৳500 short: the same মালিক দিল grows.
        val again = cash.coverShortfall(SHOP, payment, 50_000, day(2))
        assertEquals(first, again)
        assertEquals(150_000L, cash.linkedOwnerIn(payment)?.amount)
        assertEquals(1, cash.observeEntries(SHOP, day(2)).first().size)
    }

    @Test
    fun transactionRunnerRollsBackBothRepositories() = runTest {
        val runner = com.dokandar.core.data.repository.RoomTransactionRunner(db)
        val pran = parties.addParty(SHOP, Party("", PartyType.SUPPLIER, "প্রাণ", openingDate = day(1)))
        val failed = runCatching {
            runner.run {
                val id = parties.addTxn(SHOP, PartyTxn("", pran, gave = 100_000, got = 0, day(2), 0))
                cash.coverShortfall(SHOP, id, 100_000, day(2))
                error("crash before the end")
            }
        }
        assertTrue(failed.isFailure)
        assertEquals(0L, cash.cashInHand(SHOP, day(2)))
        assertEquals(0, cash.observeEntries(SHOP, day(2)).first().size)
        assertEquals(0, parties.observeLedger(pran).first()?.rows?.size ?: 0)
    }
}
