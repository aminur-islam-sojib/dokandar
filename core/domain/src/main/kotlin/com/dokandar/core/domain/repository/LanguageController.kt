package com.dokandar.core.domain.repository

import com.dokandar.core.domain.model.AppLanguage

/**
 * F20: the app's own language, independent of the phone's. Applying a language recreates the
 * screens in it at once. With nothing chosen the app is in Bangla (values/ is Bangla).
 */
interface LanguageController {
    fun current(): AppLanguage

    fun apply(language: AppLanguage)

    /**
     * US-01: S01 opens in Bangla even on a phone set to English. Call once the activity exists; does
     * nothing when the owner (or the phone's per-app setting) has already chosen a language.
     */
    fun applyDefaultIfUnset()
}
