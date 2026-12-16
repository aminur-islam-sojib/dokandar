package com.dokandar.core.data.db.entity

import androidx.room.DatabaseView
import androidx.room.Embedded
import com.dokandar.core.domain.model.PartyType

/** R-P1 in SQL: active parties with opening + Σ পেলাম − Σ দিলাম over live entries. */
@DatabaseView(
    viewName = "party_balances",
    value = """
SELECT p.id, p.businessId, p.type, p.name, p.phone,
       p.openingAmount + COALESCE(SUM(t.gotAmount - t.gaveAmount), 0) AS balance,
       MAX(COALESCE(MAX(t.createdAt), 0), p.createdAt) AS lastActivity
FROM parties p
LEFT JOIN party_txns t ON t.partyId = p.id AND t.deletedAt IS NULL
WHERE p.deletedAt IS NULL AND p.archived = 0
GROUP BY p.id""",
)
data class PartyBalanceView(
    val id: String,
    val businessId: String,
    val type: PartyType,
    val name: String,
    val phone: String?,
    val balance: Long,
    val lastActivity: Long,
)

data class HomeTotalsRow(val totalPabo: Long, val totalDebo: Long)

data class CashDayRow(val cashIn: Long, val cashOut: Long, val sale: Long, val cashInHand: Long)

data class ProductWithUnit(@Embedded val product: ProductEntity, val unitName: String)

/** A party entry with its party's type and name (S10 rows). */
data class PartyTxnWithParty(@Embedded val txn: PartyTxnEntity, val partyType: PartyType, val partyName: String)
