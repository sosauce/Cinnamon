package com.sosauce.cinnamon.settings

import androidx.compose.foundation.basicMarquee
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.util.fastForEach
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sosauce.cinnamon.R
import com.sosauce.cinnamon.core.ui.components.DefaultContactIcon
import com.sosauce.cinnamon.core.ui.components.dialogs.BlockUnblockDialog
import com.sosauce.cinnamon.core.utils.beautifyNumber
import com.sosauce.nekobites.components.settings.SettingsClickable
import com.sosauce.nekobites.components.settings.SettingsDefaults
import com.sosauce.nekobites.components.settings.SettingsEmptyState
import com.sosauce.nekobites.components.settings.SettingsGroup
import com.sosauce.nekobites.components.settings.SettingsItem
import com.sosauce.nekobites.components.settings.SettingsRow
import org.koin.androidx.compose.koinViewModel

@Composable
fun SettingsBlocked() {

    val viewModel = koinViewModel<BlockedViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    var pendingUnblock by remember { mutableStateOf<PendingUnblock?>(null) }

    pendingUnblock?.let { pending ->
        BlockUnblockDialog(
            displayName = pending.displayName,
            isBlocked = true,
            onDismissRequest = { pendingUnblock = null },
            onConfirm = {
                viewModel.unblock(pending.values)
                pendingUnblock = null
            }
        )
    }

    val blocked = state ?: return

    SettingsGroup(title = stringResource(R.string.blocked_contacts)) {
        if (blocked.contacts.isEmpty()) {
            SettingsEmptyState(
                icon = R.drawable.person_filled,
                text = stringResource(R.string.no_blocked_contacts)
            )
        }
        blocked.contacts.fastForEach { contact ->
            SettingsItem(
                onClick = { pendingUnblock = PendingUnblock(contact.displayName, contact.blockedValues) }
            ) {
                SettingsRow(
                    title = {
                        Text(
                            text = contact.displayName,
                            maxLines = 1,
                            modifier = Modifier.basicMarquee()
                        )
                    },
                    description = {
                        Text(
                            text = contact.blockedValues.joinToString { it.toDisplayValue() },
                            maxLines = 1,
                            modifier = Modifier.basicMarquee()
                        )
                    },
                    icon = {
                        DefaultContactIcon(
                            firstLetter = contact.displayName.firstOrNull(),
                            contactPfp = contact.thumbnail,
                            size = SettingsDefaults.IconBadgeSize
                        )
                    }
                )
            }
        }
    }

    SettingsGroup(title = stringResource(R.string.blocked_numbers_emails)) {
        if (blocked.others.isEmpty()) {
            SettingsEmptyState(
                icon = R.drawable.block,
                text = stringResource(R.string.no_blocked_numbers_emails)
            )
        }
        blocked.others.fastForEach { value ->
            val displayValue = value.toDisplayValue()
            SettingsClickable(
                title = displayValue,
                icon = if (value.isEmail()) R.drawable.email else R.drawable.phone,
                onClick = { pendingUnblock = PendingUnblock(displayValue, listOf(value)) }
            )
        }
    }
}

private data class PendingUnblock(
    val displayName: String,
    val values: List<String>
)

private fun String.isEmail() = '@' in this

private fun String.toDisplayValue() = if (isEmail()) this else beautifyNumber()
