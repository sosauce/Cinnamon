@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalHazeMaterialsApi::class)

package com.sosauce.cinnamon.features.messaging.presentation.conversation.components.bottombar

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.telephony.SmsMessage
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.ripple
import androidx.compose.material3.toShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.layout.layout
import com.sosauce.cinnamon.features.messaging.presentation.conversation.SEARCH_ANIMATED_SCROLL_MAX_DISTANCE
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorPosition
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.retain.RetainedEffect
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEach
import androidx.compose.ui.util.fastMap
import androidx.compose.ui.window.Popup
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sosauce.cinnamon.R
import com.sosauce.cinnamon.app.providers.ComposeFileProvider
import com.sosauce.cinnamon.core.datastore.rememberShowCharCount
import com.sosauce.cinnamon.core.utils.selfAlignHorizontally
import com.sosauce.cinnamon.core.utils.toDateAndTime
import com.sosauce.cinnamon.features.messaging.data.local.scheduledMessages.ScheduledMessageEntity
import com.sosauce.cinnamon.features.messaging.presentation.conversation.ConversationActions
import com.sosauce.cinnamon.features.messaging.presentation.conversation.ConversationDetailsState
import com.sosauce.cinnamon.features.messaging.presentation.conversation.components.dialogs.ScheduleMessageDialog
import com.sosauce.nekobites.animations.AnimatedCounter
import com.sosauce.nekobites.animations.bouncySpec
import com.sosauce.nekobites.animations.rememberAnimatedShape
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf
import androidx.compose.animation.SizeTransform
import androidx.compose.runtime.saveable.rememberSaveable

@Composable
fun ConversationBottomBar(
    state: ConversationDetailsState,
    listState: LazyListState,
    onSaveDraft: (String) -> Unit,
    prefilledMessage: String,
    onHandleConversationActions: (ConversationActions) -> Unit
) {
    val viewModel = koinViewModel<BottomBarViewModel>(
        parameters = { parametersOf(state.threadId, prefilledMessage) }
    )
    val bottomBarState by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val haptics = LocalHapticFeedback.current
    val voiceRecorder = rememberVoiceRecorder()

    var showSchedulerDialog by remember { mutableStateOf(false) }
    var isPickerExpanded by remember { mutableStateOf(false) }

    val attachmentOptions = rememberAttachmentOptions(
        viewModel = viewModel,
        onPicked = { isPickerExpanded = false },
        onSchedule = {
            if (bottomBarState.attachments.isEmpty()) showSchedulerDialog = true
        }
    )

    fun send() {
        val clip = voiceRecorder.preview
        val message = bottomBarState.message
        val attachments = clip?.let { listOf(it.uri) } ?: bottomBarState.attachments
        val sendAt = bottomBarState.scheduledTime
        val addresses = state.participants.fastMap { it.rawNumber }

        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        onHandleConversationActions(
            if (clip == null && sendAt != null && attachments.isEmpty()) {
                ConversationActions.ScheduleMessage(
                    ScheduledMessageEntity(
                        threadId = state.threadId,
                        addresses = addresses,
                        message = message,
                        sendAt = sendAt
                    )
                )
            } else {
                ConversationActions.SendMessage(
                    addresses = addresses,
                    message = message,
                    attachments = attachments
                )
            }
        )
        if (clip != null) voiceRecorder.consumePreview()
        viewModel.resetState()
    }

    RetainedEffect(Unit) {
        onRetire { onSaveDraft(bottomBarState.message) }
    }

    LaunchedEffect(voiceRecorder.preview) {
        val clip = voiceRecorder.preview ?: return@LaunchedEffect
        if (viewModel.isTooLargeForMms(clip.uri)) {
            val error = resources.getQuantityString(R.plurals.plural_files_too_large_mms, 1, 1)
            Toast.makeText(context, error, Toast.LENGTH_SHORT).show()
            voiceRecorder.discardPreview()
        }
    }

    if (showSchedulerDialog) {
        ScheduleMessageDialog(
            onDismissRequest = { showSchedulerDialog = false },
            onSetScheduledTime = viewModel::setScheduledTime
        )
    }

    val containerColor = MaterialTheme.colorScheme.surfaceContainer

    Column(
        modifier = Modifier
            .selfAlignHorizontally()
            .fillMaxWidth(0.95f)
    ) {
        ScrollToBottomCookie(listState, Modifier.align(Alignment.End))
        ScheduledTimeBanner(bottomBarState.scheduledTime, viewModel::removeScheduledTime)
        AttachmentsBox(bottomBarState.attachments, viewModel::removeAttachment)

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .imePadding()
                .navigationBarsPadding()
                .drawWithCache {
                    val radius = (size.height / 2f).coerceAtMost(28.dp.toPx())
                    onDrawBehind {
                        drawRoundRect(color = containerColor, cornerRadius = CornerRadius(radius))
                    }
                }
                .padding(6.dp)
        ) {
            AnimatedVisibility(
                visible = !voiceRecorder.isRecording && voiceRecorder.preview == null,
                enter = fadeIn() + scaleIn() + expandHorizontally(),
                exit = fadeOut() + scaleOut() + shrinkHorizontally()
            ) {
                AttachmentPicker(
                    expanded = isPickerExpanded,
                    options = attachmentOptions,
                    onToggle = { isPickerExpanded = !isPickerExpanded }
                )
            }

            MessageArea(
                voiceRecorder = voiceRecorder,
                textFieldState = viewModel.textFieldState,
                message = bottomBarState.message,
                modifier = Modifier.weight(1f)
            )

            TrailingButton(
                voiceRecorder = voiceRecorder,
                hasContent = bottomBarState.message.isNotBlank() ||
                        bottomBarState.attachments.isNotEmpty(),
                isScheduled = bottomBarState.scheduledTime != null,
                onRecordStart = { isPickerExpanded = false },
                onSend = ::send
            )
        }
    }
}

@Composable
private fun rememberAttachmentOptions(
    viewModel: BottomBarViewModel,
    onPicked: () -> Unit,
    onSchedule: () -> Unit
): List<MoreOptions> {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    var cameraPicture by rememberSaveable { mutableStateOf<Uri?>(null) }

    fun addIfNotTooLarge(uris: List<Uri>) {
        scope.launch {
            val [tooLarge, sendable] = uris.partition { viewModel.isTooLargeForMms(it) }
            if (tooLarge.isNotEmpty()) {
                val error = resources.getQuantityString(
                    R.plurals.plural_files_too_large_mms, tooLarge.size, tooLarge.size
                )
                Toast.makeText(context, error, Toast.LENGTH_SHORT).show()
            }
            viewModel.addAttachments(sendable)
        }
    }

    val media = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia()
    ) { addIfNotTooLarge(it) }
    val camera = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) cameraPicture?.let { viewModel.addAttachments(listOf(it)) }
        cameraPicture = null
    }
    val documents = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { addIfNotTooLarge(it) }

    return listOf(
        MoreOptions(
            onClick = {
                onPicked()
                val uri = ComposeFileProvider.getImageUri(context)
                cameraPicture = uri
                camera.launch(uri)
            },
            icon = R.drawable.camera,
            text = R.string.camera
        ),
        MoreOptions(
            onClick = {
                onPicked()
                media.launch(PickVisualMediaRequest(PickVisualMedia.ImageAndVideo))
            },
            icon = R.drawable.gallery,
            text = R.string.gallery
        ),
        MoreOptions(
            onClick = {
                onPicked()
                documents.launch(arrayOf("*/*"))
            },
            icon = R.drawable.attach_file,
            text = R.string.attach_file
        ),
        MoreOptions(
            onClick = {
                onPicked()
                onSchedule()
            },
            icon = R.drawable.schedule,
            text = R.string.schedule_message
        )
    )
}

@Composable
private fun MessageArea(
    voiceRecorder: VoiceRecorder,
    textFieldState: TextFieldState,
    message: String,
    modifier: Modifier = Modifier
) {
    val showCharCount by rememberShowCharCount()
    val preview = voiceRecorder.preview
    val mode = when {
        preview != null -> VoiceMode.Preview(preview)
        voiceRecorder.isRecording -> VoiceMode.Recording
        else -> VoiceMode.Idle
    }

    AnimatedContent(
        targetState = mode,
        modifier = modifier,
        transitionSpec = {
            slideInVertically { it } + fadeIn() togetherWith slideOutVertically { it } + fadeOut()
        }
    ) { target ->
        when (target) {
            VoiceMode.Idle -> MessageTextField(
                textFieldState = textFieldState,
                message = message,
                cornerRadius = 28.dp,
                showCharCount = showCharCount
            )

            VoiceMode.Recording -> RecordingIndicator(
                elapsedMs = { voiceRecorder.elapsedMs },
                amplitudes = { voiceRecorder.amplitudes },
                cancelArmed = voiceRecorder.isCancelArmed,
                lockArmed = voiceRecorder.isLockArmed,
                locked = voiceRecorder.isLocked
            )

            is VoiceMode.Preview -> VoicePreview(
                clip = target.clip,
                isPlaying = voiceRecorder.isPlaying,
                positionMs = { voiceRecorder.playbackPositionMs },
                onTogglePlayback = voiceRecorder::togglePlayback,
                onDiscard = voiceRecorder::discardPreview
            )
        }
    }
}

@Composable
private fun TrailingButton(
    voiceRecorder: VoiceRecorder,
    hasContent: Boolean,
    isScheduled: Boolean,
    onRecordStart: () -> Unit,
    onSend: () -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    var hasMicPermission by remember {
        mutableStateOf(
            context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (!granted) {
            Toast.makeText(context, R.string.microphone_permission_denied, Toast.LENGTH_SHORT).show()
        }
    }
    fun confirm() = haptics.performHapticFeedback(HapticFeedbackType.Confirm)

    val hasPreview = voiceRecorder.preview != null
    val action = when {
        hasPreview -> TrailingAction.Send
        voiceRecorder.isRecording ->
            if (voiceRecorder.isLocked) TrailingAction.Stop else TrailingAction.Mic
        hasContent || isScheduled -> TrailingAction.Send
        else -> TrailingAction.Mic
    }

    AnimatedContent(
        targetState = action,
        transitionSpec = {
            (scaleIn() + fadeIn() togetherWith scaleOut() + fadeOut())
                .using(SizeTransform(clip = false))
        }
    ) { target ->
        when (target) {
            TrailingAction.Mic -> VoiceMicButton(
                hasPermission = hasMicPermission,
                isRecording = voiceRecorder.isRecording,
                lockArmed = voiceRecorder.isLockArmed,
                onRequestPermission = {
                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                },
                onStart = {
                    onRecordStart()
                    keyboard?.hide()
                    focusManager.clearFocus()
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    voiceRecorder.start()
                },
                onLockArmedChange = { armed ->
                    if (armed) confirm()
                    voiceRecorder.armLock(armed)
                },
                onCancelArmedChange = { armed ->
                    if (armed) confirm()
                    voiceRecorder.armCancel(armed)
                },
                onRelease = { canceled, lock ->
                    when {
                        canceled -> voiceRecorder.cancel()
                        lock -> {
                            confirm()
                            voiceRecorder.lock()
                        }
                        else -> voiceRecorder.stop()
                    }
                }
            )

            TrailingAction.Stop -> StopRecordingButton(onClick = voiceRecorder::stop)

            TrailingAction.Send -> SendButton(
                isScheduled = isScheduled,
                enabled = hasPreview || hasContent,
                onClick = onSend
            )
        }
    }
}

@Composable
private fun ScrollToBottomCookie(
    listState: LazyListState,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val isScrolledUp by remember { computedStateOf { listState.firstVisibleItemIndex > 4 } }

    AnimatedVisibility(
        visible = isScrolledUp,
        enter = scaleIn(bouncySpec()) + fadeIn(),
        exit = scaleOut(bouncySpec()) + fadeOut(),
        modifier = modifier
    ) {
        val spin by rememberScrollSpin(listState)
        val interactionSource = remember { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()
        val scale by animateFloatAsState(if (isPressed) 0.95f else 1f, bouncySpec())
        val container = MaterialTheme.colorScheme.primaryContainer

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(bottom = 8.dp)
                .size(56.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .clickable(interactionSource = interactionSource, indication = ripple()) {
                    scope.launch {
                        if (listState.firstVisibleItemIndex > SEARCH_ANIMATED_SCROLL_MAX_DISTANCE) {
                            listState.scrollToItem(0)
                        } else {
                            listState.animateScrollToItem(0)
                        }
                    }
                }
        ) {
            Box(
                Modifier
                    .matchParentSize()
                    .graphicsLayer { rotationZ = spin }
                    .background(container, MaterialShapes.Cookie9Sided.toShape())
            )
            Icon(
                painter = painterResource(R.drawable.down),
                contentDescription = stringResource(R.string.scroll_to_bottom),
                tint = contentColorFor(container)
            )
        }
    }
}

@Composable
private fun rememberScrollSpin(listState: LazyListState): State<Float> {
    val spin = remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current.density

    LaunchedEffect(listState) {
        var anchorKey: Any? = null
        var anchorOffset = 0
        var lastFrameNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                val visibleItems = listState.layoutInfo.visibleItemsInfo
                val scrolledPx = visibleItems.firstOrNull { it.key == anchorKey }
                    ?.let { it.offset - anchorOffset } ?: 0
                val elapsedSeconds =
                    if (lastFrameNanos == 0L) 0f else (frameNanos - lastFrameNanos) / 1_000_000_000f

                spin.floatValue += scrolledPx / density * SPIN_DEGREES_PER_SCROLLED_DP +
                        elapsedSeconds * IDLE_SPIN_DEGREES_PER_SECOND

                anchorKey = visibleItems.firstOrNull()?.key
                anchorOffset = visibleItems.firstOrNull()?.offset ?: 0
                lastFrameNanos = frameNanos
            }
        }
    }
    return spin
}

private const val SPIN_DEGREES_PER_SCROLLED_DP = 1f
private const val IDLE_SPIN_DEGREES_PER_SECOND = 9f

@Composable
private fun ColumnScope.ScheduledTimeBanner(
    scheduledTime: Long?,
    onRemoveScheduledTime: () -> Unit
) {
    AnimatedVisibility(
        visible = scheduledTime != null,
        enter = slideInVertically(bouncySpec()) { it } + fadeIn(),
        exit = slideOutVertically(bouncySpec()) { it } + fadeOut(),
        modifier = Modifier
            .padding(horizontal = 10.dp, vertical = 5.dp)
            .animateContentSize()

    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.background)
                .dashedBorder(CircleShape)
                .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.schedule),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = scheduledTime?.toDateAndTime() ?: "",
                style = MaterialTheme.typography.labelLargeEmphasized
            )
            Spacer(Modifier.weight(1f))
            IconButton(
                onClick = onRemoveScheduledTime,
                shapes = IconButtonDefaults.shapes()
            ) {
                Icon(
                    painter = painterResource(R.drawable.close),
                    contentDescription = null
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.AttachmentsBox(
    attachments: List<Uri>,
    onRemoveAttachment: (Uri) -> Unit
) {
    AnimatedVisibility(
        visible = attachments.isNotEmpty(),
        enter = slideInVertically(bouncySpec()) { it } + fadeIn(),
        exit = slideOutVertically(bouncySpec()) { it } + fadeOut(),
        modifier = Modifier
            .padding(horizontal = 10.dp, vertical = 5.dp)
            .animateContentSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(4.dp)
        ) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                itemsIndexed(
                    items = attachments,
                    key = { _, attachment -> attachment },
                    contentType = { _, _ -> "attachment" }
                ) { index, attachment ->
                    ReadyToSendAttachment(
                        modifier = Modifier.animateItem(
                            fadeInSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                            placementSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                            fadeOutSpec = MaterialTheme.motionScheme.defaultEffectsSpec()
                        ),
                        attachment = attachment,
                        shape = animatedAttachmentShape(
                            isFirst = index == 0,
                            isLast = index == attachments.lastIndex
                        ),
                        onRemoveAttachment = { onRemoveAttachment(attachment) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AttachmentPicker(
    expanded: Boolean,
    options: List<MoreOptions>,
    onToggle: () -> Unit
) {
    val attachmentRotation by animateFloatAsState(
        targetValue = if (expanded) 45f else 0f
    )
    val attachContainer by animateColorAsState(
        if (expanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest
    )
    val attachShape = rememberAnimatedShape(
        condition = expanded,
        shapeA = MaterialShapes.Circle,
        shapeB = MaterialShapes.Cookie9Sided
    )

    Column {
        Popup(
            popupPositionProvider = MenuDefaults.rememberDropdownMenuPopupPositionProvider(
                MenuAnchorPosition.Below
            )
        ) {
            FloatingActionButtonMenu(
                expanded = expanded,
                button = {},
                horizontalAlignment = Alignment.Start
            ) {
                options.fastForEach { option ->
                    FloatingActionButtonMenuItem(
                        onClick = option.onClick,
                        text = { Text(stringResource(option.text)) },
                        icon = {
                            Icon(
                                painter = painterResource(option.icon),
                                contentDescription = null
                            )
                        }
                    )
                }

            }
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .clip(attachShape)
                .background(attachContainer)
                .clickable(onClick = onToggle)
        ) {
            Icon(
                painter = painterResource(R.drawable.add),
                contentDescription = null,
                tint = contentColorFor(attachContainer),
                modifier = Modifier.graphicsLayer { rotationZ = attachmentRotation }
            )
        }
    }
}

@Composable
private fun MessageTextField(
    textFieldState: TextFieldState,
    message: String,
    cornerRadius: Dp,
    showCharCount: Boolean,
    modifier: Modifier = Modifier
) {
    TextField(
        state = textFieldState,
        shape = RoundedCornerShape(cornerRadius),
        lineLimits = TextFieldLineLimits.MultiLine(
            minHeightInLines = 1,
            maxHeightInLines = 6
        ),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = modifier,
        colors = TextFieldDefaults.colors(
            unfocusedIndicatorColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            focusedContainerColor = Color.Transparent
        ),
        placeholder = {
            Text(
                text = stringResource(R.string.type_a_message),
                maxLines = 1
            )
        },
        trailingIcon =
            if (showCharCount) {
                { CharCounter(message) }
            } else null
    )
}

@Composable
private fun CharCounter(message: String) {
    val charCount = message.length
    val segmentCount = SmsMessage.calculateLength(message, false)[0]
    CompositionLocalProvider(LocalTextStyle provides MaterialTheme.typography.bodySmallEmphasized) {
        Row {
            AnimatedCounter(count = charCount, textStyle = LocalTextStyle.current)
            Text("/")
            AnimatedCounter(count = segmentCount, textStyle = LocalTextStyle.current)
        }
    }
}

@Composable
private fun SendButton(
    isScheduled: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    FilledIconButton(
        onClick = onClick,
        shapes = IconButtonDefaults.shapes(),
        enabled = enabled,
        modifier = Modifier.size(48.dp)
    ) {

        AnimatedContent(
            targetState = isScheduled,
            transitionSpec = { slideInHorizontally { -it } togetherWith slideOutHorizontally { it } }
        ) {
            if (it) {
                Icon(
                    painter = painterResource(R.drawable.schedule_send),
                    contentDescription = stringResource(R.string.send_scheduled_message)
                )
            } else {
                Icon(
                    painter = painterResource(R.drawable.send_filled),
                    contentDescription = stringResource(R.string.send_msg)
                )
            }

        }
    }
}

data class MoreOptions(
    val onClick: () -> Unit,
    val icon: Int,
    val text: Int,
    val tint: Color? = null
)

private sealed interface VoiceMode {
    data object Idle : VoiceMode
    data object Recording : VoiceMode
    data class Preview(val clip: VoiceClip) : VoiceMode
}

private enum class TrailingAction { Mic, Stop, Send }

@Composable
fun Modifier.dashedBorder(
    shape: Shape,
    animate: Boolean = true
): Modifier {

    val density = LocalDensity.current
    val phase = if (animate) {
        rememberInfiniteTransition().animateFloat(
            initialValue = 0f,
            targetValue = with(density) { 40.dp.toPx() },
            animationSpec = infiniteRepeatable(
                animation = tween(1500, easing = LinearEasing)
            )
        )
    } else null
    val color = MaterialTheme.colorScheme.onSurfaceVariant

    return drawWithContent {
        val outline = shape.createOutline(size, layoutDirection, this)
        val dashStroke = Stroke(
            cap = StrokeCap.Round,
            width = 2.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(
                intervals = floatArrayOf(10.dp.toPx(), 10.dp.toPx()),
                phase = phase?.value ?: 0f
            )
        )
        drawContent()
        drawOutline(
            outline = outline,
            color = color,
            style = dashStroke
        )
    }
}
