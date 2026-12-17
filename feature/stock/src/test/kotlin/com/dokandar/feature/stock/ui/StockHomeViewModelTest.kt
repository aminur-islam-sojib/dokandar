package com.dokandar.feature.stock.ui

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshots.Snapshot
import com.dokandar.core.domain.model.MoveDirection
import com.dokandar.core.domain.model.StockMove
import com.dokandar.core.domain.repository.InMemoryPrivacyState
import com.dokandar.feature.stock.FakeBusinesses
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StockHomeViewModelTest {
    private val stock = FakeStock()
    private val privacy = InMemoryPrivacyState()

    @Before
    fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun reset() = Dispatchers.resetMain()

    private suspend fun shop() {
        stock.ensureBuiltInUnits("demo")
        val bag = stock.addProduct("demo", "চাউল", "u-বস্তা")
        val kg = stock.addProduct("demo", "ডাল", "u-কেজি")
        stock.addProduct("demo", "চিনি", "u-কেজি")
        fun move(p: String, dir: MoveDirection, qty: Long, cost: Long?, day: Int) =
            StockMove("", p, dir, qty, cost, LocalDate(2026, 12, day), 0)
        stock.addMove("demo", move(bag, MoveDirection.IN, 20_000, 120_000, 15)) // 20 bags for ৳1,200
        stock.addMove("demo", move(bag, MoveDirection.OUT, 10_000, null, 16)) // 10 sold: ৳600 left
        stock.addMove("demo", move(kg, MoveDirection.IN, 15_000, 165_000, 12))
    }

    private fun TestScope.home(): StockHomeViewModel {
        val vm = StockHomeViewModel(stock, FakeBusinesses(), FakeSettings(), privacy)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        return vm
    }

    private fun StockHomeViewModel.ready() = state.value as StockUiState.Ready

    @Test
    fun `M5_1 done-when list shows quantity, unit and value, and the total stock value`() = runTest {
        shop()
        val s = home().ready()
        assertEquals("৳২,২৫০", s.total) // ৳600 + ৳1,650 (R-S3)
        assertEquals("৩", s.count)
        assertEquals(listOf("চাউল", "চিনি", "ডাল"), s.rows.map { it.name })
        val rice = s.rows.first()
        assertEquals("১০", rice.quantity)
        assertEquals("বস্তা", rice.unit)
        assertEquals("৳৬০০", rice.value)
        assertEquals(LastMoveUi(stockIn = false, date = "১৬ ডিসে"), rice.lastMove)
        assertEquals(LastMoveUi(stockIn = true, date = "১২ ডিসে"), s.rows.last().lastMove)
    }

    @Test
    fun `US-20 a product with nothing in stock is out of stock`() = runTest {
        shop()
        val sugar = home().ready().rows.single { it.name == "চিনি" }
        assertTrue(sugar.outOfStock)
        assertNull(sugar.lastMove)
        assertFalse(home().ready().rows.single { it.name == "চাউল" }.outOfStock)
    }

    @Test
    fun `US-20 search filters the rows but not the total`() = runTest {
        shop()
        val vm = home()
        Snapshot.withMutableSnapshot { vm.query.setTextAndPlaceCursorAtEnd("ডা") }
        val s = vm.ready()
        assertEquals(listOf("ডাল"), s.rows.map { it.name })
        assertEquals("৳২,২৫০", s.total)
        Snapshot.withMutableSnapshot { vm.query.setTextAndPlaceCursorAtEnd(" তেল ") }
        assertTrue(vm.ready().rows.isEmpty())
        assertEquals("তেল", vm.ready().query)
        assertTrue(vm.ready().hasProducts)
    }

    @Test
    fun `an empty shop has no products and a zero total`() = runTest {
        val s = home().ready()
        assertFalse(s.hasProducts)
        assertEquals("৳০", s.total)
        assertEquals("০", s.count)
    }

    @Test
    fun `F14 the eye hides amounts on every tab`() = runTest {
        shop()
        val vm = home()
        assertFalse(vm.ready().amountsHidden)
        vm.toggleAmounts()
        assertTrue(vm.ready().amountsHidden)
        assertTrue(privacy.hidden.value)
    }
}
