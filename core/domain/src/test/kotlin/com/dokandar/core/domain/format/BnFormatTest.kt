package com.dokandar.core.domain.format

import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class BnFormatTest {
    @Test
    fun `R-M2 ledger shows two decimals, card drops whole-taka decimals`() {
        assertEquals("৳১,২০০.০০", BnFormat.money(120_000, alwaysDecimals = true))
        assertEquals("৳১২,৩৪,৫৬৭", BnFormat.money(1_234_567L * 100))
    }

    @Test
    fun `R-M2 card keeps paisa when there are some`() {
        assertEquals("৳১২.৫০", BnFormat.money(1_250))
        assertEquals("৳০.০৫", BnFormat.money(5))
        assertEquals("৳০", BnFormat.money(0))
    }

    @Test
    fun `R-M2 sign is never shown`() {
        assertEquals("৳৩০০", BnFormat.money(-30_000))
    }

    @Test
    fun `English digits setting`() {
        assertEquals("৳1,200.00", BnFormat.money(120_000, bangla = false, alwaysDecimals = true))
        assertEquals("৳10,00,00,000", BnFormat.money(10_000_000_000, bangla = false))
    }

    @Test
    fun `lakh grouping`() {
        assertEquals("0", BnFormat.groupLakh(0))
        assertEquals("999", BnFormat.groupLakh(999))
        assertEquals("1,000", BnFormat.groupLakh(1_000))
        assertEquals("99,999", BnFormat.groupLakh(99_999))
        assertEquals("1,00,000", BnFormat.groupLakh(100_000))
        assertEquals("12,34,567", BnFormat.groupLakh(1_234_567))
        assertEquals("10,00,00,000", BnFormat.groupLakh(100_000_000))
    }

    @Test
    fun `quantities`() {
        assertEquals("২.৫", BnFormat.quantity(2_500))
        assertEquals("১০", BnFormat.quantity(10_000))
        assertEquals("০.০০৫", BnFormat.quantity(5))
        assertEquals("1,00,000.25", BnFormat.quantity(100_000_250, bangla = false))
    }

    @Test
    fun `dates`() {
        assertEquals("১৫ ডিসেম্বর, ২০২৬", BnFormat.date(LocalDate(2026, 12, 15)))
        assertEquals("1 January, 2027", BnFormat.date(LocalDate(2027, 1, 1), bangla = false))
        assertEquals("১৫ ডিসে", BnFormat.shortDate(LocalDate(2026, 12, 15)))
        assertEquals("৩ জুলাই", BnFormat.shortDate(LocalDate(2026, 7, 3)))
        assertEquals("3 Jul", BnFormat.shortDate(LocalDate(2026, 7, 3), bangla = false))
    }
}

class BnFormatTimeAndPhoneTest {
    @Test
    fun partsOfTheDay() {
        assertEquals("সকাল ১১:০০", BnFormat.time(11, 0))
        assertEquals("দুপুর ১২:০৫", BnFormat.time(12, 5))
        assertEquals("বিকাল ৪:১০", BnFormat.time(16, 10))
        assertEquals("সন্ধ্যা ৬:৩০", BnFormat.time(18, 30))
        assertEquals("রাত ৯:১৫", BnFormat.time(21, 15))
        assertEquals("রাত ১২:০০", BnFormat.time(0, 0))
        assertEquals("রাত ৪:৫৯", BnFormat.time(4, 59))
        assertEquals("সকাল ৫:০০", BnFormat.time(5, 0))
        assertEquals("4:10 pm", BnFormat.time(16, 10, bangla = false))
        assertEquals("12:00 am", BnFormat.time(0, 0, bangla = false))
        assertEquals("12:30 pm", BnFormat.time(12, 30, bangla = false))
    }

    @Test
    fun phoneGroups() {
        assertEquals("০১৭১১-০০০০০০", BnFormat.phone("01711000000"))
        assertEquals("01711-000000", BnFormat.phone("01711000000", bangla = false))
        assertEquals("+1 555", BnFormat.phone("+1 555", bangla = false))
    }

    @Test
    fun dayMonthWeekdayForTheDateSwitcher() {
        assertEquals("১৫ ডিসেম্বর, মঙ্গলবার", BnFormat.dayMonthWeekday(LocalDate(2026, 12, 15)))
        assertEquals("15 December, Tuesday", BnFormat.dayMonthWeekday(LocalDate(2026, 12, 15), bangla = false))
        assertEquals("২০ ডিসেম্বর, রবিবার", BnFormat.dayMonthWeekday(LocalDate(2026, 12, 20)))
    }
}
