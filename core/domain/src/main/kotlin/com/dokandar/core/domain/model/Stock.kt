package com.dokandar.core.domain.model

import kotlinx.datetime.LocalDate

enum class MoveDirection { IN, OUT }

data class Product(
    val id: String,
    val name: String,
    val unitName: String,
    val archived: Boolean = false,
    val unitId: String = "",
)

/**
 * US-17: the units every shop starts with, in the order the unit picker shows them. Stored by name, so
 * the UI can show them in English; a custom unit ("নতুন ইউনিট") is shown as typed.
 */
val BUILT_IN_UNITS = listOf(
    "কেজি",
    "গ্রাম",
    "লিটার",
    "পিস",
    "টি",
    "ডজন",
    "বস্তা",
    "কার্টন",
    "প্যাকেট",
    "সেট",
    "বক্স",
    "মিটার",
    "ফুট",
)

data class StockMove(
    val id: String,
    val productId: String,
    val direction: MoveDirection,
    /** Thousandths of a unit (R-S5). Always > 0. */
    val qtyMilli: Long,
    /** Paisa paid for the whole move. Required for IN, null for OUT. */
    val totalCost: Long?,
    val date: LocalDate,
    val createdAt: Long,
    val note: String? = null,
)

/** A product's stock after replaying its moves. Value is tracked in whole paisa, so no drift. */
data class StockState(val qtyMilli: Long = 0, val valuePaisa: Long = 0)

sealed interface StockResult {
    data class Ok(val state: StockState) : StockResult

    /** R-S6: [move] would take stock below zero; [availableMilli] was in stock at that point. */
    data class Insufficient(val move: StockMove, val availableMilli: Long) : StockResult
}
