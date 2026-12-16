package com.dokandar.core.data.repository

import androidx.room.withTransaction
import com.dokandar.core.data.db.DokandarDatabase
import com.dokandar.core.domain.model.DeletedItem
import com.dokandar.core.domain.model.RestoreResult
import com.dokandar.core.domain.model.StockResult
import com.dokandar.core.domain.repository.CashRepository
import com.dokandar.core.domain.repository.PartyRepository
import com.dokandar.core.domain.repository.RecycleBinRepository
import com.dokandar.core.domain.repository.StockRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** Restores go through the owning repositories, so each one writes its edit_log row (R-D3). */
internal class RoomRecycleBinRepository @Inject constructor(
    private val db: DokandarDatabase,
    private val parties: PartyRepository,
    private val stock: StockRepository,
    private val cash: CashRepository,
) : RecycleBinRepository {
    private val dao = db.recycleBinDao()

    override fun observe(businessId: String): Flow<List<DeletedItem>> = combine(
        dao.observeParties(businessId),
        dao.observeTxns(businessId),
        dao.observeProducts(businessId),
        dao.observeMoves(businessId),
        dao.observeCash(businessId),
    ) { parties, txns, products, moves, cash ->
        buildList<DeletedItem> {
            parties.mapTo(this) { DeletedItem.PartyItem(it.id, it.deletedAt, it.name, it.type, it.entryCount) }
            txns.mapTo(this) { DeletedItem.EntryItem(it.id, it.deletedAt, it.partyName, it.gaveAmount, it.gotAmount) }
            products.mapTo(this) { DeletedItem.ProductItem(it.id, it.deletedAt, it.name) }
            moves.mapTo(this) {
                DeletedItem.MoveItem(it.id, it.deletedAt, it.productName, it.unitName, it.direction, it.qtyMilli)
            }
            cash.mapTo(this) { DeletedItem.CashItem(it.id, it.deletedAt, it.kind, it.amount) }
        }.sortedWith(compareByDescending<DeletedItem> { it.deletedAt }.thenBy { it.id })
    }

    override suspend fun restore(item: DeletedItem): RestoreResult {
        when (item) {
            is DeletedItem.PartyItem -> parties.restoreParty(item.id)

            is DeletedItem.EntryItem -> parties.restoreTxn(item.id)

            is DeletedItem.ProductItem -> stock.restoreProduct(item.id)

            is DeletedItem.MoveItem -> if (stock.restoreMove(
                    item.id,
                ) !is StockResult.Ok
            ) {
                return RestoreResult.StockShort
            }

            is DeletedItem.CashItem -> cash.restoreEntry(item.id)
        }
        return RestoreResult.Ok
    }

    override suspend fun delete(item: DeletedItem): Boolean {
        when (item) {
            is DeletedItem.PartyItem -> parties.deleteParty(item.id)
            is DeletedItem.EntryItem -> parties.deleteTxn(item.id)
            is DeletedItem.ProductItem -> stock.deleteProduct(item.id)
            is DeletedItem.MoveItem -> return stock.deleteMove(item.id) is StockResult.Ok
            is DeletedItem.CashItem -> cash.deleteEntry(item.id)
        }
        return true
    }

    override suspend fun purge(before: Long, businessId: String?): List<String> = db.withTransaction {
        val photos = dao.purgedPhotos(before, businessId)
        dao.purgeEditLog(before, businessId)
        dao.purgeTxns(before, businessId)
        dao.purgeParties(before, businessId)
        dao.purgeMoves(before, businessId)
        dao.purgeProducts(before, businessId)
        dao.purgeCash(before, businessId)
        if (photos.isEmpty()) photos else photos - dao.photosInUse(photos).toSet()
    }
}
