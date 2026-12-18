@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.sosauce.cinnamon.features.incall.presentation

import android.content.res.Configuration
import android.net.Uri
import android.text.format.DateUtils
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.skydoves.cloudy.cloudy
import com.sosauce.cinnamon.R
import com.sosauce.cinnamon.core.datastore.rememberIsLandscape
import com.sosauce.cinnamon.core.ui.CinnamonTheme
import com.sosauce.cinnamon.core.ui.barsContentTransform
import com.sosauce.cinnamon.core.ui.components.DefaultContactIcon
import com.sosauce.cinnamon.features.incall.AudioRoute
import com.sosauce.cinnamon.features.incall.presentation.components.AddCallPane
import com.sosauce.cinnamon.features.incall.presentation.components.CallBottomBar
import com.sosauce.cinnamon.features.incall.presentation.components.CallQualityIcons
import com.sosauce.cinnamon.features.incall.presentation.components.IncomingBottomBar
import com.sosauce.nekobites.animations.bouncySpec
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CallScreen(
    onCallAction: (CallAction) -> Unit,
    callUiState: CallingState,
    scratchpad: TextFieldState
) {
    val isRinging = callUiState.callState == CallUiState.RINGING
    val isDialing = callUiState.callState == CallUiState.DIALING
    val isLandscape = rememberIsLandscape()
    val shouldPulse = isRinging || isDialing
    val pulseScale1 = remember { Animatable(1f) }
    val pulseScale2 = remember { Animatable(1f) }
    var showAddCall by remember { mutableStateOf(false) }

    LaunchedEffect(shouldPulse) {
        if (shouldPulse) {
            launch {
                pulseScale1.animateTo(
                    targetValue = 1.12f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(1100, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    )
                )
            }
            launch {
                pulseScale2.animateTo(
                    targetValue = 1.22f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(1400, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    )
                )
            }
        } else {
            launch {
                pulseScale1.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
            }
            launch {
                pulseScale2.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
            }
        }
    }

    val bottomControls: @Composable () -> Unit = {
        AnimatedContent(
            targetState = isRinging,
            transitionSpec = { barsContentTransform }
        ) { ringing ->
            if (ringing) {
                IncomingBottomBar(
                    onCallAction = onCallAction,
                    hasOtherCall = callUiState.otherCall != null
                )
            } else {
                CallBottomBar(
                    onCallAction = onCallAction,
                    callUiState = callUiState,
                    scratchpad = scratchpad,
                    addCallOpen = showAddCall,
                    onAddCallOpenChange = { showAddCall = it }
                )
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
    Scaffold(
        bottomBar = { if (!isLandscape) bottomControls() }
    ) { paddingValues ->
        Box(
            Modifier
                .fillMaxSize()
        ) {
            AsyncImage(
                model = callUiState.poster,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .cloudy(100)
                    .fillMaxSize(),
                colorFilter = ColorFilter.tint(
                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.7f),
                    blendMode = BlendMode.Darken
                )
            )

            if (isLandscape) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                ) {
                    CallerInfo(
                        onCallAction = onCallAction,
                        callUiState = callUiState,
                        avatarSize = 120.dp,
                        pulseScale1 = { pulseScale1.value },
                        pulseScale2 = { pulseScale2.value },
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp)
                    )
                    Box(
                        contentAlignment = Alignment.BottomCenter,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                    ) {
                        bottomControls()
                    }
                }
            } else {
                CallerInfo(
                    onCallAction = onCallAction,
                    callUiState = callUiState,
                    avatarSize = 184.dp,
                    pulseScale1 = { pulseScale1.value },
                    pulseScale2 = { pulseScale2.value },
                    modifier = Modifier
                        .padding(paddingValues)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(top = 32.dp)
                )
            }
        }
    }

    if (showAddCall && callUiState.canAddCall) {
        BackHandler { showAddCall = false }
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxSize()
        ) {
            AddCallPane(
                onCallNumber = { number ->
                    showAddCall = false
                    onCallAction(CallAction.AddCall(number))
                },
                onDismiss = { showAddCall = false }
            )
        }
    }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CallerInfo(
    onCallAction: (CallAction) -> Unit,
    callUiState: CallingState,
    avatarSize: Dp,
    pulseScale1: () -> Float,
    pulseScale2: () -> Float,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val transition = rememberInfiniteTransition()
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(40_000, easing = LinearEasing))
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        // Keep showing the last other call while the exit animation runs
        val lastOtherCall = remember { OtherCallHolder() }
        callUiState.otherCall?.let { lastOtherCall.value = it }
        AnimatedVisibility(
            visible = callUiState.otherCall != null,
            enter = scaleIn(bouncySpec()) + fadeIn(),
            exit = scaleOut(bouncySpec()) + fadeOut()
        ) {
            OtherCallPill(
                otherCall = callUiState.otherCall ?: lastOtherCall.value,
                modifier = Modifier.padding(bottom = 16.dp)
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(avatarSize * 1.3f)
        ) {
            Box(
                Modifier
                    .size(avatarSize * 1.25f)
                    .graphicsLayer {
                        scaleX = pulseScale2()
                        scaleY = pulseScale2()
                        rotationZ = -spin
                    }
                    .background(
                        colors.surfaceContainerHighest.copy(alpha = 0.55f),
                        MaterialShapes.Cookie9Sided.toShape()
                    )
            )
            Box(
                Modifier
                    .size(avatarSize * 1.12f)
                    .graphicsLayer {
                        scaleX = pulseScale1()
                        scaleY = pulseScale1()
                        rotationZ = spin
                    }
                    .background(
                        colors.primaryContainer.copy(alpha = 0.09f),
                        MaterialShapes.Cookie12Sided.toShape()
                    )
            )
            Box {
                Avatar(
                    firstLetter = callUiState.displayName?.firstOrNull(),
                    photo = callUiState.photo,
                    size = avatarSize
                )
                val statusColor by animateColorAsState(
                    if (callUiState.isHolding) colors.error else colors.tertiary
                )
                androidx.compose.animation.AnimatedVisibility(
                    visible = callUiState.isHolding || callUiState.isMuted,
                    enter = scaleIn(bouncySpec()) + fadeIn(),
                    exit = scaleOut(bouncySpec()) + fadeOut(),
                    modifier = Modifier.align(Alignment.BottomEnd)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .background(statusColor, MaterialShapes.Sunny.toShape())
                    ) {
                        Icon(
                            painter = painterResource(
                                if (callUiState.isHolding) R.drawable.pause_filled else R.drawable.mic_off
                            ),
                            contentDescription = null,
                            tint = contentColorFor(statusColor),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))
        Text(
            text = callUiState.displayName ?: callUiState.number.ifBlank { stringResource(R.string.unknown) },
            maxLines = 1,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.displaySmallEmphasized,
            color = colors.onSurface,
            modifier = Modifier
                .fillMaxWidth()
                .basicMarquee()
        )
        AnimatedVisibility(
            visible = callUiState.displayName != null && callUiState.number.isNotBlank(),
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Text(
                text = callUiState.number,
                style = MaterialTheme.typography.titleLargeEmphasized,
                color = colors.secondary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier.basicMarquee()
            )
        }
        Spacer(Modifier.height(16.dp))
        CallStatusPill(callUiState)
        AnimatedVisibility(
            visible = callUiState.isHdAudio || callUiState.isWifiCall,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            CallQualityIcons(
                isHdAudio = callUiState.isHdAudio,
                isWifiCall = callUiState.isWifiCall,
                modifier = Modifier.padding(top = 12.dp)
            )
        }
        AnimatedVisibility(
            visible = callUiState.conferenceParticipants.isNotEmpty() &&
                    callUiState.callState != CallUiState.ENDED,
            enter = expandVertically(bouncySpec()) + fadeIn(),
            exit = shrinkVertically(bouncySpec()) + fadeOut()
        ) {
            ConferenceParticipants(
                participants = callUiState.conferenceParticipants,
                onCallAction = onCallAction,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp)
            )
        }
    }
}

@Composable
private fun ConferenceParticipants(
    participants: List<ConferenceParticipant>,
    onCallAction: (CallAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Text(
            text = stringResource(R.string.in_conference),
            style = MaterialTheme.typography.labelLargeEmphasized,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = colors.surfaceContainer,
            contentColor = contentColorFor(colors.surfaceContainer),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(8.dp)) {
                participants.forEach { participant ->
                    val name = participant.displayName
                        ?: participant.number.ifBlank { stringResource(R.string.unknown) }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        DefaultContactIcon(
                            firstLetter = name.firstOrNull(),
                            size = 40.dp,
                            color = colors.surfaceContainerHighest
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp)
                        ) {
                            Text(
                                text = name,
                                style = MaterialTheme.typography.titleSmallEmphasized,
                                maxLines = 1,
                                modifier = Modifier.basicMarquee()
                            )
                            Text(
                                text = if (participant.isHolding) {
                                    stringResource(R.string.on_hold)
                                } else {
                                    DateUtils.formatElapsedTime(participant.timeSpentInCall)
                                },
                                style = MaterialTheme.typography.bodySmallEmphasized,
                                color = colors.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        if (participant.canSplit) {
                            IconButton(
                                onClick = { onCallAction(CallAction.SplitFromConference(participant.id)) },
                                shapes = IconButtonDefaults.shapes()
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.call_split),
                                    contentDescription = stringResource(R.string.split)
                                )
                            }
                            IconButton(
                                onClick = { onCallAction(CallAction.EndCall(participant.id)) },
                                shapes = IconButtonDefaults.shapes()
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.hang_up_filled),
                                    contentDescription = stringResource(R.string.hang_up),
                                    tint = colors.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun Avatar(
    modifier: Modifier = Modifier,
    firstLetter: Char?,
    photo: Uri?,
    size: Dp
) {
    DefaultContactIcon(
        firstLetter = firstLetter,
        size = size,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialShapes.Cookie9Sided.toShape(),
        contactPfp = photo,
        modifier = modifier
    )
}

@Composable
private fun CallStatusPill(callUiState: CallingState) {
    val colors = MaterialTheme.colorScheme
    val container by animateColorAsState(
        when (callUiState.callState) {
            CallUiState.RINGING -> colors.primary
            CallUiState.DIALING -> colors.tertiaryContainer
            CallUiState.ENDED -> colors.surfaceContainerHighest
            CallUiState.ONGOING -> colors.primaryContainer
        }
    )
    val content = contentColorFor(container)
    val icon = when (callUiState.callState) {
        CallUiState.RINGING -> R.drawable.sim_card_filled
        CallUiState.DIALING -> R.drawable.phone
        CallUiState.ENDED -> R.drawable.hang_up_filled
        CallUiState.ONGOING -> R.drawable.timer
    }
    val label: AnnotatedString = when (callUiState.callState) {
        CallUiState.RINGING -> buildAnnotatedString {
            append(stringResource(R.string.via))
            append(" ")

            val simColor = callUiState.activeSim.color?.let { Color(it) } ?: LocalContentColor.current

            withStyle(SpanStyle(color = simColor)) {
                append(callUiState.activeSim.name)
            }
        }

        CallUiState.DIALING -> AnnotatedString(stringResource(R.string.ringing))
        CallUiState.ENDED -> AnnotatedString(stringResource(R.string.call_ended))
        CallUiState.ONGOING -> AnnotatedString(DateUtils.formatElapsedTime(callUiState.timeSpentInCall))
    }

    Surface(
        shape = CircleShape,
        color = container,
        contentColor = content
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            AnimatedContent(
                targetState = icon,
                transitionSpec = { scaleIn(bouncySpec()) togetherWith scaleOut(bouncySpec()) }
            ) {
                Icon(
                    painter = painterResource(it),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLargeEmphasized
            )
        }
    }
}

private class OtherCallHolder(var value: OtherCall = OtherCall())

@Composable
private fun OtherCallPill(
    otherCall: OtherCall,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val container by animateColorAsState(
        if (otherCall.isHolding) colors.surfaceContainerHigh else colors.secondaryContainer
    )
    val status =
        stringResource(if (otherCall.isHolding) R.string.on_hold else R.string.ongoing_call)
    val name =
        otherCall.displayName ?: otherCall.number.ifBlank { stringResource(R.string.unknown) }

    Surface(
        shape = CircleShape,
        color = container,
        contentColor = contentColorFor(container),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            AnimatedContent(
                targetState = otherCall.isHolding,
                transitionSpec = { scaleIn(bouncySpec()) togetherWith scaleOut(bouncySpec()) }
            ) { holding ->
                Icon(
                    painter = painterResource(if (holding) R.drawable.pause_filled else R.drawable.phone_filled),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = "$status · $name · ${DateUtils.formatElapsedTime(otherCall.timeSpentInCall)}",
                style = MaterialTheme.typography.labelLargeEmphasized,
                maxLines = 1,
                modifier = Modifier.basicMarquee()
            )
        }
    }
}

@Preview(
    uiMode = Configuration.UI_MODE_NIGHT_YES,

    )
@Composable
private fun CallScreenPreviewRinging() {
    CinnamonTheme {
        CallScreen(
            onCallAction = {},
            scratchpad = TextFieldState(),
            callUiState = CallingState(
                number = "+1 555 0100",
                displayName = "Ava Thompson",
                callState = CallUiState.RINGING,
                availableAudioRoutes = listOf(
                    AudioRoute(name = "Speaker"),
                    AudioRoute(name = "Earpiece")
                )
            )
        )
    }
}

@Preview
@Composable
private fun CallScreenPreviewOngoing() {
    CinnamonTheme {
        CallScreen(
            onCallAction = {},
            scratchpad = TextFieldState(),
            callUiState = CallingState(
                number = "+1 555 0100",
                displayName = "Ava Thompson",
                callState = CallUiState.ONGOING,
                timeSpentInCall = 127,
                isHdAudio = true,
                isWifiCall = true,
                availableAudioRoutes = listOf(
                    AudioRoute(name = "Speaker"),
                    AudioRoute(name = "Earpiece")
                )
            )
        )
    }
}

@Preview(uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CallScreenPreviewCallWaiting() {
    CinnamonTheme {
        CallScreen(
            onCallAction = {},
            scratchpad = TextFieldState(),
            callUiState = CallingState(
                number = "+1 555 0199",
                displayName = "Bob Smith",
                callState = CallUiState.RINGING,
                otherCall = OtherCall(
                    number = "+1 555 0100",
                    displayName = "Ava Thompson",
                    timeSpentInCall = 133
                )
            )
        )
    }
}
