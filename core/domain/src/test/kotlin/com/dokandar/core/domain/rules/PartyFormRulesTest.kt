package com.dokandar.core.domain.rules

import com.dokandar.core.domain.model.BalanceSide
import com.dokandar.core.domain.model.PartyType
import org.junit.Assert.assertEquals
import org.junit.Test

class PartyFormRulesTest {
    @Test
    fun moneyReadsBanglaEnglishCommasAndTakaSign() {
        assertEquals(MoneyParse.Ok(45_000), parseMoney("450"))
        assertEquals(MoneyParse.Ok(45_050), parseMoney("৪৫০.৫০"))
        assertEquals(MoneyParse.Ok(45_050), parseMoney("৪৫০.৫"))
        assertEquals(MoneyParse.Ok(120_000), parseMoney("৳১,২০০"))
        assertEquals(MoneyParse.Ok(50), parseMoney(".50"))
        assertEquals(MoneyParse.Ok(0), parseMoney("0"))
        assertEquals(MoneyParse.Ok(10_000_000_000), parseMoney("10,00,00,000"))
    }

    @Test
    fun moneyRefusesBadInput() {
        assertEquals(MoneyParse.Empty, parseMoney(""))
        assertEquals(MoneyParse.Empty, parseMoney(" ৳ "))
        assertEquals(MoneyParse.Error(InputError.AMOUNT_INVALID), parseMoney("-5"))
        assertEquals(MoneyParse.Error(InputError.AMOUNT_INVALID), parseMoney("12a"))
        assertEquals(MoneyParse.Error(InputError.AMOUNT_INVALID), parseMoney("1.2.3"))
        assertEquals(MoneyParse.Error(InputError.AMOUNT_TOO_MANY_DECIMALS), parseMoney("1.234"))
        assertEquals(MoneyParse.Error(InputError.AMOUNT_TOO_LARGE), parseMoney("100000000.01"))
        assertEquals(MoneyParse.Error(InputError.AMOUNT_TOO_LARGE), parseMoney("9999999999"))
    }

    @Test
    fun openingSidePresetByTypeAndSigned() {
        assertEquals(BalanceSide.PABO, defaultOpeningSide(PartyType.CUSTOMER))
        assertEquals(BalanceSide.DEBO, defaultOpeningSide(PartyType.SUPPLIER))
        // Report example: সাদিক opening পাবো ৳500 is stored as −50,000 paisa.
        assertEquals(-50_000L, signedOpening(50_000, BalanceSide.PABO))
        assertEquals(10_000L, signedOpening(10_000, BalanceSide.DEBO))
        assertEquals(BalanceSide.PABO, sideOf(signedOpening(50_000, BalanceSide.PABO)))
        assertEquals(defaultOpeningSign(PartyType.CUSTOMER), signedOpening(1, defaultOpeningSide(PartyType.CUSTOMER)))
        assertEquals(defaultOpeningSign(PartyType.SUPPLIER), signedOpening(1, defaultOpeningSide(PartyType.SUPPLIER)))
    }
}
