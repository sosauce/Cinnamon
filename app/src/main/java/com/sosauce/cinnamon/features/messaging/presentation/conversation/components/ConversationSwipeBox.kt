package com.sosauce.cinnamon.features.messaging.presentation.conversation.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.sosauce.cinnamon.R
import com.sosauce.cinnamon.app.navigation.Screen
import com.sosauce.cinnamon.core.ui.components.dialogs.BlockUnblockDialog
import com.sosauce.cinnamon.core.ui.components.items.CuteSwipeAction
import com.sosauce.cinnamon.core.ui.components.items.CuteSwipeBox
import com.sosauce.cinnamon.core.utils.LocalScreen
import com.sosauce.cinnamon.core.utils.SwipeAction
import com.sosauce.cinnamon.core.utils.blockNumbers
import com.sosauce.cinnamon.core.utils.unblock
import com.sosauce.cinnamon.features.messaging.domain.CuteConversation
import com.sosauce.cinnamon.features.messaging.presentation.conversation.ConversationsAction
import com.sosauce.cinnamon.features.messaging.presentation.conversation.components.dialogs.DeleteConversationsDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun ConversationSwipeBox(
    conversation: CuteConversation,
    swipeRight: String,
    swipeLeft: String,
    enabled: Boolean,
    onHandleConversationsAction: (ConversationsAction) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isArchived = LocalScreen.current is Screen.ArchivedThreads
    val threadIds = listOf(conversation.threadId)
    val soloParticipant = conversation.participants.singleOrNull()
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showBlockDialog by remember { mutableStateOf(false) }

    if (showDeleteDialog) {
        DeleteConversationsDialog(
            onDismissRequest = { showDeleteDialog = false },
            onDelete = {
                onHandleConversationsAction(ConversationsAction.DeleteConversations(threadIds))
                showDeleteDialog = false
            },
            numberOfConversations = 1
        )
    }

    if (showBlockDialog && soloParticipant != null) {
        BlockUnblockDialog(
            displayName = soloParticipant.displayName,
            isBlocked = soloParticipant.isBlocked,
            onDismissRequest = { showBlockDialog = false },
            onConfirm = {
                scope.launch(Dispatchers.IO) {
                    if (soloParticipant.isBlocked) {
                        context.unblock(soloParticipant.rawNumber)
                    } else {
                        context.blockNumbers(listOf(soloParticipant.rawNumber))
                    }
                }
                showBlockDialog = false
            }
        )
    }

    fun swipeAction(action: String): CuteSwipeAction? = when (action) {
        SwipeAction.ARCHIVE -> CuteSwipeAction(
            icon = if (isArchived) R.drawable.unarchive_filled else R.drawable.archive_filled,
            label = if (isArchived) R.string.unarchive else R.string.archive
        ) { onHandleConversationsAction(ConversationsAction.ArchiveConversations(threadIds)) }

        SwipeAction.DELETE -> CuteSwipeAction(
            icon = R.drawable.delete_filled,
            label = R.string.delete,
            isDestructive = true
        ) { showDeleteDialog = true }

        SwipeAction.PIN -> CuteSwipeAction(
            icon = R.drawable.pin_filled,
            label = R.string.pin
        ) { onHandleConversationsAction(ConversationsAction.PinConversations(threadIds)) }

        SwipeAction.MARK_AS_READ -> if (conversation.read) null else CuteSwipeAction(
            icon = R.drawable.delivered,
            label = R.string.mark_as_read
        ) { onHandleConversationsAction(ConversationsAction.MarkAsRead(conversation.threadId)) }

        SwipeAction.BLOCK -> soloParticipant?.let {
            CuteSwipeAction(
                icon = R.drawable.block,
                label = if (it.isBlocked) R.string.unblock else R.string.block,
                isDestructive = !it.isBlocked
            ) { showBlockDialog = true }
        }

        SwipeAction.CALL -> soloParticipant?.let {
            CuteSwipeAction(
                icon = R.drawable.phone_filled,
                label = R.string.call
            ) { onHandleConversationsAction(ConversationsAction.CallNumber(it.rawNumber)) }
        }

        else -> null
    }

    CuteSwipeBox(
        modifier = modifier,
        rightAction = swipeAction(swipeRight),
        leftAction = swipeAction(swipeLeft),
        enabled = enabled,
        isHeld = { showDeleteDialog || showBlockDialog },
        content = content
    )
}
