package com.dokandar.core.domain.rules

import com.dokandar.core.domain.dec
import com.dokandar.core.domain.model.BalanceSide
import com.dokandar.core.domain.model.HomeTotals
import com.dokandar.core.domain.model.PartyType
import com.dokandar.core.domain.tk
import com.dokandar.core.domain.txn
import org.junit.Assert.assertEquals
import org.junit.Test

class PartyRulesTest {
    @Test
    fun `R-P1 R-P2 supplier Pran ends at debo 300`() {
        val opening = defaultOpeningSign(PartyType.SUPPLIER) * tk(100)
        val balance = partyBalance(opening, listOf(txn(gave = tk(1_000), got = tk(1_200))))
        assertEquals(30_000L, balance)
        assertEquals(BalanceSide.DEBO, sideOf(balance))
    }

    @Test
    fun `R-P2 customer opening 500 then got 200 ends at pabo 300`() {
        val opening = defaultOpeningSign(PartyType.CUSTOMER) * tk(500)
        val balance = partyBalance(opening, listOf(txn(got = tk(200))))
        assertEquals(-30_000L, balance)
        assertEquals(BalanceSide.PABO, sideOf(balance))
    }

    @Test
    fun `R-P2 flipped opening for a customer who paid in advance`() {
        val advance = -defaultOpeningSign(PartyType.CUSTOMER) * tk(250)
        assertEquals(BalanceSide.DEBO, sideOf(partyBalance(advance, emptyList())))
    }

    @Test
    fun `R-P1 zero balance is settled`() {
        assertEquals(BalanceSide.SETTLED, sideOf(partyBalance(-tk(100), listOf(txn(got = tk(100))))))
    }

    @Test
    fun `R-P4 backdated entry slots into the middle and later balances change`() {
        val first = txn(gave = tk(100), date = dec(15), createdAt = 1)
        val third = txn(gave = tk(50), date = dec(17), createdAt = 2)
        val before = runningBalances(0, listOf(first, third))
        assertEquals(listOf(-tk(100), -tk(150)), before.map { it.balanceAfter })

        val backdated = txn(got = tk(30), date = dec(16), createdAt = 3)
        val after = runningBalances(0, listOf(first, third, backdated))
        assertEquals(listOf(first.id, backdated.id, third.id), after.map { it.txn.id })
        assertEquals(listOf(-tk(100), -tk(70), -tk(120)), after.map { it.balanceAfter })
    }

    @Test
    fun `R-P4 same date orders by creation time`() {
        val late = txn(gave = 1, date = dec(15), createdAt = 20)
        val early = txn(gave = 2, date = dec(15), createdAt = 10)
        assertEquals(listOf(early.id, late.id), runningBalances(0, listOf(late, early)).map { it.txn.id })
    }

    @Test
    fun `R-P4 running balance starts from the opening amount`() {
        val rows = runningBalances(tk(100), listOf(txn(gave = tk(1_000), got = tk(1_200))))
        assertEquals(tk(300), rows.single().balanceAfter)
    }

    @Test
    fun `R-P3 home totals`() {
        assertEquals(
            HomeTotals(totalPabo = tk(700), totalDebo = tk(300)),
            homeTotals(listOf(tk(300), -tk(500), -tk(200), 0)),
        )
    }

    @Test
    fun `R-P3 empty khata`() {
        assertEquals(HomeTotals(0, 0), homeTotals(emptyList()))
    }
}
