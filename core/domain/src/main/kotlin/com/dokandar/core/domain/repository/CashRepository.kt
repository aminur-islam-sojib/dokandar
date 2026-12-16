package com.dokandar.core.domain.repository

import com.dokandar.core.domain.model.CashDay
import com.dokandar.core.domain.model.CashDayBreakdown
import com.dokandar.core.domain.model.CashEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

/** The cashbox. Cash in hand is computed from cash entries and party entries (R-C1, R-C2). */
interface CashRepository {
    /** S10 for one date: in, out, sale and cash in hand at the end of it. */
    fun observeDay(businessId: String, date: LocalDate): Flow<CashDay>

    /** S10 for one date with every row's amount (US-13); rows add up to the day's in and out. */
    fun observeBreakdown(businessId: String, date: LocalDate): Flow<CashDayBreakdown>

    /**
     * R-C5: saves the first drawer count as an OPENING_CASH entry dated [date]. ৳0 is allowed.
     * Returns false, saving nothing, if the shop already has one.
     */
    suspend fun setOpeningCash(businessId: String, amount: Long, date: LocalDate): Boolean

    /** The day's cash entries, in creation order. */
    fun observeEntries(businessId: String, date: LocalDate): Flow<List<CashEntry>>

    /** R-C1 at the end of [date], for the low-cash check (R-C4). [excludingPartyTxnId] / [excludingCashEntryId] leave out an entry being edited. */
    suspend fun cashInHand(
        businessId: String,
        date: LocalDate,
        excludingPartyTxnId: String? = null,
        excludingCashEntryId: String? = null,
    ): Long

    /** True once an OPENING_CASH entry exists (R-C5). */
    suspend fun hasOpeningCash(businessId: String): Boolean

    suspend fun getEntry(entryId: String): CashEntry?

    suspend fun addEntry(businessId: String, entry: CashEntry): String

    suspend fun updateEntry(entry: CashEntry)

    suspend fun deleteEntry(entryId: String)

    suspend fun restoreEntry(entryId: String)

    /**
     * R-C4 "হ্যাঁ, মালিক দিল": a মালিক দিল of [amount] on [date], linked to the cash or party entry
     * [linkedEntryId] that needed it. If that entry already has one (it was edited and came up
     * short again), that one grows by [amount] instead, so an entry never has two. Returns its ID.
     */
    suspend fun coverShortfall(businessId: String, linkedEntryId: String, amount: Long, date: LocalDate): String

    /** The OWNER_IN created for [entryId] by the low-cash prompt, if any (asked about on delete). */
    suspend fun linkedOwnerIn(entryId: String): CashEntry?
}
