package com.sosauce.cinnamon.settings.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.sosauce.cinnamon.R
import com.sosauce.cinnamon.core.datastore.rememberCallConfirmationMode
import com.sosauce.cinnamon.features.phone.domain.CallConfirmationMode
import com.sosauce.nekobites.components.settings.SelectableTile
import com.sosauce.nekobites.components.settings.SettingsPicker

@Composable
fun CallConfirmationSetting() {
    var savedMode by rememberCallConfirmationMode()
    val mode = CallConfirmationMode.fromKey(savedMode)



    SettingsPicker(
        title = stringResource(R.string.confirm_before_calling),
        description = mode.description?.let { stringResource(it) }
    ) {
        items(
            items = CallConfirmationMode.entries,
            key = { it.key },
            contentType = { "call_confirmation" }
        ) { option ->
            SelectableTile(
                selected = mode == option,
                onClick = { savedMode = option.key },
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

private val CallConfirmationMode.label
    get() = when (this) {
        CallConfirmationMode.OFF -> R.string.call_confirmation_off
        CallConfirmationMode.IMPLICIT_ONLY -> R.string.call_confirmation_implicit
        CallConfirmationMode.EVERY_CALL -> R.string.call_confirmation_every
    }

private val CallConfirmationMode.description
    get() = when (this) {
        CallConfirmationMode.OFF -> null
        CallConfirmationMode.IMPLICIT_ONLY -> R.string.call_confirmation_implicit_desc
        CallConfirmationMode.EVERY_CALL -> R.string.call_confirmation_every_desc
    }

private val CallConfirmationMode.icon
    get() = when (this) {
        CallConfirmationMode.OFF -> R.drawable.close
        CallConfirmationMode.IMPLICIT_ONLY -> R.drawable.check_alert
        CallConfirmationMode.EVERY_CALL -> R.drawable.check
    }
