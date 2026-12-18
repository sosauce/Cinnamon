@file:OptIn(ExperimentalCoroutinesApi::class)

package com.sosauce.cinnamon.features.incall.presentation

import android.app.Application
import android.net.Uri
import android.telecom.PhoneAccountHandle
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Stable
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sosauce.cinnamon.core.utils.getContactId
import com.sosauce.cinnamon.features.contacts.data.local.contactSettings.ContactSettingsDao
import com.sosauce.cinnamon.features.contacts.data.repository.ContactsRepository
import com.sosauce.cinnamon.features.incall.AudioRoute
import com.sosauce.cinnamon.features.incall.CallLauncher
import com.sosauce.cinnamon.features.incall.InCallRepository
import com.sosauce.cinnamon.features.incall.InCallState
import com.sosauce.cinnamon.features.incall.LaunchCallResult
import com.sosauce.cinnamon.features.phone.data.local.callLogs.CallLogDetailsDao
import com.sosauce.cinnamon.features.phone.domain.CuteSimCard
import com.sosauce.cinnamon.features.phone.domain.SimChoice
import com.sosauce.cinnamon.features.phone.domain.SimPickerState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CallingViewModel(
    private val application: Application,
    private val inCallRepository: InCallRepository,
    private val callLauncher: CallLauncher,
    private val callingStateMapper: CallingStateMapper,
    private val contactSettingsDao: ContactSettingsDao,
    private val callLogDetailsDao: CallLogDetailsDao,
    private val contactsRepository: ContactsRepository
) : AndroidViewModel(application) {

    val scratchpad = TextFieldState()

    // Contact that may be associated with the primary call's number, and its poster
    private val contact = callingStateMapper.callingState
        .map { it.number }
        .distinctUntilChanged()
        .mapLatest { number ->
            withContext(Dispatchers.IO) {
                try {
                    val contactId = number.getContactId(application.applicationContext)
                    contactId to contactSettingsDao.getContactPoster(contactId)?.toUri()
                } catch (_: SecurityException) {
                    -1L to null
                }
            }
        }
        .onStart { emit(-1L to null) }

    val state = combine(callingStateMapper.callingState, contact) { state, (contactId, poster) ->
        state.copy(contactId = contactId, poster = poster)
    }.scan(callingStateMapper.currentCallingState()) { previous, new ->
        if (new.callState == CallUiState.ENDED) previous.copy(callState = CallUiState.ENDED) else new
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        callingStateMapper.currentCallingState()
    )

    private val _events = Channel<CallEvents>()
    val events = _events.receiveAsFlow()

    // Only for calls launched by CallActivity (ACTION_CALL intents)
    private val _simPicker = MutableStateFlow<SimPickerState?>(null)
    val simPicker = _simPicker.asStateFlow()
    private var pickedSimCallJob: Job? = null
    private var simPickerAllowInCall = false

    private val activeState
        get() = inCallRepository.inCallState.value as? InCallState.Active


    fun handleCallAction(action: CallAction) {
        when (action) {
            is CallAction.LaunchCall -> {
                viewModelScope.launch { launchCall(action.number) }
            }

            is CallAction.PickSim -> {
                val number = _simPicker.value?.number ?: return
                if (pickedSimCallJob?.isActive == true) return
                val allowInCall = simPickerAllowInCall
                pickedSimCallJob = viewModelScope.launch {
                    launchCall(number, action.sim.handle, isAddCall = allowInCall)
                    _simPicker.update { null }
                }
            }

            is CallAction.DismissSimPicker -> {
                simPickerAllowInCall = false
                _simPicker.update { null }
            }

            is CallAction.AnswerCall -> activeState?.ringingCall?.let { inCallRepository.answer(it.id) }
            is CallAction.DeclineCall -> activeState?.ringingCall?.let { inCallRepository.reject(it.id) }
            is CallAction.HangUp -> activeState?.let { inCallRepository.disconnect(it.primaryCall.id) }
            is CallAction.StartTone -> {
                val id = activeState?.primaryCall?.id ?: return
                viewModelScope.launch {
                    inCallRepository.startTone(id, action.char)
                }
            }

            is CallAction.SwitchAudioTarget -> inCallRepository.setAudioRoute(action.route)
            is CallAction.ToggleHold -> activeState?.let { inCallRepository.toggleHold(it.primaryCall.id) }
            is CallAction.ToggleMute -> inCallRepository.setMuted(action.mute)
            // Telecom holds the current active call itself when answering a waiting call
            is CallAction.HoldAndAnswer -> activeState?.ringingCall?.let { inCallRepository.answer(it.id) }
            is CallAction.EndAndAnswer -> activeState?.ringingCall?.let { inCallRepository.endAndAnswer(it.id) }
            is CallAction.SwapCalls -> inCallRepository.swap()
            is CallAction.MergeCalls -> inCallRepository.merge()
            is CallAction.SplitFromConference -> inCallRepository.splitFromConference(action.callId)
            is CallAction.AddCall -> {
                if (action.number.isNotBlank()) viewModelScope.launch { launchCall(action.number.trim(), isAddCall = true) }
            }
            is CallAction.EndCall -> inCallRepository.disconnect(action.callId)
            is CallAction.SaveScratchpadToContact -> viewModelScope.launch {
                val contactId = state.value.contactId
                val saved = contactId != -1L &&
                        contactsRepository.appendContactNote(contactId, scratchpad.text.toString().trim())
                _events.send(CallEvents.ScratchpadSavedToContact(saved))
            }

            is CallAction.FinishPostCall -> viewModelScope.launch {
                if (action.keepNote) saveScratchpadToCallLog()
                _events.send(CallEvents.NoCallToShow)
            }

            is CallAction.TextScratchpad -> viewModelScope.launch {
                saveScratchpadToCallLog()
                _events.send(CallEvents.OpenTextComposer(state.value.number, scratchpad.text.toString().trim()))
            }
        }
    }

    private suspend fun saveScratchpadToCallLog() {
        val note = scratchpad.text.toString().trim()
        if (note.isEmpty()) return
        withContext(Dispatchers.IO) {
            callLogDetailsDao.setNote(state.value.callStartMillis, note)
        }
    }

    private suspend fun launchCall(
        number: String,
        handle: PhoneAccountHandle? = null,
        isAddCall: Boolean = false
    ) {
        when (val result = callLauncher.launchCall(number, handle, allowInCall = isAddCall)) {
            LaunchCallResult.NotAllowed -> _events.send(CallEvents.RequestDefaultDialer)
            is LaunchCallResult.NeedsSimSelection -> {
                simPickerAllowInCall = isAddCall
                _simPicker.value = SimPickerState(number, result.choices)
            }
            LaunchCallResult.Started -> Unit
            LaunchCallResult.ServiceCodeSent, LaunchCallResult.Failed -> {
                if (!isAddCall) _events.send(CallEvents.NoCallToShow)
            }
        }
    }

}


/**
 * @param activeSim Sim used for the ongoing call, for incoming calls for example, it's the sim that's getting called + is gonna get used for the call
 */
@Stable
data class CallingState(
    val callState: CallUiState = CallUiState.DIALING,
    val number: String = "",
    val callStartMillis: Long = 0,
    val contactId: Long = -1,
    val displayName: String? = null,
    val isMuted: Boolean = false,
    val isHolding: Boolean = false,
    val timeSpentInCall: Long = 0,
    val availableAudioRoutes: List<AudioRoute> = emptyList(),
    val currentAudioRoute: AudioRoute = AudioRoute(),
    val photo: Uri? = null,
    val poster: Uri? = null, // contact that may or may nor be associated with the caller
    val activeSim: CuteSimCard = CuteSimCard(),
    val isHdAudio: Boolean = false,
    val isWifiCall: Boolean = false,
    val otherCall: OtherCall? = null, // second call (call waiting / on hold), null when there's only one call
    val canAddCall: Boolean = false,
    val canSwapCalls: Boolean = false,
    val canMergeConference: Boolean = false,
    val conferenceParticipants: List<ConferenceParticipant> = emptyList()
)

/**
 * The call that isn't shown as the main one in the call screen.
 */
@Stable
data class OtherCall(
    val number: String = "",
    val displayName: String? = null,
    val isHolding: Boolean = false,
    val timeSpentInCall: Long = 0
)

@Stable
data class ConferenceParticipant(
    val id: String,
    val number: String = "",
    val displayName: String? = null,
    val isHolding: Boolean = false,
    val timeSpentInCall: Long = 0,
    val canSplit: Boolean = false
)

sealed interface CallAction {
    data class LaunchCall(val number: String) : CallAction
    data class PickSim(val sim: SimChoice) : CallAction
    data object DismissSimPicker : CallAction
    data class StartTone(val char: Char) : CallAction
    data class ToggleMute(val mute: Boolean) : CallAction
    data class SwitchAudioTarget(val route: AudioRoute) : CallAction
    data object AnswerCall : CallAction
    data object DeclineCall : CallAction
    data object ToggleHold : CallAction
    data object HangUp : CallAction
    data object HoldAndAnswer : CallAction
    data object EndAndAnswer : CallAction
    data object SwapCalls : CallAction
    data object MergeCalls : CallAction
    data class SplitFromConference(val callId: String) : CallAction
    data class AddCall(val number: String) : CallAction
    data class EndCall(val callId: String) : CallAction
    data object SaveScratchpadToContact : CallAction
    data class FinishPostCall(val keepNote: Boolean) : CallAction
    data object TextScratchpad : CallAction
}

sealed interface CallEvents {
    /**
     * The call couldn't be launched because Cinnamon isn't the default dialer app
     */
    data object RequestDefaultDialer : CallEvents

    /**
     * The launched number didn't become a call (service code, failure), CallActivity has nothing to show
     */
    data object NoCallToShow : CallEvents

    data class ScratchpadSavedToContact(val saved: Boolean) : CallEvents

    data class OpenTextComposer(val number: String, val note: String) : CallEvents
}
