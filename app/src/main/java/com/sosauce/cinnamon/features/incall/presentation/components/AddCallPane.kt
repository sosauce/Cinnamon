@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.sosauce.cinnamon.features.incall.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.insert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEach
import androidx.compose.ui.util.fastMap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import com.sosauce.cinnamon.R
import com.sosauce.cinnamon.app.navigation.Screen
import com.sosauce.cinnamon.core.ui.components.DefaultContactIcon
import com.sosauce.cinnamon.core.ui.components.buttons.LongClickButton
import com.sosauce.cinnamon.core.ui.components.items.CuteListItem
import com.sosauce.cinnamon.core.utils.backspace
import com.sosauce.cinnamon.core.utils.beautifyNumber
import com.sosauce.cinnamon.core.utils.rememberFocusRequester
import com.sosauce.cinnamon.features.contacts.domain.CuteContact
import com.sosauce.cinnamon.features.contacts.presentation.ContactListItem
import com.sosauce.cinnamon.features.contacts.presentation.ContactsListItem
import com.sosauce.cinnamon.features.contacts.presentation.components.FavoriteContact
import com.sosauce.cinnamon.features.contacts.presentation.components.dialogs.NumberPickerDialog
import com.sosauce.cinnamon.features.contacts.presentation.contactsList
import com.sosauce.cinnamon.features.incall.presentation.AddCallViewModel
import com.sosauce.cinnamon.features.phone.presentation.dialer.DialerAction
import com.sosauce.nekobites.components.LoadingBox
import com.sosauce.nekobites.components.NoXFound
import com.sosauce.nekobites.helpers.ScopedViewModel
import org.koin.androidx.compose.koinViewModel
import kotlin.collections.emptyList

@Composable
fun AddCallPane(
    onCallNumber: (String) -> Unit,
    onDismiss: () -> Unit
) {
    ScopedViewModel {
        val viewModel = koinViewModel<AddCallViewModel>()
        AddCallPaneContent(
            viewModel = viewModel,
            onCallNumber = onCallNumber,
            onDismiss = onDismiss
        )
    }
}

@Composable
private fun AddCallPaneContent(
    viewModel: AddCallViewModel,
    onCallNumber: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val dialpadLayout = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("*", "0", "#")
    )
    val t9Map = mapOf(
        "2" to "ABC",
        "3" to "DEF",
        "4" to "GHI",
        "5" to "JKL",
        "6" to "MNO",
        "7" to "PQRS",
        "8" to "TUV",
        "9" to "WXYZ",
        "0" to "+"
    )
    val focusRequester = rememberFocusRequester()
    var numberPickerContact by remember { mutableStateOf<CuteContact?>(null) }
    val textFieldState = viewModel.textFieldState
    val state by viewModel.state.collectAsStateWithLifecycle()
    val contacts = viewModel.contacts.collectAsLazyPagingItems()

    numberPickerContact?.let { contact ->
        NumberPickerDialog(
            onDismissRequest = { numberPickerContact = null },
            onPickNumber = { number ->
                numberPickerContact = null
                onCallNumber(number)
            },
            phoneNumbers = contact.phoneNumbers.fastMap { it.number }
        )
    }


    Scaffold(
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                    )
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    DisableSoftKeyboard {
                        TextField(
                            state = textFieldState,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            shape = RoundedCornerShape(50.dp),
                            modifier = Modifier
                                .padding(10.dp)
                                .fillMaxWidth()
                                .focusRequester(focusRequester),
                            colors = TextFieldDefaults.colors(
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            ),
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.enter_number)
                                )
                            },
                            leadingIcon = {
                                IconButton(
                                    onClick = onDismiss,
                                    shapes = IconButtonDefaults.shapes()
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.back),
                                        contentDescription = null
                                    )
                                }
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = { textFieldState.backspace() },
                                    shapes = IconButtonDefaults.shapes(),
                                    enabled = textFieldState.text.isNotEmpty()
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.backspace),
                                        contentDescription = stringResource(R.string.backspace)
                                    )
                                }
                            }
                        )
                    }
                }
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 5.dp)
                    ) {
                        dialpadLayout.fastForEach { rowKeys ->
                            Row(
                                modifier = Modifier
                                    .padding(vertical = 5.dp)
                                    .fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                rowKeys.fastForEach { number ->
                                    val letters = t9Map[number] ?: ""
                                    val onLongClick = remember {
                                        when {
                                            letters == "+" -> {
                                                { textFieldState.edit { insert(selection.start, "+") } }
                                            }
                                            else -> null
                                        }
                                    }

                                    LongClickButton(
                                        onClick = {
                                            textFieldState.edit {
                                                insert(textFieldState.text.length, number)
                                            }
                                        },
                                        onLongClick = onLongClick,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(64.dp),
                                        contentPadding = ButtonDefaults.ContentPadding,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                            contentColor = contentColorFor(MaterialTheme.colorScheme.surfaceContainerHighest)
                                        )
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = number,
                                                style = MaterialTheme.typography.headlineSmallEmphasized.copy(
                                                    fontWeight = FontWeight.ExtraBold
                                                )
                                            )
                                            Text(
                                                text = letters,
                                                style = MaterialTheme.typography.labelSmallEmphasized.copy(
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        FilledIconButton(
                            onClick = { onCallNumber(textFieldState.text.toString()) },
                            shapes = IconButtonDefaults.shapes(),
                            modifier = Modifier
                                .padding(top = 10.dp)
                                .fillMaxWidth(0.5f)
                                .align(Alignment.CenterHorizontally)
                                .size(IconButtonDefaults.mediumContainerSize(IconButtonDefaults.IconButtonWidthOption.Wide)),
                            enabled = textFieldState.text.isNotBlank()
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.add_call_filled),
                                contentDescription = null
                            )
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        LazyColumn(
            contentPadding = paddingValues,
            modifier = Modifier.padding(horizontal = 10.dp)
        ) {
            val onContactClick: (CuteContact) -> Unit = { contact ->
                if (contact.phoneNumbers.size > 1) {
                    numberPickerContact = contact
                } else {
                    contact.phoneNumbers.firstOrNull()?.let {
                        onCallNumber(it.number)
                    }
                }
            }

            contactsList(
                favorites = state.favorites,
                contacts = contacts,
                emptyState = {
                    NoXFound(
                        headlineText = R.string.no_contacts_found,
                        bodyText = R.string.no_contacts_add_call,
                        icon = R.drawable.contacts
                    )
                },
                favoriteContactItem = { contact ->
                    FavoriteContact(
                        modifier = Modifier.animateItem(),
                        contact = contact,
                        isSelected = false,
                        onClick = { onContactClick(contact) },
                        onLongClick = {},
                        showNumber = true
                    )
                }
            ) { contact ->
                ContactListItem(
                    modifier = Modifier.animateItem(),
                    contact = contact,
                    isSelected = false,
                    onClick = { onContactClick(contact) },
                    showNumber = true
                )
            }
        }

    }
}

@Composable
private fun AddCallContactRow(
    contact: CuteContact,
    onClick: () -> Unit
) {
    CuteListItem(
        onClick = onClick,
        backgroundColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        leadingContent = {
            DefaultContactIcon(
                modifier = Modifier.padding(start = 10.dp),
                firstLetter = contact.displayName.firstOrNull(),
                size = 50.dp,
                contactPfp = contact.thumbnail
            )
        },
        trailingContent = {
            Icon(
                painter = painterResource(R.drawable.call),
                contentDescription = stringResource(R.string.call),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(end = 12.dp)
            )
        }
    ) {
        Text(
            text = contact.displayName,
            style = MaterialTheme.typography.titleMediumEmphasized,
            maxLines = 1,
            modifier = Modifier.basicMarquee()
        )
        contact.phoneNumbers.firstOrNull()?.number?.let { number ->
            Text(
                text = number.beautifyNumber(),
                style = MaterialTheme.typography.bodyMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.basicMarquee()
            )
        }
    }
}
