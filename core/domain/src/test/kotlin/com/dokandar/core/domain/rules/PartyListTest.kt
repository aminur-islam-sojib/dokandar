package com.dokandar.core.domain.rules

import com.dokandar.core.domain.dec
import com.dokandar.core.domain.format.BnFormat
import com.dokandar.core.domain.model.PartyBalance
import com.dokandar.core.domain.model.PartyType
import com.dokandar.core.domain.repository.InMemoryPrivacyState
import com.dokandar.core.domain.tk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PartyListTest {
    private fun p(
        id: String,
        name: String,
        type: PartyType = PartyType.CUSTOMER,
        phone: String? = null,
        balance: Long = 0,
        last: Long = 0,
    ) = PartyBalance(id, type, name, phone, balance, last)

    private val pran = p("1", "প্রাণ", PartyType.SUPPLIER, "01000000001", tk(300), last = 40)
    private val rahim = p("2", "রহিম", phone = "01711000000", balance = tk(-1200), last = 30)
    private val sadik = p("3", "সাদিক", phone = null, balance = tk(-450), last = 20)
    private val karim = p("4", "Karim 2", phone = "01000000004", balance = 0, last = 10)
    private val all = listOf(karim, sadik, pran, rahim)

    @Test
    fun defaultIsAllByLatestActivity() {
        assertEquals(listOf(pran, rahim, sadik, karim), partyList(all))
    }

    @Test
    fun chipsFilterByType() {
        assertEquals(listOf(rahim, sadik, karim), partyList(all, filter = PartyFilter.CUSTOMERS))
        assertEquals(listOf(pran), partyList(all, filter = PartyFilter.SUPPLIERS))
    }

    @Test
    fun sortByAmountUsesTheSizeEitherWay() {
        assertEquals(listOf(rahim, sadik, pran, karim), partyList(all, sort = PartySort.AMOUNT))
    }

    @Test
    fun sortByNameIgnoresCase() {
        val list = partyList(all + p("5", "abul"), sort = PartySort.NAME).map { it.name }
        assertEquals(listOf("abul", "Karim 2", "প্রাণ", "রহিম", "সাদিক"), list)
    }

    @Test
    fun nameSearchIsCaseInsensitiveAndPartial() {
        assertEquals(listOf(sadik), partyList(all, query = "সাদ"))
        assertEquals(listOf(karim), partyList(all, query = "  kar "))
        assertEquals(listOf(karim), partyList(all, query = "karim ২"))
    }

    @Test
    fun phoneSearchTakesBanglaOrEnglishDigits() {
        assertEquals(listOf(rahim), partyList(all, query = "01711"))
        assertEquals(listOf(rahim), partyList(all, query = "০১৭১১"))
        assertEquals(listOf(rahim), partyList(all, query = "+880 1711-000"))
        assertEquals(listOf(rahim), partyList(all, query = "8801711"))
        assertEquals(listOf(pran, karim), partyList(all, query = "0100000000"))
    }

    @Test
    fun searchCombinesWithChip() {
        assertEquals(listOf(karim), partyList(all, query = "01000", filter = PartyFilter.CUSTOMERS))
        assertTrue(partyList(all, query = "রহিম", filter = PartyFilter.SUPPLIERS).isEmpty())
    }

    @Test
    fun noPhoneOrNonDigitQueryDoesNotMatchPhones() {
        assertFalse(matchesQuery(sadik, "017"))
        assertFalse(matchesQuery(rahim, "017x"))
        assertTrue(matchesQuery(rahim, ""))
    }

    @Test
    fun countsSplitByType() {
        assertEquals(PartyCounts(customers = 3, suppliers = 1), partyCounts(all))
    }

    @Test
    fun headerDate() {
        assertEquals("১৫ ডিসেম্বর", BnFormat.dayMonth(dec(15)))
        assertEquals("15 December", BnFormat.dayMonth(dec(15), bangla = false))
    }

    @Test
    fun privacyToggles() {
        val privacy = InMemoryPrivacyState()
        assertFalse(privacy.hidden.value)
        privacy.toggle()
        assertTrue(privacy.hidden.value)
        privacy.toggle()
        assertFalse(privacy.hidden.value)
    }
}
