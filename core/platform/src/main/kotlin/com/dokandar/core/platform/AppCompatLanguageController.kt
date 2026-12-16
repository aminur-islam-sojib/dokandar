package com.dokandar.core.platform

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.dokandar.core.domain.model.AppLanguage
import com.dokandar.core.domain.repository.LanguageController
import javax.inject.Inject

/**
 * Per-app language through AppCompat (tech spec §Strings). On Android 13+ the system stores the
 * choice; on older phones AppCompat stores it (autoStoreLocales in the app manifest).
 * AppCompat recreates the open activity, so every string changes at once.
 */
internal class AppCompatLanguageController @Inject constructor() : LanguageController {
    override fun current(): AppLanguage = languageOf(AppCompatDelegate.getApplicationLocales().toLanguageTags())

    override fun apply(language: AppLanguage) {
        val chosen = AppCompatDelegate.getApplicationLocales()
        if (!chosen.isEmpty && current() == language) return
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tagOf(language)))
    }

    override fun applyDefaultIfUnset() {
        if (AppCompatDelegate.getApplicationLocales().isEmpty) apply(AppLanguage.BANGLA)
    }

    companion object {
        fun tagOf(language: AppLanguage): String = when (language) {
            AppLanguage.BANGLA -> "bn"
            AppLanguage.ENGLISH -> "en"
        }

        /** Nothing chosen, or anything but English, means Bangla: values/ is Bangla. */
        fun languageOf(tags: String): AppLanguage =
            if (tags.substringBefore(',').startsWith("en")) AppLanguage.ENGLISH else AppLanguage.BANGLA
    }
}
