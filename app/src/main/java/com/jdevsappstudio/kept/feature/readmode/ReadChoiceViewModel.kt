package com.jdevsappstudio.kept.feature.readmode

import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jdevsappstudio.kept.core.model.ReadMode
import com.jdevsappstudio.kept.data.ai.DeviceModelState
import com.jdevsappstudio.kept.data.quota.MeterView
import com.jdevsappstudio.kept.data.queue.ReadModeSwitcher
import com.jdevsappstudio.kept.data.settings.SettingsStore
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

enum class ChoiceDialog { NONE, DETAILS, UNAVAILABLE }

@Stable
data class ReadChoiceState(
    /** Null while the on-device check runs (Continue waits for it). */
    val device: DeviceModelState? = null,
    val saved: ReadMode? = null,
    val cloudHelp: Boolean = false,
    /** The card tapped on this screen, not yet kept. */
    val picked: ReadMode? = null,
    val reads: MeterView? = null,
    val answers: MeterView? = null,
    val dialog: ChoiceDialog = ChoiceDialog.NONE,
) {
    /** Preselected: the reading in force. An 'On this phone' that can't work here is never selected. */
    val selected: ReadMode?
        get() = if (device == null) null
        else (picked ?: effectiveReadMode(saved, device, cloudHelp)).takeUnless { it == ReadMode.PHONE && !device.canReadHere }
}

sealed interface ReadChoiceAction {
    data object OnBack : ReadChoiceAction
    data object OnPrivacyPolicyClick : ReadChoiceAction
    data class OnPick(val mode: ReadMode) : ReadChoiceAction
    data object OnContinue : ReadChoiceAction
    data object OnDetails : ReadChoiceAction
    /** The 'Not available on this phone' dialog's two buttons: pick and move on. */
    data class OnDialogChoose(val mode: ReadMode) : ReadChoiceAction
    data object OnDismissDialog : ReadChoiceAction
}

sealed interface ReadChoiceEvent {
    data object Done : ReadChoiceEvent
}

/** The one 'How should Kept read your saves?' screen: onboarding, Privacy and Home's phone line (H76, H78). */
class ReadChoiceViewModel(
    private val settings: SettingsStore,
    private val switcher: ReadModeSwitcher,
    deviceModel: suspend () -> DeviceModelState,
    reads: Flow<MeterView?> = flowOf(null),
    answers: Flow<MeterView?> = flowOf(null),
) : ViewModel() {

    private val picks = MutableStateFlow(Pair<ReadMode?, ChoiceDialog>(null, ChoiceDialog.NONE))

    private val device: Flow<DeviceModelState?> = flow<DeviceModelState?> {
        emit(withTimeoutOrNull(DEVICE_CHECK_MS) { deviceModel() } ?: DeviceModelState.UNAVAILABLE)
    }.onStart { emit(null) }

    val state: StateFlow<ReadChoiceState> = combine(
        device,
        combine(settings.readMode, settings.cloudHelp) { mode, cloud -> mode to cloud },
        picks,
        combine(reads, answers) { r, a -> r to a },
    ) { d, (saved, cloud), (picked, dialog), (r, a) ->
        ReadChoiceState(d, saved, cloud, picked, r, a, dialog)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReadChoiceState())

    private val _events = Channel<ReadChoiceEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()
    private var keeping = false

    /** Back and the policy link are handled by the Root. */
    fun onAction(action: ReadChoiceAction) {
        when (action) {
            is ReadChoiceAction.OnPick -> {
                val now = state.value
                if (now.device == null) return
                if (action.mode == ReadMode.PHONE && !now.device.canReadHere) show(ChoiceDialog.UNAVAILABLE)
                else picks.update { action.mode to ChoiceDialog.NONE }
            }
            ReadChoiceAction.OnContinue -> state.value.selected?.let(::keep)
            ReadChoiceAction.OnDetails -> show(ChoiceDialog.DETAILS)
            is ReadChoiceAction.OnDialogChoose -> {
                picks.update { action.mode to ChoiceDialog.NONE }
                keep(action.mode)
            }
            ReadChoiceAction.OnDismissDialog -> show(ChoiceDialog.NONE)
            ReadChoiceAction.OnBack, ReadChoiceAction.OnPrivacyPolicyClick -> Unit
        }
    }

    private fun show(dialog: ChoiceDialog) = picks.update { it.first to dialog }

    private fun keep(mode: ReadMode) {
        if (keeping) return
        keeping = true
        viewModelScope.launch {
            switcher.choose(mode)
            keeping = false
            _events.send(ReadChoiceEvent.Done)
        }
    }

    private companion object {
        /** AICore answers in milliseconds; a hung check counts as 'no on-device AI' rather than a stuck screen. */
        const val DEVICE_CHECK_MS = 3_000L
    }
}
