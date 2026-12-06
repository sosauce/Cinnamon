@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.sosauce.cinnamon.features.contacts.presentation.components.dialogs

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEachIndexed
import com.sosauce.cinnamon.R
import com.sosauce.cinnamon.core.ui.components.items.CuteListItem
import com.sosauce.cinnamon.core.ui.components.items.CuteListItemDefaults
import com.sosauce.cinnamon.features.contacts.domain.CuteRawContact

@Composable
fun AccountPickerDialog(
    rawContacts: List<CuteRawContact>,
    onDismissRequest: () -> Unit,
    onPickRawContact: (Long) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        icon = {
            Icon(
                painter = painterResource(R.drawable.contact_filled),
                contentDescription = null
            )
        },
        title = {
            Text(
                text = stringResource(R.string.select_account_to_edit)
            )
        },
        confirmButton = {
            TextButton(
                onClick = onDismissRequest,
                shapes = ButtonDefaults.shapes()
            ) {
                Text(stringResource(R.string.cancel))
            }
        },
        text = {
            Column {
                rawContacts.fastForEachIndexed { index, rawContact ->
                    CuteListItem(
                        onClick = { onPickRawContact(rawContact.id) },
                        shape = CuteListItemDefaults.getItemShape(
                            index,
                            rawContacts.count()
                        ),
                        backgroundColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        leadingContent = {
                            Text(
                                text = "${index + 1}.",
                                modifier = Modifier.padding(start = 10.dp)
                            )
                        }
                    ) {
                        Text(if (rawContact.accountName.equals("Device", ignoreCase = true) || rawContact.accountName.isBlank()) stringResource(R.string.device) else rawContact.accountName)
                    }
                }
            }
        }
    )
}
