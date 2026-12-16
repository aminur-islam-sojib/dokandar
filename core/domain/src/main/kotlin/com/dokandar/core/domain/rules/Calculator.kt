package com.dokandar.core.domain.rules

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/** The four keypad operators, as stored in an expression and shown on screen. */
object CalcOp {
    const val PLUS = '+'
    const val MINUS = '−'
    const val TIMES = '×'
    const val DIVIDE = '÷'
    const val ALL = "+−×÷"
}

/** Result of working out a keypad expression. */
sealed interface CalcResult {
    /** Nothing typed yet. */
    data object Empty : CalcResult

    data class Ok(val paisa: Long) : CalcResult

    data class Error(val error: InputError) : CalcResult
}

/**
 * The S07 / S11 calculator keypad (US-05). An expression is kept as ASCII digits, '.' and the
 * [CalcOp] signs, for example "120×5". Every edit goes through [press]; it never builds an
 * expression that cannot be read: no leading operator, no two operators in a row, at most one
 * '.' and two decimals per number, and no number longer than ৳10 crore needs.
 *
 * [evaluate] works out the amount in paisa. × and ÷ come before + and −, as on a phone calculator.
 * The sum is exact (BigDecimal) and rounded half-up to the paisa once, at the end.
 */
object Calculator {
    /** Key ids for [press]. Digits are '0'..'9'. */
    const val KEY_DOUBLE_ZERO = "00"
    const val KEY_POINT = "."
    const val KEY_BACKSPACE = "del"
    const val KEY_EQUALS = "="

    /** Whole-taka digits in one number: ৳10 crore is 9 digits. */
    private const val MAX_WHOLE_DIGITS = 9
    private const val MAX_DECIMALS = 2

    /** Longest expression kept, so the card's expression line stays readable. */
    const val MAX_LENGTH = 40

    private val DIV_CONTEXT = MathContext(34, RoundingMode.HALF_EVEN)

    /** The expression after pressing [key] on [expr]. Keys that make no sense here are ignored. */
    fun press(expr: String, key: String): String = when {
        key == KEY_BACKSPACE -> expr.dropLast(1)
        key == KEY_EQUALS -> equalsOf(expr)
        expr.length >= MAX_LENGTH -> expr
        key.length == 1 && key[0] in CalcOp.ALL -> pressOp(expr, key[0])
        key == KEY_POINT -> pressPoint(expr)
        key == KEY_DOUBLE_ZERO -> pressDigit(pressDigit(expr, '0'), '0').takeIf { lastNumber(expr) != "" } ?: expr
        key.length == 1 && key[0] in '0'..'9' -> pressDigit(expr, key[0])
        else -> expr
    }

    private fun lastNumber(expr: String): String = expr.takeLastWhile { it !in CalcOp.ALL }

    private fun pressOp(expr: String, op: Char): String = when {
        expr.isEmpty() -> expr
        expr.last() in CalcOp.ALL -> expr.dropLast(1) + op
        expr.last() == '.' -> expr.dropLast(1) + op
        else -> expr + op
    }

    private fun pressPoint(expr: String): String {
        val number = lastNumber(expr)
        return when {
            '.' in number -> expr
            number.isEmpty() -> expr + "0."
            else -> "$expr."
        }
    }

    private fun pressDigit(expr: String, digit: Char): String {
        val number = lastNumber(expr)
        val whole = number.substringBefore('.')
        return when {
            '.' in number && number.substringAfter('.').length >= MAX_DECIMALS -> expr
            '.' !in number && whole == "0" -> expr.dropLast(1) + digit
            '.' !in number && whole.length >= MAX_WHOLE_DIGITS -> expr
            else -> expr + digit
        }
    }

    /** "=" puts the result in place of the sum, so the owner can carry on from it. */
    private fun equalsOf(expr: String): String = when (val r = evaluate(expr)) {
        is CalcResult.Ok -> plain(r.paisa)
        else -> expr
    }

    /** True once the expression holds an operator after its first number, so the card shows the sum line. */
    fun hasOperator(expr: String): Boolean = expr.drop(1).any { it in CalcOp.ALL }

    /**
     * The amount in paisa. A trailing operator or point is ignored, so the card can show the
     * result while the owner is still typing. Refuses a negative result, division by zero and
     * anything over the R-L1 limit.
     */
    fun evaluate(expr: String): CalcResult {
        val trimmed = expr.trimEnd { it in CalcOp.ALL || it == '.' }
        if (trimmed.isEmpty()) return CalcResult.Empty
        val numbers = mutableListOf<BigDecimal>()
        val ops = mutableListOf<Char>()
        var start = 0
        for (i in trimmed.indices) {
            if (trimmed[i] in CalcOp.ALL && i > start) {
                numbers += number(trimmed.substring(start, i)) ?: return CalcResult.Error(InputError.AMOUNT_INVALID)
                ops += trimmed[i]
                start = i + 1
            }
        }
        numbers += number(trimmed.substring(start)) ?: return CalcResult.Error(InputError.AMOUNT_INVALID)
        if (numbers.size != ops.size + 1) return CalcResult.Error(InputError.AMOUNT_INVALID)

        // × and ÷ first: fold them into terms, then add the terms up.
        val terms = mutableListOf(numbers[0])
        val signs = mutableListOf(CalcOp.PLUS)
        for ((i, op) in ops.withIndex()) {
            val n = numbers[i + 1]
            when (op) {
                CalcOp.TIMES -> terms[terms.lastIndex] = terms.last().multiply(n)

                CalcOp.DIVIDE -> {
                    if (n.signum() == 0) return CalcResult.Error(InputError.DIVIDE_BY_ZERO)
                    terms[terms.lastIndex] = terms.last().divide(n, DIV_CONTEXT)
                }

                else -> {
                    terms += n
                    signs += op
                }
            }
        }
        val total = terms.indices.fold(BigDecimal.ZERO) { acc, i ->
            if (signs[i] == CalcOp.MINUS) acc.subtract(terms[i]) else acc.add(terms[i])
        }
        val paisa = total.setScale(MAX_DECIMALS, RoundingMode.HALF_UP).movePointRight(MAX_DECIMALS)
        return when {
            paisa.signum() < 0 -> CalcResult.Error(InputError.AMOUNT_NEGATIVE)
            paisa > BigDecimal.valueOf(Limits.MAX_AMOUNT_PAISA) -> CalcResult.Error(InputError.AMOUNT_TOO_LARGE)
            else -> CalcResult.Ok(paisa.longValueExact())
        }
    }

    private fun number(s: String): BigDecimal? = s.toBigDecimalOrNull()

    /** 60000 → "600", 12050 → "120.50": the expression that stands for an amount, for editing it. */
    fun plain(paisa: Long): String {
        val frac = paisa % 100
        return "${paisa / 100}" + if (frac != 0L) "." + frac.toString().padStart(2, '0') else ""
    }
}
