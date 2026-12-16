package com.dokandar.core.domain.model

import kotlinx.datetime.LocalDate

enum class MoveDirection { IN, OUT }

data class Product(val id: String, val name: String, val unitName: String, val archived: Boolean = false)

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
