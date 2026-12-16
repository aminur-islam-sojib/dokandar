package com.dokandar.core.domain.model

import kotlinx.datetime.LocalDate

enum class PartyType { CUSTOMER, SUPPLIER }

/** R-P1: which way a balance points. */
enum class BalanceSide {
    /** They owe us (balance < 0). */
    PABO,

    /** We owe them (balance > 0). */
    DEBO,

    /** Nothing owed. */
    SETTLED,
}

data class Party(
    val id: String,
    val type: PartyType,
    val name: String,
    val phone: String? = null,
    /** Signed like a balance: > 0 = আমি দেবো, < 0 = আমি পাবো (R-P2). */
    val openingAmount: Long = 0,
    val openingDate: LocalDate,
    /** Relative to filesDir, such as "photos/<uuid>.jpg" (tech spec §Photos). */
    val photoPath: String? = null,
    val archived: Boolean = false,
    val createdAt: Long = 0,
)

/** One দিলাম / পেলাম entry. Either amount may be zero, not both (checked by [com.dokandar.core.domain.rules.validatePartyTxn]). */
data class PartyTxn(
    val id: String,
    val partyId: String,
    /** দিলাম, paisa */
    val gave: Long,
    /** পেলাম, paisa */
    val got: Long,
    val entryDate: LocalDate,
    /** Epoch millis; breaks ties between entries on the same date (R-P4). */
    val createdAt: Long,
    val note: String? = null,
    /** Relative to filesDir (tech spec §Photos). */
    val photoPath: String? = null,
    /** True once the entry was changed after saving (S06 shows "এডিট করা"). Set by the repository. */
    val edited: Boolean = false,
)

/** A ledger line with the running balance after it (R-P4). */
data class LedgerRow(val txn: PartyTxn, val balanceAfter: Long)

/** R-P3: the two numbers on the খাতা totals card. Both are ≥ 0. */
data class HomeTotals(val totalPabo: Long, val totalDebo: Long)
