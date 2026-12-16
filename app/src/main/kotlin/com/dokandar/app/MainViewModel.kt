package com.dokandar.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dokandar.core.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface LaunchState {
    data object Loading : LaunchState

    /** Onboarding (S01) on a fresh install, else straight to খাতা (S03). */
    data class Ready(val onboardingDone: Boolean) : LaunchState
}

@HiltViewModel
class MainViewModel @Inject constructor(settings: SettingsRepository) : ViewModel() {
    /** Settings come from DataStore only, so this never waits for the database. */
    val launch: StateFlow<LaunchState> = settings.settings
        .map { LaunchState.Ready(it.onboardingDone) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, LaunchState.Loading)
}
