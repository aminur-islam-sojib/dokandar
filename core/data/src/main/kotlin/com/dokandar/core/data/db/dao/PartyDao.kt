package com.dokandar.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.dokandar.core.data.db.entity.HomeTotalsRow
import com.dokandar.core.data.db.entity.PartyBalanceView
import com.dokandar.core.data.db.entity.PartyEntity
import com.dokandar.core.data.db.entity.PartyTxnEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PartyDao {
    @Query("SELECT * FROM party_balances WHERE businessId = :businessId ORDER BY lastActivity DESC")
    fun observeBalances(businessId: String): Flow<List<PartyBalanceView>>

    /** R-P3: মোট পাবো = Σ negative balances shown positive; মোট দেবো = Σ positive balances. */
    @Query(
        """
SELECT COALESCE(SUM(CASE WHEN balance < 0 THEN -balance ELSE 0 END), 0) AS totalPabo,
       COALESCE(SUM(CASE WHEN balance > 0 THEN balance ELSE 0 END), 0) AS totalDebo
FROM party_balances WHERE businessId = :businessId""",
    )
    fun observeHomeTotals(businessId: String): Flow<HomeTotalsRow>

    @Query("SELECT * FROM parties WHERE id = :id AND deletedAt IS NULL")
    fun observeParty(id: String): Flow<PartyEntity?>

    /** Including deleted rows, for restore and the edit log. */
    @Query("SELECT * FROM parties WHERE id = :id")
    suspend fun getParty(id: String): PartyEntity?

    @Query("SELECT * FROM parties WHERE businessId = :businessId AND phone = :phone AND deletedAt IS NULL")
    suspend fun partiesWithPhone(businessId: String, phone: String): List<PartyEntity>

    @Insert
    suspend fun insertParty(party: PartyEntity)

    /** Seed data only. */
    @Insert
    suspend fun insertParties(parties: List<PartyEntity>)

    @Update
    suspend fun updateParty(party: PartyEntity)

    /** Live entries in ledger order (R-P4). */
    @Query("SELECT * FROM party_txns WHERE partyId = :partyId AND deletedAt IS NULL ORDER BY entryDate, createdAt")
    fun observeTxns(partyId: String): Flow<List<PartyTxnEntity>>

    @Query("SELECT * FROM party_txns WHERE id = :id")
    suspend fun getTxn(id: String): PartyTxnEntity?

    @Query("SELECT * FROM party_txns WHERE partyId = :partyId AND deletedAt IS NULL")
    suspend fun liveTxns(partyId: String): List<PartyTxnEntity>

    /** The entries deleted together with their party, so restoring the party brings back exactly those. */
    @Query("SELECT * FROM party_txns WHERE partyId = :partyId AND deletedAt = :deletedAt")
    suspend fun txnsDeletedAt(partyId: String, deletedAt: Long): List<PartyTxnEntity>

    @Insert
    suspend fun insertTxn(txn: PartyTxnEntity)

    @Insert
    suspend fun insertTxns(txns: List<PartyTxnEntity>)

    @Update
    suspend fun updateTxn(txn: PartyTxnEntity)

    @Update
    suspend fun updateTxns(txns: List<PartyTxnEntity>)
}
