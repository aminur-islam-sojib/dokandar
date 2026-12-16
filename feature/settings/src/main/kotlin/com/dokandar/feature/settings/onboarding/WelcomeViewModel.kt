package com.dokandar.feature.settings.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dokandar.core.domain.model.AppLanguage
import com.dokandar.core.domain.repository.LanguageController
import com.dokandar.core.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class WelcomeViewModel @Inject constructor(
    private val languages: LanguageController,
    private val settings: SettingsRepository,
) : ViewModel() {
    private val _language = MutableStateFlow(languages.current())
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    /** US-01: switches every label at once (the activity is recreated in the new language). */
    fun selectLanguage(language: AppLanguage) {
        if (language == _language.value) return
        _language.value = language
        languages.apply(language)
        // The ViewModel outlives the recreated activity, so this save still finishes.
        viewModelScope.launch { settings.setLanguage(language) }
    }
}
