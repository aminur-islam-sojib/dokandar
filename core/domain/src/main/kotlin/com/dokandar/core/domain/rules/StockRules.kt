package com.dokandar.core.domain.rules

import com.dokandar.core.domain.model.MILLI_PER_UNIT
import com.dokandar.core.domain.model.MoveDirection
import com.dokandar.core.domain.model.StockMove
import com.dokandar.core.domain.model.StockResult
import com.dokandar.core.domain.model.StockState
import java.math.BigInteger

/** Stock moves are replayed by date, then creation time. */
val stockOrder: Comparator<StockMove> = compareBy<StockMove>({ it.date }, { it.createdAt })

/**
 * R-S1 to R-S3 and R-S6: replay a product's moves in order.
 * - IN adds its quantity and cost (R-S1: the average becomes total value ÷ total quantity).
 * - OUT removes quantity at the current average, rounded to the paisa (R-S2), so the average holds.
 * - An OUT larger than the stock at that point stops the replay as [StockResult.Insufficient] (R-S6).
 * Tracking whole-paisa value instead of an average price avoids rounding drift over many moves.
 */
fun replayStock(moves: List<StockMove>): StockResult {
    var s = StockState()
    for (m in moves.sortedWith(stockOrder)) {
        s = when (m.direction) {
            MoveDirection.IN -> {
                val cost = requireNotNull(m.totalCost) { "Stock in ${m.id} has no cost" }
                StockState(s.qtyMilli + m.qtyMilli, s.valuePaisa + cost)
            }

            MoveDirection.OUT -> {
                if (m.qtyMilli > s.qtyMilli) return StockResult.Insufficient(m, s.qtyMilli)
                val removed = mulDivRoundHalfUp(s.valuePaisa, m.qtyMilli, s.qtyMilli)
                StockState(s.qtyMilli - m.qtyMilli, s.valuePaisa - removed)
            }
        }
    }
    return StockResult.Ok(s)
}

/**
 * R-S4: an edit, delete or backdated move is checked by replaying the whole history with the change.
 * [replaceId] is the move being edited or deleted; [replacement] is its new version, or null to delete it.
 * Returns the replay result: [StockResult.Insufficient] means the change must be refused.
 */
fun replayWithChange(moves: List<StockMove>, replaceId: String?, replacement: StockMove?): StockResult {
    val others = if (replaceId == null) moves else moves.filterNot { it.id == replaceId }
    return replayStock(if (replacement == null) others else others + replacement)
}

/** Average cost of one whole unit, in paisa, for display only (never stored). Null when out of stock. */
fun averageCostPerUnit(state: StockState): Long? =
    if (state.qtyMilli == 0L) null else mulDivRoundHalfUp(state.valuePaisa, MILLI_PER_UNIT, state.qtyMilli)

/** R-S3: মোট স্টক মূল্য, the sum of every product's value. */
fun totalStockValue(states: List<StockState>): Long = states.sumOf { it.valuePaisa }

/** a × b ÷ c rounded half away from zero, without Long overflow in the product. */
fun mulDivRoundHalfUp(a: Long, b: Long, c: Long): Long {
    require(c != 0L) { "Division by zero" }
    val product = BigInteger.valueOf(a).multiply(BigInteger.valueOf(b))
    val divisor = BigInteger.valueOf(c)
    val (q, r) = product.divideAndRemainder(divisor).let { it[0] to it[1] }
    val roundAway = r.abs().shiftLeft(1) >= divisor.abs()
    val negative = product.signum() * divisor.signum() < 0
    val result = when {
        !roundAway -> q
        negative -> q.subtract(BigInteger.ONE)
        else -> q.add(BigInteger.ONE)
    }
    return result.longValueExact()
}

/** S15: one move and the stock right after it (R-S4: always replayed, never stored). */
data class StockLine(val move: StockMove, val after: StockState)

/** S15 header: everything bought and sold, in thousandths. */
data class StockTotals(val boughtMilli: Long, val soldMilli: Long)

/**
 * R-S1, R-S2 and R-S4: the running stock after each move, in replay order (S15 shows it newest first).
 * A stored history never goes below zero (R-S6 is checked on every write); if one did, the line shows
 * the quantity and no value instead of failing.
 */
fun stockLines(moves: List<StockMove>): List<StockLine> {
    var s = StockState()
    return moves.sortedWith(stockOrder).map { m ->
        s = when (m.direction) {
            MoveDirection.IN -> StockState(s.qtyMilli + m.qtyMilli, s.valuePaisa + (m.totalCost ?: 0))

            MoveDirection.OUT -> if (m.qtyMilli > s.qtyMilli || s.qtyMilli == 0L) {
                StockState(s.qtyMilli - m.qtyMilli, 0)
            } else {
                StockState(
                    s.qtyMilli - m.qtyMilli,
                    s.valuePaisa - mulDivRoundHalfUp(s.valuePaisa, m.qtyMilli, s.qtyMilli),
                )
            }
        }
        StockLine(m, s)
    }
}

fun stockTotals(moves: List<StockMove>): StockTotals = StockTotals(
    boughtMilli = moves.filter { it.direction == MoveDirection.IN }.sumOf { it.qtyMilli },
    soldMilli = moves.filter { it.direction == MoveDirection.OUT }.sumOf { it.qtyMilli },
)

/** Why S16 cannot save a move, or what the stock becomes if it does. */
sealed interface MoveCheck {
    /** Saving leaves the product with [after] (all moves, this one included). */
    data class Ok(val after: StockState) : MoveCheck

    /** R-S6: this sale is larger than the [availableMilli] in stock on its date ("স্টকে আছে ১০ বস্তা"). */
    data class TooMuch(val availableMilli: Long) : MoveCheck

    /**
     * R-S4, R-S6: the change leaves a later sale, [sale], without stock ([availableMilli] at that point),
     * as when a stock-in is edited below what was sold after it.
     */
    data class BreaksLaterSale(val sale: StockMove, val availableMilli: Long) : MoveCheck
}

/**
 * S16: checks [candidate] (a new move, or the new version of the move with [candidate]'s ID) against the
 * product's live [moves], or a delete when [candidate] is null and [deleteId] names the move.
 */
fun checkMove(moves: List<StockMove>, candidate: StockMove?, deleteId: String? = null): MoveCheck {
    val replaceId = candidate?.id?.takeIf { id -> moves.any { it.id == id } } ?: deleteId
    return when (val r = replayWithChange(moves, replaceId, candidate)) {
        is StockResult.Ok -> MoveCheck.Ok(r.state)

        is StockResult.Insufficient -> if (candidate != null && r.move.id == candidate.id) {
            MoveCheck.TooMuch(r.availableMilli)
        } else {
            MoveCheck.BreaksLaterSale(r.move, r.availableMilli)
        }
    }
}
