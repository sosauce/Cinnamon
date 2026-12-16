package com.sosauce.cinnamon.core.ui.components.items

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.sosauce.nekobites.animations.bouncySpec
import kotlinx.coroutines.flow.first
import kotlin.math.abs

private const val TRIGGER_FRACTION = 0.4f

class CuteSwipeAction(
    @param:DrawableRes val icon: Int,
    @param:StringRes val label: Int,
    val isDestructive: Boolean = false,
    val onSwipe: () -> Unit
)

@Composable
fun CuteSwipeBox(
    rightAction: CuteSwipeAction?,
    leftAction: CuteSwipeAction?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isHeld: () -> Boolean = { false },
    content: @Composable () -> Unit
) {
    val state = rememberSwipeToDismissBoxState(
        positionalThreshold = { totalDistance -> totalDistance * TRIGGER_FRACTION }
    )
    val haptics = LocalHapticFeedback.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val startAction = if (isRtl) leftAction else rightAction
    val endAction = if (isRtl) rightAction else leftAction
    val currentIsHeld by rememberUpdatedState(isHeld)
    val contentBackground = MaterialTheme.colorScheme.background

    SideEffect(state.targetValue) {
        if (state.targetValue != SwipeToDismissBoxValue.Settled &&
            state.settledValue == SwipeToDismissBoxValue.Settled
        ) {
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        }
    }

    LaunchedEffect(state.settledValue) {
        val action = when (state.settledValue) {
            SwipeToDismissBoxValue.StartToEnd -> startAction
            SwipeToDismissBoxValue.EndToStart -> endAction
            SwipeToDismissBoxValue.Settled -> return@LaunchedEffect
        }
        action?.onSwipe?.invoke()
        snapshotFlow { currentIsHeld() }.first { !it }
        state.reset()
    }

    val accessibilityActions = if (enabled) {
        listOfNotNull(rightAction, leftAction).map { action ->
            CustomAccessibilityAction(stringResource(action.label)) {
                action.onSwipe()
                true
            }
        }
    } else {
        emptyList()
    }

    SwipeToDismissBox(
        state = state,
        modifier = modifier
            .semantics { customActions = accessibilityActions },
        enableDismissFromStartToEnd = startAction != null,
        enableDismissFromEndToStart = endAction != null,
        gesturesEnabled = enabled,
        backgroundContent = {
            val direction = state.dismissDirection
            val action = when (direction) {
                SwipeToDismissBoxValue.StartToEnd -> startAction
                SwipeToDismissBoxValue.EndToStart -> endAction
                SwipeToDismissBoxValue.Settled -> null
            }

            if (action != null) {
                SwipeBackground(
                    action = action,
                    isArmed = state.targetValue != SwipeToDismissBoxValue.Settled,
                    offsetProvider = { state.requireOffset() },
                    alignment = if (direction == SwipeToDismissBoxValue.StartToEnd) Alignment.CenterStart else Alignment.CenterEnd
                )
            }
        }
    ) {
        Box(
            modifier = Modifier.drawBehind {
                val horizontalInset = 5.dp.toPx()
                val verticalInset = 1.dp.toPx()
                drawRoundRect(
                    color = contentBackground,
                    topLeft = Offset(horizontalInset, verticalInset),
                    size = Size(size.width - horizontalInset * 2, size.height - verticalInset * 2),
                    cornerRadius = CornerRadius(24.dp.toPx())
                )
            }
        ) { content() }
    }
}

@Composable
private fun SwipeBackground(
    action: CuteSwipeAction,
    isArmed: Boolean,
    offsetProvider: () -> Float,
    alignment: Alignment
) {
    val colors = MaterialTheme.colorScheme
    val targetColor = if (action.isDestructive) colors.error else colors.primary
    val targetIconColor = if (action.isDestructive) colors.onError else colors.onPrimary
    val iconScale by animateFloatAsState(
        targetValue = if (isArmed) 1.2f else 1f,
        animationSpec = bouncySpec()
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 5.dp, vertical = 1.dp)
            .clip(RoundedCornerShape(24.dp))
            .drawBehind {
                val progress = (abs(offsetProvider()) / (size.width * TRIGGER_FRACTION)).coerceIn(0f, 1f)
                drawRect(lerp(colors.surfaceContainerHigh, targetColor, progress))
            }
            .padding(horizontal = 24.dp),
        contentAlignment = alignment
    ) {
        Icon(
            painter = painterResource(action.icon),
            contentDescription = null,
            modifier = Modifier.graphicsLayer {
                val progress = (abs(offsetProvider()) / (size.width * TRIGGER_FRACTION)).coerceIn(0f, 1f)
                colorFilter = ColorFilter.tint(
                    lerp(colors.onSurfaceVariant, targetIconColor, progress)
                )
                scaleX = iconScale
                scaleY = iconScale
            }
        )
    }
}
