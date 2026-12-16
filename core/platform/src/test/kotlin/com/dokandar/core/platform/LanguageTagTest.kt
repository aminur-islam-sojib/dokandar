package com.dokandar.core.platform

import com.dokandar.core.domain.model.AppLanguage
import com.dokandar.core.platform.AppCompatLanguageController.Companion.languageOf
import com.dokandar.core.platform.AppCompatLanguageController.Companion.tagOf
import org.junit.Assert.assertEquals
import org.junit.Test

class LanguageTagTest {
    @Test
    fun noChoiceMeansBangla() {
        assertEquals(AppLanguage.BANGLA, languageOf(""))
        assertEquals(AppLanguage.BANGLA, languageOf("bn"))
        assertEquals(AppLanguage.BANGLA, languageOf("bn-BD"))
    }

    @Test
    fun englishInAnyRegion() {
        assertEquals(AppLanguage.ENGLISH, languageOf("en"))
        assertEquals(AppLanguage.ENGLISH, languageOf("en-US,bn"))
    }

    @Test
    fun tagsRoundTrip() {
        AppLanguage.entries.forEach { assertEquals(it, languageOf(tagOf(it))) }
    }
}
