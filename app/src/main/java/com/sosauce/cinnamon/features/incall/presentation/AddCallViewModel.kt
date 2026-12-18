@file:OptIn(kotlinx.coroutines.FlowPreview::class)

package com.sosauce.cinnamon.features.incall.presentation

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import com.sosauce.cinnamon.features.contacts.data.repository.ContactsRepository
import com.sosauce.cinnamon.features.contacts.domain.CuteContact
import com.sosauce.cinnamon.features.contacts.presentation.ContactsListItem
import com.sosauce.cinnamon.features.contacts.presentation.ContactsPager
import com.sosauce.cinnamon.features.contacts.presentation.searchResults
import com.sosauce.cinnamon.features.contacts.presentation.toPhoneContactsSelection
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.stateIn
import kotlin.time.Duration.Companion.milliseconds

class AddCallViewModel(
    contactsRepository: ContactsRepository
) : ViewModel() {
    private val query = snapshotFlow { textFieldState.text.toString() }
        .debounce(250.milliseconds)
        .distinctUntilChanged()

    private val pager = ContactsPager(
        contactsRepository = contactsRepository,
        scope = viewModelScope,
        selection = contactsRepository.searchResults(query)
            .map { it.toPhoneContactsSelection() },
        sortAscending = flowOf(true)
    )

    val textFieldState = TextFieldState()

    val state = combine(
        pager.favorites
    ) { favorites ->
        AddCallState(
            isLoading = false,
            favorites = favorites.firstOrNull().orEmpty()
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        AddCallState(true)
    )

    val contacts: Flow<PagingData<ContactsListItem>> = pager.contacts
}

data class AddCallState(
    val isLoading: Boolean = false,
    val favorites: List<CuteContact> = emptyList()
)
