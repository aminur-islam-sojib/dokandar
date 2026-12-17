package com.dokandar.feature.stock

import com.dokandar.core.domain.model.AppLanguage
import com.dokandar.core.domain.model.AppSettings
import com.dokandar.core.domain.model.BUILT_IN_UNITS
import com.dokandar.core.domain.model.Business
import com.dokandar.core.domain.model.DigitsMode
import com.dokandar.core.domain.model.PinHash
import com.dokandar.core.domain.model.Product
import com.dokandar.core.domain.model.ProductLedger
import com.dokandar.core.domain.model.ProductStock
import com.dokandar.core.domain.model.StockMove
import com.dokandar.core.domain.model.StockResult
import com.dokandar.core.domain.model.StockState
import com.dokandar.core.domain.model.StockUnit
import com.dokandar.core.domain.model.ThemeMode
import com.dokandar.core.domain.repository.BusinessRepository
import com.dokandar.core.domain.repository.SettingsRepository
import com.dokandar.core.domain.repository.StockRepository
import com.dokandar.core.domain.repository.TransactionRunner
import com.dokandar.core.domain.rules.replayStock
import com.dokandar.core.domain.rules.replayWithChange
import com.dokandar.core.domain.rules.stockOrder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** Products, units and moves in memory; stock follows the domain replay (R-S1 to R-S3). */
internal class FakeStock : StockRepository {
    val units = MutableStateFlow<List<StockUnit>>(emptyList())
    val products = MutableStateFlow<List<Product>>(emptyList())
    val moves = MutableStateFlow<List<StockMove>>(emptyList())
    var ensured = 0
    private var ids = 0

    override fun observeProducts(businessId: String): Flow<List<ProductStock>> =
        kotlinx.coroutines.flow.combine(products, moves) { ps, ms ->
            ps.map { p ->
                val own = ms.filter { it.productId == p.id }.sortedWith(compareBy({ it.date }, { it.createdAt }))
                val state = (replayStock(own) as? StockResult.Ok)?.state ?: StockState()
                ProductStock(p, state, own.lastOrNull())
            }
        }

    override fun observeUnits(businessId: String): Flow<List<StockUnit>> = units

    override suspend fun ensureBuiltInUnits(businessId: String) {
        ensured++
        if (units.value.isEmpty()) {
            units.value = BUILT_IN_UNITS.mapIndexed { i, n -> StockUnit("u-$n", n, builtIn = true, sortOrder = i) }
        }
    }

    override suspend fun addUnit(businessId: String, name: String): String {
        units.value.firstOrNull { it.name == name }?.let { return it.id }
        val unit = StockUnit("c${++ids}", name, builtIn = false, sortOrder = Int.MAX_VALUE)
        units.value += unit
        return unit.id
    }

    private fun unitName(id: String) = units.value.first { it.id == id }.name

    override suspend fun getProduct(productId: String): Product? = products.value.firstOrNull { it.id == productId }

    override suspend fun addProduct(businessId: String, name: String, unitId: String): String {
        val id = "p${++ids}"
        products.value += Product(id, name, unitName(unitId), unitId = unitId)
        return id
    }

    override suspend fun updateProduct(productId: String, name: String, unitId: String) {
        products.value = products.value.map {
            if (it.id == productId) it.copy(name = name, unitId = unitId, unitName = unitName(unitId)) else it
        }
    }

    /** Moves deleted (and not restored), kept for [restoreMove]. */
    val deletedMoves = mutableListOf<StockMove>()
    val deletedProducts = mutableListOf<Product>()

    private fun own(productId: String) = moves.value.filter { it.productId == productId }

    override suspend fun addMove(businessId: String, move: StockMove): StockResult {
        val new = move.copy(
            id = move.id.ifBlank { "m${++ids}" },
            createdAt =
                move.createdAt.takeIf { it > 0 } ?: (++ids).toLong(),
        )
        val r = replayWithChange(own(move.productId), null, new)
        if (r is StockResult.Ok) moves.value += new
        return r
    }

    override fun observeLedger(productId: String): Flow<ProductLedger?> =
        kotlinx.coroutines.flow.combine(products, moves) { ps, ms ->
            ps.firstOrNull { it.id == productId }?.let { p ->
                val own = ms.filter { it.productId == productId }.sortedWith(stockOrder)
                ProductLedger(p, own, (replayStock(own) as? StockResult.Ok)?.state ?: StockState())
            }
        }

    override suspend fun deleteProduct(productId: String) {
        deletedProducts += products.value.filter { it.id == productId }
        products.value = products.value.filterNot { it.id == productId }
    }

    override suspend fun restoreProduct(productId: String) {
        products.value += deletedProducts.filter { it.id == productId }
        deletedProducts.removeAll { it.id == productId }
    }

    override suspend fun getMove(moveId: String): StockMove? = moves.value.firstOrNull { it.id == moveId }

    override suspend fun updateMove(move: StockMove): StockResult {
        val old = moves.value.first { it.id == move.id }
        val r = replayWithChange(own(old.productId), old.id, move)
        if (r is StockResult.Ok) moves.value = moves.value.map { if (it.id == move.id) move else it }
        return r
    }

    override suspend fun deleteMove(moveId: String): StockResult {
        val old = moves.value.first { it.id == moveId }
        val r = replayWithChange(own(old.productId), old.id, null)
        if (r is StockResult.Ok) {
            moves.value = moves.value.filterNot { it.id == moveId }
            deletedMoves += old
        }
        return r
    }

    override suspend fun restoreMove(moveId: String): StockResult {
        val old = deletedMoves.first { it.id == moveId }
        val r = replayWithChange(own(old.productId), null, old)
        if (r is StockResult.Ok) {
            moves.value += old
            deletedMoves.remove(old)
        }
        return r
    }
}

internal class FakeTransactions : TransactionRunner {
    var runs = 0
    override suspend fun <T> run(block: suspend () -> T): T {
        runs++
        return block()
    }
}

internal class FakeBusinesses : BusinessRepository {
    private val shop = Business("demo", "সজীব স্টোর")
    override fun observeActive(): Flow<Business?> = flowOf(shop)
    override suspend fun active(): Business? = shop
    override suspend fun create(name: String, phone: String?, id: String?): String = error("unused")
    override suspend fun update(business: Business) = Unit
}

internal class FakeSettings(language: AppLanguage = AppLanguage.BANGLA) : SettingsRepository {
    override val settings: Flow<AppSettings> = MutableStateFlow(AppSettings(language = language)).map { it }
    override suspend fun setLanguage(language: AppLanguage) = Unit
    override suspend fun setDigits(digits: DigitsMode) = Unit
    override suspend fun setTheme(theme: ThemeMode) = Unit
    override suspend fun setActiveBusiness(businessId: String) = Unit
    override suspend fun setOnboardingDone(done: Boolean) = Unit
    override suspend fun dismissTip(tipId: String) = Unit
    override suspend fun setAutoBackup(enabled: Boolean, driveAccount: String?) = Unit
    override suspend fun recordBackup(at: Long, ok: Boolean) = Unit
    override suspend fun setBiometric(enabled: Boolean) = Unit
    override suspend fun setPin(pin: PinHash?) = Unit
    override suspend fun pin(): PinHash? = null
}
