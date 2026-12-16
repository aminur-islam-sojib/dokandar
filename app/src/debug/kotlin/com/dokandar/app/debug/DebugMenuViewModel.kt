package com.dokandar.app.debug

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dokandar.core.data.seed.DebugSeeder
import com.dokandar.core.data.seed.SeedResult
import com.dokandar.core.domain.model.HomeTotals
import com.dokandar.core.domain.repository.BusinessRepository
import com.dokandar.core.domain.repository.PartyRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.time.Clock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

data class DebugMenuState(
    val shopName: String? = null,
    val totals: HomeTotals? = null,
    val running: Boolean = false,
    val lastResult: SeedResult? = null,
    val error: String? = null,
)

@HiltViewModel
class DebugMenuViewModel @Inject constructor(
    private val seeder: DebugSeeder,
    businesses: BusinessRepository,
    parties: PartyRepository,
) : ViewModel() {
    private val run = MutableStateFlow(DebugMenuState())

    @OptIn(ExperimentalCoroutinesApi::class)
    private val shop = businesses.observeActive().flatMapLatest { b ->
        if (b == null) flowOf(null to null) else parties.observeHomeTotals(b.id).map { b.name to it }
    }

    val state: StateFlow<DebugMenuState> = combine(run, shop) { r, (name, totals) ->
        r.copy(shopName = name, totals = totals)
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DebugMenuState())

    fun seedDemo() = launchSeed { seeder.seedDemo() }

    fun seedStress() = launchSeed { seeder.seedStress(Clock.System.todayIn(TimeZone.currentSystemDefault())) }

    private fun launchSeed(block: suspend () -> SeedResult) {
        if (run.value.running) return
        run.value = run.value.copy(running = true, error = null)
        viewModelScope.launch {
            run.value = try {
                run.value.copy(running = false, lastResult = block())
            } catch (e: Exception) {
                run.value.copy(running = false, error = e.message ?: e::class.simpleName)
            }
        }
    }
}
