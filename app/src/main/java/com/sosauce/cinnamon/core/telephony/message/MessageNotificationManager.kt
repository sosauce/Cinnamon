package com.sosauce.cinnamon.core.telephony.message

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.IconCompat
import com.sosauce.cinnamon.R
import com.sosauce.cinnamon.app.MainActivity
import com.sosauce.cinnamon.core.NumberLookup
import com.sosauce.cinnamon.core.datastore.UserPreferences
import com.sosauce.cinnamon.core.system.receivers.ArchiveThreadReceiver
import com.sosauce.cinnamon.core.system.receivers.CopyOtpReceiver
import com.sosauce.cinnamon.core.system.receivers.DeleteMessageReceiver
import com.sosauce.cinnamon.core.system.receivers.MarkAsReadReceiver
import com.sosauce.cinnamon.core.system.receivers.MessageReplyReceiver
import com.sosauce.cinnamon.core.utils.CuteIntents
import com.sosauce.cinnamon.core.utils.IS_SMS
import com.sosauce.cinnamon.core.utils.MESSAGE_ID
import com.sosauce.cinnamon.core.utils.NotificationAction
import com.sosauce.cinnamon.core.utils.RESULT_KEY
import com.sosauce.cinnamon.core.utils.THREAD_ID
import com.sosauce.cinnamon.core.utils.beautifyNumber
import com.sosauce.cinnamon.core.utils.getAddressFromThreadId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MessageNotificationManager(
    private val context: Context,
    private val cuteTelephonyManager: CuteTelephonyManager,
    private val scope: CoroutineScope,
    private val notificationManager: NotificationManager,
    private val numberLookup: NumberLookup,
    private val userPreferences: UserPreferences
) {

    private val flag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    } else PendingIntent.FLAG_UPDATE_CURRENT

    // TODO: make this navigate to the discussion
    private val intent = Intent(context, MainActivity::class.java)
    private val contentIntent =
        PendingIntent.getActivity(context, 1001, intent, PendingIntent.FLAG_IMMUTABLE)


    /**
     * This should only be used the reply to a message via a notification
     * @param message String message given by the remote input, NOT a CuteMessage
     */
    fun reply(
        threadId: Long,
        message: String,
        person: Person
    ) {
        // Nullable tho if we're replying to a notification obviously it should exist
        val threadIdAsNotif =
            notificationManager.activeNotifications.find { it.id == threadId.toInt() }
        val messageStyle =
            NotificationCompat.MessagingStyle.Message(message, System.currentTimeMillis(), person)

        scope.launch {
            val maxMessages = userPreferences.maxMessagesPerNotification.first()
            val actions = userPreferences.notificationActions.first()
            threadIdAsNotif?.let { notification ->
                val activeStyle = NotificationCompat.MessagingStyle
                    .extractMessagingStyleFromNotification(notification.notification)
                    ?.let { style ->
                        NotificationCompat.MessagingStyle(style.user).also { capped ->
                            style.messages.takeLast(maxMessages - 1).forEach(capped::addMessage)
                            capped.addMessage(messageStyle)
                        }
                    }
                notificationManager.notify(
                    threadId.toInt(),
                    messageNotificationBuilder(threadId, activeStyle, actions, isSms = true, messageId = 0)
                        .build()
                )
            }
            cuteTelephonyManager.sendMessage(
                addresses = listOf(threadId.getAddressFromThreadId(context)),
                message = message,
                attachments = emptyList()
            )
        }
    }

    suspend fun sendOrAppendMessageNotification(
        threadId: Long,
        message: String,
        number: String?,
        messageId: Long,
        isSms: Boolean = true,
        imageUri: Uri? = null
    ) {

        if (ActiveThreadId.threadId == threadId) return

        val contactName = number?.let { numberLookup.fetchContactDisplayName(it) }
        val name = contactName ?: number?.beautifyNumber() ?: context.getString(R.string.unknown)
        val personIcon = number?.let { numberLookup.fetchPersonIcon(it) }
            ?: placeholderPersonIcon(contactName)


        val person = Person.Builder()
            .setIcon(personIcon)
            .setName(name)
            .build()

        val threadIdAsNotif =
            notificationManager.activeNotifications.find { it.id == threadId.toInt() }

        val intent = Intent(context, MainActivity::class.java).apply {
            action = CuteIntents.NOTIFICATION_NAVIGATE_TO_THREAD
            putExtra("threadId", threadId)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            threadId.toInt(),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        makeRoomForShortcut(conversationId(threadId))
        ShortcutManagerCompat.pushDynamicShortcut(
            context,
            ShortcutInfoCompat.Builder(context, conversationId(threadId))
                .setShortLabel(name)
                .setIcon(personIcon)
                .setPerson(person)
                .setLongLived(true)
                .setIntent(intent)
                .build()
        )

        val appLockEnabled = userPreferences.appLockEnabled.first()
        val notificationActions = userPreferences.notificationActions.first()

        // app lock disables certain things about message notif
        if (appLockEnabled) {
            val previousCount = threadIdAsNotif?.notification?.let { notification ->
                if (notification.extras.getBoolean(EXTRA_CONTENT_HIDDEN)) {
                    notification.number
                } else {
                    NotificationCompat.MessagingStyle
                        .extractMessagingStyleFromNotification(notification)
                        ?.messages?.size ?: 0
                }
            } ?: 0
            val count = previousCount + 1
            val summary = NotificationCompat.MessagingStyle.Message(
                context.resources.getQuantityString(
                    R.plurals.locked_notification_messages,
                    count,
                    count
                ),
                System.currentTimeMillis(),
                person
            )
            val contentHiddenExtra = Bundle().apply { putBoolean(EXTRA_CONTENT_HIDDEN, true) }

            notificationManager.notify(
                threadId.toInt(),
                NotificationCompat.Builder(context, INCOMING_MESSAGES_CHANNEL_ID)
                    .setSmallIcon(R.drawable.app_icon)
                    .setPriority(NotificationCompat.PRIORITY_MAX)
                    .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                    .setShortcutId(conversationId(threadId))
                    .setStyle(NotificationCompat.MessagingStyle(person).addMessage(summary))
                    .setNumber(count)
                    .addExtras(contentHiddenExtra)
                    .setContentIntent(pendingIntent)
                    .setAutoCancel(true)
                    .build()
            )
            return
        }

        val receivedMessage =
            NotificationCompat.MessagingStyle.Message(message, System.currentTimeMillis(), person)
                .apply {
                    if (imageUri != null) {
                        setData("image/", imageUri)
                    }
                }
        val notificationStyle = NotificationCompat.MessagingStyle(person)
            .addMessage(receivedMessage)
        val otp = extractOtp(message)

        // A hidden "x messages" notification has nothing worth appending to, start a new one
        threadIdAsNotif
            ?.takeUnless { it.notification.extras.getBoolean(EXTRA_CONTENT_HIDDEN) }
            ?.let { notification ->
            val maxMessages = userPreferences.maxMessagesPerNotification.first()
            val activeStyle =
                NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification.notification)
                    ?.let { style ->
                        NotificationCompat.MessagingStyle(style.user).also { capped ->
                            style.messages.takeLast(maxMessages - 1).forEach(capped::addMessage)
                            capped.addMessage(receivedMessage)
                        }
                    }

            notificationManager.notify(
                threadId.toInt(),
                messageNotificationBuilder(threadId, activeStyle, notificationActions, otp, messageId, isSms)
                    .setContentIntent(pendingIntent)
                    .setAutoCancel(true)
                    .build()
            )
        } ?: notificationManager.notify(
            threadId.toInt(),
            messageNotificationBuilder(threadId, notificationStyle, notificationActions, otp, messageId, isSms)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .build()
        )
    }

    /**
     * What every message notification has in common, including its actions
     */
    private fun messageNotificationBuilder(
        threadId: Long,
        style: NotificationCompat.Style?,
        actions: Set<NotificationAction>,
        otp: String? = null,
        messageId: Long,
        isSms: Boolean
    ): NotificationCompat.Builder {
        val messageCount = (style as? NotificationCompat.MessagingStyle)?.messages?.size ?: 0
        val builder = NotificationCompat.Builder(context, INCOMING_MESSAGES_CHANNEL_ID)
            .setContentIntent(contentIntent)
            .setChannelId(INCOMING_MESSAGES_CHANNEL_ID)
            .setSmallIcon(R.drawable.app_icon)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setShortcutId(conversationId(threadId))
            .setStyle(style)

        if (NotificationAction.REPLY in actions) builder.addAction(replyAction(threadId))
        if (NotificationAction.MARK_AS_READ in actions) builder.addAction(markAsReadAction(threadId))
        if (NotificationAction.COPY_CODE in actions) otp?.let { builder.addAction(copyOtpAction(threadId, it)) }
        if (NotificationAction.DELETE in actions && messageCount == 1) builder.addAction(deleteAction(threadId, messageId, isSms))
        if (NotificationAction.ARCHIVE in actions) builder.addAction(archiveAction(threadId))

        return builder
    }

    private fun copyOtpAction(
        threadId: Long,
        otp: String
    ): NotificationCompat.Action {
        val copyIntent = Intent(context, CopyOtpReceiver::class.java).apply {
            putExtra(THREAD_ID, threadId)
            putExtra(CopyOtpReceiver.EXTRA_OTP, otp)
        }
        val copyPendingIntent = PendingIntent.getBroadcast(
            context,
            threadId.toInt(),
            copyIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Action.Builder(
            0,
            context.getString(R.string.copy_code, otp),
            copyPendingIntent
        ).build()
    }

    private fun replyAction(
        threadId: Long
    ): NotificationCompat.Action {
        val replyIntent = Intent(context, MessageReplyReceiver::class.java).apply {
            putExtra(THREAD_ID, threadId)
        }
        val replyPendingIntent =
            PendingIntent.getBroadcast(context, threadId.toInt(), replyIntent, flag)

        val remoteInput = RemoteInput.Builder(RESULT_KEY)
            .setLabel(context.getString(R.string.type_here))
            .build()

        return NotificationCompat.Action.Builder(
            0,
            context.getString(R.string.reply),
            replyPendingIntent
        )
            .addRemoteInput(remoteInput)
            .setAllowGeneratedReplies(true)
            .build()
    }

    private fun markAsReadAction(
        threadId: Long
    ): NotificationCompat.Action {
        val readIntent = Intent(context, MarkAsReadReceiver::class.java).apply {
            putExtra(THREAD_ID, threadId)
        }
        val readPendingIntent =
            PendingIntent.getBroadcast(context, threadId.toInt(), readIntent, flag)

        return NotificationCompat.Action.Builder(
            0,
            context.getString(R.string.mark_as_read),
            readPendingIntent
        ).build()
    }

    private fun deleteAction(
        threadId: Long,
        messageId: Long,
        isSms: Boolean
    ): NotificationCompat.Action {
        val deleteIntent = Intent(context, DeleteMessageReceiver::class.java).apply {
            putExtra(THREAD_ID, threadId)
            putExtra(MESSAGE_ID, messageId)
            putExtra(IS_SMS, isSms)
        }
        val deletePendingIntent =
            PendingIntent.getBroadcast(context, threadId.toInt(), deleteIntent, flag)

        return NotificationCompat.Action.Builder(
            0,
            context.getString(R.string.delete),
            deletePendingIntent
        ).build()
    }

    private fun archiveAction(
        threadId: Long
    ): NotificationCompat.Action {
        val archiveIntent = Intent(context, ArchiveThreadReceiver::class.java).apply {
            putExtra(THREAD_ID, threadId)
        }
        val archivePendingIntent =
            PendingIntent.getBroadcast(context, threadId.toInt(), archiveIntent, flag)

        return NotificationCompat.Action.Builder(
            0,
            context.getString(R.string.archive),
            archivePendingIntent
        ).build()
    }

    fun clearThreadNotifications(threadId: Long) = notificationManager.cancel(threadId.toInt())

    fun openNotificationSettings(threadId: Long, conversationName: String) {
        val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .putExtra(Settings.EXTRA_CHANNEL_ID, INCOMING_MESSAGES_CHANNEL_ID)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val conversationId = conversationId(threadId)
            notificationManager.createNotificationChannel(
                NotificationChannel(
                    conversationChannelId(threadId),
                    conversationName,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    group = MESSAGES_GROUP
                    setConversationId(INCOMING_MESSAGES_CHANNEL_ID, conversationId)
                }
            )
            intent.putExtra(Settings.EXTRA_CONVERSATION_ID, conversationId)
        }

        context.startActivity(intent)
    }

    private fun makeRoomForShortcut(id: String) {
        val dynamic = ShortcutManagerCompat.getDynamicShortcuts(context)
        if (dynamic.any { it.id == id }) return
        val manifestCount =
            ShortcutManagerCompat.getShortcuts(context, ShortcutManagerCompat.FLAG_MATCH_MANIFEST).size
        val excess = dynamic.size + manifestCount - ShortcutManagerCompat.getMaxShortcutCountPerActivity(context) + 1
        if (excess <= 0) return
        ShortcutManagerCompat.removeDynamicShortcuts(
            context,
            dynamic.sortedBy { it.lastChangedTimestamp }.take(excess).map { it.id }
        )
    }

    fun forgetConversations(threadIds: List<Long>) {
        ShortcutManagerCompat.removeLongLivedShortcuts(context, threadIds.map(::conversationId))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            threadIds.forEach { notificationManager.deleteNotificationChannel(conversationChannelId(it)) }
        }
    }

    private fun placeholderPersonIcon(name: String?): IconCompat {
        val bitmap = createBitmap(AVATAR_SIZE, AVATAR_SIZE)
        val canvas = Canvas(bitmap)
        val center = AVATAR_SIZE / 2f
        canvas.drawCircle(
            center,
            center,
            center,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AVATAR_BACKGROUND }
        )

        val firstLetter = name?.firstOrNull()?.takeIf { it.isLetter() }
        if (firstLetter != null) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = AVATAR_FOREGROUND
                textSize = AVATAR_SIZE / 2f
                textAlign = Paint.Align.CENTER
                typeface = ResourcesCompat.getFont(context, R.font.google_sans_flex)
                fontVariationSettings = "'wght' 700, 'ROND' 100"
            }
            val baseline = center - (paint.descent() + paint.ascent()) / 2
            canvas.drawText(firstLetter.uppercase(), center, baseline, paint)
        } else {
            val inset = AVATAR_SIZE / 4
            ContextCompat.getDrawable(context, R.drawable.contact_filled)?.mutate()?.apply {
                setTint(AVATAR_FOREGROUND)
                setBounds(inset, inset, AVATAR_SIZE - inset, AVATAR_SIZE - inset)
                draw(canvas)
            }
        }

        return IconCompat.createWithBitmap(bitmap)
    }

    private fun conversationId(threadId: Long) = "thread_$threadId"

    private fun conversationChannelId(threadId: Long) =
        "$INCOMING_MESSAGES_CHANNEL_ID:${conversationId(threadId)}"

    companion object {
        const val INCOMING_MESSAGES_CHANNEL_ID = "incoming_messages_channel"
        const val MESSAGES_GROUP = "messages_group"

        private const val AVATAR_SIZE = 192
        private const val AVATAR_BACKGROUND = 0xFFF4A7BD.toInt()
        private const val AVATAR_FOREGROUND = 0xFF5C1A2E.toInt()

        /** Marks notifications posted while the app lock hides message content */
        private const val EXTRA_CONTENT_HIDDEN = "com.sosauce.cinnamon.CONTENT_HIDDEN"
    }
}

// otp detection is english only

private val otpKeyword = Regex("\\b(code|otp|verif\\w*|pass(word|code)?|pin)\\b", RegexOption.IGNORE_CASE)
private val otpCode = Regex("\\b\\d{4,8}\\b")
private fun extractOtp(message: String): String? =
    if (otpKeyword.containsMatchIn(message)) otpCode.find(message)?.value else null

/**
 * Used to prevent notifications for current threadId
 */
object ActiveThreadId {
    var threadId: Long? = null
}
