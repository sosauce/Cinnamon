@file:OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)

package com.sosauce.cinnamon.features.messaging.presentation.archived

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.util.fastAny
import androidx.compose.ui.util.fastFilter
import androidx.compose.ui.util.fastMap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sosauce.cinnamon.core.datastore.UserPreferences
import com.sosauce.cinnamon.core.telephony.message.MessageNotificationManager
import com.sosauce.cinnamon.features.incall.CallLauncher
import com.sosauce.cinnamon.features.incall.LaunchCallResult
import com.sosauce.cinnamon.features.messaging.data.model.toCuteConversation
import com.sosauce.cinnamon.features.messaging.data.repository.ConversationsRepository
import com.sosauce.cinnamon.features.messaging.domain.CuteConversation
import com.sosauce.cinnamon.features.messaging.presentation.conversation.ConversationsAction
import com.sosauce.cinnamon.features.messaging.presentation.conversation.ConversationsEvent
import com.sosauce.cinnamon.features.messaging.presentation.conversation.perform
import com.sosauce.cinnamon.features.phone.domain.CallConfirmation
import com.sosauce.cinnamon.features.phone.domain.SimPickerState
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

class ArchivedConversationsViewModel(
    private val userPreferences: UserPreferences,
    private val conversationsRepository: ConversationsRepository,
    private val messageNotificationManager: MessageNotificationManager,
    private val callLauncher: CallLauncher
) : ViewModel() {

    private val _events = Channel<ConversationsEvent>()
    val events = _events.receiveAsFlow()

    val callConfirmation = CallConfirmation()
    private val _simPicker = MutableStateFlow<SimPickerState?>(null)
    val simPicker = _simPicker.asStateFlow()


    val textFieldState = TextFieldState()
    private val searchQuery = snapshotFlow { textFieldState.text }.debounce(250.milliseconds)

    val state = combine(
        userPreferences.archivedConversations,
        conversationsRepository.fetchLatestConversations(),
        searchQuery
    ) { archived, conversations, search ->
        val archivedConversations =
            conversations.fastFilter { archived.contains(it.threadId.toString()) }
                .fastFilter { it.participants.fastAny { it.displayName.contains(search, true) } }

        ArchivedState(
            isLoading = false,
            conversations = archivedConversations.fastMap { it.toCuteConversation("") }
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        ArchivedState(isLoading = true)
    )

    fun handleThreadsAction(action: ConversationsAction) {
        when (action) {
            is ConversationsAction.CallNumber -> {
                viewModelScope.launch {
                    when (val result = callLauncher.launchCall(action.number, confirmation = callConfirmation)) {
                        LaunchCallResult.NotAllowed -> _events.send(ConversationsEvent.RequestDefaultDialer)
                        is LaunchCallResult.NeedsSimSelection -> _simPicker.update {
                            SimPickerState(action.number, result.choices)
                        }

                        else -> Unit
                    }
                }
            }

            is ConversationsAction.PickSim -> {
                val number = _simPicker.value?.number ?: return
                _simPicker.update { null }
                viewModelScope.launch {
                    if (callLauncher.launchCall(number, action.sim.handle) == LaunchCallResult.NotAllowed) {
                        _events.send(ConversationsEvent.RequestDefaultDialer)
                    }
                }
            }

            is ConversationsAction.DismissSimPicker -> _simPicker.update { null }

            else -> viewModelScope.launch {
                action.perform(userPreferences, conversationsRepository, messageNotificationManager)
            }
        }
    }


}

@Stable
data class ArchivedState(
    val isLoading: Boolean = false,
    val conversations: List<CuteConversation> = emptyList()
)