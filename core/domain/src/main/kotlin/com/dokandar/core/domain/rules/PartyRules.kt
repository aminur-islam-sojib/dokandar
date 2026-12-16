package com.dokandar.core.domain.rules

import com.dokandar.core.domain.model.BalanceSide
import com.dokandar.core.domain.model.HomeTotals
import com.dokandar.core.domain.model.LedgerRow
import com.dokandar.core.domain.model.PartyTxn
import com.dokandar.core.domain.model.PartyType

/**
 * R-P2: the party form presets the opening side by type. A customer's opening due is
 * আমি পাবো (negative), a supplier's আমি দেবো (positive). The owner can flip it.
 * The opening amount is stored signed, so nothing after saving needs the party type.
 */
fun defaultOpeningSign(type: PartyType): Long = if (type == PartyType.SUPPLIER) 1 else -1

/** R-P2 as the S05 chips show it: আমি পাবো for a customer, আমি দেবো for a supplier. */
fun defaultOpeningSide(type: PartyType): BalanceSide = if (type ==
    PartyType.SUPPLIER
) {
    BalanceSide.DEBO
} else {
    BalanceSide.PABO
}

/** S05: the typed amount (≥ 0) with the chosen chip, as the signed value stored on the party. */
fun signedOpening(paisa: Long, side: BalanceSide): Long = if (side == BalanceSide.PABO) -paisa else paisa

/** R-P1: opening + Σ পেলাম − Σ দিলাম. > 0 = দেবো, < 0 = পাবো, 0 = settled. */
fun partyBalance(opening: Long, txns: List<PartyTxn>): Long = opening + txns.sumOf { it.got - it.gave }

/** R-P1: which side a balance is on. */
fun sideOf(balance: Long): BalanceSide = when {
    balance > 0 -> BalanceSide.DEBO
    balance < 0 -> BalanceSide.PABO
    else -> BalanceSide.SETTLED
}

/** R-P4: the order every ledger uses: entry date, then creation time. */
val ledgerOrder: Comparator<PartyTxn> = compareBy<PartyTxn>({ it.entryDate }, { it.createdAt })

/**
 * R-P4: rows in ledger order with the balance after each. A backdated entry
 * slots in at its date and every later balance changes with it.
 */
fun runningBalances(opening: Long, txns: List<PartyTxn>): List<LedgerRow> {
    var balance = opening
    return txns.sortedWith(ledgerOrder).map { txn ->
        balance += txn.got - txn.gave
        LedgerRow(txn, balance)
    }
}

/**
 * R-P3: মোট পাবো is the sum of negative balances (shown positive), মোট দেবো the sum of
 * positive ones. The caller passes balances of parties that are neither deleted nor archived.
 */
fun homeTotals(balances: List<Long>): HomeTotals = HomeTotals(
    totalPabo = balances.filter { it < 0 }.sumOf { -it },
    totalDebo = balances.filter { it > 0 }.sum(),
)
