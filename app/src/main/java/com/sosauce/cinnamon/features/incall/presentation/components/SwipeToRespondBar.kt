@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.sosauce.cinnamon.features.incall.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.sosauce.cinnamon.R
import com.sosauce.cinnamon.core.ui.CinnamonTheme
import com.sosauce.nekobites.animations.bouncySpec
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private const val TRIGGER_THRESHOLD = 0.75f
private const val HANG_UP_ROTATION = 135f
private val ThumbSize = 64.dp
private val BarPadding = 4.dp

@Composable
fun SwipeToRespondBar(
    answerLabel: String,
    onAnswer: () -> Unit,
    onDecline: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val scope = rememberCoroutineScope()
    val offset = remember { Animatable(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var hasResponded by remember { mutableStateOf(false) }
    val declineLabel = stringResource(R.string.decline)
    val colors = MaterialTheme.colorScheme

    val shake by rememberInfiniteTransition().animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            keyframes {
                durationMillis = 1800
                10f at 100
                -10f at 200
                8f at 300
                -8f at 400
                0f at 500
            }
        )
    )
    val shakeAmount by animateFloatAsState(if (isDragging || hasResponded) 0f else 1f)

    val thumbCorner by animateDpAsState(
        targetValue = if (isDragging) 20.dp else ThumbSize / 2,
        animationSpec = bouncySpec()
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(ThumbSize + BarPadding * 2)
            .clip(CircleShape)
            .background(colors.surfaceContainer)
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction(answerLabel) { onAnswer(); true },
                    CustomAccessibilityAction(declineLabel) { onDecline(); true }
                )
            }
    ) {
        val maxOffset = with(density) { ((maxWidth - ThumbSize) / 2 - BarPadding).toPx() }
        val progress by remember(maxOffset) {
            computedStateOf { (offset.value / maxOffset).coerceIn(-1f, 1f) }
        }
        val isPastThreshold by remember {
            computedStateOf { abs(progress) >= TRIGGER_THRESHOLD }
        }

        LaunchedEffect(isPastThreshold) {
            if (isPastThreshold) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
                .graphicsLayer { alpha = 1f - abs(progress) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SideHint(
                label = declineLabel,
                tint = colors.error,
                modifier = Modifier.weight(1f)
            )
            Box(Modifier.size(ThumbSize))
            SideHint(
                label = answerLabel,
                tint = colors.primary,
                modifier = Modifier.weight(1f),
                alignEnd = true
            )
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.Center)
                .offset { IntOffset(offset.value.roundToInt(), 0) }
                .size(ThumbSize)
                .graphicsLayer {
                    val scale = 1f + 0.08f * abs(progress)
                    scaleX = scale
                    scaleY = scale
                }
                .clip(RoundedCornerShape(thumbCorner))
                .drawBehind {
                    drawRect(
                        color = lerp(
                            colors.secondaryContainer,
                            if (progress >= 0f) colors.primary else colors.error,
                            abs(progress)
                        )
                    )
                }
                .draggable(
                    state = rememberDraggableState { delta ->
                        scope.launch {
                            offset.snapTo((offset.value + delta).coerceIn(-maxOffset, maxOffset))
                        }
                    },
                    orientation = Orientation.Horizontal,
                    enabled = !hasResponded,
                    reverseDirection = isRtl,
                    onDragStarted = { isDragging = true },
                    onDragStopped = {
                        isDragging = false
                        when {
                            progress >= TRIGGER_THRESHOLD -> {
                                hasResponded = true
                                onAnswer()
                                offset.animateTo(maxOffset, bouncySpec())
                            }

                            progress <= -TRIGGER_THRESHOLD -> {
                                hasResponded = true
                                onDecline()
                                offset.animateTo(-maxOffset, bouncySpec())
                            }

                            else -> offset.animateTo(0f, bouncySpec())
                        }
                    }
                )
        ) {
            Icon(
                painter = painterResource(R.drawable.phone_filled),
                contentDescription = null,
                modifier = Modifier
                    .size(ButtonDefaults.MediumIconSize)
                    .graphicsLayer {
                        rotationZ = HANG_UP_ROTATION * (-progress).coerceAtLeast(0f) + shake * shakeAmount
                        colorFilter = ColorFilter.tint(
                            lerp(
                                colors.onSecondaryContainer,
                                if (progress >= 0f) colors.onPrimary else colors.onError,
                                abs(progress)
                            )
                        )
                    }
            )
        }
    }
}

@Composable
private fun SideHint(
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
    alignEnd: Boolean = false
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (alignEnd) Arrangement.End else Arrangement.Start
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLargeEmphasized,
            color = tint,
            maxLines = 1,
            modifier = Modifier
                .weight(1f, fill = false)
                .padding(horizontal = 6.dp)
                .basicMarquee()
        )
    }
}

@Preview
@Composable
private fun SwipeToRespondPreview() {
    CinnamonTheme {
        SwipeToRespondBar(
            answerLabel = "Answer",
            onAnswer = {},
            onDecline = {}
        )
    }
}
