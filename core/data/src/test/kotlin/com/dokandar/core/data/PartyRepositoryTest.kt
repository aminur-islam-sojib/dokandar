package com.dokandar.core.data

import com.dokandar.core.data.db.entity.EditAction
import com.dokandar.core.domain.model.HomeTotals
import com.dokandar.core.domain.model.Party
import com.dokandar.core.domain.model.PartyTxn
import com.dokandar.core.domain.model.PartyType
import com.dokandar.core.domain.rules.homeTotals
import com.dokandar.core.domain.rules.partyBalance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PartyRepositoryTest : DbTest() {
    private suspend fun party(
        name: String,
        type: PartyType = PartyType.CUSTOMER,
        opening: Long = 0,
        archived: Boolean = false,
    ) = parties.addParty(
        SHOP,
        Party("", type, name, openingAmount = opening, openingDate = day(1), archived = archived),
    )

    private suspend fun txn(partyId: String, gave: Long = 0, got: Long = 0, date: Int = 2) =
        parties.addTxn(SHOP, PartyTxn("", partyId, gave, got, day(date), createdAt = 0))

    @Test
    fun balanceListMatchesDomainRule() = runTest {
        val rahim = party("রহিম", opening = -50_000)
        txn(rahim, gave = 120_000)
        txn(rahim, got = 30_000)
        val deleted = txn(rahim, got = 999_999)
        parties.deleteTxn(deleted)
        val karim = party("করিম")
        txn(karim, gave = 10_000)
        txn(karim, got = 10_000)
        val supplier = party("আলম ট্রেডার্স", PartyType.SUPPLIER, opening = 200_000)
        txn(supplier, gave = 50_000)
        party("পুরনো", opening = -1_000, archived = true)
        val gone = party("মুছে ফেলা", opening = -7_000)
        parties.deleteParty(gone)

        val rows = parties.observeBalances(SHOP).first()

        assertEquals(listOf(supplier, karim, rahim), rows.map { it.id }) // latest activity first
        rows.forEach { row ->
            val ledger = parties.observeLedger(row.id).first()!!
            assertEquals(partyBalance(ledger.party.openingAmount, ledger.rows.map { it.txn }), row.balance)
            assertEquals(ledger.balance, row.balance)
        }
        assertEquals(listOf(150_000L, 0L, -140_000L), rows.map { it.balance })
        assertEquals(homeTotals(rows.map { it.balance }), parties.observeHomeTotals(SHOP).first())
        assertEquals(HomeTotals(totalPabo = 140_000, totalDebo = 150_000), parties.observeHomeTotals(SHOP).first())
    }

    @Test
    fun emptyShopHasZeroTotals() = runTest {
        assertEquals(HomeTotals(0, 0), parties.observeHomeTotals(SHOP).first())
        assertTrue(parties.observeBalances(SHOP).first().isEmpty())
    }

    @Test
    fun ledgerRunsInDateThenCreationOrder() = runTest {
        val p = party("রহিম")
        val late = txn(p, gave = 1_000, date = 5)
        val backdated = txn(p, got = 400, date = 3)
        val sameDay = txn(p, gave = 100, date = 5)

        val ledger = parties.observeLedger(p).first()!!

        assertEquals(listOf(backdated, late, sameDay), ledger.rows.map { it.txn.id })
        assertEquals(listOf(400L, -600L, -700L), ledger.rows.map { it.balanceAfter })
    }

    @Test
    fun editKeepsOldRowInEditLog() = runTest {
        val p = party("রহিম")
        val t = txn(p, gave = 1_000)
        val before = parties.getTxn(t)!!

        parties.updateTxn(before.copy(gave = 2_500, note = "ভুল ঠিক করা"))

        val after = parties.getTxn(t)!!
        assertEquals(2_500L, after.gave)
        assertEquals(before.createdAt, after.createdAt)
        val log = db.editLogDao().history("party_txns", t)
        assertEquals(listOf(EditAction.EDIT), log.map { it.action })
        assertTrue(log.single().oldValuesJson.contains("\"gaveAmount\":1000"))
    }

    @Test
    fun deletingPartyHidesItsEntriesAndRestoreBringsThemBack() = runTest {
        val p = party("রহিম", opening = -500)
        txn(p, gave = 1_000)
        val earlierDeleted = txn(p, gave = 9_000)
        parties.deleteTxn(earlierDeleted)

        parties.deleteParty(p)
        assertNull(parties.observeLedger(p).first())
        assertEquals(0L, cash.cashInHand(SHOP, day(28)))

        parties.restoreParty(p)
        val ledger = parties.observeLedger(p).first()!!
        assertEquals(1, ledger.rows.size) // the entry deleted on its own stays deleted
        assertEquals(-1_500L, ledger.balance)
        assertEquals(
            listOf(EditAction.DELETE, EditAction.RESTORE),
            db.editLogDao().history("parties", p).map { it.action },
        )
    }

    @Test
    fun duplicatePhoneLookupIgnoresDeletedParties() = runTest {
        parties.addParty(SHOP, Party("", PartyType.CUSTOMER, "রহিম", phone = "01700000000", openingDate = day(1)))
        val old = parties.addParty(
            SHOP,
            Party("", PartyType.CUSTOMER, "রহিম ২", phone = "01700000000", openingDate = day(1)),
        )
        parties.deleteParty(old)

        assertEquals(listOf("রহিম"), parties.partiesWithPhone(SHOP, "01700000000").map { it.name })
    }
}
