package com.dokandar.core.domain.model

import kotlinx.datetime.LocalDate

enum class CashKind {
    /** ক্যাশ বেচা */
    CASH_SALE,

    /** ক্যাশ কেনা */
    CASH_PURCHASE,

    /** খরচ */
    EXPENSE,

    /** মালিক দিল */
    OWNER_IN,

    /** মালিক নিল */
    OWNER_OUT,

    /** The first cash count in the drawer (R-C5). */
    OPENING_CASH,

    /** A later correction of the drawer count; its amount is signed. */
    ADJUSTMENT,
}

data class CashEntry(
    val id: String,
    val kind: CashKind,
    /** Paisa, > 0, except [CashKind.ADJUSTMENT] which is signed. */
    val amount: Long,
    val date: LocalDate,
    val createdAt: Long,
    val note: String? = null,
    /** Set on an OWNER_IN created by the low-cash prompt (R-C4), pointing at the entry that needed it. */
    val linkedEntryId: String? = null,
)

/** Any change to the drawer, from a cash entry or a party entry, signed: > 0 in, < 0 out. */
data class CashMove(val date: LocalDate, val signed: Long)

/** S10 breakdown for one day. All values ≥ 0. */
data class CashDay(val date: LocalDate, val cashIn: Long, val cashOut: Long, val sale: Long, val cashInHand: Long)

/** One S10 row (US-13). In rows first, then out rows, in the order the screen shows them. */
enum class CashRow(val cashIn: Boolean) {
    /** শুরুর ক্যাশ: only on the day of the opening count (R-C5). */
    OPENING(true),

    /** ক্যাশ বেচা */
    CASH_SALE(true),

    /** বাকি আদায়: customer পেলাম (R-C2). */
    DUE_COLLECTED(true),

    /** মালিক দিল */
    OWNER_IN(true),

    /** ক্যাশ মিলানো that added cash. */
    ADJUST_IN(true),

    /** ক্যাশ কেনা */
    CASH_PURCHASE(false),

    /** খরচ */
    EXPENSE(false),

    /** পেমেন্ট দেয়া: supplier দিলাম (R-C2). */
    SUPPLIER_PAYMENT(false),

    /** মালিক নিল */
    OWNER_OUT(false),

    /** ক্যাশ মিলানো that took cash out. */
    ADJUST_OUT(false),
}

/** A party entry of one day, with what S10 needs to show it. */
data class PartyCashEntry(val type: PartyType, val partyName: String, val txn: PartyTxn)

/**
 * S10 for one day: [day] as the SQL computes it, and the amount of every row (R-C2), which add up
 * to [CashDay.cashIn] and [CashDay.cashOut]. [partyNames] lists who paid or was paid, for the
 * বাকি আদায় and পেমেন্ট দেয়া rows, in entry order without repeats.
 */
data class CashDayBreakdown(
    val day: CashDay,
    val rows: Map<CashRow, Long>,
    val partyNames: Map<CashRow, List<String>> = emptyMap(),
    /** The day's cash entries and cash-moving party entries, for the drill-down lists (M4.3). */
    val items: Map<CashRow, List<CashRowItem>> = emptyMap(),
) {
    fun amount(row: CashRow): Long = rows[row] ?: 0

    fun items(row: CashRow): List<CashRowItem> = items[row].orEmpty()
}

/** One line of an S10 drill-down list (US-13). [amount] is ≥ 0; the row says in or out. */
sealed interface CashRowItem {
    val amount: Long
    val createdAt: Long

    /** Opens in S11. */
    data class Cash(val entry: CashEntry) : CashRowItem {
        override val amount: Long get() = kotlin.math.abs(entry.amount)
        override val createdAt: Long get() = entry.createdAt
    }

    /** বাকি আদায় or পেমেন্ট দেয়া: edited from the party's ledger (S07), not here. */
    data class Party(val entry: PartyCashEntry, override val amount: Long) : CashRowItem {
        override val createdAt: Long get() = entry.txn.createdAt
    }
}

/** R-C4: S12's figures. [cashInHand] is the date's closing cash without the entry, and may be below zero. */
data class LowCash(val cashInHand: Long, val outAmount: Long, val shortfall: Long)
