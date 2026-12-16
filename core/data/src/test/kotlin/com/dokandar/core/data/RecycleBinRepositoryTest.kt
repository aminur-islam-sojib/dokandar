package com.dokandar.core.data

import com.dokandar.core.data.db.entity.EditAction
import com.dokandar.core.data.repository.RoomRecycleBinRepository
import com.dokandar.core.domain.model.CashEntry
import com.dokandar.core.domain.model.CashKind
import com.dokandar.core.domain.model.DeletedItem
import com.dokandar.core.domain.model.HomeTotals
import com.dokandar.core.domain.model.MoveDirection
import com.dokandar.core.domain.model.Party
import com.dokandar.core.domain.model.PartyTxn
import com.dokandar.core.domain.model.PartyType
import com.dokandar.core.domain.model.RestoreResult
import com.dokandar.core.domain.model.StockMove
import com.dokandar.core.domain.repository.RecycleBinRepository
import com.dokandar.core.domain.rules.DAY_MILLIS
import com.dokandar.core.domain.rules.purgeCutoff
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RecycleBinRepositoryTest : DbTest() {
    private val bin: RecycleBinRepository by lazy { RoomRecycleBinRepository(db, parties, stock, cash) }

    private suspend fun party(name: String, opening: Long = 0, photo: String? = null) = parties.addParty(
        SHOP,
        Party("", PartyType.CUSTOMER, name, openingAmount = opening, openingDate = day(1), photoPath = photo),
    )

    private suspend fun txn(partyId: String, gave: Long = 0, got: Long = 0, photo: String? = null) =
        parties.addTxn(SHOP, PartyTxn("", partyId, gave, got, day(2), createdAt = 0, photoPath = photo))

    private suspend fun totals() = parties.observeHomeTotals(SHOP).first()

    @Test
    fun deleteThenRestoreEntryBringsBalanceBack() = runTest {
        val rahim = party("রহিম")
        txn(rahim, gave = 50_000)
        val wrong = txn(rahim, got = 20_000)
        parties.deleteTxn(wrong)
        assertEquals(HomeTotals(50_000, 0), totals())

        val item = bin.observe(SHOP).first().single() as DeletedItem.EntryItem
        assertEquals(wrong, item.id)
        assertEquals("রহিম", item.partyName)
        assertEquals(20_000L, item.got)

        assertEquals(RestoreResult.Ok, bin.restore(item))
        assertEquals(HomeTotals(30_000, 0), totals())
        assertTrue(bin.observe(SHOP).first().isEmpty())
        // S20's আনডু puts it back in the bin; a second restore works the same.
        assertTrue(bin.delete(item))
        assertEquals(HomeTotals(50_000, 0), totals())
        bin.restore(bin.observe(SHOP).first().single())
        // A restore is not an edit: the entry must not get the "এডিট করা" tag.
        assertFalse(parties.getTxn(wrong)!!.edited)
    }

    @Test
    fun restoringPartyRestoresItsEntriesAndTotals() = runTest {
        val karim = party("করিম", opening = -10_000)
        txn(karim, gave = 40_000)
        val earlier = txn(karim, got = 5_000)
        parties.deleteTxn(earlier) // deleted on its own, before the party
        txn(karim, got = 15_000)
        val before = totals()
        parties.deleteParty(karim)
        assertEquals(HomeTotals(0, 0), totals())

        val items = bin.observe(SHOP).first()
        // The entry deleted with the party is part of its row; the one deleted earlier is hidden
        // until the party is back, because it cannot be restored without it.
        val row = items.single() as DeletedItem.PartyItem
        assertEquals(2, row.entryCount)

        bin.restore(row)
        assertEquals(before, totals())
        assertEquals(HomeTotals(35_000, 0), totals())
        // The entry deleted on its own stays in the bin.
        assertEquals(earlier, (bin.observe(SHOP).first().single() as DeletedItem.EntryItem).id)
    }

    @Test
    fun listIsNewestDeletedFirstAndCoversStockAndCash() = runTest {
        stock.ensureBuiltInUnits(SHOP)
        val kg = stock.observeUnits(SHOP).first().first { it.name == "কেজি" }
        val rice = stock.addProduct(SHOP, "চাল", kg.id)
        val oil = stock.addProduct(SHOP, "তেল", kg.id)
        stock.addMove(SHOP, StockMove("", oil, MoveDirection.IN, 5_000, 50_000, day(2), 0))
        val moveId = db.stockDao().liveMoves(oil).single().id
        val sale = cash.addEntry(SHOP, CashEntry("", CashKind.CASH_SALE, 7_000, day(2), 0))
        val p = party("জামাল")

        stock.deleteProduct(rice)
        stock.deleteMove(moveId)
        cash.deleteEntry(sale)
        parties.deleteParty(p)

        val items = bin.observe(SHOP).first()
        val kinds = listOf(
            DeletedItem.PartyItem::class,
            DeletedItem.CashItem::class,
            DeletedItem.MoveItem::class,
            DeletedItem.ProductItem::class,
        )
        assertEquals(kinds, items.map { it::class })
        val move = items[2] as DeletedItem.MoveItem
        assertEquals("তেল", move.productName)
        assertEquals("কেজি", move.unitName)
        assertEquals(5_000L, move.qtyMilli)

        items.forEach { assertEquals(RestoreResult.Ok, bin.restore(it)) }
        assertTrue(bin.observe(SHOP).first().isEmpty())
        assertEquals(2, stock.observeProducts(SHOP).first().size)
        assertNotNull(cash.getEntry(sale))
    }

    @Test
    fun restoringASaleThatWouldGoNegativeIsRefused() = runTest {
        stock.ensureBuiltInUnits(SHOP)
        val kg = stock.observeUnits(SHOP).first().first { it.name == "কেজি" }
        val rice = stock.addProduct(SHOP, "চাল", kg.id)
        stock.addMove(SHOP, StockMove("", rice, MoveDirection.IN, 10_000, 100_000, day(2), 0))
        stock.addMove(SHOP, StockMove("", rice, MoveDirection.OUT, 6_000, null, day(3), 0))
        val firstSale = db.stockDao().liveMoves(rice).first { it.direction == MoveDirection.OUT }.id
        stock.deleteMove(firstSale)
        stock.addMove(SHOP, StockMove("", rice, MoveDirection.OUT, 8_000, null, day(4), 0))

        val item = bin.observe(SHOP).first().single()
        assertEquals(RestoreResult.StockShort, bin.restore(item))
        assertEquals(1, bin.observe(SHOP).first().size)
    }

    @Test
    fun purgeRemovesOnlyItemsOlderThanThirtyDaysWithTheirHistoryAndPhotos() = runTest {
        val old = party("পুরনো", opening = -1_000, photo = "photos/old-party.jpg")
        val oldEntry = txn(old, gave = 2_000, photo = "photos/old-entry.jpg")
        val keep = party("রাখুন")
        val oldSingle = txn(keep, gave = 3_000, photo = "photos/shared.jpg")
        txn(keep, gave = 4_000, photo = "photos/shared.jpg") // same file still used by a live entry
        val recent = txn(keep, got = 500)
        val oldCash = cash.addEntry(SHOP, CashEntry("", CashKind.EXPENSE, 900, day(2), 0))

        clock = 10 * DAY_MILLIS
        parties.deleteParty(old)
        parties.deleteTxn(oldSingle)
        cash.deleteEntry(oldCash)
        clock = 25 * DAY_MILLIS
        parties.deleteTxn(recent)

        // 41 days in: the first deletes are 31 days old, the last one 16.
        val photos = bin.purge(purgeCutoff(41 * DAY_MILLIS))

        assertEquals(listOf("photos/old-entry.jpg", "photos/old-party.jpg"), photos.sorted())
        assertNull(db.partyDao().getParty(old))
        assertNull(db.partyDao().getTxn(oldEntry))
        assertNull(db.partyDao().getTxn(oldSingle))
        assertNull(db.cashDao().get(oldCash))
        assertTrue(db.editLogDao().history("parties", old).isEmpty())
        assertTrue(db.editLogDao().history("party_txns", oldSingle).isEmpty())
        // The recent delete stays, with its edit_log row.
        assertEquals(recent, (bin.observe(SHOP).first().single() as DeletedItem.EntryItem).id)
        assertEquals(EditAction.DELETE, db.editLogDao().history("party_txns", recent).single().action)
        assertEquals(HomeTotals(4_000, 0), totals())
    }

    @Test
    fun purgeOfOneShopLeavesOthers() = runTest {
        val p = party("এক")
        parties.deleteParty(p)
        assertEquals(emptyList<String>(), bin.purge(before = Long.MAX_VALUE, businessId = "other-shop"))
        assertEquals(1, bin.observe(SHOP).first().size)
        bin.purge(before = Long.MAX_VALUE, businessId = SHOP)
        assertTrue(bin.observe(SHOP).first().isEmpty())
    }

    @Test
    fun historyListsEarlierValuesNewestFirst() = runTest {
        val p = party("রহিম")
        val id = txn(p, gave = 10_000)
        val first = parties.getTxn(id)!!
        parties.updateTxn(first.copy(gave = 12_000, note = "ভুল ঠিক"))
        parties.updateTxn(parties.getTxn(id)!!.copy(gave = 15_000))
        parties.deleteTxn(id)
        parties.restoreTxn(id)

        val history = parties.txnHistory(id)
        assertEquals(listOf(12_000L, 10_000L), history.map { it.gave })
        assertEquals(listOf("ভুল ঠিক", null), history.map { it.note })
        assertTrue(history[0].changedAt > history[1].changedAt)
        assertTrue(parties.getTxn(id)!!.edited)
    }
}
