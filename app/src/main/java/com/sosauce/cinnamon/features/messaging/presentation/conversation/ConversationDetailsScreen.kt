@file:OptIn(
    ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class,
    ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class,
    ExperimentalHazeMaterialsApi::class, ExperimentalZoomableApi::class
)

package com.sosauce.cinnamon.features.messaging.presentation.conversation

import android.content.ClipData
import android.telephony.PhoneNumberUtils
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.retain.RetainedEffect
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import coil3.compose.AsyncImage
import com.skydoves.cloudy.cloudy
import com.sosauce.cinnamon.R
import com.sosauce.cinnamon.app.navigation.Screen
import com.sosauce.cinnamon.core.datastore.rememberChatZoomScale
import com.sosauce.cinnamon.core.datastore.rememberEnablePinchToZoom
import com.sosauce.cinnamon.core.telephony.message.ActiveThreadId
import com.sosauce.cinnamon.core.ui.CinnamonTheme
import com.sosauce.cinnamon.core.ui.components.CuteHero
import com.sosauce.cinnamon.core.ui.components.pagingLoadStates
import com.sosauce.cinnamon.core.utils.beautifyNumber
import com.sosauce.cinnamon.core.utils.isEmoji
import com.sosauce.cinnamon.features.messaging.data.local.conversationSettings.ConversationSettingActions
import com.sosauce.cinnamon.features.messaging.domain.CuteMessage
import com.sosauce.cinnamon.features.messaging.domain.MessageType
import com.sosauce.cinnamon.features.messaging.domain.Participant
import com.sosauce.cinnamon.features.messaging.domain.listKey
import com.sosauce.cinnamon.features.messaging.presentation.conversation.about.contactScreen
import com.sosauce.cinnamon.features.messaging.presentation.conversation.components.TextingUnavailableBar
import com.sosauce.cinnamon.features.messaging.presentation.conversation.components.TextingUnavailableReason
import com.sosauce.cinnamon.features.messaging.presentation.conversation.components.bottombar.ConversationBottomBar
import com.sosauce.cinnamon.features.messaging.presentation.conversation.components.bubble.MessageLayout
import com.sosauce.cinnamon.features.messaging.presentation.conversation.components.bubble.MmsBubble
import com.sosauce.cinnamon.features.messaging.presentation.conversation.components.bubble.SandwichPosition
import com.sosauce.cinnamon.features.messaging.presentation.conversation.components.bubble.TextBubble
import com.sosauce.cinnamon.features.messaging.presentation.conversation.components.dialogs.MessageInfoDialog
import com.sosauce.cinnamon.features.messaging.presentation.conversation.components.topbars.ConversationSearchTopBar
import com.sosauce.cinnamon.features.messaging.presentation.conversation.components.topbars.ConversationTopBar
import com.sosauce.cinnamon.features.messaging.presentation.conversation.components.topbars.DeleteMessagesDialog
import com.sosauce.cinnamon.features.messaging.presentation.conversation.components.topbars.SelectedTopBar
import com.sosauce.cinnamon.features.phone.domain.CuteSimCard
import com.sosauce.nekobites.animations.bouncySpec
import com.sosauce.nekobites.components.LoadingBox
import com.sosauce.nekobites.components.SelectOverlayAction
import com.sosauce.nekobites.components.SelectOverlayItem
import com.sosauce.sweetselect.SweetSelectState
import com.sosauce.sweetselect.rememberSweetSelectState
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import net.engawapg.lib.zoomable.ExperimentalZoomableApi

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SharedTransitionScope.ConversationDetailsScreen(
    state: ConversationDetailsState,
    messages: LazyPagingItems<CuteMessage>,
    searchTextFieldState: TextFieldState,
    prefilledMessage: String,
    onDeleteConversation: () -> Unit,
    onHandleConversationSettingsActions: (ConversationSettingActions) -> Unit,
    onHandleConversationActions: (ConversationActions) -> Unit,
    onNavigateUp: () -> Unit,
    onNavigate: (Screen) -> Unit
) {

    val listState = rememberLazyListState()
    val sweetSelectState = rememberSweetSelectState<CuteMessage>()
    val lifecycleOwner = LocalLifecycleOwner.current
    var chatFontScale by rememberChatZoomScale()
    val pinchToZoom by rememberEnablePinchToZoom()
    var liveFontScale by remember { mutableFloatStateOf(chatFontScale) }
    LaunchedEffect(chatFontScale) { liveFontScale = chatFontScale }
    val isGroupChat = state.participants.size > 1
    val senderOf = rememberSenderResolver(state.participants)

    val density = LocalDensity.current
    val scaledDensity = remember(density, liveFontScale) {
        Density(
            density = density.density,
            fontScale = density.fontScale * liveFontScale
        )
    }


    RetainedEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_CREATE, Lifecycle.Event.ON_RESUME, Lifecycle.Event.ON_START -> ActiveThreadId.threadId =
                    state.threadId

                else -> ActiveThreadId.threadId = null
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onRetire { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val scheduledCount = state.scheduledMessages.size
    val totalCount = scheduledCount + messages.itemCount

    /**
     * Message at [listIndex] of the conversation list without triggering a page load,
     * null if out of bounds or not loaded yet.
     */
    fun messageAt(listIndex: Int): CuteMessage? = when {
        listIndex < 0 || listIndex >= totalCount -> null
        listIndex < scheduledCount -> state.scheduledMessages[listIndex]
        else -> messages.peek(listIndex - scheduledCount)
    }

    val search = state.search
    val highlightQuery = search.query.takeIf { search.isActive && it.isNotBlank() }
    val focusedMatchKey = search.currentMatch?.key

    // Scroll to the bottom when a new message shows up (sent, received or scheduled).
    // Ignores the key going null -> non-null, which happens when pages get dropped by a search jump.
    val newestMessageKey = messageAt(0)?.listKey
    var lastNewestMessageKey by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(newestMessageKey) {
        if (newestMessageKey == null) return@LaunchedEffect
        if (
            lastNewestMessageKey != null &&
            lastNewestMessageKey != newestMessageKey &&
            !search.isActive
        ) {
            listState.animateScrollToItem(0)
        }
        lastNewestMessageKey = newestMessageKey
    }

    // Bring the focused search match into view, unloaded pages get loaded once we land on them
    LaunchedEffect(search.currentMatch) {
        val match = search.currentMatch ?: return@LaunchedEffect
        val distance = abs(listState.firstVisibleItemIndex - match.listIndex)
        if (distance > SEARCH_ANIMATED_SCROLL_MAX_DISTANCE) {
            listState.scrollToItem(match.listIndex)
        } else {
            listState.animateScrollToItem(match.listIndex)
        }
    }

    BackHandler(enabled = search.isActive && !sweetSelectState.isInSelectionMode) {
        onHandleConversationActions(ConversationActions.CloseSearch)
    }

    val topBarMode = when {
        sweetSelectState.isInSelectionMode -> TopBarMode.SELECTION
        search.isActive -> TopBarMode.SEARCH
        else -> TopBarMode.DEFAULT
    }

    LoadingBox(
        isLoading = state.isLoading
    ) {
        val screenOpenedAt = remember { System.currentTimeMillis() }
        val scheduledKeysOnOpen = remember { state.scheduledMessages.map { it.listKey }.toSet() }
        val animatedBubbleKeys = remember { mutableSetOf<String>() }
        Scaffold(
            topBar = {
                AnimatedContent(
                    targetState = topBarMode,
                    transitionSpec = {
                        ContentTransform(
                            targetContentEnter = slideInVertically(bouncySpec()) { -it } + fadeIn(),
                            initialContentExit = slideOutVertically(bouncySpec()) { -it } + fadeOut(),
                            sizeTransform = SizeTransform(clip = false)
                        )
                    }
                ) { mode ->
                    when (mode) {
                        TopBarMode.SELECTION -> SelectedTopBar(
                            sweetSelectState = sweetSelectState,
                            onSelectAll = {
                                // only what's loaded, see paging
                                sweetSelectState.toggleAll(
                                    state.scheduledMessages + messages.itemSnapshotList.items
                                )
                            },
                            onUnselectAll = sweetSelectState::clearSelected,
                            onNavigate = onNavigate,
                            onHandleConversationActions = onHandleConversationActions
                        )

                        TopBarMode.SEARCH -> ConversationSearchTopBar(
                            textFieldState = searchTextFieldState,
                            search = search,
                            onHandleConversationActions = onHandleConversationActions
                        )

                        TopBarMode.DEFAULT -> ConversationTopBar(
                            state = state,
                            onNavigateUp = onNavigateUp,
                            onNavigate = onNavigate,
                            onDeleteConversation = onDeleteConversation,
                            onHandleConversationActions = onHandleConversationActions
                        )
                    }
                }
            },
            bottomBar = {
                when {
                    state.isShortCode -> TextingUnavailableBar(
                        reason = TextingUnavailableReason.SHORT_CODE
                    )

                    state.participants.firstOrNull()?.isBlocked == true -> TextingUnavailableBar(
                        reason = TextingUnavailableReason.BLOCKED
                    )

                    else -> {
                        ConversationBottomBar(
                            state = state,
                            listState = listState,
                            prefilledMessage = prefilledMessage,
                            onSaveDraft = { draft ->
                                onHandleConversationSettingsActions(
                                    ConversationSettingActions.UpsertDraft(draft)
                                )
                            },
                            onHandleConversationActions = onHandleConversationActions
                        )
                    }
                }
            }
        ) { paddingValues ->

            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(pinchToZoom) {
                        if (!pinchToZoom) return@pointerInput
                        awaitEachGesture {
                            awaitFirstDown(
                                requireUnconsumed = false,
                                pass = PointerEventPass.Initial
                            )
                            var zoomed = false
                            do {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                if (event.changes.count { it.pressed } >= 2) {
                                    liveFontScale = (liveFontScale * event.calculateZoom())
                                        .coerceIn(0.9f, 2.2f)
                                    zoomed = true
                                    event.changes.forEach { it.consume() }
                                }
                            } while (event.changes.any { it.pressed })
                            if (zoomed) chatFontScale = liveFontScale
                        }
                    }
            ) {
                AsyncImage(
                    model = state.settings.wallpaper,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .cloudy(
                            state.settings.wallpaperBlurIntensity,
                            state.settings.wallpaperBlurIntensity > 0
                        )
                )
                CompositionLocalProvider(
                    LocalDensity provides scaledDensity
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize(),
                        state = listState,
                        contentPadding = paddingValues,
                        reverseLayout = true
                    ) {


                        // List order (reversed layout, index 0 = bottom/newest):
                        // scheduled messages first, then the paged SMS/MMS.
                        // Date headers are drawn inside the oldest message of each day so that
                        // list indexes always map 1:1 to messages (needed to jump to search results).

                        val messageItem: @Composable LazyItemScope.(Int, CuteMessage) -> Unit =
                            { listIndex, message ->
                                val older = messageAt(listIndex + 1)
                                val newer = messageAt(listIndex - 1)
                                val isOldest = listIndex == totalCount - 1
                                val animateIn = remember(message.listKey) {
                                    val isNew = if (message.isScheduled) {
                                        message.listKey !in scheduledKeysOnOpen
                                    } else {
                                        message.timestamp >= screenOpenedAt
                                    }
                                    isNew && animatedBubbleKeys.add(message.listKey)
                                }

                                ConversationMessageItem(
                                    message = message,
                                    older = older,
                                    newer = newer,
                                    showDateHeader = older?.let { it.date != message.date }
                                        ?: isOldest,
                                    sweetSelectState = sweetSelectState,
                                    isGroupChat = isGroupChat,
                                    participants = state.participants,
                                    sims = state.sims,
                                    senderOf = senderOf,
                                    highlightQuery = highlightQuery,
                                    isFocusedMatch = focusedMatchKey == message.listKey,
                                    animateIn = animateIn,
                                    onHandleConversationActions = onHandleConversationActions,
                                    onNavigate = onNavigate
                                )
                            }

                        itemsIndexed(
                            items = state.scheduledMessages,
                            key = { _, message -> message.listKey },
                            contentType = { _, _ -> "scheduled" }
                        ) { index, message ->
                            messageItem(index, message)
                        }

                        items(
                            count = messages.itemCount,
                            key = messages.itemKey { it.listKey },
                            contentType = messages.itemContentType { it.isMms }
                        ) { index ->
                            val message = messages[index]
                            if (message != null) {
                                messageItem(scheduledCount + index, message)
                            } else {
                                // placeholder while the page loads
                                Spacer(Modifier
                                    .fillMaxWidth()
                                    .height(56.dp))
                            }
                        }

                        if (
                            totalCount == 0 &&
                            messages.loadState.refresh is LoadState.NotLoading
                        ) {
                            item {
                                CuteHero(
                                    icon = R.drawable.message_rounded,
                                    title = stringResource(R.string.conversation_starter),
                                    description = stringResource(R.string.conversation_starter_desc),
                                    size = 140.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 24.dp)
                                )
                            }
                        }

                        pagingLoadStates(messages)
                    }
                }
            }

        }
    }
}

private enum class TopBarMode { DEFAULT, SELECTION, SEARCH }

// Past this many items a smooth scroll gets slow, so we jump instead
internal const val SEARCH_ANIMATED_SCROLL_MAX_DISTANCE = 40

@Composable
private fun LazyItemScope.ConversationMessageItem(
    message: CuteMessage,
    older: CuteMessage?,
    newer: CuteMessage?,
    showDateHeader: Boolean,
    sweetSelectState: SweetSelectState<CuteMessage>,
    isGroupChat: Boolean,
    participants: List<Participant>,
    sims: Map<Int, CuteSimCard>,
    senderOf: (CuteMessage) -> Participant?,
    highlightQuery: String?,
    isFocusedMatch: Boolean,
    animateIn: Boolean = false,
    onHandleConversationActions: (ConversationActions) -> Unit,
    onNavigate: (Screen) -> Unit
) {
    val sender = if (isGroupChat && message.type == MessageType.RECEIVED) senderOf(message) else null

    // bubbles only connect with neighbours from the same day, of the same type and,
    // in group chats, from the same sender
    fun connectsWith(other: CuteMessage?): Boolean {
        if (other == null || other.date != message.date || other.type != message.type) return false
        return sender == null || senderOf(other) == sender
    }

    val sameAsPrev = connectsWith(older)
    val sameAsNext = connectsWith(newer)

    val sandwichPosition = when {
        !sameAsPrev && !sameAsNext -> SandwichPosition.SOLO
        !sameAsPrev && sameAsNext -> SandwichPosition.TOP
        sameAsPrev && sameAsNext -> SandwichPosition.MIDDLE
        sameAsPrev && !sameAsNext -> SandwichPosition.BOTTOM
        else -> SandwichPosition.SOLO
    }

    val isSelected by sweetSelectState.isSelectedAsState(message)
    var isTimestampVisible by remember { mutableStateOf(false) }

    Column(Modifier.animateItem()) {
        if (showDateHeader) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = message.date,
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier
                        .background(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(50)
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        SelectOverlayItem(
            enabled = !sweetSelectState.isInSelectionMode,
            actions = messageSelectActions(
                message = message,
                participants = participants,
                sims = sims,
                senderOf = senderOf,
                onNavigate = onNavigate,
                onHandleConversationActions = onHandleConversationActions
            ),
            onSelect = { sweetSelectState.toggle(message) }
        ) { showOverlay ->
            MessageLayout(
                message = message,
                sandwichPosition = sandwichPosition,
                isSelected = isSelected,
                isGroupChat = isGroupChat,
                isTimestampVisible = isTimestampVisible,
                onClick = {
                    when {
                        sweetSelectState.isInSelectionMode -> sweetSelectState.toggle(message)
                        message.type == MessageType.FAILED -> onHandleConversationActions(
                            ConversationActions.RetryMessage(message)
                        )

                        else -> isTimestampVisible = !isTimestampVisible
                    }
                },
                onLongClick = {
                    if (sweetSelectState.isInSelectionMode) {
                        sweetSelectState.toggle(message)
                    } else {
                        showOverlay()
                    }
                },
                sender = sender,
                onSenderClick = { sender?.let { onNavigate(it.contactScreen()) } },
                animateIn = animateIn,
                statusContent = {
                    AnimatedContent(
                        targetState = message.type
                    ) {
                        when (it) {
                            MessageType.SENDING -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularWavyProgressIndicator(
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.sending),
                                        style = MaterialTheme.typography.labelLargeEmphasized,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            MessageType.FAILED -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.info),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.not_sent) + ", " +
                                                stringResource(R.string.tap_to_retry),
                                        style = MaterialTheme.typography.labelLargeEmphasized,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }

                            else -> Unit
                        }
                    }

                }
            ) {

                val bubbleColor = when {
                    message.body.isEmoji() || message.isScheduled -> Color.Transparent
                    message.type == MessageType.RECEIVED -> MaterialTheme.colorScheme.surfaceContainerHigh
                    else -> MaterialTheme.colorScheme.primary
                }
                if (message.isMms) {
                    MmsBubble(
                        message = message,
                        sandwichPosition = sandwichPosition,
                        bubbleColor = bubbleColor,
                        onHandleConversationActions = onHandleConversationActions,
                        highlightQuery = highlightQuery,
                        isFocusedMatch = isFocusedMatch
                    )
                } else {
                    TextBubble(
                        body = message.body,
                        type = message.type,
                        sandwichPosition = sandwichPosition,
                        isScheduled = message.isScheduled,
                        bubbleColor = bubbleColor,
                        highlightQuery = highlightQuery,
                        isFocusedMatch = isFocusedMatch
                    )
                }
            }
        }
    }
}

@Composable
private fun messageSelectActions(
    message: CuteMessage,
    participants: List<Participant>,
    sims: Map<Int, CuteSimCard>,
    senderOf: (CuteMessage) -> Participant?,
    onNavigate: (Screen) -> Unit,
    onHandleConversationActions: (ConversationActions) -> Unit
): List<SelectOverlayAction> {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }

    if (showInfoDialog) {
        MessageInfoDialog(
            message = message,
            correspondents = if (message.type == MessageType.RECEIVED) {
                listOfNotNull(senderOf(message) ?: participants.firstOrNull())
            } else {
                participants
            },
            sim = message.subId?.let { sims[it] },
            onDismissRequest = { showInfoDialog = false }
        )
    }

    if (showDeleteDialog) {
        DeleteMessagesDialog(
            numberOfMessages = 1,
            onDismissRequest = { showDeleteDialog = false },
            onDelete = {
                onHandleConversationActions(ConversationActions.DeleteSelectedMessages(listOf(message)))
                showDeleteDialog = false
            }
        )
    }

    return buildList {
        if (message.type == MessageType.FAILED) {
            add(
                SelectOverlayAction(
                    label = stringResource(R.string.retry),
                    icon = R.drawable.restart_alt,
                    onClick = {
                        onHandleConversationActions(ConversationActions.RetryMessage(message))
                    }
                )
            )
        }
        add(
            SelectOverlayAction(
                label = stringResource(R.string.forward),
                icon = R.drawable.forward,
                onClick = { onNavigate(Screen.Forwarding(message.body)) }
            )
        )
        add(
            SelectOverlayAction(
                label = stringResource(R.string.copy),
                icon = R.drawable.copy,
                onClick = {
                    scope.launch(Dispatchers.IO) {
                        clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("", message.body)))
                    }
                }
            )
        )
        add(
            SelectOverlayAction(
                label = stringResource(R.string.info),
                icon = R.drawable.info,
                onClick = { showInfoDialog = true }
            )
        )
        add(
            SelectOverlayAction(
                label = stringResource(R.string.delete),
                icon = R.drawable.delete,
                isDestructive = true,
                onClick = { showDeleteDialog = true }
            )
        )
    }
}

/**
 * Maps a received message to the participant who sent it, a participant is made up from the
 * address when it doesn't match any, null when the sender is unknown.
 */
@Composable
private fun rememberSenderResolver(participants: List<Participant>): (CuteMessage) -> Participant? {
    return remember(participants) {
        val cache = mutableMapOf<String, Participant>()
        val resolver: (CuteMessage) -> Participant? = { message ->
            message.senderAddress?.let { address ->
                cache.getOrPut(address) {
                    participants.firstOrNull { PhoneNumberUtils.compare(it.rawNumber, address) }
                        ?: Participant(
                            rawNumber = address,
                            displayName = address.beautifyNumber(),
                            photoUriString = null,
                            isBlocked = false
                        )
                }
            }
        }
        resolver
    }
}

@Preview(showBackground = true)
@Composable
private fun GroupChatPreview() {
    val alice = Participant(rawNumber = "+33600000001", displayName = "Alice", photoUriString = null, isBlocked = false, contactId = 1)
    val bob = Participant(rawNumber = "+33600000002", displayName = "Bob", photoUriString = null, isBlocked = false, contactId = 2)
    val unknown = Participant(rawNumber = "+33600000003", displayName = "+33 6 00 00 00 03", photoUriString = null, isBlocked = false)
    val participants = listOf(alice, bob, unknown)

    val script = listOf(
        alice to "Who's up for dinner tonight?",
        alice to "Thinking that new ramen place",
        bob to "I'm in!",
        null to "Same, 8pm?",
        unknown to "Count me in too",
        bob to "8 works",
        bob to "I'll book a table",
        alice to "\uD83C\uDF5C",
        null to "See you there"
    )
    val messages = script.mapIndexed { index, [sender, body] ->
        CuteMessage(
            id = index.toLong(),
            body = body,
            type = if (sender == null) MessageType.SENT else MessageType.RECEIVED,
            date = "Nov 19",
            time = "19:${(10 + index).toString().padStart(2, '0')}",
            timestamp = index.toLong(),
            threadId = 1,
            read = true,
            isMms = false,
            isScheduled = false,
            delivered = sender == null,
            senderAddress = sender?.rawNumber
        )
    }.asReversed()

    CinnamonTheme {
        val sweetSelectState = rememberSweetSelectState<CuteMessage>()
        val senderOf: (CuteMessage) -> Participant? = { message ->
            participants.firstOrNull { it.rawNumber == message.senderAddress }
        }

        LazyColumn(reverseLayout = true) {
            itemsIndexed(
                messages,
                key = { _, message -> message.listKey },
                contentType = { _, _ -> "message" }
            ) { index, message ->
                ConversationMessageItem(
                    message = message,
                    older = messages.getOrNull(index + 1),
                    newer = messages.getOrNull(index - 1),
                    showDateHeader = index == messages.lastIndex,
                    sweetSelectState = sweetSelectState,
                    isGroupChat = true,
                    participants = participants,
                    sims = emptyMap(),
                    senderOf = senderOf,
                    highlightQuery = null,
                    isFocusedMatch = false,
                    onHandleConversationActions = {},
                    onNavigate = {}
                )
            }
        }
    }
}
