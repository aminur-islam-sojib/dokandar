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
