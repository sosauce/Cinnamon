package com.sosauce.cinnamon.features.contacts.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.util.fastMap
import com.sosauce.cinnamon.R
import com.sosauce.cinnamon.app.navigation.Screen
import com.sosauce.cinnamon.core.ui.components.dialogs.BlockUnblockDialog
import com.sosauce.cinnamon.core.ui.components.items.CuteSwipeAction
import com.sosauce.cinnamon.core.ui.components.items.CuteSwipeBox
import com.sosauce.cinnamon.core.utils.SwipeAction
import com.sosauce.cinnamon.core.utils.getThreadIdOrCreate
import com.sosauce.cinnamon.features.contacts.domain.CuteContact
import com.sosauce.cinnamon.features.contacts.presentation.ContactsAction
import com.sosauce.cinnamon.features.contacts.presentation.components.dialogs.DeleteContactDialog
import com.sosauce.cinnamon.features.contacts.presentation.components.dialogs.NumberPickerDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ContactSwipeBox(
    contact: CuteContact,
    swipeRight: String,
    swipeLeft: String,
    enabled: Boolean,
    onHandleContactsAction: (ContactsAction) -> Unit,
    onNavigate: (Screen) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val numbers = contact.phoneNumbers.fastMap { it.number }
    val isBlocked = contact.phoneNumbers.isNotEmpty() && contact.phoneNumbers.all { it.isBlocked }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showBlockDialog by remember { mutableStateOf(false) }
    var onNumberPicked by remember { mutableStateOf<((String) -> Unit)?>(null) }

    val callNumber: (String) -> Unit = { number ->
        onHandleContactsAction(ContactsAction.CallNumber(number))
    }
    val messageNumber: (String) -> Unit = { number ->
        scope.launch {
            val threadId = withContext(Dispatchers.IO) { number.getThreadIdOrCreate(context) }
            onNavigate(Screen.ConversationDetails(threadId))
        }
    }

    fun withNumber(action: (String) -> Unit) {
        val onlyNumber = numbers.singleOrNull()
        if (onlyNumber != null) action(onlyNumber) else onNumberPicked = action
    }

    if (showDeleteDialog) {
        DeleteContactDialog(
            displayName = contact.displayName,
            onDismissRequest = { showDeleteDialog = false },
            onDelete = {
                onHandleContactsAction(ContactsAction.DeleteContacts(listOf(contact.id)))
                showDeleteDialog = false
            }
        )
    }

    if (showBlockDialog) {
        BlockUnblockDialog(
            displayName = contact.displayName,
            isBlocked = isBlocked,
            onDismissRequest = { showBlockDialog = false },
            onConfirm = {
                onHandleContactsAction(
                    if (isBlocked) ContactsAction.UnblockNumbers(numbers)
                    else ContactsAction.BlockNumbers(numbers)
                )
                showBlockDialog = false
            },
            confirmationText = if (isBlocked) null else stringResource(R.string.block_contact_u_sure, contact.displayName)
        )
    }

    onNumberPicked?.let { action ->
        NumberPickerDialog(
            onDismissRequest = { onNumberPicked = null },
            onPickNumber = { number ->
                onNumberPicked = null
                action(number)
            },
            phoneNumbers = numbers
        )
    }

    fun swipeAction(action: String): CuteSwipeAction? = when (action) {
        SwipeAction.EDIT -> CuteSwipeAction(
            icon = R.drawable.edit_filled,
            label = R.string.edit_contact
        ) { onHandleContactsAction(ContactsAction.EditContact(contact.id)) }

        SwipeAction.DELETE -> CuteSwipeAction(
            icon = R.drawable.delete_filled,
            label = R.string.delete,
            isDestructive = true
        ) { showDeleteDialog = true }

        SwipeAction.FAVORITE -> CuteSwipeAction(
            icon = if (contact.isFavorite) R.drawable.favorite else R.drawable.favorite_filled,
            label = if (contact.isFavorite) R.string.remove_favorite else R.string.add_favorite
        ) { onHandleContactsAction(ContactsAction.ToggleFavorite(listOf(contact))) }

        SwipeAction.CALL -> if (numbers.isEmpty()) null else CuteSwipeAction(
            icon = R.drawable.phone_filled,
            label = R.string.call
        ) { withNumber(callNumber) }

        SwipeAction.MESSAGE -> if (numbers.isEmpty()) null else CuteSwipeAction(
            icon = R.drawable.messages_filled,
            label = R.string.send_msg
        ) { withNumber(messageNumber) }

        SwipeAction.BLOCK -> if (numbers.isEmpty()) null else CuteSwipeAction(
            icon = R.drawable.block,
            label = if (isBlocked) R.string.unblock else R.string.block,
            isDestructive = !isBlocked
        ) { showBlockDialog = true }

        else -> null
    }

    CuteSwipeBox(
        modifier = modifier,
        rightAction = swipeAction(swipeRight),
        leftAction = swipeAction(swipeLeft),
        enabled = enabled,
        isHeld = { showDeleteDialog || showBlockDialog || onNumberPicked != null },
        content = content
    )
}
