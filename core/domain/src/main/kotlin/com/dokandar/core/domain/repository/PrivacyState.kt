package com.dokandar.core.domain.repository

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * F14 / US-16: the eye button on S04, S10 and S13. One switch for every tab, kept in memory
 * only, so it lasts until the app process ends and is never saved.
 */
interface PrivacyState {
    val hidden: StateFlow<Boolean>

    fun toggle()
}

/** The app keeps exactly one of these (a singleton in DI). */
class InMemoryPrivacyState : PrivacyState {
    private val state = MutableStateFlow(false)
    override val hidden: StateFlow<Boolean> = state.asStateFlow()

    override fun toggle() {
        state.value = !state.value
    }
}
