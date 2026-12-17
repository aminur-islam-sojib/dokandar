package com.dokandar.core.domain.rules

import com.dokandar.core.domain.model.CashDay
import com.dokandar.core.domain.model.CashEntry
import com.dokandar.core.domain.model.CashKind
import com.dokandar.core.domain.model.CashMove
import com.dokandar.core.domain.model.CashRow
import com.dokandar.core.domain.model.CashRowItem
import com.dokandar.core.domain.model.PartyCashEntry
import com.dokandar.core.domain.model.PartyTxn
import com.dokandar.core.domain.model.PartyType
import kotlinx.datetime.LocalDate

/**
 * R-C2: what a party entry does to the drawer.
 * Customer পেলাম is বাকি আদায় (cash in); customer দিলাম is a credit sale (no cash).
 * Supplier দিলাম is a payment (cash out); supplier পেলাম is goods on credit (no cash).
 */
fun cashEffect(type: PartyType, gave: Long, got: Long): Long = when (type) {
    PartyType.CUSTOMER -> got
    PartyType.SUPPLIER -> -gave
}

/** R-C2: what a cash entry does to the drawer. */
fun cashEffect(kind: CashKind, amount: Long): Long = when (kind) {
    CashKind.CASH_SALE, CashKind.OWNER_IN, CashKind.OPENING_CASH -> amount
    CashKind.CASH_PURCHASE, CashKind.EXPENSE, CashKind.OWNER_OUT -> -amount
    CashKind.ADJUSTMENT -> amount
}

/** Every drawer change from cash entries and party entries. Entries with no cash effect are left out. */
fun cashMoves(entries: List<CashEntry>, partyTxns: List<Pair<PartyType, PartyTxn>>): List<CashMove> =
    entries.map { CashMove(it.date, cashEffect(it.kind, it.amount)) } +
        partyTxns.mapNotNull { (type, txn) ->
            cashEffect(type, txn.gave, txn.got).takeIf { it != 0L }?.let { CashMove(txn.entryDate, it) }
        }

/** R-C1: cash in hand at the end of [onOrBefore]. */
fun cashInHand(moves: List<CashMove>, onOrBefore: LocalDate): Long =
    moves.filter { it.date <= onOrBefore }.sumOf { it.signed }

/** R-C3: আজকের বেচা in the MVP is the day's ক্যাশ বেচা entries. */
fun daySale(entries: List<CashEntry>, date: LocalDate): Long =
    entries.filter { it.kind == CashKind.CASH_SALE && it.date == date }.sumOf { it.amount }

/** S10: in, out, sale and closing cash for one day. */
fun cashDay(entries: List<CashEntry>, moves: List<CashMove>, date: LocalDate): CashDay {
    val today = moves.filter { it.date == date }
    return CashDay(
        date = date,
        cashIn = today.filter { it.signed > 0 }.sumOf { it.signed },
        cashOut = today.filter { it.signed < 0 }.sumOf { -it.signed },
        sale = daySale(entries, date),
        cashInHand = cashInHand(moves, date),
    )
}

/**
 * R-C4: how much cash is missing if [outAmount] leaves the drawer on a date that ends with
 * [cashAtEndOfEntryDate] (computed without the new entry). 0 means no prompt. Later dates are not checked.
 */
fun shortfall(cashAtEndOfEntryDate: Long, outAmount: Long): Long = (outAmount - cashAtEndOfEntryDate).coerceAtLeast(0)

/** R-C4: how much a cash entry takes out of the drawer; 0 for money coming in. */
fun cashOutAmount(kind: CashKind, amount: Long): Long = (-cashEffect(kind, amount)).coerceAtLeast(0)

/** R-C4: how much a party entry takes out of the drawer: a supplier দিলাম; 0 otherwise. */
fun cashOutAmount(type: PartyType, gave: Long, got: Long): Long = (-cashEffect(type, gave, got)).coerceAtLeast(0)

/** Which S10 row a cash entry belongs to (R-C2). A signed ADJUSTMENT goes in or out by its sign. */
fun cashRow(entry: CashEntry): CashRow = when (entry.kind) {
    CashKind.OPENING_CASH -> CashRow.OPENING
    CashKind.CASH_SALE -> CashRow.CASH_SALE
    CashKind.OWNER_IN -> CashRow.OWNER_IN
    CashKind.CASH_PURCHASE -> CashRow.CASH_PURCHASE
    CashKind.EXPENSE -> CashRow.EXPENSE
    CashKind.OWNER_OUT -> CashRow.OWNER_OUT
    CashKind.ADJUSTMENT -> if (entry.amount >= 0) CashRow.ADJUST_IN else CashRow.ADJUST_OUT
}

/** Which S10 row a party entry belongs to, or null if it touches no cash (R-C2). */
fun cashRow(type: PartyType, txn: PartyTxn): CashRow? = when {
    cashEffect(type, txn.gave, txn.got) == 0L -> null
    type == PartyType.CUSTOMER -> CashRow.DUE_COLLECTED
    else -> CashRow.SUPPLIER_PAYMENT
}

/**
 * US-13: S10 rows for one day from that day's cash entries and party entries. Amounts are ≥ 0;
 * in rows add up to [CashDay.cashIn] and out rows to [CashDay.cashOut].
 */
fun cashRows(entries: List<CashEntry>, partyEntries: List<PartyCashEntry>): Map<CashRow, Long> {
    val rows = mutableMapOf<CashRow, Long>()
    entries.forEach { e ->
        val row = cashRow(e)
        rows[row] = (rows[row] ?: 0) + kotlin.math.abs(cashEffect(e.kind, e.amount))
    }
    partyEntries.forEach { p ->
        val row = cashRow(p.type, p.txn) ?: return@forEach
        rows[row] = (rows[row] ?: 0) + kotlin.math.abs(cashEffect(p.type, p.txn.gave, p.txn.got))
    }
    return rows
}

/** Names for the বাকি আদায় and পেমেন্ট দেয়া rows, in entry order, each name once. */
fun cashRowParties(partyEntries: List<PartyCashEntry>): Map<CashRow, List<String>> = partyEntries
    .mapNotNull { p -> cashRow(p.type, p.txn)?.let { it to p.partyName } }
    .groupBy({ it.first }, { it.second })
    .mapValues { (_, names) -> names.distinct() }

/** US-13 drill-down: each row's entries, oldest first. Party entries that touch no cash are left out. */
fun cashRowItems(entries: List<CashEntry>, partyEntries: List<PartyCashEntry>): Map<CashRow, List<CashRowItem>> {
    val cash = entries.map { cashRow(it) to CashRowItem.Cash(it) }
    val party = partyEntries.mapNotNull { p ->
        cashRow(p.type, p.txn)?.let { row ->
            row to CashRowItem.Party(p, kotlin.math.abs(cashEffect(p.type, p.txn.gave, p.txn.got)))
        }
    }
    return (cash + party).groupBy({
        it.first
    }, { it.second }).mapValues { (_, items) -> items.sortedBy { it.createdAt } }
}
