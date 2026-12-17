package com.dokandar.feature.stock.move

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshots.Snapshot
import androidx.lifecycle.SavedStateHandle
import com.dokandar.core.domain.model.MoveDirection
import com.dokandar.core.domain.model.StockMove
import com.dokandar.core.domain.rules.InputError
import com.dokandar.feature.stock.FakeBusinesses
import com.dokandar.feature.stock.FakeSettings
import com.dokandar.feature.stock.FakeStock
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private val TODAY = LocalDate(2026, 12, 16)
private val NOW = Instant.parse("2026-12-16T06:00:00Z").toEpochMilliseconds()

@OptIn(ExperimentalCoroutinesApi::class)
class StockMoveFormViewModelTest {
    private val stock = FakeStock()
    private lateinit var rice: String
    private lateinit var buyId: String
    private lateinit var saleId: String

    @Before
    fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun reset() = Dispatchers.resetMain()

    /** 20 bags for ৳1,200 on 15 Dec, 10 sold on 16 Dec: 10 bags worth ৳600. */
    private suspend fun riceDemo() {
        stock.ensureBuiltInUnits("demo")
        rice = stock.addProduct("demo", "মিনিকেট চাল", "u-বস্তা")
        stock.addMove("demo", StockMove("", rice, MoveDirection.IN, 20_000, 120_000, LocalDate(2026, 12, 15), 0))
        stock.addMove("demo", StockMove("", rice, MoveDirection.OUT, 10_000, null, TODAY, 0))
        buyId = stock.moves.value[0].id
        saleId = stock.moves.value[1].id
    }

    private fun form(moveId: String? = null, direction: MoveDirection? = null) = StockMoveFormViewModel(
        SavedStateHandle(
            buildMap {
                put("productId", rice)
                moveId?.let { put("moveId", it) }
                direction?.let { put("direction", it.name) }
            },
        ),
        stock,
        FakeBusinesses(),
        FakeSettings(),
    ) { NOW }

    private fun TextFieldState.type(text: String) = Snapshot.withMutableSnapshot { setTextAndPlaceCursorAtEnd(text) }

    @Test
    fun `US-18 a purchase updates the average and the value`() = runTest {
        riceDemo()
        val vm = form(direction = MoveDirection.IN)
        assertTrue(vm.state.value.stockIn)
        assertEquals("১০", vm.state.value.inStock)
        assertEquals("মিনিকেট চাল", vm.state.value.productName)
        vm.qty.type("১০")
        vm.cost.type("৮০০")
        assertEquals("৳৮০", vm.state.value.perUnit)
        assertEquals("৳১,৪০০", vm.state.value.afterValue) // ৳600 + ৳800 (R-S1)
        vm.note.type("প্রাণ থেকে এল")
        vm.save()
        vm.saved.first()
        val added = stock.moves.value.last()
        assertEquals(MoveDirection.IN, added.direction)
        assertEquals(10_000L, added.qtyMilli)
        assertEquals(80_000L, added.totalCost)
        assertEquals(TODAY, added.date)
        assertEquals("প্রাণ থেকে এল", added.note)
    }

    @Test
    fun `US-19 a sale shows the stock after it, at average cost`() = runTest {
        riceDemo()
        val vm = form(direction = MoveDirection.OUT)
        assertFalse(vm.state.value.stockIn)
        vm.qty.type("5")
        assertEquals("৫", vm.state.value.afterQty)
        assertEquals("৳৩০০", vm.state.value.afterValue)
        vm.save()
        vm.saved.first()
        assertEquals(null, stock.moves.value.last().totalCost)
        assertEquals(5_000L, stock.moves.value.last().qtyMilli)
    }

    @Test
    fun `M5_2 done-when R-S6 selling 11 of 10 bags is blocked`() = runTest {
        riceDemo()
        val vm = form(direction = MoveDirection.OUT)
        vm.qty.type("11")
        assertEquals("১০", vm.state.value.tooMuch)
        assertTrue(vm.state.value.blocked)
        vm.save()
        assertEquals(2, stock.moves.value.size)
        vm.qty.type("10")
        assertNull(vm.state.value.tooMuch)
        assertEquals("০", vm.state.value.afterQty)
    }

    @Test
    fun `R-S6 a sale dated before the purchase is blocked on its own date`() = runTest {
        riceDemo()
        val vm = form(direction = MoveDirection.OUT)
        vm.qty.type("1")
        vm.setDate(LocalDate(2026, 12, 14))
        assertEquals("০", vm.state.value.tooMuch)
        vm.setDate(LocalDate(2026, 12, 20)) // future: refused
        assertEquals(LocalDate(2026, 12, 14), vm.state.value.date)
    }

    @Test
    fun `M5_2 done-when an edit that breaks a later sale is refused`() = runTest {
        riceDemo()
        val vm = form(moveId = buyId)
        assertTrue(vm.state.value.editing)
        assertEquals("20", vm.qty.text.toString())
        assertEquals("1200", vm.cost.text.toString())
        vm.qty.type("8")
        assertEquals(LaterSaleUi("১৬ ডিসে", "৮"), vm.state.value.laterSale)
        vm.save()
        assertEquals(20_000L, stock.moves.value.first { it.id == buyId }.qtyMilli)

        vm.qty.type("12")
        vm.cost.type("720")
        assertNull(vm.state.value.laterSale)
        vm.save()
        vm.saved.first()
        assertEquals(12_000L, stock.moves.value.first { it.id == buyId }.qtyMilli)
    }

    @Test
    fun `R-S4 deleting a purchase a later sale needs is refused, deleting the sale works`() = runTest {
        riceDemo()
        val buy = form(moveId = buyId)
        buy.delete()
        assertEquals(LaterSaleUi("১৬ ডিসে", "০"), buy.state.value.deleteBlocked)
        assertEquals(2, stock.moves.value.size)
        buy.dismissDeleteBlocked()
        assertNull(buy.state.value.deleteBlocked)

        val sale = form(moveId = saleId)
        assertFalse(sale.state.value.stockIn)
        sale.delete()
        assertEquals(saleId, sale.deleted.first())
        assertEquals(listOf(buyId), stock.moves.value.map { it.id })
    }

    @Test
    fun `a purchase needs its cost and a quantity, errors after save`() = runTest {
        riceDemo()
        val vm = form(direction = MoveDirection.IN)
        assertNull(vm.state.value.qtyError)
        assertNull(vm.state.value.costError)
        vm.save()
        assertEquals(InputError.QTY_INVALID, vm.state.value.qtyError)
        assertEquals(InputError.COST_MISSING, vm.state.value.costError)
        vm.qty.type("1.2345")
        assertEquals(InputError.QTY_TOO_MANY_DECIMALS, vm.state.value.qtyError)
        vm.setStockIn(false)
        assertNull(vm.state.value.costError)
        assertEquals(2, stock.moves.value.size)
    }
}
