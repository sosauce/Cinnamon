package com.sosauce.cinnamon.core.datastore

import android.content.Context
import android.telephony.SubscriptionManager
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.sosauce.cinnamon.core.datastore.PreferencesKeys.DEFAULT_TAB
import com.sosauce.cinnamon.core.datastore.PreferencesKeys.LAST_CRASH_LOG
import com.sosauce.cinnamon.core.utils.CutePaletteStyle
import com.sosauce.cinnamon.core.utils.CuteTheme
import com.sosauce.cinnamon.core.utils.DefaultTabOption
import com.sosauce.cinnamon.core.utils.MmsSize
import com.sosauce.cinnamon.core.utils.NotificationAction
import com.sosauce.cinnamon.core.utils.SwipeAction
import com.sosauce.cinnamon.features.phone.domain.CallConfirmationMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking

private const val PREFERENCES_NAME = "settings"

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(PREFERENCES_NAME)

data object PreferencesKeys {
    val THEME = stringPreferencesKey("theme")
    val USE_SYSTEM_FONT = booleanPreferencesKey("use_sys_font")
    val PALETTE_STYLE = stringPreferencesKey("PALETTE_STYLE")

    val PINNED_CONVOS = stringSetPreferencesKey("pinned_convos")
    val ARCHIVED_CONVOS = stringSetPreferencesKey("archived_convos")
    val MMS_MAX_SIZE_LIMIT = longPreferencesKey("MMS_MAX_SIZE_LIMIT")
    val DEFAULT_MESSAGES_SIM = intPreferencesKey("DEFAULT_MESSAGES_SIM")
    val DEFAULT_PHONE_HANDLE_ID = stringPreferencesKey("DEFAULT_PHONE_HANDLE_ID")
    val SEND_LONG_AS_MMS = booleanPreferencesKey("SEND_LONG_AS_MMS")
    val SHOW_CHAR_COUNT = booleanPreferencesKey("DISPLAY_CHAR_COUNT")
    val SEND_GROUP_AS_MMS = booleanPreferencesKey("SEND_GROUP_AS_MMS")
    val ENABLE_DELIVERY_REPORTS = booleanPreferencesKey("ENABLE_DELIVERY_REPORTS")
    val MAX_MESSAGES_PER_NOTIFICATION = intPreferencesKey("MAX_MESSAGES_PER_NOTIFICATION")
    val NOTIFICATION_ACTIONS = stringSetPreferencesKey("NOTIFICATION_ACTIONS")
    val DEFAULT_TAB = intPreferencesKey("DEFAULT_TAB")

    val CALL_CONFIRMATION_MODE = stringPreferencesKey("call_confirmation_mode")
    val GROUP_SUBSEQUENT_CALLS = booleanPreferencesKey("GROUP_SUBSEQUENT_CALLS")
    val SORT_CONVERSATIONS_ASCENDING = booleanPreferencesKey("SORT_CONVERSATIONS_ASCENDING")
    val SORT_CONTACTS_ASCENDING = booleanPreferencesKey("SORT_CONTACTS_ASCENDING")
    val ENABLE_T9_DIALING = booleanPreferencesKey("ENABLE_T9_DIALING")
    val SORT_LOGS_ASCENDING = booleanPreferencesKey("SORT_LOGS_ASCENDING")
    val INCOMING_CALL_FULLSCREEN = booleanPreferencesKey("INCOMING_CALL_FULLSCREEN")
    val SWIPE_TO_RESPOND = booleanPreferencesKey("SWIPE_TO_RESPOND")
    val PROXIMITY_SENSOR_IN_CALL = booleanPreferencesKey("PROXIMITY_SENSOR_IN_CALL")
    val ENABLE_PINCH_TO_ZOOM = booleanPreferencesKey("ENABLE_PINCH_TO_ZOOM")
    val CHAT_ZOOM_SCALE = floatPreferencesKey("CHAT_ZOOM_SCALE")
    val LAST_CRASH_LOG = stringPreferencesKey("LAST_CRASH_LOG")
    val SEARCH_MESSAGE_CONTENT = booleanPreferencesKey("SEARCH_MESSAGE_CONTENT")
    val SETUP_COMPLETED = booleanPreferencesKey("SETUP_COMPLETED")
    val SPEED_DIALS = stringSetPreferencesKey("speed_dials")
    val CONVERSATION_SWIPE_RIGHT = stringPreferencesKey("CONVERSATION_SWIPE_RIGHT")
    val CONVERSATION_SWIPE_LEFT = stringPreferencesKey("CONVERSATION_SWIPE_LEFT")
    val CONTACT_SWIPE_RIGHT = stringPreferencesKey("CONTACT_SWIPE_RIGHT")
    val CONTACT_SWIPE_LEFT = stringPreferencesKey("CONTACT_SWIPE_LEFT")
    val CALL_LOG_SWIPE_RIGHT = stringPreferencesKey("CALL_LOG_SWIPE_RIGHT")
    val CALL_LOG_SWIPE_LEFT = stringPreferencesKey("CALL_LOG_SWIPE_LEFT")

    // App lock, only written through AppLockManager
    val APP_LOCK_ENABLED = booleanPreferencesKey("APP_LOCK_ENABLED")
    val APP_LOCK_PIN_HASH = stringPreferencesKey("APP_LOCK_PIN_HASH")
    val APP_LOCK_PIN_SALT = stringPreferencesKey("APP_LOCK_PIN_SALT")
    val APP_LOCK_TIMEOUT = longPreferencesKey("APP_LOCK_TIMEOUT")
    val APP_LOCK_USE_BIOMETRICS = booleanPreferencesKey("APP_LOCK_USE_BIOMETRICS")
    val APP_LOCK_FAILED_ATTEMPTS = intPreferencesKey("APP_LOCK_FAILED_ATTEMPTS")
    val APP_LOCK_LOCKOUT_UNTIL = longPreferencesKey("APP_LOCK_LOCKOUT_UNTIL")
}


@Composable
fun rememberAppTheme() =
    rememberPreference(key = PreferencesKeys.THEME, defaultValue = CuteTheme.SYSTEM)

@Composable
fun rememberUseSystemFont() =
    rememberPreference(key = PreferencesKeys.USE_SYSTEM_FONT, defaultValue = false)

@Composable
fun rememberPaletteStyle() =
    rememberPreference(
        key = PreferencesKeys.PALETTE_STYLE,
        defaultValue = CutePaletteStyle.TONAL_SPOT
    )

@Composable
fun rememberPinnedConversations() =
    rememberPreference(key = PreferencesKeys.PINNED_CONVOS, defaultValue = emptySet())

@Composable
fun rememberArchivedConversations() =
    rememberPreference(key = PreferencesKeys.ARCHIVED_CONVOS, defaultValue = emptySet())

@Composable
fun rememberMmsMaxSizeLimit() =
    rememberPreference(PreferencesKeys.MMS_MAX_SIZE_LIMIT, MmsSize.FILE_SIZE_600_KB)


@Composable
fun rememberDefaultMessagesSim() =
    rememberPreference(
        PreferencesKeys.DEFAULT_MESSAGES_SIM,
        SubscriptionManager.getDefaultSmsSubscriptionId()
    )

@Composable
fun rememberShowCharCount() = rememberPreference(PreferencesKeys.SHOW_CHAR_COUNT, false)

@Composable
fun rememberSendGroupAsMms() = rememberPreference(PreferencesKeys.SEND_GROUP_AS_MMS, false)

@Composable
fun rememberEnableDeliveryReports() =
    rememberPreference(PreferencesKeys.ENABLE_DELIVERY_REPORTS, false)

@Composable
fun rememberSendLongAsMms() = rememberPreference(PreferencesKeys.SEND_LONG_AS_MMS, false)

@Composable
fun rememberMaxMessagesPerNotification() =
    rememberPreference(PreferencesKeys.MAX_MESSAGES_PER_NOTIFICATION, 7)

@Composable
fun rememberNotificationActions() =
    rememberPreference(
        PreferencesKeys.NOTIFICATION_ACTIONS,
        NotificationAction.DEFAULT.map { it.name }.toSet()
    )


@Composable
fun rememberCallConfirmationMode() =
    rememberPreference(PreferencesKeys.CALL_CONFIRMATION_MODE, CallConfirmationMode.OFF.key)

@Composable
fun rememberGroupSubsequentCalls() =
    rememberPreference(PreferencesKeys.GROUP_SUBSEQUENT_CALLS, false)

@Composable
fun rememberSortConversationsAscending() =
    rememberPreference(PreferencesKeys.SORT_CONVERSATIONS_ASCENDING, true)

@Composable
fun rememberSortContactsAscending() =
    rememberPreference(PreferencesKeys.SORT_CONTACTS_ASCENDING, true)

@Composable
fun rememberEnableT9Dialing() = rememberPreference(PreferencesKeys.ENABLE_T9_DIALING, true)

@Composable
fun rememberSortLogsAscending() = rememberPreference(PreferencesKeys.SORT_LOGS_ASCENDING, true)

@Composable
fun rememberIncomingCallFullscreen() =
    rememberPreference(PreferencesKeys.INCOMING_CALL_FULLSCREEN, true)

@Composable
fun rememberSwipeToRespond() =
    rememberPreference(PreferencesKeys.SWIPE_TO_RESPOND, false)

@Composable
fun rememberProximitySensorInCall() =
    rememberPreference(PreferencesKeys.PROXIMITY_SENSOR_IN_CALL, true)

@Composable
fun rememberChatZoomScale() = rememberPreference(PreferencesKeys.CHAT_ZOOM_SCALE, 1f)

@Composable
fun rememberEnablePinchToZoom() = rememberPreference(PreferencesKeys.ENABLE_PINCH_TO_ZOOM, false)

@Composable
fun rememberSearchMessageContent() =
    rememberPreference(PreferencesKeys.SEARCH_MESSAGE_CONTENT, true)

@Composable
fun rememberConversationSwipeRight() =
    rememberPreference(PreferencesKeys.CONVERSATION_SWIPE_RIGHT, SwipeAction.ARCHIVE)

@Composable
fun rememberConversationSwipeLeft() =
    rememberPreference(PreferencesKeys.CONVERSATION_SWIPE_LEFT, SwipeAction.DELETE)

@Composable
fun rememberContactSwipeRight() =
    rememberPreference(PreferencesKeys.CONTACT_SWIPE_RIGHT, SwipeAction.EDIT)

@Composable
fun rememberContactSwipeLeft() =
    rememberPreference(PreferencesKeys.CONTACT_SWIPE_LEFT, SwipeAction.DELETE)

@Composable
fun rememberCallLogSwipeRight() =
    rememberPreference(PreferencesKeys.CALL_LOG_SWIPE_RIGHT, SwipeAction.NONE)

@Composable
fun rememberCallLogSwipeLeft() =
    rememberPreference(PreferencesKeys.CALL_LOG_SWIPE_LEFT, SwipeAction.DELETE)

@Composable
fun rememberInitialScreen() = rememberPreference(DEFAULT_TAB, DefaultTabOption.MESSAGES)

@Composable
fun rememberLastCrash() = rememberPreference(LAST_CRASH_LOG, "")

@Composable
fun rememberInitialScreenBlocking(): Int {
    val context = LocalContext.current

    return runBlocking {
        context.dataStore.data.map { it[DEFAULT_TAB] ?: DefaultTabOption.MESSAGES }.first()
    }
}
