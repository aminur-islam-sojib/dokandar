package com.dokandar.core.domain.rules

import com.dokandar.core.domain.dec
import com.dokandar.core.domain.model.Party
import com.dokandar.core.domain.model.PartyLedger
import com.dokandar.core.domain.model.PartyTxn
import com.dokandar.core.domain.model.PartyType
import com.dokandar.core.domain.tk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LedgerColumnsTest {
    private fun ledger(opening: Long, vararg txns: PartyTxn): PartyLedger {
        val party = Party("p", PartyType.SUPPLIER, "প্রাণ", openingAmount = opening, openingDate = dec(14))
        return PartyLedger(party, runningBalances(opening, txns.toList()))
    }

    @Test
    fun pranReportExample() {
        // Report: opening দেবো ৳100, then দিলাম ৳1,000 and পেলাম ৳1,200 → দেবো ৳300.
        val l =
            ledger(tk(100), PartyTxn("t", "p", gave = tk(1_000), got = tk(1_200), entryDate = dec(15), createdAt = 5))
        assertEquals(listOf(tk(300)), l.rows.map { it.balanceAfter })
        assertEquals(tk(300), l.balance)
        assertEquals(tk(1_000), l.gaveColumn)
        assertEquals(tk(1_300), l.gotColumn)
        assertEquals(l.balance, l.gotColumn - l.gaveColumn)
        assertEquals(5L, l.lastEntryAt)
    }

    @Test
    fun paboOpeningCountsOnTheGaveSide() {
        val l = ledger(tk(-500), PartyTxn("t", "p", gave = 0, got = tk(200), entryDate = dec(16), createdAt = 9))
        assertEquals(tk(500), l.gaveColumn)
        assertEquals(tk(200), l.gotColumn)
        assertEquals(tk(-300), l.balance)
        assertEquals(l.balance, l.gotColumn - l.gaveColumn)
    }

    @Test
    fun noEntries() {
        val l = ledger(0)
        assertEquals(0L, l.gaveColumn)
        assertEquals(0L, l.gotColumn)
        assertNull(l.lastEntryAt)
    }
}
