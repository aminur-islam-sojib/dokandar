package com.dokandar.core.domain.model

/** A row of the খাতা list (S03/S04): the party with its computed balance (R-P1). */
data class PartyBalance(
    val id: String,
    val type: PartyType,
    val name: String,
    val phone: String?,
    /** > 0 = দেবো, < 0 = পাবো. */
    val balance: Long,
    /** Epoch millis of the latest entry, or of the party itself when it has none. */
    val lastActivity: Long,
)

/** S06: one party and its ledger with running balances. */
data class PartyLedger(val party: Party, val rows: List<LedgerRow>) {
    val balance: Long get() = rows.lastOrNull()?.balanceAfter ?: party.openingAmount
    val totalGave: Long get() = rows.sumOf { it.txn.gave }
    val totalGot: Long get() = rows.sumOf { it.txn.got }

    /**
     * S06 footer, দিলাম column: entries plus a পাবো opening, which the শুরু line shows on that side.
     * [gotColumn] − [gaveColumn] is always [balance].
     */
    val gaveColumn: Long get() = totalGave + maxOf(0L, -party.openingAmount)

    /** S06 footer, পেলাম column: entries plus a দেবো opening. */
    val gotColumn: Long get() = totalGot + maxOf(0L, party.openingAmount)

    /** Epoch millis of the newest saved entry (by creation), for "শেষ লেনদেন"; null with no entries. */
    val lastEntryAt: Long? get() = rows.maxOfOrNull { it.txn.createdAt }
}

/** A built-in (কেজি, পিস, বস্তা …) or custom unit. */
data class StockUnit(val id: String, val name: String, val builtIn: Boolean, val sortOrder: Int)

/** S13 row: a product with its replayed stock (R-S1 to R-S3) and its latest move, if any ("শেষ বেচা ১৫ ডিসে"). */
data class ProductStock(val product: Product, val state: StockState, val lastMove: StockMove? = null)

/** S15: a product, its moves in order and the resulting stock. */
data class ProductLedger(val product: Product, val moves: List<StockMove>, val state: StockState)
