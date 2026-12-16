package com.dokandar.core.domain

import com.dokandar.core.domain.model.CashEntry
import com.dokandar.core.domain.model.CashKind
import com.dokandar.core.domain.model.MoveDirection
import com.dokandar.core.domain.model.PartyTxn
import com.dokandar.core.domain.model.StockMove
import kotlinx.datetime.LocalDate

/** ৳ to paisa, so tests read like the report: tk(300) = 30,000 paisa. */
fun tk(taka: Long): Long = taka * 100

fun dec(day: Int): LocalDate = LocalDate(2026, 12, day)

private var clock = 1_000L

fun txn(
    gave: Long = 0,
    got: Long = 0,
    date: LocalDate = dec(15),
    createdAt: Long = clock++,
    id: String = "t$createdAt",
) = PartyTxn(id = id, partyId = "p", gave = gave, got = got, entryDate = date, createdAt = createdAt)

fun cash(kind: CashKind, amount: Long, date: LocalDate = dec(15)) =
    CashEntry(id = "c${clock++}", kind = kind, amount = amount, date = date, createdAt = clock)

fun stockIn(qtyMilli: Long, cost: Long, date: LocalDate = dec(15), id: String = "in${clock++}") =
    StockMove(id, "rice", MoveDirection.IN, qtyMilli, cost, date, clock++)

fun stockOut(qtyMilli: Long, date: LocalDate = dec(16), id: String = "out${clock++}") =
    StockMove(id, "rice", MoveDirection.OUT, qtyMilli, null, date, clock++)

/** Whole units to milli: units(10) = 10,000. */
fun units(n: Long): Long = n * 1000
