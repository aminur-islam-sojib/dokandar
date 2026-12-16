package com.dokandar.app.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class TopLevelDestinationTest {
    @Test
    fun fourTabsInOrder() {
        assertEquals(
            listOf("KHATA", "CASHBOX", "STOCK", "MENU"),
            TopLevelDestination.entries.map { it.name },
        )
    }
}
