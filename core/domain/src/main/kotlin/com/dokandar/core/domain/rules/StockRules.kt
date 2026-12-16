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
