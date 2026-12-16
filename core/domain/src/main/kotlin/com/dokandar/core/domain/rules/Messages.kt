package com.dokandar.core.domain.rules

import com.dokandar.core.domain.model.PartyType

/**
 * One line of a receipt sent to a party (US-06, PRD "Messages sent to parties"). The lines are
 * written from the party's side, so the shop's দিলাম reads "আজ নিলেন" for a customer. The UI maps
 * each kind to a string resource for the party type and fills in [amount] (paisa, never negative).
 */
data class ReceiptLine(val kind: Kind, val amount: Long = 0) {
    enum class Kind {
        /** What the party owed before this entry: a customer's বাকি, a supplier's পাওনা. */
        PREVIOUS_DUE,

        /** What the party had paid ahead before this entry: a customer's জমা, our advance to a supplier. */
        PREVIOUS_ADVANCE,
        GAVE,
        GOT,
        BALANCE_DUE,
        BALANCE_ADVANCE,
        BALANCE_SETTLED,
    }
}

/** R-P1: the balance before an entry, given the balance after it. */
fun balanceBefore(balanceAfter: Long, gave: Long, got: Long): Long = balanceAfter - (got - gave)

/**
 * What a party owes, seen from their side: a customer owes on পাবো (negative balance), a supplier
 * is owed on দেবো (positive). Positive means they are owed or owe as the receipt's "বাকি / পাওনা".
 */
private fun dueFor(type: PartyType, balance: Long): Long = if (type == PartyType.CUSTOMER) -balance else balance

/**
 * US-06: the receipt's lines in order. A customer reads previous, নিলেন (our দিলাম), দিলেন (our
 * পেলাম), balance; a supplier reads previous, মাল পেলাম, টাকা দিলাম, balance. Lines with a zero
 * amount are left out, except the closing balance line, which always shows (settled at zero).
 */
fun receiptLines(type: PartyType, previous: Long, gave: Long, got: Long, balance: Long): List<ReceiptLine> {
    val lines = mutableListOf<ReceiptLine>()
    val before = dueFor(type, previous)
    when {
        before > 0 -> lines += ReceiptLine(ReceiptLine.Kind.PREVIOUS_DUE, before)
        before < 0 -> lines += ReceiptLine(ReceiptLine.Kind.PREVIOUS_ADVANCE, -before)
    }
    val gaveLine = ReceiptLine(ReceiptLine.Kind.GAVE, gave).takeIf { gave > 0 }
    val gotLine = ReceiptLine(ReceiptLine.Kind.GOT, got).takeIf { got > 0 }
    lines += if (type == PartyType.CUSTOMER) listOfNotNull(gaveLine, gotLine) else listOfNotNull(gotLine, gaveLine)
    val now = dueFor(type, balance)
    lines += when {
        now > 0 -> ReceiptLine(ReceiptLine.Kind.BALANCE_DUE, now)
        now < 0 -> ReceiptLine(ReceiptLine.Kind.BALANCE_ADVANCE, -now)
        else -> ReceiptLine(ReceiptLine.Kind.BALANCE_SETTLED)
    }
    return lines
}

/** F09: a তাগাদা asks for what a party owes us, so only a পাবো balance has an amount. */
fun reminderAmount(balance: Long): Long? = if (balance < 0) -balance else null

/**
 * Tech spec §Sharing: WhatsApp wants the number with the country code and no plus sign,
 * 01711000000 → 8801711000000. Null for anything that is not a saved BD mobile number.
 */
fun whatsAppNumber(phone: String?): String? = (phone?.let(::parsePhone) as? PhoneParse.Ok)?.phone?.let { "88$it" }

/** The number for an smsto: URI, 01711000000 as saved; null with no usable phone. */
fun smsNumber(phone: String?): String? = (phone?.let(::parsePhone) as? PhoneParse.Ok)?.phone
