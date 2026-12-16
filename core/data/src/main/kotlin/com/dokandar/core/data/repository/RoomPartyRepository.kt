package com.dokandar.core.data.repository

import androidx.room.withTransaction
import com.dokandar.core.data.db.DokandarDatabase
import com.dokandar.core.data.db.entity.EditAction
import com.dokandar.core.data.db.entity.EditLogEntity
import com.dokandar.core.data.db.entity.PartyEntity
import com.dokandar.core.data.db.entity.PartyTxnEntity
import com.dokandar.core.data.db.logChange
import com.dokandar.core.data.db.toDb
import com.dokandar.core.data.db.toDomain
import com.dokandar.core.data.util.NewId
import com.dokandar.core.domain.model.HomeTotals
import com.dokandar.core.domain.model.Party
import com.dokandar.core.domain.model.PartyBalance
import com.dokandar.core.domain.model.PartyLedger
import com.dokandar.core.domain.model.PartyTxn
import com.dokandar.core.domain.model.TxnVersion
import com.dokandar.core.domain.repository.PartyRepository
import com.dokandar.core.domain.rules.runningBalances
import com.dokandar.core.domain.util.NowMillis
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

private const val PARTIES = "parties"
private const val TXNS = "party_txns"

internal class RoomPartyRepository @Inject constructor(
    private val db: DokandarDatabase,
    private val now: NowMillis,
    private val newId: NewId,
) : PartyRepository {
    private val dao = db.partyDao()

    override fun observeBalances(businessId: String): Flow<List<PartyBalance>> =
        dao.observeBalances(businessId).map { rows -> rows.map { it.toDomain() } }

    override fun observeHomeTotals(businessId: String): Flow<HomeTotals> =
        dao.observeHomeTotals(businessId).map { HomeTotals(it.totalPabo, it.totalDebo) }

    override fun observeLedger(partyId: String): Flow<PartyLedger?> =
        combine(dao.observeParty(partyId), dao.observeTxns(partyId)) { party, txns ->
            party?.let { p -> PartyLedger(p.toDomain(), runningBalances(p.openingAmount, txns.map { it.toDomain() })) }
        }

    override suspend fun getParty(partyId: String): Party? = dao.getParty(partyId)?.takeIf {
        it.deletedAt == null
    }?.toDomain()

    override suspend fun partiesWithPhone(businessId: String, phone: String): List<Party> =
        dao.partiesWithPhone(businessId, phone).map { it.toDomain() }

    override suspend fun addParty(businessId: String, party: Party): String {
        val id = party.id.ifBlank { newId() }
        val at = now()
        dao.insertParty(
            PartyEntity(
                id = id,
                businessId = businessId,
                type = party.type,
                name = party.name.trim(),
                phone = party.phone,
                photoPath = party.photoPath,
                openingAmount = party.openingAmount,
                openingDate = party.openingDate.toDb(),
                archived = party.archived,
                createdAt = at,
                updatedAt = at,
                deletedAt = null,
            ),
        )
        return id
    }

    override suspend fun updateParty(party: Party) = db.withTransaction {
        val old = dao.getParty(party.id) ?: error("No party ${party.id}")
        val at = now()
        dao.updateParty(
            old.copy(
                type = party.type,
                name = party.name.trim(),
                phone = party.phone,
                photoPath = party.photoPath,
                openingAmount = party.openingAmount,
                openingDate = party.openingDate.toDb(),
                archived = party.archived,
                updatedAt = at,
            ),
        )
        db.logChange(PARTIES, old.id, EditAction.EDIT, PartyEntity.serializer(), old, at)
    }

    /** R-D2: the party's live entries are deleted with it (same timestamp), so balances and cash stay consistent. */
    override suspend fun deleteParty(partyId: String) = db.withTransaction {
        val old = dao.getParty(partyId) ?: return@withTransaction
        if (old.deletedAt != null) return@withTransaction
        val at = now()
        dao.updateTxns(dao.liveTxns(partyId).map { it.copy(deletedAt = at) })
        dao.updateParty(old.copy(deletedAt = at))
        db.logChange(PARTIES, partyId, EditAction.DELETE, PartyEntity.serializer(), old, at)
    }

    override suspend fun restoreParty(partyId: String) = db.withTransaction {
        val old = dao.getParty(partyId) ?: return@withTransaction
        val deletedAt = old.deletedAt ?: return@withTransaction
        val at = now()
        dao.updateTxns(dao.txnsDeletedAt(partyId, deletedAt).map { it.copy(deletedAt = null) })
        dao.updateParty(old.copy(deletedAt = null, updatedAt = at))
        db.logChange(PARTIES, partyId, EditAction.RESTORE, PartyEntity.serializer(), old, at)
    }

    override suspend fun getTxn(txnId: String): PartyTxn? = dao.getTxn(txnId)?.takeIf {
        it.deletedAt == null
    }?.toDomain()

    override suspend fun addTxn(businessId: String, txn: PartyTxn): String {
        val id = txn.id.ifBlank { newId() }
        val at = now()
        dao.insertTxn(
            PartyTxnEntity(
                id = id,
                businessId = businessId,
                partyId = txn.partyId,
                gaveAmount = txn.gave,
                gotAmount = txn.got,
                note = txn.note,
                photoPath = txn.photoPath,
                entryDate = txn.entryDate.toDb(),
                createdAt = at,
                updatedAt = at,
                deletedAt = null,
            ),
        )
        return id
    }

    /** Keeps createdAt, so an edited entry keeps its place among same-day entries (R-P4). */
    override suspend fun updateTxn(txn: PartyTxn) = db.withTransaction {
        val old = dao.getTxn(txn.id) ?: error("No entry ${txn.id}")
        val at = now()
        dao.updateTxn(
            old.copy(
                gaveAmount = txn.gave,
                gotAmount = txn.got,
                entryDate = txn.entryDate.toDb(),
                note = txn.note,
                photoPath = txn.photoPath,
                updatedAt = at,
            ),
        )
        db.logChange(TXNS, old.id, EditAction.EDIT, PartyTxnEntity.serializer(), old, at)
    }

    override suspend fun deleteTxn(txnId: String) = db.withTransaction {
        val old = dao.getTxn(txnId)?.takeIf { it.deletedAt == null } ?: return@withTransaction
        val at = now()
        dao.updateTxn(old.copy(deletedAt = at))
        db.logChange(TXNS, txnId, EditAction.DELETE, PartyTxnEntity.serializer(), old, at)
    }

    override suspend fun restoreTxn(txnId: String) = db.withTransaction {
        val old = dao.getTxn(txnId)?.takeIf { it.deletedAt != null } ?: return@withTransaction
        val at = now()
        // updatedAt stays: it marks an edit ("এডিট করা"), and a restore is not one.
        dao.updateTxn(old.copy(deletedAt = null))
        db.logChange(TXNS, txnId, EditAction.RESTORE, PartyTxnEntity.serializer(), old, at)
    }

    override suspend fun txnHistory(txnId: String): List<TxnVersion> =
        db.editLogDao().history(TXNS, txnId).filter { it.action == EditAction.EDIT }.map { it.toVersion() }.reversed()

    private fun EditLogEntity.toVersion(): TxnVersion {
        val old = Json.decodeFromString(PartyTxnEntity.serializer(), oldValuesJson).toDomain()
        return TxnVersion(old.gave, old.got, old.entryDate, old.note, old.photoPath != null, changedAt)
    }
}
