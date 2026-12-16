package com.dokandar.core.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.dokandar.core.domain.model.CashKind
import com.dokandar.core.domain.model.MoveDirection
import com.dokandar.core.domain.model.PartyType
import kotlinx.serialization.Serializable

/*
 * Schema v1 (tech spec §Data). Rules that hold for every table:
 * - IDs are random UUID strings, so rows can later sync without clashes.
 * - Money is Long paisa, quantity Long milli (R-M1, R-S5).
 * - Dates the owner picks are ISO "yyyy-MM-dd" text, which sorts correctly; timestamps are epoch millis.
 * - Balances and stock are never stored (R-P1): they are computed from these rows.
 * - Rows are soft-deleted with deletedAt (R-D2); every edit, delete and restore writes edit_log (R-D3).
 * Entities are @Serializable so the edit log can keep the old row as JSON.
 */

@Serializable
@Entity(tableName = "businesses")
data class BusinessEntity(
    @PrimaryKey val id: String,
    val name: String,
    val phone: String?,
    val address: String?,
    val paymentNumber: String?,
    val logoPath: String?,
    val createdAt: Long,
    val updatedAt: Long,
)

@Serializable
@Entity(
    tableName = "parties",
    foreignKeys = [ForeignKey(entity = BusinessEntity::class, parentColumns = ["id"], childColumns = ["businessId"])],
    indices = [Index("businessId"), Index("businessId", "phone")],
)
data class PartyEntity(
    @PrimaryKey val id: String,
    val businessId: String,
    val type: PartyType,
    val name: String,
    val phone: String?,
    val photoPath: String?,
    /** Signed: > 0 আমি দেবো, < 0 আমি পাবো (R-P2). */
    val openingAmount: Long,
    val openingDate: String,
    val archived: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
)

@Serializable
@Entity(
    tableName = "party_txns",
    foreignKeys = [ForeignKey(entity = PartyEntity::class, parentColumns = ["id"], childColumns = ["partyId"])],
    indices = [Index("partyId", "entryDate", "createdAt"), Index("businessId", "entryDate")],
)
data class PartyTxnEntity(
    @PrimaryKey val id: String,
    val businessId: String,
    val partyId: String,
    /** দিলাম */
    val gaveAmount: Long,
    /** পেলাম */
    val gotAmount: Long,
    val note: String?,
    val photoPath: String?,
    val entryDate: String,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
)

@Serializable
@Entity(tableName = "cash_entries", indices = [Index("businessId", "entryDate"), Index("linkedEntryId")])
data class CashEntryEntity(
    @PrimaryKey val id: String,
    val businessId: String,
    val kind: CashKind,
    /** > 0, except ADJUSTMENT which is signed. */
    val amount: Long,
    val note: String?,
    val entryDate: String,
    val linkedEntryId: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
)

@Serializable
@Entity(tableName = "units", indices = [Index("businessId", "name", unique = true)])
data class UnitEntity(
    @PrimaryKey val id: String,
    val businessId: String,
    val name: String,
    val builtIn: Boolean,
    val sortOrder: Int,
)

@Serializable
@Entity(
    tableName = "products",
    foreignKeys = [ForeignKey(entity = UnitEntity::class, parentColumns = ["id"], childColumns = ["unitId"])],
    indices = [Index("businessId", "name"), Index("unitId")],
)
data class ProductEntity(
    @PrimaryKey val id: String,
    val businessId: String,
    val name: String,
    val unitId: String,
    val archived: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
)

@Serializable
@Entity(
    tableName = "stock_moves",
    foreignKeys = [ForeignKey(entity = ProductEntity::class, parentColumns = ["id"], childColumns = ["productId"])],
    indices = [Index("productId", "moveDate", "createdAt"), Index("businessId"), Index("partyTxnId")],
)
data class StockMoveEntity(
    @PrimaryKey val id: String,
    val businessId: String,
    val productId: String,
    val direction: MoveDirection,
    val qtyMilli: Long,
    /** Total cost of an IN, in paisa. Null for OUT. */
    val totalCost: Long?,
    /** Phase 2: the customer due a বেচা records. Always null in the MVP. */
    val partyTxnId: String?,
    val note: String?,
    val moveDate: String,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
)

enum class EditAction { EDIT, DELETE, RESTORE }

/** R-D3: the row as it was before each edit, delete or restore. S06 shows an entry's EDIT rows as its history. */
@Entity(tableName = "edit_log", indices = [Index("tableName", "rowId")])
data class EditLogEntity(
    @PrimaryKey val id: String,
    val tableName: String,
    val rowId: String,
    val action: EditAction,
    val oldValuesJson: String,
    val changedAt: Long,
)
