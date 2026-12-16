package com.dokandar.core.designsystem

import com.dokandar.core.designsystem.component.initialsOf
import org.junit.Assert.assertEquals
import org.junit.Test

class InitialsTest {
    @Test
    fun takesTheFirstWrittenSyllable() {
        assertEquals("সা", initialsOf("সাদিক"))
        assertEquals("প্রা", initialsOf("প্রাণ"))
        assertEquals("ক", initialsOf("করিম"))
        assertEquals("ক্ষ্মা", initialsOf("ক্ষ্মা"))
        assertEquals("শ্রী", initialsOf("শ্রীমঙ্গল স্টোর"))
    }

    @Test
    fun handlesLatinAndBlank() {
        assertEquals("R", initialsOf("  rahim"))
        assertEquals("?", initialsOf("   "))
    }
}
