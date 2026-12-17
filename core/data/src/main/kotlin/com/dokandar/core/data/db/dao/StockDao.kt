package com.dokandar.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.dokandar.core.data.db.entity.ProductEntity
import com.dokandar.core.data.db.entity.ProductWithUnit
import com.dokandar.core.data.db.entity.StockMoveEntity
import com.dokandar.core.data.db.entity.UnitEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface StockDao {
    @Query(
        "SELECT p.*, u.name AS unitName FROM products p JOIN units u ON u.id = p.unitId " +
            "WHERE p.businessId = :businessId AND p.deletedAt IS NULL ORDER BY p.name",
    )
    fun observeProducts(businessId: String): Flow<List<ProductWithUnit>>

    @Query(
        "SELECT p.*, u.name AS unitName FROM products p JOIN units u ON u.id = p.unitId WHERE p.id = :id AND p.deletedAt IS NULL",
    )
    fun observeProduct(id: String): Flow<ProductWithUnit?>

    @Query("SELECT * FROM products WHERE id = :id")
    suspend fun getProduct(id: String): ProductEntity?

    @Query(
        "SELECT p.*, u.name AS unitName FROM products p JOIN units u ON u.id = p.unitId WHERE p.id = :id AND p.deletedAt IS NULL",
    )
    suspend fun productWithUnit(id: String): ProductWithUnit?

    @Insert
    suspend fun insertProduct(product: ProductEntity)

    /** Seed data only. */
    @Insert
    suspend fun insertProducts(products: List<ProductEntity>)

    @Update
    suspend fun updateProduct(product: ProductEntity)

    @Query("SELECT * FROM units WHERE businessId = :businessId ORDER BY builtIn DESC, sortOrder, name")
    fun observeUnits(businessId: String): Flow<List<UnitEntity>>

    @Query("SELECT * FROM units WHERE businessId = :businessId ORDER BY builtIn DESC, sortOrder, name")
    suspend fun unitsOnce(businessId: String): List<UnitEntity>

    /** Ignores a name the business already has (unique index on businessId, name). */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertUnits(units: List<UnitEntity>)

    @Query("UPDATE units SET sortOrder = :sortOrder WHERE businessId = :businessId AND name = :name AND builtIn = 1")
    suspend fun setBuiltInOrder(businessId: String, name: String, sortOrder: Int)

    @Query("SELECT * FROM units WHERE businessId = :businessId AND name = :name")
    suspend fun unitByName(businessId: String, name: String): UnitEntity?

    /** Live moves of every product in the business, in replay order (for the S13 list). */
    @Query(
        "SELECT * FROM stock_moves WHERE businessId = :businessId AND deletedAt IS NULL ORDER BY moveDate, createdAt",
    )
    fun observeMoves(businessId: String): Flow<List<StockMoveEntity>>

    @Query("SELECT * FROM stock_moves WHERE productId = :productId AND deletedAt IS NULL ORDER BY moveDate, createdAt")
    fun observeProductMoves(productId: String): Flow<List<StockMoveEntity>>

    @Query("SELECT * FROM stock_moves WHERE productId = :productId AND deletedAt IS NULL")
    suspend fun liveMoves(productId: String): List<StockMoveEntity>

    /** R-S1 quantity in SQL, as a cross-check on the replay (StockDaoTest). Value needs the replay. */
    @Query(
        "SELECT COALESCE(SUM(CASE WHEN direction = 'IN' THEN qtyMilli ELSE -qtyMilli END), 0) " +
            "FROM stock_moves WHERE productId = :productId AND deletedAt IS NULL",
    )
    suspend fun quantity(productId: String): Long

    @Query("SELECT * FROM stock_moves WHERE id = :id")
    suspend fun getMove(id: String): StockMoveEntity?

    @Insert
    suspend fun insertMove(move: StockMoveEntity)

    @Insert
    suspend fun insertMoves(moves: List<StockMoveEntity>)

    @Update
    suspend fun updateMove(move: StockMoveEntity)
}
