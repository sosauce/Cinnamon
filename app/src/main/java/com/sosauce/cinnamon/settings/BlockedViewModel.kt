package com.sosauce.cinnamon.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sosauce.cinnamon.features.contacts.data.repository.ContactsRepository
import com.sosauce.cinnamon.features.contacts.domain.BlockedEntries
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class BlockedViewModel(
    private val contactsRepository: ContactsRepository
) : ViewModel() {

    val state: StateFlow<BlockedEntries?> = contactsRepository.fetchLatestBlocked()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun unblock(values: List<String>) {
        viewModelScope.launch { contactsRepository.unblock(values) }
    }
}
