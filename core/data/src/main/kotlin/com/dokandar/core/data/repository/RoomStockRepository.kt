package com.dokandar.core.data.repository

import androidx.room.withTransaction
import com.dokandar.core.data.db.DokandarDatabase
import com.dokandar.core.data.db.entity.EditAction
import com.dokandar.core.data.db.entity.ProductEntity
import com.dokandar.core.data.db.entity.StockMoveEntity
import com.dokandar.core.data.db.entity.UnitEntity
import com.dokandar.core.data.db.logChange
import com.dokandar.core.data.db.toDb
import com.dokandar.core.data.db.toDomain
import com.dokandar.core.data.util.NewId
import com.dokandar.core.domain.model.BUILT_IN_UNITS
import com.dokandar.core.domain.model.MoveDirection
import com.dokandar.core.domain.model.Product
import com.dokandar.core.domain.model.ProductLedger
import com.dokandar.core.domain.model.ProductStock
import com.dokandar.core.domain.model.StockMove
import com.dokandar.core.domain.model.StockResult
import com.dokandar.core.domain.model.StockState
import com.dokandar.core.domain.model.StockUnit
import com.dokandar.core.domain.repository.StockRepository
import com.dokandar.core.domain.rules.replayStock
import com.dokandar.core.domain.rules.replayWithChange
import com.dokandar.core.domain.util.NowMillis
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

private const val PRODUCTS = "products"
private const val MOVES = "stock_moves"

/**
 * The replayed stock. Writes are checked (R-S6), so a stored history never goes below zero;
 * if one somehow does, the list still shows the quantity and no value instead of failing.
 */
internal fun stateOf(moves: List<StockMove>): StockState = when (val r = replayStock(moves)) {
    is StockResult.Ok -> r.state

    is StockResult.Insufficient -> StockState(
        qtyMilli = moves.sumOf { if (it.direction == MoveDirection.IN) it.qtyMilli else -it.qtyMilli },
        valuePaisa = 0,
    )
}

internal class RoomStockRepository @Inject constructor(
    private val db: DokandarDatabase,
    private val now: NowMillis,
    private val newId: NewId,
) : StockRepository {
    private val dao = db.stockDao()

    override fun observeProducts(businessId: String): Flow<List<ProductStock>> =
        combine(dao.observeProducts(businessId), dao.observeMoves(businessId)) { products, moves ->
            val byProduct = moves.groupBy({ it.productId }, { it.toDomain() })
            products.map {
                val own = byProduct[it.product.id].orEmpty()
                // Moves arrive in replay order (date, then createdAt), so the last one is the latest.
                ProductStock(it.toDomain(), stateOf(own), own.lastOrNull())
            }
        }

    override fun observeLedger(productId: String): Flow<ProductLedger?> =
        combine(dao.observeProduct(productId), dao.observeProductMoves(productId)) { product, moves ->
            product?.let { p ->
                val domainMoves = moves.map { it.toDomain() }
                ProductLedger(p.toDomain(), domainMoves, stateOf(domainMoves))
            }
        }

    override fun observeUnits(businessId: String): Flow<List<StockUnit>> =
        dao.observeUnits(businessId).map { rows -> rows.map { it.toDomain() } }

    override suspend fun ensureBuiltInUnits(businessId: String) = db.withTransaction {
        dao.insertUnits(
            BUILT_IN_UNITS.mapIndexed { i, name ->
                UnitEntity(newId(), businessId, name, builtIn = true, sortOrder = i)
            },
        )
        // Shops made before the list grew (M5.1) keep their rows; only the order is brought up to date.
        BUILT_IN_UNITS.forEachIndexed { i, name -> dao.setBuiltInOrder(businessId, name, i) }
    }

    override suspend fun getProduct(productId: String): Product? = dao.productWithUnit(productId)?.toDomain()

    override suspend fun addUnit(businessId: String, name: String): String = db.withTransaction {
        val trimmed = name.trim()
        dao.unitByName(businessId, trimmed)?.id ?: newId().also { id ->
            dao.insertUnits(listOf(UnitEntity(id, businessId, trimmed, builtIn = false, sortOrder = Int.MAX_VALUE)))
        }
    }

    override suspend fun addProduct(businessId: String, name: String, unitId: String): String {
        val id = newId()
        val at = now()
        dao.insertProduct(
            ProductEntity(id, businessId, name.trim(), unitId, archived = false, at, at, deletedAt = null),
        )
        return id
    }

    override suspend fun updateProduct(productId: String, name: String, unitId: String) = db.withTransaction {
        val old = dao.getProduct(productId) ?: error("No product $productId")
        val at = now()
        dao.updateProduct(old.copy(name = name.trim(), unitId = unitId, updatedAt = at))
        db.logChange(PRODUCTS, productId, EditAction.EDIT, ProductEntity.serializer(), old, at)
    }

    override suspend fun deleteProduct(productId: String) = db.withTransaction {
        val old = dao.getProduct(productId)?.takeIf { it.deletedAt == null } ?: return@withTransaction
        val at = now()
        dao.updateProduct(old.copy(deletedAt = at))
        db.logChange(PRODUCTS, productId, EditAction.DELETE, ProductEntity.serializer(), old, at)
    }

    override suspend fun restoreProduct(productId: String) = db.withTransaction {
        val old = dao.getProduct(productId)?.takeIf { it.deletedAt != null } ?: return@withTransaction
        val at = now()
        dao.updateProduct(old.copy(deletedAt = null, updatedAt = at))
        db.logChange(PRODUCTS, productId, EditAction.RESTORE, ProductEntity.serializer(), old, at)
    }

    override suspend fun getMove(moveId: String): StockMove? = dao.getMove(moveId)?.takeIf {
        it.deletedAt == null
    }?.toDomain()

    override suspend fun addMove(businessId: String, move: StockMove): StockResult = db.withTransaction {
        val at = now()
        val new = move.copy(id = move.id.ifBlank { newId() }, createdAt = at)
        val result = replayWithChange(liveMoves(move.productId), replaceId = null, replacement = new)
        if (result is StockResult.Ok) {
            dao.insertMove(
                StockMoveEntity(
                    id = new.id,
                    businessId = businessId,
                    productId = new.productId,
                    direction = new.direction,
                    qtyMilli = new.qtyMilli,
                    totalCost = new.totalCost.takeIf { new.direction == MoveDirection.IN },
                    partyTxnId = null,
                    note = new.note,
                    moveDate = new.date.toDb(),
                    createdAt = at,
                    updatedAt = at,
                    deletedAt = null,
                ),
            )
        }
        result
    }

    override suspend fun updateMove(move: StockMove): StockResult = db.withTransaction {
        val old = dao.getMove(move.id)?.takeIf { it.deletedAt == null } ?: error("No stock move ${move.id}")
        // The product and creation time never change on edit.
        val edited = move.copy(productId = old.productId, createdAt = old.createdAt)
        val result = replayWithChange(liveMoves(old.productId), replaceId = old.id, replacement = edited)
        if (result is StockResult.Ok) {
            val at = now()
            dao.updateMove(
                old.copy(
                    direction = edited.direction,
                    qtyMilli = edited.qtyMilli,
                    totalCost = edited.totalCost.takeIf { edited.direction == MoveDirection.IN },
                    note = edited.note,
                    moveDate = edited.date.toDb(),
                    updatedAt = at,
                ),
            )
            db.logChange(MOVES, old.id, EditAction.EDIT, StockMoveEntity.serializer(), old, at)
        }
        result
    }

    override suspend fun deleteMove(moveId: String): StockResult = db.withTransaction {
        val old = dao.getMove(moveId)?.takeIf { it.deletedAt == null } ?: error("No stock move $moveId")
        val result = replayWithChange(liveMoves(old.productId), replaceId = old.id, replacement = null)
        if (result is StockResult.Ok) {
            val at = now()
            dao.updateMove(old.copy(deletedAt = at))
            db.logChange(MOVES, old.id, EditAction.DELETE, StockMoveEntity.serializer(), old, at)
        }
        result
    }

    override suspend fun restoreMove(moveId: String): StockResult = db.withTransaction {
        val old = dao.getMove(moveId)?.takeIf { it.deletedAt != null } ?: error("No deleted stock move $moveId")
        val back = old.copy(deletedAt = null).toDomain()
        val result = replayWithChange(liveMoves(old.productId), replaceId = null, replacement = back)
        if (result is StockResult.Ok) {
            val at = now()
            dao.updateMove(old.copy(deletedAt = null, updatedAt = at))
            db.logChange(MOVES, old.id, EditAction.RESTORE, StockMoveEntity.serializer(), old, at)
        }
        result
    }

    private suspend fun liveMoves(productId: String): List<StockMove> = dao.liveMoves(productId).map { it.toDomain() }
}
