package com.sosauce.cinnamon.settings.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.sosauce.cinnamon.R
import com.sosauce.cinnamon.core.utils.SwipeAction
import com.sosauce.nekobites.components.settings.SelectableTile
import com.sosauce.nekobites.components.settings.SettingsGroup
import com.sosauce.nekobites.components.settings.SettingsPicker

data class SwipeActionOption(
    val value: String,
    @param:DrawableRes val icon: Int,
    @param:StringRes val label: Int
)

val NoSwipeAction = SwipeActionOption(SwipeAction.NONE, R.drawable.close, R.string.nothing)

@Composable
fun SwipeActionsSettings(
    options: List<SwipeActionOption>,
    swipeRight: String,
    swipeLeft: String,
    onSwipeRightChange: (String) -> Unit,
    onSwipeLeftChange: (String) -> Unit
) {
    SettingsGroup(title = stringResource(R.string.swipe_actions)) {
        SwipeActionPicker(
            title = R.string.swipe_right,
            options = options,
            selected = swipeRight,
            onSelect = onSwipeRightChange
        )
        SwipeActionPicker(
            title = R.string.swipe_left,
            options = options,
            selected = swipeLeft,
            onSelect = onSwipeLeftChange
        )
    }
}

@Composable
private fun SwipeActionPicker(
    @StringRes title: Int,
    options: List<SwipeActionOption>,
    selected: String,
    onSelect: (String) -> Unit
) {
    SettingsPicker(title = stringResource(title)) {
        items(options, key = { it.value }, contentType = { "action" }) { option ->
            SelectableTile(
                selected = selected == option.value,
                onClick = { onSelect(option.value) },
                label = stringResource(option.label),
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
            ) {
                Icon(
                    painter = painterResource(option.icon),
                    contentDescription = null,
                    tint = contentColorFor(MaterialTheme.colorScheme.surfaceContainerHighest)
                )
            }
        }
    }
}
