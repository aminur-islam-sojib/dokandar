package com.dokandar.core.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class DokandarInfoTest {
    @Test
    fun takaHasOneHundredPaisa() {
        assertEquals(1250L, 12 * DokandarInfo.PAISA_PER_TAKA + 50)
    }
}
