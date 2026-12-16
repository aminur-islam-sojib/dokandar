package com.dokandar.feature.settings.onboarding

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dokandar.core.domain.repository.BusinessRepository
import com.dokandar.core.domain.repository.SettingsRepository
import com.dokandar.core.domain.rules.PhoneParse
import com.dokandar.core.domain.rules.checkName
import com.dokandar.core.domain.rules.parsePhone
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ShopSetupUiState(val phoneInvalid: Boolean = false, val saving: Boolean = false)

@HiltViewModel
class ShopSetupViewModel @Inject constructor(
    private val businesses: BusinessRepository,
    private val settings: SettingsRepository,
) : ViewModel() {
    val name = TextFieldState()
    val phone = TextFieldState()

    private val _state = MutableStateFlow(ShopSetupUiState())
    val state: StateFlow<ShopSetupUiState> = _state.asStateFlow()

    private val _saved = Channel<Unit>(Channel.BUFFERED)

    /** Emits once the shop is saved and onboarding is done; the screen then opens S03. */
    val saved = _saved.receiveAsFlow()

    init {
        // The phone error goes away as soon as the owner edits the number.
        viewModelScope.launch {
            snapshotFlow { phone.text.toString() }.collect { _state.update { it.copy(phoneInvalid = false) } }
        }
    }

    fun save() {
        if (_state.value.saving || checkName(name.text.toString()) != null) return
        val phoneValue = when (val p = parsePhone(phone.text.toString())) {
            PhoneParse.Empty -> null

            is PhoneParse.Ok -> p.phone

            PhoneParse.Invalid -> {
                _state.update { it.copy(phoneInvalid = true) }
                return
            }
        }
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            val shopName = name.text.toString().trim()
            // A shop left from an earlier, unfinished onboarding is renamed instead of duplicated.
            val existing = businesses.active()
            if (existing == null) {
                businesses.create(shopName, phoneValue)
            } else {
                businesses.update(existing.copy(name = shopName, phone = phoneValue))
            }
            settings.setOnboardingDone(true)
            _saved.send(Unit)
        }
    }
}
