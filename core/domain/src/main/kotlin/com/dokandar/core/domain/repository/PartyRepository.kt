package com.dokandar.core.domain.repository

import com.dokandar.core.domain.model.HomeTotals
import com.dokandar.core.domain.model.Party
import com.dokandar.core.domain.model.PartyBalance
import com.dokandar.core.domain.model.PartyLedger
import com.dokandar.core.domain.model.PartyTxn
import com.dokandar.core.domain.model.TxnVersion
import kotlinx.coroutines.flow.Flow

/**
 * Parties and their দিলাম / পেলাম entries. Balances are always computed (R-P1), never stored.
 * Every edit and delete keeps the old row in the edit log in the same transaction (R-D3),
 * and deletes are soft (R-D2).
 */
interface PartyRepository {
    /** Active parties (not deleted or archived) with balances. */
    fun observeBalances(businessId: String): Flow<List<PartyBalance>>

    /** R-P3 totals over active parties. */
    fun observeHomeTotals(businessId: String): Flow<HomeTotals>

    /** Null once the party is deleted. */
    fun observeLedger(partyId: String): Flow<PartyLedger?>

    suspend fun getParty(partyId: String): Party?

    /** Active parties with this normalised phone, for the duplicate warning (S05). */
    suspend fun partiesWithPhone(businessId: String, phone: String): List<Party>

    /** Saves a new party; [Party.id] blank means "make an ID". Returns the ID. */
    suspend fun addParty(businessId: String, party: Party): String

    suspend fun updateParty(party: Party)

    suspend fun deleteParty(partyId: String)

    suspend fun restoreParty(partyId: String)

    suspend fun getTxn(txnId: String): PartyTxn?

    /** Returns the new entry's ID. [PartyTxn.id] and [PartyTxn.createdAt] are filled in. */
    suspend fun addTxn(businessId: String, txn: PartyTxn): String

    suspend fun updateTxn(txn: PartyTxn)

    suspend fun deleteTxn(txnId: String)

    suspend fun restoreTxn(txnId: String)

    /** R-D3: the entry's earlier values, newest change first; empty if it was never edited. */
    suspend fun txnHistory(txnId: String): List<TxnVersion>
}
