package com.sosauce.cinnamon.core.di

import android.app.NotificationManager
import android.telecom.TelecomManager
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.room.Room
import androidx.work.WorkManager
import com.sosauce.cinnamon.core.MediaManager
import com.sosauce.cinnamon.core.NumberLookup
import com.sosauce.cinnamon.core.applock.AppLockManager
import com.sosauce.cinnamon.core.datastore.UserPreferences
import com.sosauce.cinnamon.core.repository.SimsRepository
import com.sosauce.cinnamon.core.telephony.PhoneNumberNormalizer
import com.sosauce.cinnamon.core.telephony.message.CuteTelephonyManager
import com.sosauce.cinnamon.core.telephony.message.MessageNotificationManager
import com.sosauce.cinnamon.features.incall.CallNotificationManager
import com.sosauce.cinnamon.features.contacts.data.backup.ContactsBackupRepository
import com.sosauce.cinnamon.features.incall.CallLauncher
import com.sosauce.cinnamon.features.incall.InCallRepository
import com.sosauce.cinnamon.features.incall.presentation.CallingStateMapper
import com.sosauce.cinnamon.features.contacts.data.backup.ContactsImportRepository
import com.sosauce.cinnamon.features.contacts.data.local.contactSettings.ContactSettingsDao
import com.sosauce.cinnamon.features.contacts.data.local.contactSettings.ContactSettingsDatabase
import com.sosauce.cinnamon.features.contacts.data.local.contactSettings.MIGRATION_1_2_CONTACT_SETTINGS
import com.sosauce.cinnamon.features.contacts.data.repository.ContactGroupsRepository
import com.sosauce.cinnamon.features.contacts.data.repository.ContactsRepository
import com.sosauce.cinnamon.features.contacts.presentation.ContactDetailsViewModel
import com.sosauce.cinnamon.features.contacts.presentation.ContactsViewModel
import com.sosauce.cinnamon.features.contacts.presentation.editor.EditContactViewModel
import com.sosauce.cinnamon.features.messaging.data.ScheduledMessageManager
import com.sosauce.cinnamon.features.messaging.data.backup.MessageBackupRepository
import com.sosauce.cinnamon.features.messaging.data.backup.MessagesImportRepository
import com.sosauce.cinnamon.features.messaging.data.local.conversationSettings.ConversationSettingsDao
import com.sosauce.cinnamon.features.messaging.data.local.conversationSettings.ConversationSettingsDatabase
import com.sosauce.cinnamon.features.messaging.data.local.conversationSettings.MIGRATION_1_2_CONVERSATION_SETTINGS
import com.sosauce.cinnamon.features.messaging.data.local.conversationSettings.MIGRATION_2_3_CONVERSATION_SETTINGS
import com.sosauce.cinnamon.features.messaging.data.local.scheduledMessages.MIGRATION_1_2_SCHEDULED_MESSAGE
import com.sosauce.cinnamon.features.messaging.data.local.scheduledMessages.MIGRATION_2_3_SCHEDULED_MESSAGE
import com.sosauce.cinnamon.features.messaging.data.local.scheduledMessages.ScheduledMessagesDao
import com.sosauce.cinnamon.features.messaging.data.local.scheduledMessages.ScheduledMessagesDatabase
import com.sosauce.cinnamon.features.messaging.data.repository.ConversationsRepository
import com.sosauce.cinnamon.features.messaging.data.repository.MessagesRepository
import com.sosauce.cinnamon.features.messaging.presentation.archived.ArchivedConversationsViewModel
import com.sosauce.cinnamon.features.messaging.presentation.conversation.ConversationDetailsViewModel
import com.sosauce.cinnamon.features.messaging.presentation.conversation.ConversationsViewModel
import com.sosauce.cinnamon.features.messaging.presentation.conversation.components.bottombar.BottomBarViewModel
import com.sosauce.cinnamon.features.messaging.presentation.conversation.forwarding.ForwardingViewModel
import com.sosauce.cinnamon.features.messaging.presentation.customization.ThemingViewModel
import com.sosauce.cinnamon.features.messaging.presentation.starter.StartConversationViewModel
import com.sosauce.cinnamon.features.phone.data.backup.CallLogsBackupRepository
import com.sosauce.cinnamon.features.phone.data.backup.CallLogsImportRepository
import com.sosauce.cinnamon.features.phone.data.local.callLogs.CallLogDatabase
import com.sosauce.cinnamon.features.phone.data.local.callLogs.CallLogDetailsDao
import com.sosauce.cinnamon.features.phone.data.repository.CallLogsRepository
import com.sosauce.cinnamon.features.phone.data.repository.VoicemailsRepository
import com.sosauce.cinnamon.features.incall.presentation.AddCallViewModel
import com.sosauce.cinnamon.features.incall.presentation.CallingViewModel
import com.sosauce.cinnamon.features.phone.presentation.dialer.DialerViewModel
import com.sosauce.cinnamon.features.phone.presentation.logs.CallLogsViewModel
import com.sosauce.cinnamon.features.phone.presentation.voicemail.VoicemailViewModel
import com.sosauce.cinnamon.settings.AppLockSettingsViewModel
import com.sosauce.cinnamon.settings.BackupViewModel
import com.sosauce.cinnamon.settings.BlockedViewModel
import com.sosauce.cinnamon.settings.ContactLabelsViewModel
import com.sosauce.cinnamon.settings.SimsViewModel
import com.sosauce.cinnamon.settings.SpeedDialViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val appModule = module {

    single<ConversationSettingsDao> {
        Room.databaseBuilder(
            context = androidContext(),
            klass = ConversationSettingsDatabase::class.java,
            name = "conversationSettingsEntity.db"
        ).addMigrations(MIGRATION_1_2_CONVERSATION_SETTINGS, MIGRATION_2_3_CONVERSATION_SETTINGS)
            .build().dao
    }

    single<ScheduledMessagesDao> {
        Room.databaseBuilder(
            context = androidContext(),
            klass = ScheduledMessagesDatabase::class.java,
            name = "scheduledMessages.db"
        ).addMigrations(MIGRATION_1_2_SCHEDULED_MESSAGE, MIGRATION_2_3_SCHEDULED_MESSAGE)
            .build().dao
    }

    single<ContactSettingsDao> {
        Room.databaseBuilder(
            context = androidContext(),
            klass = ContactSettingsDatabase::class.java,
            name = "contactSettingsEntity.db"
        ).addMigrations(MIGRATION_1_2_CONTACT_SETTINGS).build().dao
    }

    single<CallLogDetailsDao> {
        Room.databaseBuilder(
            context = androidContext(),
            klass = CallLogDatabase::class.java,
            name = "callLogs.db"
        ).build().dao
    }

    single { CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate) }

    single { WorkManager.getInstance(androidContext()) }

    single<TelecomManager> {
        androidContext().getSystemService(TelecomManager::class.java)
    }
    single<TelephonyManager> {
        androidContext().getSystemService(TelephonyManager::class.java)
    }

    single<NotificationManager> {
        androidContext().getSystemService(NotificationManager::class.java)
    }

    single<SubscriptionManager> {
        androidContext().getSystemService(SubscriptionManager::class.java)
    }

    single {
        PhoneNumberNormalizer(
            telephonyManager = get()
        )
    }

    singleOf(::UserPreferences)
    singleOf(::AppLockManager)
    singleOf(::NumberLookup)
    singleOf(::ScheduledMessageManager)
    singleOf(::InCallRepository)
    singleOf(::CallLauncher)
    singleOf(::CallingStateMapper)
    singleOf(::MessageNotificationManager)
    singleOf(::CallNotificationManager)
    singleOf(::CuteTelephonyManager)
    singleOf(::MessagesRepository)
    singleOf(::ContactsRepository)
    singleOf(::ContactGroupsRepository)
    singleOf(::ConversationsRepository)
    singleOf(::CallLogsRepository)
    singleOf(::VoicemailsRepository)
    singleOf(::SimsRepository)
    singleOf(::MediaManager)
    singleOf(::MessageBackupRepository)
    singleOf(::ContactsBackupRepository)
    singleOf(::ContactsImportRepository)
    singleOf(::MessagesImportRepository)
    singleOf(::CallLogsBackupRepository)
    singleOf(::CallLogsImportRepository)


    viewModelOf(::ContactsViewModel)
    viewModelOf(::ContactDetailsViewModel)
    viewModelOf(::ConversationDetailsViewModel)
    viewModelOf(::ThemingViewModel)
    viewModelOf(::ConversationsViewModel)
    viewModelOf(::ArchivedConversationsViewModel)
    viewModelOf(::CallLogsViewModel)
    viewModelOf(::VoicemailViewModel)
    viewModelOf(::DialerViewModel)
    viewModelOf(::CallingViewModel)
    viewModelOf(::AddCallViewModel)
    viewModelOf(::BottomBarViewModel)
    viewModelOf(::BackupViewModel)
    viewModelOf(::ContactLabelsViewModel)
    viewModelOf(::BlockedViewModel)
    viewModelOf(::StartConversationViewModel)
    viewModelOf(::EditContactViewModel)
    viewModelOf(::SimsViewModel)
    viewModelOf(::SpeedDialViewModel)
    viewModelOf(::ForwardingViewModel)
    viewModelOf(::AppLockSettingsViewModel)
}
