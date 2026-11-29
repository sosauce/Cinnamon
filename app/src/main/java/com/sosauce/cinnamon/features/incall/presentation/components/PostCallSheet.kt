@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.sosauce.cinnamon.features.incall.presentation.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sosauce.cinnamon.R
import com.sosauce.cinnamon.core.ui.components.items.CuteListItem
import com.sosauce.cinnamon.core.ui.components.items.CuteListItemDefaults

@Composable
fun PostCallSheet(
    scratchpad: TextFieldState,
    canSaveToContact: Boolean,
    canText: Boolean,
    onSaveToContact: () -> Unit,
    onTextIt: () -> Unit,
    onCopy: () -> Unit,
    onDone: () -> Unit,
    onDiscard: () -> Unit
) {
    val actions = buildList {
        if (canSaveToContact) add(PostCallOption(R.drawable.contact, R.string.save_to_contact_notes, onSaveToContact))
        if (canText) add(PostCallOption(R.drawable.message_rounded, R.string.text_it_to_them, onTextIt))
        add(PostCallOption(R.drawable.copy, R.string.copy_to_clipboard, onCopy))
    }

    ModalBottomSheet(
        onDismissRequest = onDone,
        sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden)
    ) {
        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(horizontal = 10.dp)
        ) {
            Text(
                text = stringResource(R.string.call_notes),
                style = MaterialTheme.typography.bodyLargeEmphasized.copy(
                    color = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
            )
            TextField(
                state = scratchpad,
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2, maxHeightInLines = 6),
                textStyle = MaterialTheme.typography.bodyLargeEmphasized,
                shape = RoundedCornerShape(24.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
            )
            actions.forEachIndexed { index, option ->
                CuteListItem(
                    onClick = option.onClick,
                    shape = CuteListItemDefaults.getItemShape(index, actions.size),
                    backgroundColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    leadingContent = {
                        Icon(
                            painter = painterResource(option.icon),
                            contentDescription = null,
                            modifier = Modifier.padding(start = 10.dp)
                        )
                    }
                ) {
                    Text(
                        text = stringResource(option.label),
                        style = MaterialTheme.typography.titleMediumEmphasized
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(vertical = 10.dp)
            ) {
                TextButton(
                    onClick = onDiscard,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.delete),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = stringResource(R.string.discard),
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(start = ButtonDefaults.IconSpacing)
                    )
                }
                Button(
                    onClick = onDone,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.check),
                        contentDescription = null
                    )
                    Text(
                        text = stringResource(R.string.done),
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        modifier = Modifier.padding(start = ButtonDefaults.IconSpacing)
                    )
                }
            }
        }
    }
}

private data class PostCallOption(
    @DrawableRes val icon: Int,
    @StringRes val label: Int,
    val onClick: () -> Unit
)
