package com.dokandar.feature.stock.ledger

import androidx.lifecycle.SavedStateHandle
import com.dokandar.core.domain.model.MoveDirection
import com.dokandar.core.domain.model.StockMove
import com.dokandar.feature.stock.FakeSettings
import com.dokandar.feature.stock.FakeStock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProductLedgerViewModelTest {
    private val stock = FakeStock()
    private lateinit var rice: String

    @Before
    fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun reset() = Dispatchers.resetMain()

    private suspend fun riceDemo() {
        stock.ensureBuiltInUnits("demo")
        rice = stock.addProduct("demo", "মিনিকেট চাল", "u-বস্তা")
        stock.addMove("demo", StockMove("", rice, MoveDirection.IN, 20_000, 120_000, LocalDate(2026, 12, 15), 0))
        stock.addMove(
            "demo",
            StockMove("", rice, MoveDirection.OUT, 10_000, null, LocalDate(2026, 12, 16), 0, note = "ক্যাশে বেচা"),
        )
    }

    private fun TestScope.ledger(): ProductLedgerViewModel {
        val vm = ProductLedgerViewModel(SavedStateHandle(mapOf("productId" to rice)), stock, FakeSettings())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        return vm
    }

    private fun ProductLedgerViewModel.ready() = state.value as ProductLedgerUiState.Ready

    @Test
    fun `M5_2 done-when the rice demo shows 10 bags worth 600`() = runTest {
        riceDemo()
        val s = ledger().ready()
        assertEquals("মিনিকেট চাল", s.name)
        assertEquals("বস্তা", s.unit)
        assertEquals("১০", s.qty)
        assertEquals("৳৬০০", s.value)
        assertEquals("৳৬০", s.average)
        assertEquals("২০", s.bought)
        assertEquals("১০", s.sold)
    }

    @Test
    fun `US-20 moves newest first with the stock after each and the cost of purchases`() = runTest {
        riceDemo()
        val lines = ledger().ready().lines
        assertEquals(listOf(false, true), lines.map { it.stockIn })
        assertEquals(listOf("১০", "২০"), lines.map { it.after })
        assertEquals("ক্যাশে বেচা", lines[0].note)
        assertNull(lines[0].cost)
        assertEquals("৳১,২০০", lines[1].cost)
        assertEquals(true, lines[1].dateTime.startsWith("১৫ ডিসে · "))
    }

    @Test
    fun `R-S4 a backdated purchase recomputes every later line`() = runTest {
        riceDemo()
        val vm = ledger()
        stock.addMove("demo", StockMove("", rice, MoveDirection.IN, 5_000, 40_000, LocalDate(2026, 12, 14), 0))
        val s = vm.ready()
        assertEquals(listOf("১৫", "২৫", "৫"), s.lines.map { it.after })
        assertEquals("৳৯৬০", s.value) // 25 bags for ৳1,600, 10 out at ৳64
    }

    @Test
    fun `undo brings a deleted move back`() = runTest {
        riceDemo()
        val vm = ledger()
        val sale = vm.ready().lines.first().id
        stock.deleteMove(sale)
        assertEquals("২০", vm.ready().qty)
        vm.restoreMove(sale)
        assertEquals("১০", vm.ready().qty)
    }

    @Test
    fun `a deleted product closes the ledger`() = runTest {
        riceDemo()
        val vm = ledger()
        stock.deleteProduct(rice)
        assertEquals(ProductLedgerUiState.Gone, vm.state.value)
    }
}
