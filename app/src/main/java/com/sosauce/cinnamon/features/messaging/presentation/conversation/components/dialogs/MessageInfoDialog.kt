@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.sosauce.cinnamon.features.messaging.presentation.conversation.components.dialogs

import android.text.format.DateUtils
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.util.fastForEachIndexed
import com.sosauce.cinnamon.R
import com.sosauce.cinnamon.core.ui.components.items.CuteListItem
import com.sosauce.cinnamon.core.ui.components.items.CuteListItemDefaults
import com.sosauce.cinnamon.core.utils.beautifyNumber
import com.sosauce.cinnamon.features.messaging.domain.CuteMessage
import com.sosauce.cinnamon.features.messaging.domain.MessageType
import com.sosauce.cinnamon.features.messaging.domain.Participant
import com.sosauce.cinnamon.features.phone.domain.CuteSimCard

@Composable
fun MessageInfoDialog(
    message: CuteMessage,
    correspondents: List<Participant>,
    sim: CuteSimCard?,
    onDismissRequest: () -> Unit
) {
    val context = LocalContext.current
    val isReceived = message.type == MessageType.RECEIVED

    fun formatDate(timestamp: Long) = DateUtils.formatDateTime(
        context,
        timestamp,
        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_YEAR
    )

    val people = correspondents.joinToString { participant ->
        val number = participant.rawNumber.beautifyNumber()
        if (participant.displayName == number) number else "${participant.displayName} ($number)"
    }

    val rows = buildList {
        val type = when {
            message.isScheduled -> R.string.scheduled_message
            message.isMms -> R.string.multimedia_message
            else -> R.string.text_message
        }
        add(R.string.message_type to stringResource(type))

        if (people.isNotEmpty()) {
            add((if (isReceived) R.string.message_from else R.string.message_to) to people)
        }

        when {
            message.isScheduled -> add(R.string.message_scheduled_for to formatDate(message.timestamp))
            isReceived -> {
                message.senderSentTimestamp?.let { add(R.string.message_sent to formatDate(it)) }
                add(R.string.message_received to formatDate(message.timestamp))
            }

            else -> add(R.string.message_sent to formatDate(message.timestamp))
        }

        if (!isReceived && !message.isScheduled) {
            val status = when (message.type) {
                MessageType.FAILED -> R.string.not_sent
                MessageType.SENDING -> R.string.sending
                else -> if (message.delivered) R.string.message_delivered else R.string.message_sent
            }
            add(R.string.message_status to stringResource(status))
        }

        sim?.let { add(R.string.message_sim to it.name) }

        message.attachment?.attachmentDetails?.size?.takeIf { it > 0 }?.let {
            add(R.string.message_attachments to it.toString())
        }
    }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        icon = {
            Icon(
                painter = painterResource(R.drawable.info),
                contentDescription = null
            )
        },
        title = { Text(stringResource(R.string.message_details)) },
        confirmButton = {
            TextButton(
                onClick = onDismissRequest,
                shapes = ButtonDefaults.shapes()
            ) {
                Text(stringResource(R.string.close))
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                rows.fastForEachIndexed { index, (label, value) ->
                    CuteListItem(
                        onClick = null,
                        shape = CuteListItemDefaults.getItemShape(index, rows.size),
                        backgroundColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        leadingContent = {}
                    ) {
                        Text(
                            text = stringResource(label),
                            style = MaterialTheme.typography.bodyMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = value,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            maxLines = 1,
                            modifier = Modifier.basicMarquee()
                        )
                    }
                }
            }
        }
    )
}
