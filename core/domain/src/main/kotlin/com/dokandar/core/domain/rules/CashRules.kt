package com.dokandar.core.domain.rules

import com.dokandar.core.domain.model.CashDay
import com.dokandar.core.domain.model.CashEntry
import com.dokandar.core.domain.model.CashKind
import com.dokandar.core.domain.model.CashMove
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
