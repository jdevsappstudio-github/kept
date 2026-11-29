package com.jdevsappstudio.kept.feature.readmode

import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jdevsappstudio.kept.core.model.ReadMode
import com.jdevsappstudio.kept.data.quota.MeterView
import com.jdevsappstudio.kept.data.queue.PhoneTrouble
import com.jdevsappstudio.kept.data.queue.ReadModeSwitcher
import com.jdevsappstudio.kept.data.saves.SaveLocalDataSource
import com.jdevsappstudio.kept.data.settings.SettingsStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Stable
data class PhoneTroubleState(val show: Boolean = false, val reads: MeterView? = null)

/** H79 popup: Switch to cloud (the consent), Try again, Not now (Home keeps a line that reopens it). */
class PhoneTroubleViewModel(
    private val trouble: PhoneTrouble,
    private val settings: SettingsStore,
    private val switcher: ReadModeSwitcher,
    private val saves: SaveLocalDataSource,
    /** ReadQueue.retry in the app. */
    private val retry: () -> Unit,
    reads: Flow<MeterView?> = flowOf(null),
) : ViewModel() {

    val state: StateFlow<PhoneTroubleState> = combine(trouble.failing, settings.cloudOfferDismissed, reads) { failing, no, meter ->
        PhoneTroubleState(show = failing && !no, reads = meter)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PhoneTroubleState())

    fun switchToCloud() {
        viewModelScope.launch {
            switcher.choose(ReadMode.CLOUD)
            trouble.reset()
        }
    }

    fun tryAgain() {
        viewModelScope.launch {
            trouble.reset()
            saves.requeueUnread()
            retry()
        }
    }

    fun notNow() {
        viewModelScope.launch { settings.setCloudOfferDismissed(true) }
    }
}
