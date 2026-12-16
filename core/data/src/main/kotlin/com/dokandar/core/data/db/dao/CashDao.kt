package com.dokandar.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.dokandar.core.data.db.entity.CashDayRow
import com.dokandar.core.data.db.entity.CashEntryEntity
import com.dokandar.core.data.db.entity.PartyTxnWithParty
import kotlinx.coroutines.flow.Flow

/*
 * R-C2 in SQL. These must match cashEffect() in :core:domain; CashDaoTest checks them against it.
 * A party's entries are soft-deleted with the party, so the party table needs no deletedAt check here.
 */
private const val CASH_EFFECT =
    "CASE WHEN kind IN ('CASH_SALE', 'OWNER_IN', 'OPENING_CASH', 'ADJUSTMENT') THEN amount ELSE -amount END"
private const val PARTY_EFFECT = "CASE WHEN p.type = 'CUSTOMER' THEN t.gotAmount ELSE -t.gaveAmount END"

@Dao
interface CashDao {
    /** R-C1: cash in hand at the end of [date], optionally leaving out an entry being edited. */
    @Query(
        """
SELECT
  COALESCE((SELECT SUM($CASH_EFFECT) FROM cash_entries
            WHERE businessId = :businessId AND deletedAt IS NULL AND entryDate <= :date
              AND (:excludeCashId IS NULL OR id != :excludeCashId)), 0)
+ COALESCE((SELECT SUM($PARTY_EFFECT) FROM party_txns t JOIN parties p ON p.id = t.partyId
            WHERE t.businessId = :businessId AND t.deletedAt IS NULL AND t.entryDate <= :date
              AND (:excludeTxnId IS NULL OR t.id != :excludeTxnId)), 0)""",
    )
    suspend fun cashInHand(
        businessId: String,
        date: String,
        excludeTxnId: String? = null,
        excludeCashId: String? = null,
    ): Long

    /** S10: the day's cash in and out (from both tables), ক্যাশ বেচা, and cash in hand at the end of it. */
    @Query(
        """
WITH moves(d, s) AS (
  SELECT entryDate, $CASH_EFFECT FROM cash_entries
  WHERE businessId = :businessId AND deletedAt IS NULL AND entryDate <= :date
  UNION ALL
  SELECT t.entryDate, $PARTY_EFFECT FROM party_txns t JOIN parties p ON p.id = t.partyId
  WHERE t.businessId = :businessId AND t.deletedAt IS NULL AND t.entryDate <= :date
)
SELECT
  COALESCE(SUM(CASE WHEN d = :date AND s > 0 THEN s ELSE 0 END), 0) AS cashIn,
  COALESCE(SUM(CASE WHEN d = :date AND s < 0 THEN -s ELSE 0 END), 0) AS cashOut,
  COALESCE(SUM(s), 0) AS cashInHand,
  (SELECT COALESCE(SUM(amount), 0) FROM cash_entries
   WHERE businessId = :businessId AND deletedAt IS NULL AND kind = 'CASH_SALE' AND entryDate = :date) AS sale
FROM moves""",
    )
    fun observeDay(businessId: String, date: String): Flow<CashDayRow>

    @Query(
        "SELECT * FROM cash_entries WHERE businessId = :businessId AND entryDate = :date AND deletedAt IS NULL " +
            "ORDER BY createdAt",
    )
    fun observeEntries(businessId: String, date: String): Flow<List<CashEntryEntity>>

    /** S10 rows: the day's live party entries with their party's type and name, in entry order. */
    @Query(
        """
SELECT t.*, p.type AS partyType, p.name AS partyName FROM party_txns t JOIN parties p ON p.id = t.partyId
WHERE t.businessId = :businessId AND t.entryDate = :date AND t.deletedAt IS NULL
ORDER BY t.createdAt""",
    )
    fun observeDayPartyTxns(businessId: String, date: String): Flow<List<PartyTxnWithParty>>

    @Query(
        "SELECT EXISTS(SELECT 1 FROM cash_entries WHERE businessId = :businessId AND kind = 'OPENING_CASH' AND deletedAt IS NULL)",
    )
    suspend fun hasOpeningCash(businessId: String): Boolean

    @Query("SELECT * FROM cash_entries WHERE id = :id")
    suspend fun get(id: String): CashEntryEntity?

    @Query("SELECT * FROM cash_entries WHERE linkedEntryId = :entryId AND deletedAt IS NULL LIMIT 1")
    suspend fun linkedTo(entryId: String): CashEntryEntity?

    @Insert
    suspend fun insert(entry: CashEntryEntity)

    /** Seed data only. */
    @Insert
    suspend fun insertAll(entries: List<CashEntryEntity>)

    @Update
    suspend fun update(entry: CashEntryEntity)
}
