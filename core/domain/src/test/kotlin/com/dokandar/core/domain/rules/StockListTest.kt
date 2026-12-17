package com.dokandar.core.domain.rules

import com.dokandar.core.domain.model.BUILT_IN_UNITS
import com.dokandar.core.domain.model.Product
import com.dokandar.core.domain.model.ProductStock
import com.dokandar.core.domain.model.StockState
import com.dokandar.core.domain.tk
import com.dokandar.core.domain.units
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StockListTest {
    private fun product(id: String, name: String, unitId: String = "bag") =
        Product(id, name, unitName = "বস্তা", unitId = unitId)

    private fun stock(id: String, name: String, qty: Long = 0, value: Long = 0) =
        ProductStock(product(id, name), StockState(qty, value))

    @Test
    fun `US-17 thirteen built-in units in the order of the picker`() {
        assertEquals(13, BUILT_IN_UNITS.size)
        assertEquals(listOf("কেজি", "গ্রাম", "লিটার"), BUILT_IN_UNITS.take(3))
        assertEquals("ফুট", BUILT_IN_UNITS.last())
        assertEquals(BUILT_IN_UNITS.size, BUILT_IN_UNITS.toSet().size)
    }

    @Test
    fun `US-20 search matches part of the name in any case and either digits`() {
        assertTrue(matchesProduct("মিনিকেট চাল", "চাল"))
        assertTrue(matchesProduct("Lux Soap", "lux"))
        assertTrue(matchesProduct("কোক ২৫০ মিলি", "250"))
        assertTrue(matchesProduct("Coke 250ml", "২৫০"))
        assertTrue(matchesProduct("ডাল", "  "))
        assertFalse(matchesProduct("ডাল", "চাল"))
    }

    @Test
    fun `S13 list is filtered and sorted by name`() {
        val list = listOf(stock("3", "সয়াবিন তেল"), stock("1", "ডাল"), stock("2", "চাউল"), stock("0", "ডাল"))
        assertEquals(listOf("2", "0", "1", "3"), stockList(list).map { it.product.id })
        assertEquals(listOf("0", "1"), stockList(list, "ডাল").map { it.product.id })
        assertEquals(emptyList<String>(), stockList(list, "চিনি").map { it.product.id })
    }

    @Test
    fun `R-S3 total stock value is the sum of the listed products`() {
        val list = listOf(stock("1", "চাউল", units(10), tk(600)), stock("2", "ডাল", units(15), tk(1_650)))
        assertEquals(tk(2_250), totalStockValue(list.map { it.state }))
    }

    @Test
    fun `US-17 same name and unit is a duplicate, ignoring case, spaces and the product being edited`() {
        val products = listOf(product("1", "Chal"), product("2", "ডাল", unitId = "kg"))
        assertTrue(isDuplicateProduct(products, " chal ", "bag"))
        assertFalse(isDuplicateProduct(products, "chal", "kg"))
        assertFalse(isDuplicateProduct(products, "chal", "bag", exceptId = "1"))
        assertFalse(isDuplicateProduct(products, "chal", null))
        assertFalse(isDuplicateProduct(products, " ", "bag"))
        assertTrue(isDuplicateProduct(products, "ডাল", "kg", exceptId = "1"))
    }

    @Test
    fun `US-17 opening stock is optional`() {
        assertEquals(OpeningStock.None, parseOpeningStock("", ""))
        assertEquals(OpeningStock.None, parseOpeningStock(" ", " "))
    }

    @Test
    fun `US-17 opening stock 20 bags for 1200 taka`() {
        assertEquals(OpeningStock.Ok(units(20), tk(1_200)), parseOpeningStock("২০", "৳১,২০০"))
        assertEquals(OpeningStock.Ok(2_500, 12_550), parseOpeningStock("2.5", "125.50"))
    }

    @Test
    fun `US-17 quantity and cost need each other`() {
        assertEquals(
            OpeningStock.Error(OpeningField.COST, InputError.COST_MISSING),
            parseOpeningStock("20", ""),
        )
        assertEquals(
            OpeningStock.Error(OpeningField.QTY, InputError.QTY_INVALID),
            parseOpeningStock("", "1200"),
        )
    }

    @Test
    fun `US-18 R-S5 R-L1 bad quantities and costs are refused`() {
        assertEquals(OpeningStock.Error(OpeningField.QTY, InputError.QTY_ZERO), parseOpeningStock("0", "10"))
        assertEquals(
            OpeningStock.Error(OpeningField.QTY, InputError.QTY_TOO_MANY_DECIMALS),
            parseOpeningStock("1.2345", "10"),
        )
        assertEquals(OpeningStock.Error(OpeningField.QTY, InputError.QTY_INVALID), parseOpeningStock("abc", "10"))
        assertEquals(OpeningStock.Error(OpeningField.COST, InputError.AMOUNT_ZERO), parseOpeningStock("5", "0"))
        assertEquals(
            OpeningStock.Error(OpeningField.COST, InputError.AMOUNT_INVALID),
            parseOpeningStock("5", "-10"),
        )
        assertEquals(
            OpeningStock.Error(OpeningField.COST, InputError.AMOUNT_TOO_LARGE),
            parseOpeningStock("5", "2000000000"),
        )
    }
}
