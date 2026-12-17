package com.sosauce.cinnamon.settings.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import com.sosauce.cinnamon.R
import com.sosauce.cinnamon.core.datastore.rememberCallConfirmationMode
import com.sosauce.cinnamon.features.phone.domain.CallConfirmationMode
import com.sosauce.nekobites.components.settings.SettingsClickable
import com.sosauce.nekobites.components.settings.SettingsItem
import com.sosauce.nekobites.components.settings.SettingsRow

@Composable
fun CallConfirmationSetting() {
    var savedMode by rememberCallConfirmationMode()
    val mode = CallConfirmationMode.fromKey(savedMode)
    var expanded by rememberSaveable { mutableStateOf(false) }
    val rotation by animateFloatAsState(if (expanded) 270f else 90f)

    val actionLabel = stringResource(if (expanded) R.string.hide_call_options else R.string.show_call_options)
    SettingsClickable(
        modifier = Modifier.semantics { onClick(label = actionLabel, action = null) },
        title = stringResource(R.string.confirm_before_calling),
        description = if (expanded) null else stringResource(mode.label),
        icon = R.drawable.phone,
        onClick = { expanded = !expanded },
        trailing = {
            Icon(
                painter = painterResource(R.drawable.arrow_right),
                contentDescription = null,
                modifier = Modifier.rotate(rotation)
            )
        }
    )
    AnimatedVisibility(expanded) {
        SettingsItem {
            Column(Modifier.selectableGroup()) {
                CallConfirmationMode.entries.forEach { option ->
                    val selected = mode == option
                    SettingsRow(
                        modifier = Modifier.selectable(
                            selected = selected,
                            role = Role.RadioButton,
                            onClick = { savedMode = option.key }
                        ),
                        title = { Text(stringResource(option.label)) },
                        description = option.description?.let { text ->
                            { Text(stringResource(text)) }
                        },
                        icon = { RadioButton(selected = selected, onClick = null) }
                    )
                }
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
