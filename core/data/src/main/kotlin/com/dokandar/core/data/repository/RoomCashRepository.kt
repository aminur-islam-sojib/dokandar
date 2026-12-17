package com.dokandar.core.data.repository

import androidx.room.withTransaction
import com.dokandar.core.data.db.DokandarDatabase
import com.dokandar.core.data.db.entity.CashEntryEntity
import com.dokandar.core.data.db.entity.EditAction
import com.dokandar.core.data.db.logChange
import com.dokandar.core.data.db.toDb
import com.dokandar.core.data.db.toDomain
import com.dokandar.core.data.util.NewId
import com.dokandar.core.domain.model.CashDay
import com.dokandar.core.domain.model.CashDayBreakdown
import com.dokandar.core.domain.model.CashEntry
import com.dokandar.core.domain.model.CashKind
import com.dokandar.core.domain.model.PartyCashEntry
import com.dokandar.core.domain.repository.CashRepository
import com.dokandar.core.domain.rules.cashRowItems
import com.dokandar.core.domain.rules.cashRowParties
import com.dokandar.core.domain.rules.cashRows
import com.dokandar.core.domain.util.NowMillis
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate

private const val CASH = "cash_entries"

internal class RoomCashRepository @Inject constructor(
    private val db: DokandarDatabase,
    private val now: NowMillis,
    private val newId: NewId,
) : CashRepository {
    private val dao = db.cashDao()

    override fun observeDay(businessId: String, date: LocalDate): Flow<CashDay> =
        dao.observeDay(businessId, date.toDb()).map { CashDay(date, it.cashIn, it.cashOut, it.sale, it.cashInHand) }

    override fun observeBreakdown(businessId: String, date: LocalDate): Flow<CashDayBreakdown> = combine(
        observeDay(businessId, date),
        observeEntries(businessId, date),
        dao.observeDayPartyTxns(businessId, date.toDb()),
    ) { day, entries, txns ->
        val party = txns.map { PartyCashEntry(it.partyType, it.partyName, it.txn.toDomain()) }
        CashDayBreakdown(day, cashRows(entries, party), cashRowParties(party), cashRowItems(entries, party))
    }

    /** R-C5: one opening count only; the check and the insert share a transaction. */
    override suspend fun setOpeningCash(businessId: String, amount: Long, date: LocalDate): Boolean =
        db.withTransaction {
            if (dao.hasOpeningCash(businessId)) return@withTransaction false
            addEntry(businessId, CashEntry("", CashKind.OPENING_CASH, amount, date, createdAt = 0))
            true
        }

    override fun observeEntries(businessId: String, date: LocalDate): Flow<List<CashEntry>> =
        dao.observeEntries(businessId, date.toDb()).map { rows -> rows.map { it.toDomain() } }

    override suspend fun cashInHand(
        businessId: String,
        date: LocalDate,
        excludingPartyTxnId: String?,
        excludingCashEntryId: String?,
    ): Long = dao.cashInHand(businessId, date.toDb(), excludingPartyTxnId, excludingCashEntryId)

    override suspend fun hasOpeningCash(businessId: String): Boolean = dao.hasOpeningCash(businessId)

    override suspend fun getEntry(entryId: String): CashEntry? = dao.get(entryId)?.takeIf {
        it.deletedAt == null
    }?.toDomain()

    override suspend fun addEntry(businessId: String, entry: CashEntry): String {
        val id = entry.id.ifBlank { newId() }
        val at = now()
        dao.insert(
            CashEntryEntity(
                id = id,
                businessId = businessId,
                kind = entry.kind,
                amount = entry.amount,
                note = entry.note,
                entryDate = entry.date.toDb(),
                linkedEntryId = entry.linkedEntryId,
                createdAt = at,
                updatedAt = at,
                deletedAt = null,
            ),
        )
        return id
    }

    override suspend fun updateEntry(entry: CashEntry) = db.withTransaction {
        val old = dao.get(entry.id) ?: error("No cash entry ${entry.id}")
        val at = now()
        dao.update(
            old.copy(
                kind = entry.kind,
                amount = entry.amount,
                note = entry.note,
                entryDate = entry.date.toDb(),
                linkedEntryId = entry.linkedEntryId,
                updatedAt = at,
            ),
        )
        db.logChange(CASH, old.id, EditAction.EDIT, CashEntryEntity.serializer(), old, at)
    }

    override suspend fun deleteEntry(entryId: String) = db.withTransaction {
        val old = dao.get(entryId)?.takeIf { it.deletedAt == null } ?: return@withTransaction
        val at = now()
        dao.update(old.copy(deletedAt = at))
        db.logChange(CASH, entryId, EditAction.DELETE, CashEntryEntity.serializer(), old, at)
    }

    override suspend fun restoreEntry(entryId: String) = db.withTransaction {
        val old = dao.get(entryId)?.takeIf { it.deletedAt != null } ?: return@withTransaction
        val at = now()
        dao.update(old.copy(deletedAt = null, updatedAt = at))
        db.logChange(CASH, entryId, EditAction.RESTORE, CashEntryEntity.serializer(), old, at)
    }

    override suspend fun coverShortfall(businessId: String, linkedEntryId: String, amount: Long, date: LocalDate) =
        db.withTransaction {
            val existing = dao.linkedTo(linkedEntryId)?.toDomain()
            if (existing == null) {
                addEntry(
                    businessId,
                    CashEntry("", CashKind.OWNER_IN, amount, date, createdAt = 0, linkedEntryId = linkedEntryId),
                )
            } else {
                updateEntry(existing.copy(amount = existing.amount + amount))
                existing.id
            }
        }

    override suspend fun linkedOwnerIn(entryId: String): CashEntry? = dao.linkedTo(entryId)?.toDomain()
}
