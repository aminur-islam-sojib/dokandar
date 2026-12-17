package com.dokandar.core.domain.rules

import com.dokandar.core.domain.model.PartyBalance
import com.dokandar.core.domain.model.PartyType
import kotlin.math.abs

/** S04 chips: সব / কাস্টমার / সাপ্লায়ার. */
enum class PartyFilter { ALL, CUSTOMERS, SUPPLIERS }

/** S04 sort menu (US-04). RECENT is the default. */
enum class PartySort { RECENT, AMOUNT, NAME }

/** "কাস্টমার ১২ / সাপ্লায়ার ৩". */
data class PartyCounts(val customers: Int, val suppliers: Int)

fun partyCounts(parties: List<PartyBalance>): PartyCounts {
    val customers = parties.count { it.type == PartyType.CUSTOMER }
    return PartyCounts(customers = customers, suppliers = parties.size - customers)
}

/**
 * US-04 search: a party matches when its name contains the query (any case, Bangla or English
 * digits alike), or when the query holds digits and the party's phone contains them.
 * Spaces, dashes and a leading +88 or 88 (before 0) in the query are ignored for phone matching. A blank query matches all.
 */
fun matchesQuery(party: PartyBalance, query: String): Boolean {
    val q = asciiDigits(query.trim()).lowercase()
    if (q.isEmpty()) return true
    if (asciiDigits(party.name).lowercase().contains(q)) return true
    val phone = party.phone ?: return false
    val qDigits = phoneDigits(q) ?: return false
    return phone.filter { it.isAsciiDigit() }.contains(qDigits)
}

/** The S04 list: filter by chip and query, then sort. Ties fall back to name, then id, so order is stable. */
fun partyList(
    parties: List<PartyBalance>,
    query: String = "",
    filter: PartyFilter = PartyFilter.ALL,
    sort: PartySort = PartySort.RECENT,
): List<PartyBalance> {
    val byName = compareBy<PartyBalance>({ it.name.lowercase() }, { it.id })
    val comparator = when (sort) {
        PartySort.RECENT -> compareByDescending<PartyBalance> { it.lastActivity }.then(byName)
        PartySort.AMOUNT -> compareByDescending<PartyBalance> { abs(it.balance) }.then(byName)
        PartySort.NAME -> byName
    }
    return parties
        .filter {
            when (filter) {
                PartyFilter.ALL -> true
                PartyFilter.CUSTOMERS -> it.type == PartyType.CUSTOMER
                PartyFilter.SUPPLIERS -> it.type == PartyType.SUPPLIER
            }
        }
        .filter { matchesQuery(it, query) }
        .sortedWith(comparator)
}

private fun Char.isAsciiDigit() = this in '0'..'9'

internal fun asciiDigits(s: String): String = buildString(s.length) {
    s.forEach { c -> append(if (c in '০'..'৯') '0' + (c - '০') else c) }
}

/** Digits of a phone-like query, or null when it has other characters or no digits. */
private fun phoneDigits(q: String): String? {
    if (q.any { !it.isAsciiDigit() && it !in " -+" }) return null
    val digits = q.filter { it.isAsciiDigit() }
    if (digits.isEmpty()) return null
    return if (digits.startsWith("880")) digits.drop(2) else digits
}
