package com.dokandar.core.domain.rules

import com.dokandar.core.domain.rules.Calculator.KEY_BACKSPACE
import com.dokandar.core.domain.rules.Calculator.KEY_DOUBLE_ZERO
import com.dokandar.core.domain.rules.Calculator.KEY_EQUALS
import com.dokandar.core.domain.rules.Calculator.KEY_POINT
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculatorTest {
    private fun keys(vararg k: String): String = k.fold("") { e, key -> Calculator.press(e, key) }

    private fun type(s: String): String = keys(*s.map { it.toString() }.toTypedArray())

    private fun ok(paisa: Long) = CalcResult.Ok(paisa)

    @Test
    fun oneTwentyTimesFiveIsSixHundred() {
        // M3.2 done-when.
        val expr = type("120×5")
        assertEquals("120×5", expr)
        assertEquals(ok(60_000), Calculator.evaluate(expr))
        assertTrue(Calculator.hasOperator(expr))
    }

    @Test
    fun timesAndDivideComeBeforePlusAndMinus() {
        assertEquals(ok(20_000), Calculator.evaluate("100+20×5"))
        assertEquals(ok(9_000), Calculator.evaluate("100−20÷2"))
        assertEquals(ok(120_000), Calculator.evaluate("1000+200"))
        assertEquals(ok(0), Calculator.evaluate("500−500"))
    }

    @Test
    fun decimalsRoundHalfUpToThePaisaOnceAtTheEnd() {
        assertEquals(ok(33_33), Calculator.evaluate("100÷3"))
        assertEquals(ok(100_00), Calculator.evaluate("100÷3×3"))
        assertEquals(ok(66_67), Calculator.evaluate("200÷3"))
        assertEquals(ok(301_25), Calculator.evaluate("120.50×2.5"))
        assertEquals(ok(1), Calculator.evaluate("0.005×1"))
    }

    @Test
    fun badSumsAreRefused() {
        assertEquals(CalcResult.Error(InputError.DIVIDE_BY_ZERO), Calculator.evaluate("50÷0"))
        assertEquals(CalcResult.Error(InputError.AMOUNT_NEGATIVE), Calculator.evaluate("5−10"))
        assertEquals(CalcResult.Error(InputError.AMOUNT_TOO_LARGE), Calculator.evaluate("100000000×2"))
        assertEquals(ok(Limits.MAX_AMOUNT_PAISA), Calculator.evaluate("100000000"))
    }

    @Test
    fun trailingOperatorOrPointIsIgnoredWhileTyping() {
        assertEquals(CalcResult.Empty, Calculator.evaluate(""))
        assertEquals(ok(12_000), Calculator.evaluate("120×"))
        assertEquals(ok(12_000), Calculator.evaluate("120."))
        assertFalse(Calculator.hasOperator("120"))
    }

    @Test
    fun keypadNeverBuildsAnUnreadableExpression() {
        assertEquals("", type("×+"))
        assertEquals("12+", type("12×+"))
        assertEquals("12+", type("12.+"))
        assertEquals("0.5", keys(KEY_POINT, "5"))
        assertEquals("1.25", type("1.259"))
        assertEquals("1.2", type("1.2."))
        assertEquals("7", type("007"))
        assertEquals("5+0.", keys("5", "+", KEY_POINT))
        assertEquals("999999999", type("9999999999"))
    }

    @Test
    fun doubleZeroBackspaceAndEquals() {
        assertEquals("500", keys("5", KEY_DOUBLE_ZERO))
        assertEquals("", keys(KEY_DOUBLE_ZERO))
        assertEquals("5+", keys("5", "+", KEY_DOUBLE_ZERO))
        assertEquals("12", keys("1", "2", "3", KEY_BACKSPACE))
        assertEquals("", keys(KEY_BACKSPACE))
        assertEquals("600", keys("1", "2", "0", "×", "5", KEY_EQUALS))
        assertEquals("33.33", keys("1", "0", "0", "÷", "3", KEY_EQUALS))
        assertEquals("5÷0", keys("5", "÷", "0", KEY_EQUALS))
        assertEquals("", keys(KEY_EQUALS))
    }

    @Test
    fun plainShowsAmountsAsAnExpression() {
        assertEquals("600", Calculator.plain(60_000))
        assertEquals("120.50", Calculator.plain(12_050))
        assertEquals("0.05", Calculator.plain(5))
        assertEquals(ok(12_050), Calculator.evaluate(Calculator.plain(12_050)))
    }
}
