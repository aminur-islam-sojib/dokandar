package com.dokandar.feature.khata.share

import android.content.res.Resources
import com.dokandar.core.domain.format.BnFormat
import com.dokandar.core.domain.model.PartyType
import com.dokandar.core.domain.rules.ReceiptLine
import com.dokandar.core.domain.rules.ReceiptLine.Kind
import com.dokandar.core.domain.rules.receiptLines
import com.dokandar.feature.khata.R

/** What a receipt message says (US-06). Amounts are paisa with the shop's signs (R-P1). */
data class ReceiptFacts(
    val shop: String,
    /** "১৬ ডিসেম্বর, ২০২৬". */
    val date: String,
    /** "বিকাল ৪:১০". */
    val time: String,
    val name: String,
    val type: PartyType,
    val previous: Long,
    val gave: Long,
    val got: Long,
    val balance: Long,
    val bangla: Boolean,
)

/** Each receipt line's words: the customer's version, then the supplier's. */
private val LINE_TEXT: Map<Kind, Pair<Int, Int>> = mapOf(
    Kind.PREVIOUS_DUE to (R.string.msg_customer_previous_due to R.string.msg_supplier_previous_due),
    Kind.PREVIOUS_ADVANCE to (R.string.msg_customer_previous_advance to R.string.msg_supplier_previous_advance),
    Kind.GAVE to (R.string.msg_customer_gave to R.string.msg_supplier_gave),
    Kind.GOT to (R.string.msg_customer_got to R.string.msg_supplier_got),
    Kind.BALANCE_DUE to (R.string.msg_customer_balance_due to R.string.msg_supplier_balance_due),
    Kind.BALANCE_ADVANCE to (R.string.msg_customer_balance_advance to R.string.msg_supplier_balance_advance),
    Kind.BALANCE_SETTLED to (R.string.msg_customer_settled to R.string.msg_supplier_settled),
)

/**
 * PRD "Messages sent to parties": the receipt text for WhatsApp and SMS, written from the
 * party's side. Which lines appear comes from [receiptLines]; the words from string resources.
 */
fun receiptMessage(res: Resources, f: ReceiptFacts): String {
    val customer = f.type == PartyType.CUSTOMER
    fun line(kind: Kind): Int = LINE_TEXT.getValue(kind).let { (c, sup) -> if (customer) c else sup }
    val body = receiptLines(f.type, f.previous, f.gave, f.got, f.balance).map {
        if (it.kind == Kind.BALANCE_SETTLED) {
            res.getString(line(it.kind))
        } else {
            res.getString(line(it.kind), BnFormat.money(it.amount, f.bangla))
        }
    }
    return buildList {
        add(f.shop)
        add(res.getString(R.string.msg_when, f.date, f.time))
        add(res.getString(if (customer) R.string.msg_header_customer else R.string.msg_header_supplier, f.name))
        addAll(body)
        // The PRD's supplier receipt has no closing thanks.
        if (customer) add(res.getString(R.string.msg_thanks))
    }.joinToString("\n")
}

/**
 * US-11 তাগাদা: the reminder for a party who owes [amount] paisa. The bKash/Nagad line appears
 * only when the shop profile has a number, which stays in English digits so it can be copied
 * into a payment app.
 */
fun reminderMessage(
    res: Resources,
    name: String,
    shop: String,
    amount: Long,
    paymentNumber: String?,
    bangla: Boolean,
): String = buildList {
    add(res.getString(R.string.msg_reminder, name, shop, BnFormat.money(amount, bangla)))
    paymentNumber?.takeIf { it.isNotBlank() }?.let { add(res.getString(R.string.msg_reminder_payment, it)) }
    add(res.getString(R.string.msg_thanks))
}.joinToString("\n")
