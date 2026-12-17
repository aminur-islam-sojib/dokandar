package com.dokandar.core.data.db

import com.dokandar.core.data.db.entity.CashEntryEntity
import com.dokandar.core.data.db.entity.PartyBalanceView
import com.dokandar.core.data.db.entity.PartyEntity
import com.dokandar.core.data.db.entity.PartyTxnEntity
import com.dokandar.core.data.db.entity.ProductWithUnit
import com.dokandar.core.data.db.entity.StockMoveEntity
import com.dokandar.core.data.db.entity.UnitEntity
import com.dokandar.core.domain.model.CashEntry
import com.dokandar.core.domain.model.Party
import com.dokandar.core.domain.model.PartyBalance
import com.dokandar.core.domain.model.PartyTxn
import com.dokandar.core.domain.model.Product
import com.dokandar.core.domain.model.StockMove
import com.dokandar.core.domain.model.StockUnit
import kotlinx.datetime.LocalDate

internal fun String.toDate(): LocalDate = LocalDate.parse(this)

internal fun LocalDate.toDb(): String = toString()

internal fun PartyEntity.toDomain() = Party(
    id = id,
    type = type,
    name = name,
    phone = phone,
    openingAmount = openingAmount,
    openingDate = openingDate.toDate(),
    photoPath = photoPath,
    archived = archived,
    createdAt = createdAt,
)

internal fun PartyBalanceView.toDomain() = PartyBalance(id, type, name, phone, balance, lastActivity)

internal fun PartyTxnEntity.toDomain() = PartyTxn(
    id = id,
    partyId = partyId,
    gave = gaveAmount,
    got = gotAmount,
    entryDate = entryDate.toDate(),
    createdAt = createdAt,
    note = note,
    photoPath = photoPath,
    edited = updatedAt > createdAt,
)

internal fun CashEntryEntity.toDomain() = CashEntry(
    id = id,
    kind = kind,
    amount = amount,
    date = entryDate.toDate(),
    createdAt = createdAt,
    note = note,
    linkedEntryId = linkedEntryId,
)

internal fun ProductWithUnit.toDomain() = Product(product.id, product.name, unitName, product.archived, product.unitId)

internal fun UnitEntity.toDomain() = StockUnit(id, name, builtIn, sortOrder)

internal fun StockMoveEntity.toDomain() = StockMove(
    id = id,
    productId = productId,
    direction = direction,
    qtyMilli = qtyMilli,
    totalCost = totalCost,
    date = moveDate.toDate(),
    createdAt = createdAt,
    note = note,
)
