package com.dokandar.feature.stock.product

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshots.Snapshot
import androidx.lifecycle.SavedStateHandle
import com.dokandar.core.domain.model.MoveDirection
import com.dokandar.core.domain.rules.InputError
import com.dokandar.feature.stock.FakeBusinesses
import com.dokandar.feature.stock.FakeSettings
import com.dokandar.feature.stock.FakeStock
import com.dokandar.feature.stock.FakeTransactions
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

private val NOW = Instant.parse("2026-12-16T06:00:00Z").toEpochMilliseconds()

@OptIn(ExperimentalCoroutinesApi::class)
class ProductFormViewModelTest {
    private val stock = FakeStock()
    private val transactions = FakeTransactions()

    @Before
    fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun reset() = Dispatchers.resetMain()

    private fun form(productId: String? = null) = ProductFormViewModel(
        SavedStateHandle(buildMap { productId?.let { put("productId", it) } }),
        stock,
        transactions,
        FakeBusinesses(),
        FakeSettings(),
    ) { NOW }

    private fun TextFieldState.type(text: String) = Snapshot.withMutableSnapshot { setTextAndPlaceCursorAtEnd(text) }

    @Test
    fun `US-17 opening stock is saved as the first stock-in, in one transaction`() = runTest {
        val vm = form()
        assertTrue(vm.state.value.ready)
        assertEquals(1, stock.ensured)
        assertEquals(13, vm.state.value.units.size)
        vm.name.type(" চাউল ")
        vm.pickUnit("u-বস্তা")
        vm.qty.type("২০")
        vm.cost.type("১,২০০")
        assertEquals("৳৬০", vm.state.value.average) // US-18: ৳60 a bag
        vm.save()

        val id = vm.saved.first()
        val product = stock.products.value.single()
        assertEquals(id, product.id)
        assertEquals("চাউল", product.name)
        assertEquals("বস্তা", product.unitName)
        val move = stock.moves.value.single()
        assertEquals(MoveDirection.IN, move.direction)
        assertEquals(20_000L, move.qtyMilli)
        assertEquals(120_000L, move.totalCost)
        assertEquals(LocalDate(2026, 12, 16), move.date)
        assertEquals(1, transactions.runs)
    }

    @Test
    fun `opening stock is optional`() = runTest {
        val vm = form()
        vm.name.type("ডাল")
        vm.pickUnit("u-কেজি")
        assertNull(vm.state.value.average)
        vm.save()
        vm.saved.first()
        assertEquals(1, stock.products.value.size)
        assertTrue(stock.moves.value.isEmpty())
    }

    @Test
    fun `US-17 a name and a unit are needed, and errors show only after save`() = runTest {
        val vm = form()
        assertNull(vm.state.value.nameError)
        assertFalse(vm.state.value.unitMissing)
        vm.save()
        assertEquals(InputError.NAME_EMPTY, vm.state.value.nameError)
        assertTrue(vm.state.value.unitMissing)
        assertTrue(stock.products.value.isEmpty())

        vm.name.type("x".repeat(61))
        assertEquals(InputError.NAME_TOO_LONG, vm.state.value.nameError)
        vm.name.type("চিনি")
        vm.pickUnit("u-কেজি")
        assertNull(vm.state.value.nameError)
        assertFalse(vm.state.value.unitMissing)
    }

    @Test
    fun `a quantity needs its cost, and a cost its quantity`() = runTest {
        val vm = form()
        vm.name.type("চিনি")
        vm.pickUnit("u-কেজি")
        vm.qty.type("৫")
        vm.save()
        assertEquals(InputError.COST_MISSING, vm.state.value.costError)
        assertNull(vm.state.value.qtyError)
        vm.qty.type("")
        vm.cost.type("500")
        assertEquals(InputError.QTY_INVALID, vm.state.value.qtyError)
        vm.qty.type("2.5")
        vm.cost.type("0")
        assertEquals(InputError.AMOUNT_ZERO, vm.state.value.costError)
        assertTrue(stock.products.value.isEmpty())
    }

    @Test
    fun `US-17 the same name and unit warns, and still saves`() = runTest {
        stock.ensureBuiltInUnits("demo")
        stock.addProduct("demo", "Chal", "u-বস্তা")
        val vm = form()
        vm.name.type("chal ")
        assertFalse(vm.state.value.duplicate)
        vm.pickUnit("u-বস্তা")
        assertTrue(vm.state.value.duplicate)
        vm.pickUnit("u-কেজি")
        assertFalse(vm.state.value.duplicate)
        vm.pickUnit("u-বস্তা")
        vm.save()
        vm.saved.first()
        assertEquals(2, stock.products.value.size)
    }

    @Test
    fun `US-17 a new unit is added for every product and picked`() = runTest {
        val vm = form()
        assertFalse(vm.addUnit("  "))
        assertFalse(vm.addUnit("x".repeat(21)))
        assertTrue(vm.addUnit(" হালি "))
        val unit = vm.state.value.unit
        assertEquals("হালি", unit?.name)
        assertFalse(unit!!.builtIn)
        assertEquals("হালি", vm.state.value.units.last().name)
    }

    @Test
    fun `editing changes the name and unit and adds no stock`() = runTest {
        stock.ensureBuiltInUnits("demo")
        val id = stock.addProduct("demo", "চাল", "u-বস্তা")
        val vm = form(id)
        assertTrue(vm.state.value.editing)
        assertEquals("চাল", vm.name.text.toString())
        assertEquals("u-বস্তা", vm.state.value.unitId)
        assertFalse(vm.state.value.duplicate) // not a duplicate of itself
        vm.name.type("মিনিকেট চাল")
        vm.pickUnit("u-কেজি")
        vm.save()
        assertEquals(id, vm.saved.first())
        assertEquals("মিনিকেট চাল", stock.products.value.single().name)
        assertEquals("কেজি", stock.products.value.single().unitName)
        assertTrue(stock.moves.value.isEmpty())
    }

    @Test
    fun `F06 deleting a product while editing sends it to the bin`() = runTest {
        stock.ensureBuiltInUnits("demo")
        val id = stock.addProduct("demo", "চাল", "u-বস্তা")
        val vm = form(id)
        vm.delete()
        assertEquals(DeletedProduct(id, "চাল"), vm.deleted.first())
        assertTrue(stock.products.value.isEmpty())
        form().delete() // a new product has nothing to delete
        assertEquals(1, stock.deletedProducts.size)
    }
}
