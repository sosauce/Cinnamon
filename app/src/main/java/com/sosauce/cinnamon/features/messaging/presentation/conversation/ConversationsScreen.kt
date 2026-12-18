@file:OptIn(
    ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalHazeApi::class
)

package com.sosauce.cinnamon.features.messaging.presentation.conversation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey
import com.sosauce.cinnamon.R
import com.sosauce.cinnamon.app.navigation.Screen
import com.sosauce.cinnamon.core.datastore.rememberConversationSwipeLeft
import com.sosauce.cinnamon.core.datastore.rememberConversationSwipeRight
import com.sosauce.cinnamon.core.ui.components.ConversationsSelectedBar
import com.sosauce.cinnamon.core.ui.components.pagingLoadStates
import com.sosauce.cinnamon.core.ui.components.searchbars.MainSearchbar
import com.sosauce.cinnamon.core.utils.LazyListKeys
import com.sosauce.cinnamon.core.utils.LocalScreen
import com.sosauce.cinnamon.core.utils.PermissionUtils
import com.sosauce.cinnamon.core.utils.selfAlignHorizontally
import com.sosauce.cinnamon.features.messaging.domain.CuteConversation
import com.sosauce.cinnamon.features.messaging.presentation.conversation.components.Conversation
import com.sosauce.cinnamon.features.messaging.presentation.conversation.components.ConversationSwipeBox
import com.sosauce.cinnamon.features.messaging.presentation.conversation.components.PinnedConversation
import com.sosauce.cinnamon.features.messaging.presentation.conversation.components.dialogs.DeleteConversationsDialog
import com.sosauce.cinnamon.setup.SetupDefaultMessageApp
import com.sosauce.nekobites.animations.AnimatedFab
import com.sosauce.nekobites.components.LoadingBox
import com.sosauce.nekobites.components.NoXFound
import com.sosauce.nekobites.components.SelectOverlayAction
import com.sosauce.nekobites.components.SelectOverlayItem
import com.sosauce.sweetselect.SweetSelectState
import com.sosauce.sweetselect.rememberSweetSelectState
import dev.chrisbanes.haze.ExperimentalHazeApi

@Composable
fun SharedTransitionScope.ConversationsScreen(
    state: ConversationsState,
    conversations: LazyPagingItems<CuteConversation>,
    textFieldState: TextFieldState,
    onNavigate: (Screen) -> Unit,
    onDefaultSmsAppChanged: (Boolean) -> Unit,
    onHandleConversationsAction: (ConversationsAction) -> Unit
) {
    val listState = rememberLazyListState()
    val sweetSelectState = rememberSweetSelectState<CuteConversation>()
    val isDefaultSmsApp by PermissionUtils.observeHasDefaultApp(PermissionUtils.SMS)
    val swipeRight by rememberConversationSwipeRight()
    val swipeLeft by rememberConversationSwipeLeft()
    var isRefreshing by remember { mutableStateOf(false) }
    val refreshState by remember(conversations) { derivedStateOf { conversations.loadState.refresh } }
    val pullToRefreshState = rememberPullToRefreshState()

    LaunchedEffect(isDefaultSmsApp) {
        onDefaultSmsAppChanged(isDefaultSmsApp)
    }

    LaunchedEffect(refreshState) {
        if (isRefreshing && refreshState !is LoadState.Loading) {
            isRefreshing = false
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {

            MainSearchbar(
                textFieldState = textFieldState,
                isInSelectionMode = sweetSelectState.isInSelectionMode,
                sortingMenu = {},
                fab = {
                    AnimatedVisibility(
                        visible = isDefaultSmsApp,
                        enter = slideInVertically { it },
                        exit = slideOutVertically { it }
                    ) {
                        AnimatedFab(
                            onClick = { onNavigate(Screen.StartConversation) },
                            icon = R.drawable.add
                        )
                    }
                },
                selectedBar = {
                    ConversationsSelectedBar(
                        modifier = Modifier.selfAlignHorizontally(),
                        // only what's loaded, see paging
                        items = state.pinnedConversations + conversations.itemSnapshotList.items,
                        multiSelectState = sweetSelectState,
                        onDeleteConversations = {
                            val threadIds = sweetSelectState.selectedItems.map { it.threadId }
                            onHandleConversationsAction(
                                ConversationsAction.DeleteConversations(
                                    threadIds
                                )
                            )
                            sweetSelectState.clearSelected()
                        },
                        onArchiveThreads = {
                            val threadIds = sweetSelectState.selectedItems.map { it.threadId }
                            onHandleConversationsAction(
                                ConversationsAction.ArchiveConversations(
                                    threadIds
                                )
                            )
                            sweetSelectState.clearSelected()
                        },
                        onPinThreads = {
                            val threadIds = sweetSelectState.selectedItems.map { it.threadId }
                            onHandleConversationsAction(
                                ConversationsAction.PinConversations(
                                    threadIds
                                )
                            )
                            sweetSelectState.clearSelected()
                        }
                    )
                },
                onNavigate = onNavigate
            )
        }
    ) { paddingValues ->


        if (!isDefaultSmsApp) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                SetupDefaultMessageApp(onNext = {})
            }
            return@Scaffold
        }

        LoadingBox(
            isLoading = state.isLoading
        ) {
            PullToRefreshBox(
                modifier = Modifier.fillMaxSize(),
                isRefreshing = isRefreshing,
                state = pullToRefreshState,
                indicator = {
                    PullToRefreshDefaults.LoadingIndicator(
                        state = pullToRefreshState,
                        isRefreshing = isRefreshing,
                        modifier = Modifier.align(Alignment.TopCenter)
                    )
                },
                onRefresh = {
                    isRefreshing = true
                    conversations.refresh()
                }
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize(),
                    contentPadding = paddingValues,
                    state = listState
                ) {
                    if (state.hasArchivedThreads) {
                        item(LazyListKeys.ARCHIVED) {
                            FilledTonalButton(
                                onClick = { onNavigate(Screen.ArchivedThreads) },
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier
                                    .animateItem()
                                    .selfAlignHorizontally()
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.archive),
                                    contentDescription = null
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(stringResource(R.string.archived))
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                    }

                    threadsList(
                        pinnedConversations = state.pinnedConversations,
                        conversations = conversations,
                        searchQuery = state.searchQuery,
                        sweetSelectState = sweetSelectState,
                        swipeRight = swipeRight,
                        swipeLeft = swipeLeft,
                        onNavigate = onNavigate,
                        sharedTransitionScope = this@ConversationsScreen,
                        onHandleConversationsAction = onHandleConversationsAction,
                        emptyState = {
                            NoXFound(
                                modifier = Modifier.animateItem(),
                                headlineText = R.string.no_convo_found,
                                bodyText = R.string.no_convo_found_desc,
                                icon = R.drawable.message_rounded
                            )
                        }
                    )
                }
            }
        }
    }
}

fun LazyListScope.threadsList(
    pinnedConversations: List<CuteConversation>,
    conversations: LazyPagingItems<CuteConversation>,
    searchQuery: String,
    sweetSelectState: SweetSelectState<CuteConversation>,
    swipeRight: String,
    swipeLeft: String,
    onNavigate: (Screen) -> Unit,
    sharedTransitionScope: SharedTransitionScope,
    emptyState: @Composable LazyItemScope.() -> Unit,
    onHandleConversationsAction: (ConversationsAction) -> Unit
) {
    threadsList(
        pinnedConversations = pinnedConversations,
        conversationCount = conversations.itemCount,
        conversationKey = conversations.itemKey { it.threadId },
        conversationAt = { conversations[it] },
        isEmpty = conversations.itemCount == 0 &&
                conversations.loadState.refresh is LoadState.NotLoading,
        searchQuery = searchQuery,
        sweetSelectState = sweetSelectState,
        swipeRight = swipeRight,
        swipeLeft = swipeLeft,
        onNavigate = onNavigate,
        sharedTransitionScope = sharedTransitionScope,
        emptyState = emptyState,
        onHandleConversationsAction = onHandleConversationsAction
    )

    pagingLoadStates(conversations)
}

fun LazyListScope.threadsList(
    pinnedConversations: List<CuteConversation>,
    conversations: List<CuteConversation>,
    sweetSelectState: SweetSelectState<CuteConversation>,
    swipeRight: String,
    swipeLeft: String,
    onNavigate: (Screen) -> Unit,
    sharedTransitionScope: SharedTransitionScope,
    emptyState: @Composable LazyItemScope.() -> Unit,
    onHandleConversationsAction: (ConversationsAction) -> Unit
) {
    threadsList(
        pinnedConversations = pinnedConversations,
        conversationCount = conversations.size,
        conversationKey = { conversations[it].threadId },
        conversationAt = { conversations[it] },
        isEmpty = conversations.isEmpty(),
        sweetSelectState = sweetSelectState,
        swipeRight = swipeRight,
        swipeLeft = swipeLeft,
        onNavigate = onNavigate,
        sharedTransitionScope = sharedTransitionScope,
        emptyState = emptyState,
        onHandleConversationsAction = onHandleConversationsAction
    )
}

private fun LazyListScope.threadsList(
    pinnedConversations: List<CuteConversation>,
    conversationCount: Int,
    conversationKey: (Int) -> Any,
    conversationAt: (Int) -> CuteConversation?,
    isEmpty: Boolean,
    searchQuery: String = "",
    sweetSelectState: SweetSelectState<CuteConversation>,
    swipeRight: String,
    swipeLeft: String,
    onNavigate: (Screen) -> Unit,
    sharedTransitionScope: SharedTransitionScope,
    emptyState: @Composable LazyItemScope.() -> Unit,
    onHandleConversationsAction: (ConversationsAction) -> Unit
) {
    item(LazyListKeys.PINNED_CONVERSATIONS) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .animateItem()
        ) {
            items(
                items = pinnedConversations,
                key = { it.threadId },
                contentType = { "pinned" }
            ) { conversation ->

                val isSelected by sweetSelectState.isSelectedAsState(conversation)

                SelectOverlayItem(
                    modifier = Modifier
                        .fillMaxHeight()
                        .animateItem(),
                    enabled = !sweetSelectState.isInSelectionMode,
                    actions = conversationSelectActions(
                        conversation = conversation,
                        isPinned = true,
                        onHandleConversationsAction = onHandleConversationsAction
                    ),
                    onSelect = { sweetSelectState.toggle(conversation) }
                ) { showOverlay ->
                    PinnedConversation(
                        modifier = Modifier.fillMaxHeight(),
                        conversation = conversation,
                        isSelected = isSelected,
                        isInSelectionMode = sweetSelectState.isInSelectionMode,
                        onClick = {
                            if (sweetSelectState.isInSelectionMode) {
                                sweetSelectState.toggle(conversation)
                            } else {
                                onNavigate(conversation.toDetailsScreen(searchQuery))
                            }
                        },
                        onLongClick = {
                            if (sweetSelectState.isInSelectionMode) {
                                sweetSelectState.toggle(conversation)
                            } else {
                                showOverlay()
                            }
                        }
                    )
                }
            }
        }
    }

    with(sharedTransitionScope) {
        items(
            count = conversationCount,
            key = conversationKey,
            contentType = { "conversation" }
        ) { index ->
            val conversation = conversationAt(index) ?: return@items

            val isSelected by sweetSelectState.isSelectedAsState(conversation)

            SelectOverlayItem(
                modifier = Modifier.animateItem(),
                enabled = !sweetSelectState.isInSelectionMode,
                actions = conversationSelectActions(
                    conversation = conversation,
                    isPinned = false,
                    onHandleConversationsAction = onHandleConversationsAction
                ),
                onSelect = { sweetSelectState.toggle(conversation) }
            ) { showOverlay ->
                ConversationSwipeBox(
                    conversation = conversation,
                    swipeRight = swipeRight,
                    swipeLeft = swipeLeft,
                    enabled = !sweetSelectState.isInSelectionMode,
                    onHandleConversationsAction = onHandleConversationsAction
                ) {
                    Conversation(
                        conversation = conversation,
                        onClick = {
                            if (sweetSelectState.isInSelectionMode) {
                                sweetSelectState.toggle(conversation)
                            } else {
                                onNavigate(conversation.toDetailsScreen(searchQuery))
                            }
                        },
                        onLongClick = {
                            if (sweetSelectState.isInSelectionMode) {
                                sweetSelectState.toggle(conversation)
                            } else {
                                showOverlay()
                            }
                        },
                        isSelected = isSelected
                    )
                }
            }
        }
    }
    if (isEmpty && pinnedConversations.isEmpty()) {
        item { emptyState() }
    }
}

@Composable
private fun conversationSelectActions(
    conversation: CuteConversation,
    isPinned: Boolean,
    onHandleConversationsAction: (ConversationsAction) -> Unit
): List<SelectOverlayAction> {
    var showDeleteDialog by remember { mutableStateOf(false) }
    val isArchived = LocalScreen.current is Screen.ArchivedThreads
    val threadIds = listOf(conversation.threadId)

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

    return listOf(
        SelectOverlayAction(
            label = stringResource(if (isPinned) R.string.unpin else R.string.pin),
            icon = if (isPinned) R.drawable.unpin else R.drawable.pin,
            onClick = { onHandleConversationsAction(ConversationsAction.PinConversations(threadIds)) }
        ),
        SelectOverlayAction(
            label = stringResource(if (isArchived) R.string.unarchive else R.string.archive),
            icon = if (isArchived) R.drawable.unarchive else R.drawable.archive,
            onClick = { onHandleConversationsAction(ConversationsAction.ArchiveConversations(threadIds)) }
        ),
        SelectOverlayAction(
            label = stringResource(R.string.delete),
            icon = R.drawable.delete,
            isDestructive = true,
            onClick = { showDeleteDialog = true }
        )
    )
}

/**
 * Opens the conversation, with its search prefilled when it matched [searchQuery] through its messages
 */
private fun CuteConversation.toDetailsScreen(searchQuery: String) = Screen.ConversationDetails(
    threadId = threadId,
    searchQuery = if (matchingMessagesCount > 0) searchQuery else ""
)
