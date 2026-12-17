package com.dokandar.core.domain.repository

import com.dokandar.core.domain.model.Product
import com.dokandar.core.domain.model.ProductLedger
import com.dokandar.core.domain.model.ProductStock
import com.dokandar.core.domain.model.StockMove
import com.dokandar.core.domain.model.StockResult
import com.dokandar.core.domain.model.StockUnit
import kotlinx.coroutines.flow.Flow

/** Products and stock moves. Quantity and value come from replaying moves (R-S1 to R-S4). */
interface StockRepository {
    fun observeProducts(businessId: String): Flow<List<ProductStock>>

    fun observeLedger(productId: String): Flow<ProductLedger?>

    fun observeUnits(businessId: String): Flow<List<StockUnit>>

    /** Adds any missing [com.dokandar.core.domain.model.BUILT_IN_UNITS] and puts them in that order; custom units follow. */
    suspend fun ensureBuiltInUnits(businessId: String)

    suspend fun addUnit(businessId: String, name: String): String

    /** A live product with its unit, or null. */
    suspend fun getProduct(productId: String): Product?

    suspend fun addProduct(businessId: String, name: String, unitId: String): String

    suspend fun updateProduct(productId: String, name: String, unitId: String)

    suspend fun deleteProduct(productId: String)

    suspend fun restoreProduct(productId: String)

    suspend fun getMove(moveId: String): StockMove?

    /**
     * Saves the move only if the product's full history still replays without going below zero
     * (R-S6). Returns [StockResult.Ok] with the new stock, or [StockResult.Insufficient] and saves nothing.
     */
    suspend fun addMove(businessId: String, move: StockMove): StockResult

    /** R-S4: refused (nothing saved) if the edited history would go below zero. */
    suspend fun updateMove(move: StockMove): StockResult

    /** R-S4: deleting a purchase that later sales depend on is refused. */
    suspend fun deleteMove(moveId: String): StockResult

    /** Brings a deleted move back if stock stays ≥ 0 at every point (R-S6); otherwise it stays deleted. */
    suspend fun restoreMove(moveId: String): StockResult
}
