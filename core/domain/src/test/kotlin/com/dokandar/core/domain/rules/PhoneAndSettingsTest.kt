package com.dokandar.core.domain.rules

import com.dokandar.core.domain.model.AppLanguage
import com.dokandar.core.domain.model.DigitsMode
import com.dokandar.core.domain.model.useBanglaDigits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneAndSettingsTest {
    @Test
    fun `US-01 phone is optional`() {
        assertEquals(PhoneParse.Empty, parsePhone(""))
        assertEquals(PhoneParse.Empty, parsePhone("  - "))
    }

    @Test
    fun `US-01 phone is 11 digits starting with 01, in either digit set`() {
        assertEquals(PhoneParse.Ok("01711000000"), parsePhone("01711000000"))
        assertEquals(PhoneParse.Ok("01711000000"), parsePhone("০১৭১১-০০০০০০"))
        assertEquals(PhoneParse.Ok("01711000000"), parsePhone("+880 1711 000000"))
        assertEquals(PhoneParse.Ok("01711000000"), parsePhone("8801711000000"))
    }

    @Test
    fun `US-01 wrong phones are refused`() {
        listOf("0171100000", "017110000000", "02711000000", "11711000000", "0171100000a", "+১২৩").forEach {
            assertEquals(it, PhoneParse.Invalid, parsePhone(it))
        }
    }

    @Test
    fun `US-01 shop name is 1 to 60 characters`() {
        assertEquals(InputError.NAME_EMPTY, checkName("   "))
        assertEquals(null, checkName("সজীব স্টোর"))
        assertEquals(null, checkName("ক".repeat(60)))
        assertEquals(InputError.NAME_TOO_LONG, checkName("ক".repeat(61)))
    }

    @Test
    fun `US-26 digits follow the language unless always English`() {
        assertTrue(useBanglaDigits(AppLanguage.BANGLA, DigitsMode.FOLLOW_LANGUAGE))
        assertFalse(useBanglaDigits(AppLanguage.BANGLA, DigitsMode.ENGLISH))
        assertFalse(useBanglaDigits(AppLanguage.ENGLISH, DigitsMode.FOLLOW_LANGUAGE))
        assertFalse(useBanglaDigits(AppLanguage.ENGLISH, DigitsMode.ENGLISH))
    }
}
