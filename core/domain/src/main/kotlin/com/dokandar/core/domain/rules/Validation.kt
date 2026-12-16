package com.dokandar.core.domain.rules

import com.dokandar.core.domain.model.MILLI_PER_UNIT
import com.dokandar.core.domain.model.PAISA_PER_TAKA
import kotlinx.datetime.LocalDate

/** R-L1 limits. */
object Limits {
    /** ৳10 crore. */
    const val MAX_AMOUNT_PAISA: Long = 10_000_000_000

    /** 1,000,000 units. */
    const val MAX_QTY_MILLI: Long = 1_000_000 * MILLI_PER_UNIT
    const val MAX_NAME_LENGTH = 60
    const val MAX_NOTE_LENGTH = 200
    const val MAX_PHOTO_BYTES = 300 * 1024

    /** R-S5: three decimal places. */
    const val QTY_DECIMALS = 3
}

/** Why an input was refused. The UI maps each to a Bangla message. */
enum class InputError {
    FUTURE_DATE,
    AMOUNT_NEGATIVE,
    AMOUNT_TOO_LARGE,
    BOTH_AMOUNTS_ZERO,
    AMOUNT_ZERO,
    QTY_ZERO,
    QTY_TOO_LARGE,
    QTY_TOO_MANY_DECIMALS,
    QTY_INVALID,
    COST_MISSING,
    NAME_EMPTY,
    NAME_TOO_LONG,
    NOTE_TOO_LONG,
    PHONE_INVALID,
    AMOUNT_INVALID,
    AMOUNT_TOO_MANY_DECIMALS,
    DIVIDE_BY_ZERO,
}

/** R-D1: entries may not be dated after the phone's today. */
fun checkEntryDate(date: LocalDate, today: LocalDate): InputError? = if (date > today) InputError.FUTURE_DATE else null

/** R-L1: one amount, in paisa. Zero is allowed here; callers decide whether zero makes sense. */
fun checkAmount(paisa: Long): InputError? = when {
    paisa < 0 -> InputError.AMOUNT_NEGATIVE
    paisa > Limits.MAX_AMOUNT_PAISA -> InputError.AMOUNT_TOO_LARGE
    else -> null
}

fun checkName(name: String): InputError? = when {
    name.isBlank() -> InputError.NAME_EMPTY
    name.trim().length > Limits.MAX_NAME_LENGTH -> InputError.NAME_TOO_LONG
    else -> null
}

/** Result of reading a phone number typed by the owner. */
sealed interface PhoneParse {
    /** Nothing typed: fine, the phone is optional. */
    data object Empty : PhoneParse

    /** Canonical form: 11 ASCII digits starting with 01. */
    data class Ok(val phone: String) : PhoneParse

    data object Invalid : PhoneParse
}

/**
 * US-01 / R-L1: a Bangladeshi mobile number is 11 digits starting with 01. Bangla digits, spaces,
 * dashes and a leading +88 or 88 are accepted and dropped, so "+৮৮০১৭১১-০০০০০০" reads as 01711000000.
 */
fun parsePhone(input: String): PhoneParse {
    val kept = input.filterNot { it == ' ' || it == '-' || it == '(' || it == ')' }
    if (kept.isEmpty()) return PhoneParse.Empty
    val ascii = kept.map { c -> if (c in '০'..'৯') '0' + (c - '০') else c }.joinToString("")
    val digits = ascii.removePrefix("+").let { if (it.length == 13 && it.startsWith("880")) it.drop(2) else it }
    return if (digits.length == 11 && digits.startsWith("01") && digits.all { it in '0'..'9' }) {
        PhoneParse.Ok(digits)
    } else {
        PhoneParse.Invalid
    }
}

fun checkNote(note: String?): InputError? =
    if (note != null && note.trim().length > Limits.MAX_NOTE_LENGTH) InputError.NOTE_TOO_LONG else null

/** A দিলাম / পেলাম entry: amounts within limits, not both zero, not in the future, note not too long. */
fun validatePartyTxn(gave: Long, got: Long, date: LocalDate, today: LocalDate, note: String? = null): InputError? =
    checkAmount(gave)
        ?: checkAmount(got)
        ?: (if (gave == 0L && got == 0L) InputError.BOTH_AMOUNTS_ZERO else null)
        ?: checkEntryDate(date, today)
        ?: checkNote(note)

/**
 * A cash entry. [signed] is true only for ADJUSTMENT, which may be negative; [zeroAllowed] only for
 * the opening count (R-C5), where an empty drawer is ৳0.
 */
fun validateCashEntry(
    amount: Long,
    date: LocalDate,
    today: LocalDate,
    note: String? = null,
    signed: Boolean = false,
    zeroAllowed: Boolean = false,
): InputError? = (if (signed) checkAmount(kotlin.math.abs(amount)) else checkAmount(amount))
    ?: (if (amount == 0L && !zeroAllowed) InputError.AMOUNT_ZERO else null)
    ?: checkEntryDate(date, today)
    ?: checkNote(note)

/** A stock move. Stock in needs its cost; stock out has none. R-S6 is checked by [replayStock]. */
fun validateStockMove(
    qtyMilli: Long,
    isIn: Boolean,
    totalCost: Long?,
    date: LocalDate,
    today: LocalDate,
    note: String? = null,
): InputError? = when {
    qtyMilli <= 0 -> InputError.QTY_ZERO
    qtyMilli > Limits.MAX_QTY_MILLI -> InputError.QTY_TOO_LARGE
    isIn && totalCost == null -> InputError.COST_MISSING
    else -> null
} ?: totalCost?.let(::checkAmount)
    ?: checkEntryDate(date, today)
    ?: checkNote(note)

/** Result of reading a typed quantity. */
sealed interface QtyParse {
    data class Ok(val milli: Long) : QtyParse

    data class Error(val error: InputError) : QtyParse
}

/**
 * R-S5: read "2.5", "২.৫" or "10" as thousandths. A fourth decimal is refused, as are
 * empty, negative or malformed input and quantities over the R-L1 limit.
 */
fun parseQuantity(input: String): QtyParse {
    val s = input.trim().map { c -> if (c in '০'..'৯') '0' + (c - '০') else c }.joinToString("")
    if (s.isEmpty() || !Regex("""\d+(\.\d*)?|\.\d+""").matches(s)) return QtyParse.Error(InputError.QTY_INVALID)
    val whole = s.substringBefore('.').ifEmpty { "0" }
    val frac = s.substringAfter('.', "")
    if (frac.length > Limits.QTY_DECIMALS) return QtyParse.Error(InputError.QTY_TOO_MANY_DECIMALS)
    if (whole.length > 7) return QtyParse.Error(InputError.QTY_TOO_LARGE)
    val milli = whole.toLong() * MILLI_PER_UNIT + frac.padEnd(Limits.QTY_DECIMALS, '0').toLong()
    return when {
        milli == 0L -> QtyParse.Error(InputError.QTY_ZERO)
        milli > Limits.MAX_QTY_MILLI -> QtyParse.Error(InputError.QTY_TOO_LARGE)
        else -> QtyParse.Ok(milli)
    }
}

/** Result of reading a typed taka amount. */
sealed interface MoneyParse {
    /** Nothing typed. */
    data object Empty : MoneyParse

    data class Ok(val paisa: Long) : MoneyParse

    data class Error(val error: InputError) : MoneyParse
}

/**
 * R-M1 / R-L1: read "450", "৪৫০.৫০", "1,200" or "৳১,২০০" as paisa. Commas, spaces and the ৳ sign are
 * dropped; a third decimal, a minus sign, letters and amounts over ৳10 crore are refused.
 */
fun parseMoney(input: String): MoneyParse {
    val s = input.filterNot { it == ',' || it == ' ' || it == '৳' }
        .map { c -> if (c in '০'..'৯') '0' + (c - '০') else c }.joinToString("")
    if (s.isEmpty()) return MoneyParse.Empty
    if (!Regex("""\d+(\.\d*)?|\.\d+""").matches(s)) return MoneyParse.Error(InputError.AMOUNT_INVALID)
    val whole = s.substringBefore('.').ifEmpty { "0" }.trimStart('0').ifEmpty { "0" }
    val frac = s.substringAfter('.', "")
    if (frac.length > 2) return MoneyParse.Error(InputError.AMOUNT_TOO_MANY_DECIMALS)
    if (whole.length > 9) return MoneyParse.Error(InputError.AMOUNT_TOO_LARGE)
    val paisa = whole.toLong() * PAISA_PER_TAKA + frac.padEnd(2, '0').toLong()
    return checkAmount(paisa)?.let { MoneyParse.Error(it) } ?: MoneyParse.Ok(paisa)
}
