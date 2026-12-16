package com.dokandar.core.domain.model

import kotlinx.datetime.LocalDate

/**
 * One row of the S20 recycle bin (R-D2, US-27). Entries deleted together with their party are part
 * of the party's row, not rows of their own; the same goes for stock moves of a deleted product.
 */
sealed interface DeletedItem {
    val id: String

    /** Epoch millis. */
    val deletedAt: Long

    /** A party with the [entryCount] entries deleted together with it. */
    data class PartyItem(
        override val id: String,
        override val deletedAt: Long,
        val name: String,
        val type: PartyType,
        val entryCount: Int,
    ) : DeletedItem

    /** A দিলাম / পেলাম entry deleted on its own; its party is still in the খাতা. */
    data class EntryItem(
        override val id: String,
        override val deletedAt: Long,
        val partyName: String,
        val gave: Long,
        val got: Long,
    ) : DeletedItem

    data class ProductItem(override val id: String, override val deletedAt: Long, val name: String) : DeletedItem

    /** A stock move deleted on its own; its product is still in the list. */
    data class MoveItem(
        override val id: String,
        override val deletedAt: Long,
        val productName: String,
        val unitName: String,
        val direction: MoveDirection,
        val qtyMilli: Long,
    ) : DeletedItem

    data class CashItem(override val id: String, override val deletedAt: Long, val kind: CashKind, val amount: Long) :
        DeletedItem
}

sealed interface RestoreResult {
    data object Ok : RestoreResult

    /** R-S6: bringing back a stock OUT would take stock below zero, so it stays in the bin. */
    data object StockShort : RestoreResult
}

/**
 * R-D3: an entry as it was before one edit. [changedAt] (epoch millis) is when the owner replaced
 * these values with the next ones.
 */
data class TxnVersion(
    val gave: Long,
    val got: Long,
    val entryDate: LocalDate,
    val note: String?,
    val hasPhoto: Boolean,
    val changedAt: Long,
)
