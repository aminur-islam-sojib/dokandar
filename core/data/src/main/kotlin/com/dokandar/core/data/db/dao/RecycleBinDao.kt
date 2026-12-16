package com.dokandar.core.data.db.dao

import androidx.room.Dao
import androidx.room.Query
import com.dokandar.core.domain.model.CashKind
import com.dokandar.core.domain.model.MoveDirection
import com.dokandar.core.domain.model.PartyType
import kotlinx.coroutines.flow.Flow

data class DeletedPartyRow(
    val id: String,
    val name: String,
    val type: PartyType,
    val deletedAt: Long,
    val entryCount: Int,
)

data class DeletedTxnRow(
    val id: String,
    val partyName: String,
    val gaveAmount: Long,
    val gotAmount: Long,
    val deletedAt: Long,
)

data class DeletedProductRow(val id: String, val name: String, val deletedAt: Long)

data class DeletedMoveRow(
    val id: String,
    val productName: String,
    val unitName: String,
    val direction: MoveDirection,
    val qtyMilli: Long,
    val deletedAt: Long,
)

data class DeletedCashRow(val id: String, val kind: CashKind, val amount: Long, val deletedAt: Long)

/*
 * Which rows a purge removes, given a cutoff :c and an optional shop :b. A deleted party takes all
 * its entries with it (they were deleted with it, or earlier); a deleted product takes all its
 * moves, because deleting a product hides its moves without deleting them.
 */
private const val SHOP = "(:b IS NULL OR businessId = :b)"
private const val GONE_PARTIES = "SELECT id FROM parties WHERE deletedAt < :c AND $SHOP"
private const val GONE_TXNS = "SELECT id FROM party_txns WHERE $SHOP AND (deletedAt < :c OR partyId IN ($GONE_PARTIES))"
private const val GONE_PRODUCTS = "SELECT id FROM products WHERE deletedAt < :c AND $SHOP"
private const val GONE_MOVES =
    "SELECT id FROM stock_moves WHERE $SHOP AND (deletedAt < :c OR productId IN ($GONE_PRODUCTS))"
private const val GONE_CASH = "SELECT id FROM cash_entries WHERE deletedAt < :c AND $SHOP"

/** S20 lists and the R-D2 purge. Restores go through the repositories, so they are logged. */
@Dao
interface RecycleBinDao {
    /** [DeletedPartyRow.entryCount]: the entries deleted at the same moment, which a restore brings back. */
    @Query(
        """
SELECT p.id, p.name, p.type, p.deletedAt,
       (SELECT COUNT(*) FROM party_txns t WHERE t.partyId = p.id AND t.deletedAt = p.deletedAt) AS entryCount
FROM parties p WHERE p.businessId = :businessId AND p.deletedAt IS NOT NULL""",
    )
    fun observeParties(businessId: String): Flow<List<DeletedPartyRow>>

    /** Entries deleted on their own: those of a deleted party come back with the party. */
    @Query(
        """
SELECT t.id, p.name AS partyName, t.gaveAmount, t.gotAmount, t.deletedAt
FROM party_txns t JOIN parties p ON p.id = t.partyId
WHERE t.businessId = :businessId AND t.deletedAt IS NOT NULL AND p.deletedAt IS NULL""",
    )
    fun observeTxns(businessId: String): Flow<List<DeletedTxnRow>>

    @Query("SELECT id, name, deletedAt FROM products WHERE businessId = :businessId AND deletedAt IS NOT NULL")
    fun observeProducts(businessId: String): Flow<List<DeletedProductRow>>

    @Query(
        """
SELECT m.id, p.name AS productName, u.name AS unitName, m.direction, m.qtyMilli, m.deletedAt
FROM stock_moves m JOIN products p ON p.id = m.productId JOIN units u ON u.id = p.unitId
WHERE m.businessId = :businessId AND m.deletedAt IS NOT NULL AND p.deletedAt IS NULL""",
    )
    fun observeMoves(businessId: String): Flow<List<DeletedMoveRow>>

    @Query(
        "SELECT id, kind, amount, deletedAt FROM cash_entries WHERE businessId = :businessId AND deletedAt IS NOT NULL",
    )
    fun observeCash(businessId: String): Flow<List<DeletedCashRow>>

    /** Photos of the parties and entries a purge with the same arguments removes. */
    @Query(
        """
SELECT photoPath FROM parties WHERE photoPath IS NOT NULL AND id IN ($GONE_PARTIES)
UNION SELECT photoPath FROM party_txns WHERE photoPath IS NOT NULL AND id IN ($GONE_TXNS)""",
    )
    suspend fun purgedPhotos(c: Long, b: String?): List<String>

    /** Of [paths], those a party or entry still uses (deleted ones included: they may be restored). */
    @Query(
        """
SELECT photoPath FROM parties WHERE photoPath IN (:paths)
UNION SELECT photoPath FROM party_txns WHERE photoPath IN (:paths)""",
    )
    suspend fun photosInUse(paths: List<String>): List<String>

    @Query(
        """
DELETE FROM edit_log WHERE
   (tableName = 'party_txns' AND rowId IN ($GONE_TXNS))
OR (tableName = 'parties' AND rowId IN ($GONE_PARTIES))
OR (tableName = 'stock_moves' AND rowId IN ($GONE_MOVES))
OR (tableName = 'products' AND rowId IN ($GONE_PRODUCTS))
OR (tableName = 'cash_entries' AND rowId IN ($GONE_CASH))""",
    )
    suspend fun purgeEditLog(c: Long, b: String?)

    // Children before parents, so the foreign keys never point at a removed row.

    @Query("DELETE FROM party_txns WHERE id IN ($GONE_TXNS)")
    suspend fun purgeTxns(c: Long, b: String?)

    @Query("DELETE FROM parties WHERE id IN ($GONE_PARTIES)")
    suspend fun purgeParties(c: Long, b: String?)

    @Query("DELETE FROM stock_moves WHERE id IN ($GONE_MOVES)")
    suspend fun purgeMoves(c: Long, b: String?)

    @Query("DELETE FROM products WHERE id IN ($GONE_PRODUCTS)")
    suspend fun purgeProducts(c: Long, b: String?)

    @Query("DELETE FROM cash_entries WHERE id IN ($GONE_CASH)")
    suspend fun purgeCash(c: Long, b: String?)
}
