@file:OptIn(ExperimentalCoroutinesApi::class)

package com.sosauce.cinnamon.core.datastore

import android.annotation.SuppressLint
import android.content.Context
import android.telecom.PhoneAccount
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telephony.SubscriptionManager
import androidx.compose.ui.util.fastFirstOrNull
import androidx.compose.ui.util.fastForEach
import androidx.datastore.preferences.core.edit
import com.sosauce.cinnamon.core.datastore.PreferencesKeys.APP_LOCK_ENABLED
import com.sosauce.cinnamon.core.datastore.PreferencesKeys.APP_LOCK_FAILED_ATTEMPTS
import com.sosauce.cinnamon.core.datastore.PreferencesKeys.APP_LOCK_LOCKOUT_UNTIL
import com.sosauce.cinnamon.core.datastore.PreferencesKeys.APP_LOCK_PIN_HASH
import com.sosauce.cinnamon.core.datastore.PreferencesKeys.APP_LOCK_PIN_SALT
import com.sosauce.cinnamon.core.datastore.PreferencesKeys.APP_LOCK_TIMEOUT
import com.sosauce.cinnamon.core.datastore.PreferencesKeys.APP_LOCK_USE_BIOMETRICS
import com.sosauce.cinnamon.core.datastore.PreferencesKeys.ARCHIVED_CONVOS
import com.sosauce.cinnamon.core.datastore.PreferencesKeys.DEFAULT_MESSAGES_SIM
import com.sosauce.cinnamon.core.datastore.PreferencesKeys.DEFAULT_PHONE_HANDLE_ID
import com.sosauce.cinnamon.core.datastore.PreferencesKeys.ENABLE_DELIVERY_REPORTS
import com.sosauce.cinnamon.core.datastore.PreferencesKeys.ENABLE_T9_DIALING
import com.sosauce.cinnamon.core.datastore.PreferencesKeys.GROUP_SUBSEQUENT_CALLS
import com.sosauce.cinnamon.core.datastore.PreferencesKeys.LAST_CRASH_LOG
import com.sosauce.cinnamon.core.datastore.PreferencesKeys.MAX_MESSAGES_PER_NOTIFICATION
import com.sosauce.cinnamon.core.datastore.PreferencesKeys.NOTIFICATION_ACTIONS
import com.sosauce.cinnamon.core.datastore.PreferencesKeys.PINNED_CONVOS
import com.sosauce.cinnamon.core.datastore.PreferencesKeys.SEARCH_MESSAGE_CONTENT
import com.sosauce.cinnamon.core.datastore.PreferencesKeys.SEND_GROUP_AS_MMS
import com.sosauce.cinnamon.core.datastore.PreferencesKeys.SEND_LONG_AS_MMS
import com.sosauce.cinnamon.core.datastore.PreferencesKeys.SETUP_COMPLETED
import com.sosauce.cinnamon.core.datastore.PreferencesKeys.SORT_CONTACTS_ASCENDING
import com.sosauce.cinnamon.core.datastore.PreferencesKeys.SORT_CONVERSATIONS_ASCENDING
import com.sosauce.cinnamon.core.datastore.PreferencesKeys.SORT_LOGS_ASCENDING
import com.sosauce.cinnamon.core.datastore.PreferencesKeys.SPEED_DIALS
import com.sosauce.cinnamon.core.utils.copyMutate
import com.sosauce.cinnamon.core.utils.MAX_NOTIFICATION_ACTIONS
import com.sosauce.cinnamon.core.utils.NotificationAction
import com.sosauce.cinnamon.features.phone.domain.CallConfirmationMode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest

class UserPreferences(
    private val context: Context,
    private val telecomManager: TelecomManager
) {

    val pinnedConversations = context.dataStore.data.map {
        it[PINNED_CONVOS] ?: emptySet()
    }

    val archivedConversations = context.dataStore.data.map {
        it[ARCHIVED_CONVOS] ?: emptySet()
    }

    val searchMessageContent = context.dataStore.data.map {
        it[SEARCH_MESSAGE_CONTENT] ?: true
    }

    val groupAsMms = context.dataStore.data.map {
        it[SEND_GROUP_AS_MMS] ?: false
    }

    val longAsMms = context.dataStore.data.map {
        it[SEND_LONG_AS_MMS] ?: false
    }

    val enableDeliveryReports = context.dataStore.data.map {
        it[ENABLE_DELIVERY_REPORTS] ?: false
    }

    val maxMessagesPerNotification = context.dataStore.data.map {
        it[MAX_MESSAGES_PER_NOTIFICATION] ?: 7
    }

    val notificationActions = context.dataStore.data.map { preferences ->
        val saved = preferences[NOTIFICATION_ACTIONS]
            ?: NotificationAction.DEFAULT.map { it.name }.toSet()
        NotificationAction.entries
            .filter { it.name in saved }
            .take(MAX_NOTIFICATION_ACTIONS)
            .toSet()
    }


    val defaultMessagesSim = context.dataStore.data.map {
        it[DEFAULT_MESSAGES_SIM] ?: SubscriptionManager.getDefaultSmsSubscriptionId()
    }


    val sortLogsAscending = context.dataStore.data.map {
        it[SORT_LOGS_ASCENDING] ?: true
    }

    val callConfirmationMode = context.dataStore.data.map {
        CallConfirmationMode.fromKey(it[PreferencesKeys.CALL_CONFIRMATION_MODE])
    }

    val groupSubsequentCalls = context.dataStore.data.map {
        it[GROUP_SUBSEQUENT_CALLS] ?: false
    }

    val enableT9Dialing = context.dataStore.data.map {
        it[ENABLE_T9_DIALING] ?: true
    }


    /**
     * Handles archiving or unarchiving
     */
    suspend fun toggleArchiveThreads(threadIds: List<Long>) {
        context.dataStore.edit {
            val alreadyArchived = it[ARCHIVED_CONVOS] ?: emptySet()


            val newArchived = alreadyArchived.copyMutate {
                threadIds.fastForEach { id ->
                    val idString = id.toString()
                    if (!remove(idString)) {
                        add(idString)
                    }
                }
            }

            it[ARCHIVED_CONVOS] = newArchived
        }
    }


    suspend fun archiveThreads(threadIds: List<Long>) {
        context.dataStore.edit {
            it[ARCHIVED_CONVOS] = (it[ARCHIVED_CONVOS] ?: emptySet()) + threadIds.map(Long::toString)
        }
    }


    /**
     * Handles pinning or unpinning
     */

    suspend fun pinThreads(threadIds: List<Long>) {
        context.dataStore.edit {
            val alreadyPinned = it[PINNED_CONVOS] ?: emptySet()

            val newPinned = alreadyPinned.copyMutate {
                threadIds.fastForEach { id ->
                    val idString = id.toString()
                    if (!remove(idString)) {
                        add(idString)
                    }
                }
            }

            it[PINNED_CONVOS] = newPinned
        }
    }

    val speedDials: Flow<Map<Int, String>> = context.dataStore.data.map { preferences ->
        preferences[SPEED_DIALS].orEmpty().mapNotNull { entry ->
            val digit = entry.substringBefore(":").toIntOrNull()?.takeIf { it in 1..9 }
            val number = entry.substringAfter(":", "").ifBlank { null }
            if (digit != null && number != null) digit to number else null
        }.toMap()
    }

    suspend fun saveSpeedDial(digit: Int, number: String) {
        require(digit in 1..9)
        context.dataStore.edit { preferences ->
            preferences[SPEED_DIALS] = preferences[SPEED_DIALS].orEmpty().copyMutate {
                removeAll { it.startsWith("$digit:") }
                add("$digit:$number")
            }
        }
    }

    suspend fun removeSpeedDial(digit: Int) {
        context.dataStore.edit { preferences ->
            preferences[SPEED_DIALS] = preferences[SPEED_DIALS].orEmpty().copyMutate {
                removeAll { it.startsWith("$digit:") }
            }
        }
    }

    fun getSortConversationsAscending() =
        context.dataStore.data.mapLatest { it[SORT_CONVERSATIONS_ASCENDING] ?: true }

    fun getSortContactsAscending() =
        context.dataStore.data.mapLatest { it[SORT_CONTACTS_ASCENDING] ?: true }


    /**
     * @return The SIM to call with: the one picked in Cinnamon, or the system default if none was picked.
     * Null means the user has to pick one before every call ("Ask every time").
     */
    @SuppressLint("MissingPermission")
    fun getDefaultPhoneHandle(): Flow<PhoneAccountHandle?> {
        return context.dataStore.data.map { preferences ->
            val savedId = preferences[DEFAULT_PHONE_HANDLE_ID] ?: ""

            if (savedId == ASK_EVERY_TIME_PHONE_HANDLE_ID) {
                null
            } else if (savedId.isEmpty()) {
                println("Testing - Saved ID is empty")
                telecomManager.getDefaultOutgoingPhoneAccount(PhoneAccount.SCHEME_TEL)
            } else {
                println("Testing - Saved ID is equal to: $savedId")
                telecomManager.callCapablePhoneAccounts.fastFirstOrNull { handle ->
                    handle.id == savedId
                }
            }
        }
    }

    suspend fun saveDefaultPhoneHandleId(handle: PhoneAccountHandle) {
        context.dataStore.edit { preferences ->
            preferences[DEFAULT_PHONE_HANDLE_ID] = handle.id
            println("Testing - Saved ID: ${handle.id}")
        }
    }

    /**
     * Makes Cinnamon ask which SIM to use before every call, whatever the system default is.
     */
    suspend fun saveAskEveryTimePhoneHandle() {
        context.dataStore.edit { preferences ->
            preferences[DEFAULT_PHONE_HANDLE_ID] = ASK_EVERY_TIME_PHONE_HANDLE_ID
        }
    }

    /**
     * Whether the user went through the setup screens, granting the default app roles or skipping them
     */
    val setupCompleted = context.dataStore.data.map {
        it[SETUP_COMPLETED] ?: false
    }

    suspend fun saveSetupCompleted() {
        context.dataStore.edit { preferences ->
            preferences[SETUP_COMPLETED] = true
        }
    }

    suspend fun saveCrashLogs(crash: String) {
        context.dataStore.edit { preferences ->
            preferences[LAST_CRASH_LOG] = crash
        }
    }

    // App lock (only AppLockManager should use these)
    val appLockEnabled = context.dataStore.data.map { it[APP_LOCK_ENABLED] ?: false }
    val appLockPinHash = context.dataStore.data.map { it[APP_LOCK_PIN_HASH] ?: "" }
    val appLockPinSalt = context.dataStore.data.map { it[APP_LOCK_PIN_SALT] ?: "" }
    val appLockTimeout = context.dataStore.data.map { it[APP_LOCK_TIMEOUT] ?: 0L }
    val appLockUseBiometrics = context.dataStore.data.map { it[APP_LOCK_USE_BIOMETRICS] ?: false }
    val appLockFailedAttempts = context.dataStore.data.map { it[APP_LOCK_FAILED_ATTEMPTS] ?: 0 }
    val appLockLockoutUntil = context.dataStore.data.map { it[APP_LOCK_LOCKOUT_UNTIL] ?: 0L }

    /**
     * Saves a new PIN, and turns the lock on when [enable] is true
     */
    suspend fun saveAppLockPin(hash: String, salt: String, enable: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[APP_LOCK_PIN_HASH] = hash
            preferences[APP_LOCK_PIN_SALT] = salt
            preferences[APP_LOCK_FAILED_ATTEMPTS] = 0
            preferences[APP_LOCK_LOCKOUT_UNTIL] = 0L
            if (enable) preferences[APP_LOCK_ENABLED] = true
        }
    }

    suspend fun disableAppLock() {
        context.dataStore.edit { preferences ->
            preferences[APP_LOCK_ENABLED] = false
            preferences.remove(APP_LOCK_PIN_HASH)
            preferences.remove(APP_LOCK_PIN_SALT)
            preferences[APP_LOCK_FAILED_ATTEMPTS] = 0
            preferences[APP_LOCK_LOCKOUT_UNTIL] = 0L
        }
    }

    suspend fun saveAppLockTimeout(timeoutMillis: Long) {
        context.dataStore.edit { it[APP_LOCK_TIMEOUT] = timeoutMillis }
    }

    suspend fun saveAppLockUseBiometrics(useBiometrics: Boolean) {
        context.dataStore.edit { it[APP_LOCK_USE_BIOMETRICS] = useBiometrics }
    }

    suspend fun saveAppLockFailure(failedAttempts: Int, lockoutUntil: Long) {
        context.dataStore.edit { preferences ->
            preferences[APP_LOCK_FAILED_ATTEMPTS] = failedAttempts
            preferences[APP_LOCK_LOCKOUT_UNTIL] = lockoutUntil
        }
    }

    suspend fun resetAppLockAttempts() {
        context.dataStore.edit { preferences ->
            preferences[APP_LOCK_FAILED_ATTEMPTS] = 0
            preferences[APP_LOCK_LOCKOUT_UNTIL] = 0L
        }
    }
}

/**
 * Stored in [DEFAULT_PHONE_HANDLE_ID] instead of a handle id when the user wants to pick a SIM for every call
 */
private const val ASK_EVERY_TIME_PHONE_HANDLE_ID = "ask_every_time"
