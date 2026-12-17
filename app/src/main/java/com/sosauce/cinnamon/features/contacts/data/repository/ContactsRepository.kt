@file:OptIn(ExperimentalCoroutinesApi::class)

package com.sosauce.cinnamon.features.contacts.data.repository

import android.content.ContentProviderOperation
import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.provider.BlockedNumberContract
import android.provider.BlockedNumberContract.BlockedNumbers
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Email
import android.provider.ContactsContract.PhoneLookup
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.provider.Settings
import android.telephony.PhoneNumberUtils
import androidx.compose.ui.util.fastForEach
import androidx.compose.ui.util.fastMap
import androidx.core.content.contentValuesOf
import androidx.core.net.toUri
import com.sosauce.cinnamon.R
import com.sosauce.cinnamon.core.utils.PermissionUtils
import com.sosauce.cinnamon.core.utils.beautifyNumber
import com.sosauce.cinnamon.core.utils.blockNumbers
import com.sosauce.cinnamon.core.utils.observe
import com.sosauce.cinnamon.core.utils.unblock
import com.sosauce.cinnamon.features.contacts.data.model.ContactsPage
import com.sosauce.cinnamon.features.contacts.data.model.CuteContactEntity
import com.sosauce.cinnamon.features.contacts.data.model.toDomain
import com.sosauce.cinnamon.features.contacts.domain.BlockedContact
import com.sosauce.cinnamon.features.contacts.domain.BlockedEntries
import com.sosauce.cinnamon.features.contacts.domain.ContactAccount
import com.sosauce.cinnamon.features.contacts.domain.ContactAddress
import com.sosauce.cinnamon.features.contacts.domain.ContactEmail
import com.sosauce.cinnamon.features.contacts.domain.ContactEvent
import com.sosauce.cinnamon.features.contacts.domain.ContactPhone
import com.sosauce.cinnamon.features.contacts.domain.ContactsDeletionException
import com.sosauce.cinnamon.features.contacts.domain.CuteContact
import com.sosauce.cinnamon.features.contacts.domain.CuteContactDetails
import com.sosauce.cinnamon.features.contacts.domain.CuteContactDetailsBuilder
import com.sosauce.cinnamon.features.contacts.domain.CuteRawContact
import com.sosauce.cinnamon.features.contacts.domain.RawContactEdit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.withContext

class ContactsRepository(
    private val context: Context
) {

    private val deviceAccountName get() = context.getString(R.string.device)
    fun fetchLatestContacts() =
        context.contentResolver
            .observe(ContactsContract.Contacts.CONTENT_URI)
            .mapLatest {
                fetchContacts().fastMap { it.toDomain() }
            }
            .flowOn(Dispatchers.IO)

    fun fetchLatestContactsDetails(contactId: Long) =
        combine(
            context.contentResolver.observe(ContactsContract.Data.CONTENT_URI),
            context.contentResolver.observe(BlockedNumbers.CONTENT_URI)
        ) { _, _ ->
            println("Something pushed new changes")
        }
            .mapLatest {
                fetchContactDetails(contactId)
            }
            .flowOn(Dispatchers.IO)


    /**
     * One-shot full details for a single contact for the backup/export flow.
     */
    suspend fun getContactDetailsOnce(contactId: Long): CuteContactDetails =
        withContext(Dispatchers.IO) { fetchContactDetails(contactId) }

    fun fetchContact(contactId: Long) =
        combine(
            context.contentResolver.observe(ContactsContract.Contacts.CONTENT_URI),
            context.contentResolver.observe(BlockedNumbers.CONTENT_URI)
        ) { _, _ -> Unit }
            .mapLatest {
                fetchContacts(
                    extraSelection = "${ContactsContract.Contacts._ID} = ?",
                    extraSelectionArgs = arrayOf(contactId.toString())
                ).firstOrNull()?.toDomain() ?: CuteContact()
            }
            .flowOn(Dispatchers.IO)

    fun fetchLatestBlocked() =
        merge(
            context.contentResolver.observe(BlockedNumbers.CONTENT_URI),
            context.contentResolver.observe(ContactsContract.Contacts.CONTENT_URI)
        )
            .mapLatest { fetchBlocked() }
            .flowOn(Dispatchers.IO)

    suspend fun unblock(values: List<String>) = withContext(Dispatchers.IO) {
        values.fastForEach { context.unblock(it) }
    }

    private fun fetchBlocked(): BlockedEntries {
        val blockedValues = context.contentResolver.query(
            BlockedNumbers.CONTENT_URI,
            arrayOf(BlockedNumbers.COLUMN_ORIGINAL_NUMBER),
            null,
            null,
            null
        )?.use { cursor ->
            buildList { while (cursor.moveToNext()) add(cursor.getString(cursor.getColumnIndexOrThrow(BlockedNumbers.COLUMN_ORIGINAL_NUMBER))) }
        }.orEmpty()

        val contacts = linkedMapOf<Long, BlockedContact>()
        val others = mutableListOf<String>()
        blockedValues.fastForEach { value ->
            val contact = findBlockedContact(value)
            if (contact == null) {
                others += value
            } else {
                val existing = contacts[contact.id]
                contacts[contact.id] = existing?.copy(blockedValues = existing.blockedValues + value) ?: contact
            }
        }
        return BlockedEntries(
            contacts = contacts.values.sortedBy { it.displayName.lowercase() },
            others = others
        )
    }

    private fun findBlockedContact(value: String): BlockedContact? {
        val [lookupUri, projection] = if ('@' in value) {
            Email.CONTENT_LOOKUP_URI to arrayOf(
                Email.CONTACT_ID,
                Email.DISPLAY_NAME_PRIMARY,
                Email.PHOTO_THUMBNAIL_URI
            )
        } else {
            PhoneLookup.CONTENT_FILTER_URI to arrayOf(
                PhoneLookup.CONTACT_ID,
                PhoneLookup.DISPLAY_NAME,
                PhoneLookup.PHOTO_THUMBNAIL_URI
            )
        }

        return try {
            context.contentResolver.query(
                Uri.withAppendedPath(lookupUri, Uri.encode(value)),
                projection,
                null,
                null,
                null
            )?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                BlockedContact(
                    id = cursor.getLong(0),
                    displayName = cursor.getString(1).orEmpty(),
                    thumbnail = cursor.getString(2)?.toUri(),
                    blockedValues = listOf(value)
                )
            }
        } catch (_: SecurityException) {
            null
        }
    }

    fun observeContactChanges() =
        context.contentResolver.observe(ContactsContract.Contacts.CONTENT_URI)

    /**
     * @param ringtoneUri the new ringtone, null or [Settings.System.DEFAULT_RINGTONE_URI] resets it to the default one
     */
    suspend fun setContactRingtone(
        contactId: Long,
        ringtoneUri: Uri?
    ): Boolean = withContext(Dispatchers.IO) {
        val ringtone = ringtoneUri
            ?.takeUnless { it == Settings.System.DEFAULT_RINGTONE_URI }
            ?.toString()
            ?.ifBlank { null }

        try {
            context.contentResolver.update(
                ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId),
                contentValuesOf(ContactsContract.Contacts.CUSTOM_RINGTONE to ringtone),
                null,
                null
            ) > 0
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
    suspend fun setSendToVoicemail(
        contactId: Long,
        enabled: Boolean
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.update(
                ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId),
                contentValuesOf(ContactsContract.Contacts.SEND_TO_VOICEMAIL to if (enabled) 1 else 0),
                null,
                null
            ) > 0
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun appendContactNote(
        contactId: Long,
        text: String
    ): Boolean = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        try {
            val existingNote = resolver.query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(ContactsContract.Data._ID, ContactsContract.CommonDataKinds.Note.NOTE),
                "${ContactsContract.Data.CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} = ?",
                arrayOf(contactId.toString(), ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE),
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) to cursor.getString(1).orEmpty() else null
            }

            if (existingNote != null) {
                val [dataId, note] = existingNote
                return@withContext resolver.update(
                    ContentUris.withAppendedId(ContactsContract.Data.CONTENT_URI, dataId),
                    contentValuesOf(
                        ContactsContract.CommonDataKinds.Note.NOTE to if (note.isBlank()) text else "$note\n$text"
                    ),
                    null,
                    null
                ) > 0
            }

            val rawContactId = resolver.query(
                ContactsContract.RawContacts.CONTENT_URI,
                arrayOf(ContactsContract.RawContacts._ID),
                "${ContactsContract.RawContacts.CONTACT_ID} = ? AND ${ContactsContract.RawContacts.DELETED} = 0",
                arrayOf(contactId.toString()),
                null
            )?.use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else null }
                ?: return@withContext false

            resolver.insert(
                ContactsContract.Data.CONTENT_URI,
                contentValuesOf(
                    ContactsContract.Data.RAW_CONTACT_ID to rawContactId,
                    ContactsContract.Data.MIMETYPE to ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE,
                    ContactsContract.CommonDataKinds.Note.NOTE to text
                )
            ) != null
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    private suspend fun getRingtoneName(ringtoneUri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {

            val projection = arrayOf(
                MediaStore.MediaColumns.TITLE,
                OpenableColumns.DISPLAY_NAME
            )

            context.contentResolver.query(
                ringtoneUri,
                projection,
                null,
                null,
                null
            )?.use { cursor ->
                projection.firstNotNullOfOrNull { column ->
                    cursor.getColumnIndex(column)
                        .takeIf { it >= 0 }
                        ?.let { cursor.getString(it) }
                        ?.ifBlank { null }
                }
            }
        }.getOrNull()
    }

    /**
     * A slice of the contacts matching [extraSelection], sorted by name.
     * Phone numbers and account names are only fetched for the returned contacts.
     */
    suspend fun getContactsPage(
        extraSelection: String?,
        ascending: Boolean,
        offset: Int,
        limit: Int
    ): ContactsPage = withContext(Dispatchers.IO) {

        if (!PermissionUtils.isDefaultDialerApp(context)) return@withContext ContactsPage(
            contacts = emptyList(),
            totalCount = 0
        )

        val rows = mutableListOf<CuteContactEntity>()
        var totalCount = 0

        val direction = if (ascending) "ASC" else "DESC"
        // The provider throws unless the index parameter comes with its own sort key.
        val cursor = try {
            context.contentResolver.query(
                ContactsContract.Contacts.CONTENT_URI.buildUpon()
                    .appendQueryParameter(
                        ContactsContract.Contacts.EXTRA_ADDRESS_BOOK_INDEX,
                        "true"
                    )
                    .build(),
                CONTACT_PROJECTION,
                extraSelection,
                null,
                "${ContactsContract.Contacts.SORT_KEY_PRIMARY} $direction"
            )
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            null
        } ?: context.contentResolver.query(
            ContactsContract.Contacts.CONTENT_URI,
            CONTACT_PROJECTION,
            extraSelection,
            null,
            "${ContactsContract.Contacts.DISPLAY_NAME_PRIMARY} COLLATE LOCALIZED $direction"
        )

        cursor?.use { cursor ->
            totalCount = cursor.count
            val index = AddressBookIndex.parse(cursor)

            val idCol = cursor.getColumnIndexOrThrow(ContactsContract.Contacts._ID)
            val nameCol =
                cursor.getColumnIndexOrThrow(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY)
            val starCol = cursor.getColumnIndexOrThrow(ContactsContract.Contacts.STARRED)
            val photoCol =
                cursor.getColumnIndexOrThrow(ContactsContract.Contacts.PHOTO_THUMBNAIL_URI)
            val hqPhotoCol = cursor.getColumnIndexOrThrow(ContactsContract.Contacts.PHOTO_URI)

            if (limit > 0 && cursor.moveToPosition(offset)) {
                do {
                    rows.add(
                        CuteContactEntity(
                            id = cursor.getLong(idCol),
                            displayName = cursor.getString(nameCol)
                                ?: context.getString(R.string.unknown),
                            isFavorite = cursor.getInt(starCol) == 1,
                            thumbnail = cursor.getString(photoCol),
                            photo = cursor.getString(hqPhotoCol),
                            accountName = deviceAccountName,
                            phoneNumbers = emptyList(),
                            groupTitle = index?.titleAt(cursor.position)
                        )
                    )
                } while (rows.size < limit && cursor.moveToNext())
            }
        }

        val ids = rows.fastMap { it.id }
        val phones = fetchAllPhoneNumbers(ids)
        val accountNames = fetchAccountNames(ids)

        ContactsPage(
            contacts = rows.map {
                it.copy(
                    accountName = accountNames[it.id] ?: deviceAccountName,
                    phoneNumbers = phones[it.id] ?: emptyList()
                )
            },
            totalCount = totalCount
        )
    }

    /**
     * Ids of the contacts whose name, phone numbers or emails match [query]
     */
    suspend fun searchContactIds(query: String): Set<Long> = withContext(Dispatchers.IO) {
        val like = "%${query.escapeLike()}%"
        val ids = mutableSetOf<Long>()

        // names
        context.contentResolver.query(
            ContactsContract.Contacts.CONTENT_URI,
            arrayOf(ContactsContract.Contacts._ID),
            "${ContactsContract.Contacts.DISPLAY_NAME_PRIMARY} LIKE ? ESCAPE '\\'",
            arrayOf(like),
            null
        )?.use { cursor ->
            while (cursor.moveToNext()) ids.add(cursor.getLong(0))
        }

        // phone numbers & emails (both stored in DATA1)
        context.contentResolver.query(
            ContactsContract.Data.CONTENT_URI,
            arrayOf(ContactsContract.Data.CONTACT_ID),
            "${ContactsContract.Data.MIMETYPE} IN (?, ?) AND ${ContactsContract.Data.DATA1} LIKE ? ESCAPE '\\'",
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE,
                ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE,
                like
            ),
            null
        )?.use { cursor ->
            while (cursor.moveToNext()) ids.add(cursor.getLong(0))
        }

        // "06 12 34" should match "+33 6 12 34 56 78" like numbers, so compare digits only for number-like queries
        val queryDigits = query.filter(Char::isDigit)
        val isNumberQuery = queryDigits.length >= 3 && query.all { it.isDigit() || it in " +-()." }

        if (isNumberQuery) {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.CommonDataKinds.Phone.NORMALIZED_NUMBER
                ),
                null,
                null,
                null
            )?.use { cursor ->

                val idColumn = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val numberColumn = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val normalizedNumberColumn = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NORMALIZED_NUMBER)

                while (cursor.moveToNext()) {
                    val number = cursor.getString(numberColumn).orEmpty().filter(Char::isDigit)
                    val normalized = cursor.getString(normalizedNumberColumn).orEmpty().filter(Char::isDigit)
                    if (queryDigits in number || queryDigits in normalized) {
                        ids.add(cursor.getLong(idColumn))
                    }
                }
            }
        }

        ids
    }

    /**
     * Ids of the contacts with a phone number matching [query] typed on the dialpad,
     * or whose name matches it in T9 when [t9] is enabled
     */
    suspend fun searchDialpadContactIds(query: String, t9: Boolean): Set<Long> =
        withContext(Dispatchers.IO) {
            val ids = mutableSetOf<Long>()
            val queryDigits = query.filter(Char::isDigit)

            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.CommonDataKinds.Phone.NORMALIZED_NUMBER
                ),
                null,
                null,
                null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val number = cursor.getString(1).orEmpty()
                    val matches = query in number || (
                            queryDigits.isNotEmpty() && (
                                    queryDigits in number.filter(Char::isDigit) ||
                                            queryDigits in cursor.getString(2).orEmpty()
                                        .filter(Char::isDigit)
                                    )
                            )
                    if (matches) ids.add(cursor.getLong(0))
                }
            }

            if (t9) {
                context.contentResolver.query(
                    ContactsContract.Contacts.CONTENT_URI,
                    arrayOf(
                        ContactsContract.Contacts._ID,
                        ContactsContract.Contacts.DISPLAY_NAME_PRIMARY
                    ),
                    "${ContactsContract.Contacts.HAS_PHONE_NUMBER} = 1",
                    null,
                    null
                )?.use { cursor ->
                    while (cursor.moveToNext()) {
                        if (nameToT9(cursor.getString(1).orEmpty()).contains(query, true)) {
                            ids.add(cursor.getLong(0))
                        }
                    }
                }
            }

            ids
        }

    private fun nameToT9(name: String): String {
        return name.lowercase().map {
            when (it) {
                'a', 'b', 'c' -> '2'
                'd', 'e', 'f' -> '3'
                'g', 'h', 'i' -> '4'
                'j', 'k', 'l' -> '5'
                'm', 'n', 'o' -> '6'
                'p', 'q', 'r', 's' -> '7'
                't', 'u', 'v' -> '8'
                'w', 'x', 'y', 'z' -> '9'
                '+' -> '+'
                else -> '0'
            }
        }.joinToString("")
    }

    /**
     * contactId -> account name ("Device" when it has none), for every contact
     */
    suspend fun getContactAccounts(): Map<Long, String> = withContext(Dispatchers.IO) {

        if (!PermissionUtils.isDefaultDialerApp(context)) return@withContext emptyMap()

        val accountNames = fetchAccountNames()
        val result = LinkedHashMap<Long, String>()

        context.contentResolver.query(
            ContactsContract.Contacts.CONTENT_URI,
            arrayOf(ContactsContract.Contacts._ID),
            null,
            null,
            null
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getLong(0)
                result[id] = accountNames[id]?.ifEmpty { deviceAccountName } ?: deviceAccountName
            }
        }

        result
    }

    private fun String.escapeLike(): String = this
        .replace("\\", "\\\\")
        .replace("%", "\\%")
        .replace("_", "\\_")

    fun fetchContacts(
        extraSelection: String? = null,
        extraSelectionArgs: Array<String> = emptyArray(),
    ): List<CuteContactEntity> {
        val contacts = mutableListOf<CuteContactEntity>()

        val projection = CONTACT_PROJECTION

        val allPhones = fetchAllPhoneNumbers()
        val accountNames = fetchAccountNames()

        context.contentResolver.query(
            ContactsContract.Contacts.CONTENT_URI,
            projection,
            extraSelection,
            extraSelectionArgs,
            "${ContactsContract.Contacts.DISPLAY_NAME_PRIMARY} ASC"
        )?.use { cursor ->

            val idCol =
                cursor.getColumnIndexOrThrow(ContactsContract.Contacts._ID)
            val nameCol =
                cursor.getColumnIndexOrThrow(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY)
            val starCol =
                cursor.getColumnIndexOrThrow(ContactsContract.Contacts.STARRED)
            val photoCol =
                cursor.getColumnIndexOrThrow(ContactsContract.Contacts.PHOTO_THUMBNAIL_URI)
            val hqPhotoCol =
                cursor.getColumnIndexOrThrow(ContactsContract.Contacts.PHOTO_URI)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)

                contacts.add(
                    CuteContactEntity(
                        id = id,
                        displayName = cursor.getString(nameCol)
                            ?: context.getString(R.string.unknown),
                        isFavorite = cursor.getInt(starCol) == 1,
                        thumbnail = cursor.getString(photoCol),
                        photo = cursor.getString(hqPhotoCol),
                        accountName = accountNames[id] ?: deviceAccountName,
                        phoneNumbers = allPhones[id] ?: emptyList()
                    )
                )
            }
        }

        return contacts
    }

    /**
     * A contact merged from several sources has one row per source, so numbers are deduplicated per contact.
     *
     * @param contactIds only fetch numbers of these contacts, all of them when null
     */
    private fun fetchAllPhoneNumbers(contactIds: Collection<Long>? = null): Map<Long, List<ContactPhone>> {
        // contactId -> (dedup key -> phone), insertion ordered
        val map = mutableMapOf<Long, LinkedHashMap<String, ContactPhone>>()
        if (contactIds?.isEmpty() == true) return emptyMap()


        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                ContactsContract.CommonDataKinds.Phone.NUMBER,
                ContactsContract.CommonDataKinds.Phone.NORMALIZED_NUMBER,
                ContactsContract.Data.MIMETYPE,
                ContactsContract.CommonDataKinds.Phone.IS_PRIMARY,
            ),
            contactIds?.let {
                "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} IN (${
                    it.joinToString(
                        ","
                    )
                })"
            },
            null,
            null
        )?.use { cursor ->

            val idColumn =
                cursor.getColumnIndexOrThrow(
                    ContactsContract.CommonDataKinds.Phone.CONTACT_ID
                )
            val numColumn =
                cursor.getColumnIndexOrThrow(
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                )
            val normColumn =
                cursor.getColumnIndexOrThrow(
                    ContactsContract.CommonDataKinds.Phone.NORMALIZED_NUMBER
                )
            val typeColumn =
                cursor.getColumnIndexOrThrow(ContactsContract.Data.MIMETYPE)
            val primColumn =
                cursor.getColumnIndexOrThrow(
                    ContactsContract.CommonDataKinds.Phone.IS_PRIMARY
                )

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val number = cursor.getString(numColumn) ?: continue
                val isDefault = cursor.getInt(primColumn) != 0

                // E.164 when the provider could compute it, so differently formatted copies still match
                val key = cursor.getString(normColumn)?.ifEmpty { null }
                    ?: PhoneNumberUtils.normalizeNumber(number)

                val phones = map.getOrPut(id) { linkedMapOf() }
                val existing = phones[key]

                if (existing == null) {
                    phones[key] = ContactPhone(
                        number = number.beautifyNumber(),
                        type = cursor.getInt(typeColumn),
                        isDefault = isDefault,
                        isBlocked = BlockedNumberContract.isBlocked(context, number)
                    )
                } else if (isDefault && !existing.isDefault) {
                    phones[key] = existing.copy(isDefault = true)
                }
            }
        }

        return map.mapValues { it.value.values.toList() }
    }

    private suspend fun fetchContactDetails(contactId: Long): CuteContactDetails {
        val builder = CuteContactDetailsBuilder()

        // A contact merged from several sources has one row per source, so the same info is only kept once
        val emails = mutableMapOf<String, ContactEmail>()
        val addresses = mutableMapOf<String, ContactAddress>()
        val events = mutableSetOf<ContactEvent>()
        val websites = mutableMapOf<String, String>()

        context.contentResolver.query(
            ContactsContract.Data.CONTENT_URI,
            arrayOf(
                ContactsContract.Data.MIMETYPE,
                ContactsContract.Data.DATA1,
                ContactsContract.Data.DATA2,
                ContactsContract.Data.DATA3,
                ContactsContract.Data.IS_PRIMARY,
                ContactsContract.Data.PHOTO_URI,
                ContactsContract.Data.CUSTOM_RINGTONE,
                ContactsContract.Data.SEND_TO_VOICEMAIL
            ),
            "${ContactsContract.Data.CONTACT_ID} = ?",
            arrayOf(contactId.toString()),
            null
        )?.use { cursor ->

            val mimeColumn =
                cursor.getColumnIndexOrThrow(ContactsContract.Data.MIMETYPE)
            val data1Column =
                cursor.getColumnIndexOrThrow(ContactsContract.Data.DATA1)
            val data2Column =
                cursor.getColumnIndexOrThrow(ContactsContract.Data.DATA2)
            val data3Column =
                cursor.getColumnIndexOrThrow(ContactsContract.Data.DATA3)
            val isDefaultColumn =
                cursor.getColumnIndexOrThrow(ContactsContract.Data.IS_PRIMARY)
            val photoColumn =
                cursor.getColumnIndexOrThrow(ContactsContract.Data.PHOTO_URI)
            val ringtoneColumn =
                cursor.getColumnIndexOrThrow(ContactsContract.Data.CUSTOM_RINGTONE)
            val voicemailColumn =
                cursor.getColumnIndexOrThrow(ContactsContract.Data.SEND_TO_VOICEMAIL)


            while (cursor.moveToNext()) {
                // Contact-level columns, identical on every row
                if (cursor.isFirst) {

                    val photo = cursor.getString(photoColumn)?.ifEmpty { null }
                    val ringtone = cursor.getString(ringtoneColumn)?.ifBlank { null }?.toUri()
                    val ringtoneName = ringtone?.let { getRingtoneName(it) }

                    builder.setPhoto(photo)
                    builder.setRingtone(ringtone)
                    builder.setRingtoneName(ringtoneName)
                    builder.setSendToVoicemail(cursor.getInt(voicemailColumn) == 1)
                }

                val mime = cursor.getString(mimeColumn)
                val data1 = cursor.getString(data1Column) ?: continue
                val data2 = cursor.getInt(data2Column)
                val isDefault = cursor.getInt(isDefaultColumn) != 0


                when (mime) {
                    ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE -> {
                        val key = data1.trim().lowercase()
                        val existing = emails[key]

                        if (existing == null) {
                            emails[key] = ContactEmail(
                                email = data1,
                                type = data2,
                                isDefault = isDefault,
                                isBlocked = BlockedNumberContract.isBlocked(context, data1)
                            )
                        } else if (isDefault && !existing.isDefault) {
                            emails[key] = existing.copy(isDefault = true)
                        }
                    }

                    ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE -> {
                        builder.setFirstName(cursor.getString(data2Column))
                        builder.setLastName(cursor.getString(data3Column))
                    }

                    ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE ->
                        builder.setCompany(data1)

                    ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE ->
                        builder.setNote(contactNote = data1.ifEmpty { null })

                    ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE ->
                        events.add(ContactEvent(data1.trim(), data2))

                    ContactsContract.CommonDataKinds.Website.CONTENT_ITEM_TYPE ->
                        websites.getOrPut(data1.trim().trimEnd('/').lowercase()) { data1 }

                    ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE -> {
                        val key = data1.lowercase().filterNot { it.isWhitespace() }
                        val existing = addresses[key]

                        if (existing == null) {
                            addresses[key] = ContactAddress(data1, data2, isDefault)
                        } else if (isDefault && !existing.isDefault) {
                            addresses[key] = existing.copy(isDefault = true)
                        }
                    }
                }
            }
        }

        emails.values.forEach(builder::addEmail)
        addresses.values.forEach(builder::addAddress)
        events.forEach(builder::addEvent)
        websites.values.forEach(builder::addWebsite)

        return builder.build()
    }

    suspend fun fetchContactRawContacts(contactId: Long): List<CuteRawContact> =
        withContext(Dispatchers.IO) {

            val rawContacts = mutableListOf<CuteRawContact>()

            val uri = ContactsContract.RawContacts.CONTENT_URI
            val projection = arrayOf(
                ContactsContract.RawContacts._ID,
                ContactsContract.RawContacts.ACCOUNT_NAME,
            )
            val selection =
                "${ContactsContract.RawContacts.CONTACT_ID} = ? AND ${ContactsContract.RawContacts.RAW_CONTACT_IS_READ_ONLY} = ?"
            val selectionArgs = arrayOf(
                contactId.toString(),
                "0"
            )

            context.contentResolver.query(
                uri,
                projection,
                selection,
                selectionArgs,
                null
            )?.use { cursor ->
                val rawIdColumn = cursor.getColumnIndexOrThrow(ContactsContract.RawContacts._ID)
                val accountNameColumn =
                    cursor.getColumnIndexOrThrow(ContactsContract.RawContacts.ACCOUNT_NAME)

                while (cursor.moveToNext()) {
                    val rawId = cursor.getLong(rawIdColumn)
                    // Device-local raw contacts have no account, so ACCOUNT_NAME is null
                    val accountName = cursor.getString(accountNameColumn)?.ifEmpty { null } ?: deviceAccountName
                    val rawContact = CuteRawContact(
                        id = rawId,
                        accountName = accountName
                    )
                    rawContacts.add(rawContact)
                }
            }
            return@withContext rawContacts
        }


    suspend fun fetchRawContactEdit(rawContactId: Long): RawContactEdit =
        withContext(Dispatchers.IO) {
            var contactId = 0L
            var displayName = ""
            var isFavorite = false

            var firstName: String? = null
            var middleName: String? = null
            var lastName: String? = null
            var company: String? = null
            var note: String? = null
            var photo: String? = null

            val phoneNumbers = mutableListOf<ContactPhone>()
            val emails = mutableListOf<ContactEmail>()
            val addresses = mutableListOf<ContactAddress>()
            val events = mutableListOf<ContactEvent>()
            val websites = mutableListOf<String>()

            val projection = arrayOf(
                ContactsContract.Data.CONTACT_ID,
                ContactsContract.Data.DISPLAY_NAME_PRIMARY,
                ContactsContract.Data.STARRED,
                ContactsContract.Data.MIMETYPE,
                ContactsContract.Data.DATA1,
                ContactsContract.Data.DATA2,
                ContactsContract.Data.DATA3,
                ContactsContract.Data.DATA5,
                ContactsContract.Data.IS_PRIMARY,
                ContactsContract.Data.PHOTO_URI
            )

            context.contentResolver.query(
                ContactsContract.Data.CONTENT_URI,
                projection,
                "${ContactsContract.Data.RAW_CONTACT_ID} = ?",
                arrayOf(rawContactId.toString()),
                null
            )?.use { cursor ->
                val contactIdCol = cursor.getColumnIndexOrThrow(ContactsContract.Data.CONTACT_ID)
                val displayNameCol =
                    cursor.getColumnIndexOrThrow(ContactsContract.Data.DISPLAY_NAME_PRIMARY)
                val starredCol = cursor.getColumnIndexOrThrow(ContactsContract.Data.STARRED)
                val mimeCol = cursor.getColumnIndexOrThrow(ContactsContract.Data.MIMETYPE)
                val data1Col = cursor.getColumnIndexOrThrow(ContactsContract.Data.DATA1)
                val data2Col = cursor.getColumnIndexOrThrow(ContactsContract.Data.DATA2)
                val data3Col = cursor.getColumnIndexOrThrow(ContactsContract.Data.DATA3)
                val data5Col = cursor.getColumnIndexOrThrow(ContactsContract.Data.DATA5)
                val isPrimaryCol = cursor.getColumnIndexOrThrow(ContactsContract.Data.IS_PRIMARY)
                val photoCol = cursor.getColumnIndexOrThrow(ContactsContract.Data.PHOTO_URI)

                while (cursor.moveToNext()) {

                    if (cursor.isFirst) {
                        contactId = cursor.getLong(contactIdCol)
                        displayName = cursor.getString(displayNameCol) ?: ""
                        isFavorite = cursor.getInt(starredCol) == 1
                        photo = cursor.getString(photoCol)?.ifEmpty { null }
                    }

                    val mime = cursor.getString(mimeCol) ?: continue
                    val isDefault = cursor.getInt(isPrimaryCol) != 0

                    when (mime) {
                        ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE -> {
                            val number = cursor.getString(data1Col) ?: continue
                            phoneNumbers.add(
                                ContactPhone(
                                    number = number,
                                    type = cursor.getInt(data2Col),
                                    isDefault = isDefault,
                                    isBlocked = BlockedNumberContract.isBlocked(context, number)
                                )
                            )
                        }

                        ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE -> {
                            val email = cursor.getString(data1Col) ?: continue
                            emails.add(
                                ContactEmail(
                                    email = email,
                                    type = cursor.getInt(data2Col),
                                    isDefault = isDefault
                                )
                            )
                        }

                        ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE -> {
                            firstName = cursor.getString(data2Col)
                            middleName = cursor.getString(data5Col)
                            lastName = cursor.getString(data3Col)
                        }

                        ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE -> {
                            company = cursor.getString(data1Col)
                        }

                        ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE -> {
                            note = cursor.getString(data1Col)?.ifEmpty { null }
                        }

                        ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE -> {
                            val date = cursor.getString(data1Col) ?: continue
                            events.add(ContactEvent(date, cursor.getInt(data2Col)))
                        }

                        ContactsContract.CommonDataKinds.Website.CONTENT_ITEM_TYPE -> {
                            val website = cursor.getString(data1Col) ?: continue
                            websites.add(website)
                        }

                        ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE -> {
                            val address = cursor.getString(data1Col) ?: continue
                            addresses.add(
                                ContactAddress(
                                    address = address,
                                    type = cursor.getInt(data2Col),
                                    isDefault = isDefault
                                )
                            )
                        }
                    }
                }
            }

            return@withContext RawContactEdit(
                rawContactId = rawContactId,
                contactId = contactId,
                displayName = displayName,
                firstName = firstName,
                middleName = middleName,
                lastName = lastName,
                company = company,
                note = note,
                photoString = photo,
                isFavorite = isFavorite,
                phoneNumbers = phoneNumbers.toList(),
                emails = emails.toList(),
                addresses = addresses.toList(),
                events = events.toList(),
                websites = websites.toList()
            )
        }


    /**
     * @param contactIds only fetch account names of these contacts, all of them when null
     */
    private fun fetchAccountNames(contactIds: Collection<Long>? = null): Map<Long, String> {

        if (!PermissionUtils.isDefaultDialerApp(context)) return emptyMap()

        val map = mutableMapOf<Long, String>()
        if (contactIds?.isEmpty() == true) return map
        context.contentResolver.query(
            ContactsContract.RawContacts.CONTENT_URI,
            arrayOf(
                ContactsContract.RawContacts.CONTACT_ID,
                ContactsContract.RawContacts.ACCOUNT_NAME
            ),
            contactIds?.let { "${ContactsContract.RawContacts.CONTACT_ID} IN (${it.joinToString(",")})" },
            null,
            null
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(ContactsContract.RawContacts.CONTACT_ID)
            val nameCol = cursor.getColumnIndexOrThrow(ContactsContract.RawContacts.ACCOUNT_NAME)
            while (cursor.moveToNext()) {
                val contactId = cursor.getLong(idCol)
                if (!map.containsKey(contactId)) {
                    map[contactId] = cursor.getString(nameCol) ?: deviceAccountName
                }
            }
        }
        return map
    }

    suspend fun createOrEditContact(
        rawContact: RawContactEdit,
        account: ContactAccount = ContactAccount(null, null)
    ): Boolean = withContext(Dispatchers.IO) {

        val rawId = rawContact.rawContactId

        return@withContext try {
            val operations = arrayListOf<ContentProviderOperation>()
            val pfpByteArray = rawContact.photoString?.toUri()?.let { uriToByteArray(it) }


            if (rawId == null) {
                // create new contact

                val rawContactBuilder =
                    ContentProviderOperation.newInsert(ContactsContract.RawContacts.CONTENT_URI)
                        .withValues(
                            if (account.name == null) {
                                contentValuesOf()
                            } else {
                                contentValuesOf(
                                    ContactsContract.RawContacts.ACCOUNT_NAME to account.name,
                                    ContactsContract.RawContacts.ACCOUNT_TYPE to account.type
                                )
                            }
                        )

                operations.add(rawContactBuilder.build())

                val backRefIndex = 0

                if (pfpByteArray != null) {
                    operations.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValueBackReference(
                                ContactsContract.Data.RAW_CONTACT_ID,
                                backRefIndex
                            )
                            .withValue(
                                ContactsContract.Data.MIMETYPE,
                                ContactsContract.CommonDataKinds.Photo.CONTENT_ITEM_TYPE
                            )
                            .withValue(ContactsContract.CommonDataKinds.Photo.PHOTO, pfpByteArray)
                            .build()
                    )
                }

                if (!rawContact.firstName.isNullOrBlank() || !rawContact.lastName.isNullOrBlank() || !rawContact.middleName.isNullOrBlank()) {
                    operations.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValueBackReference(
                                ContactsContract.Data.RAW_CONTACT_ID,
                                backRefIndex
                            )
                            .withValue(
                                ContactsContract.Data.MIMETYPE,
                                ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE
                            )
                            .withValue(
                                ContactsContract.CommonDataKinds.StructuredName.GIVEN_NAME,
                                rawContact.firstName
                            )
                            .withValue(
                                ContactsContract.CommonDataKinds.StructuredName.MIDDLE_NAME,
                                rawContact.middleName
                            )
                            .withValue(
                                ContactsContract.CommonDataKinds.StructuredName.FAMILY_NAME,
                                rawContact.lastName
                            )
                            .build()
                    )
                }

                if (!rawContact.company.isNullOrEmpty()) {
                    operations.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValueBackReference(
                                ContactsContract.Data.RAW_CONTACT_ID,
                                backRefIndex
                            )
                            .withValue(
                                ContactsContract.Data.MIMETYPE,
                                ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE
                            )
                            .withValue(
                                ContactsContract.CommonDataKinds.Organization.COMPANY,
                                rawContact.company
                            )
                            .build()
                    )
                }

                rawContact.phoneNumbers.forEach { phone ->
                    operations.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValueBackReference(
                                ContactsContract.Data.RAW_CONTACT_ID,
                                backRefIndex
                            )
                            .withValue(
                                ContactsContract.Data.MIMETYPE,
                                ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE
                            )
                            .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, phone.number)
                            .withValue(ContactsContract.CommonDataKinds.Phone.TYPE, phone.type)
                            .withValue(
                                ContactsContract.CommonDataKinds.Phone.IS_PRIMARY,
                                if (phone.isDefault) 1 else 0
                            )
                            .build()
                    )
                }

                rawContact.emails.forEach { email ->
                    operations.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValueBackReference(
                                ContactsContract.Data.RAW_CONTACT_ID,
                                backRefIndex
                            )
                            .withValue(
                                ContactsContract.Data.MIMETYPE,
                                ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE
                            )
                            .withValue(ContactsContract.CommonDataKinds.Email.ADDRESS, email.email)
                            .withValue(ContactsContract.CommonDataKinds.Email.TYPE, email.type)
                            .withValue(
                                ContactsContract.CommonDataKinds.Email.IS_PRIMARY,
                                if (email.isDefault) 1 else 0
                            )
                            .build()
                    )
                }

                rawContact.addresses.forEach { address ->
                    operations.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValueBackReference(
                                ContactsContract.Data.RAW_CONTACT_ID,
                                backRefIndex
                            )
                            .withValue(
                                ContactsContract.Data.MIMETYPE,
                                ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE
                            )
                            .withValue(
                                ContactsContract.CommonDataKinds.StructuredPostal.FORMATTED_ADDRESS,
                                address.address
                            )
                            .withValue(
                                ContactsContract.CommonDataKinds.StructuredPostal.TYPE,
                                address.type
                            )
                            .withValue(
                                ContactsContract.CommonDataKinds.StructuredPostal.IS_PRIMARY,
                                if (address.isDefault) 1 else 0
                            )
                            .build()
                    )
                }

                rawContact.websites.forEach { website ->
                    operations.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValueBackReference(
                                ContactsContract.Data.RAW_CONTACT_ID,
                                backRefIndex
                            )
                            .withValue(
                                ContactsContract.Data.MIMETYPE,
                                ContactsContract.CommonDataKinds.Website.CONTENT_ITEM_TYPE
                            )
                            .withValue(ContactsContract.CommonDataKinds.Website.URL, website)
                            .build()
                    )
                }

                if (!rawContact.note.isNullOrBlank()) {
                    operations.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValueBackReference(
                                ContactsContract.Data.RAW_CONTACT_ID,
                                backRefIndex
                            )
                            .withValue(
                                ContactsContract.Data.MIMETYPE,
                                ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE
                            )
                            .withValue(ContactsContract.CommonDataKinds.Note.NOTE, rawContact.note)
                            .build()
                    )
                }

                rawContact.events.forEach { event ->
                    operations.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValueBackReference(
                                ContactsContract.Data.RAW_CONTACT_ID,
                                backRefIndex
                            )
                            .withValue(
                                ContactsContract.Data.MIMETYPE,
                                ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE
                            )
                            .withValue(
                                ContactsContract.CommonDataKinds.Event.START_DATE,
                                event.date
                            )
                            .withValue(ContactsContract.CommonDataKinds.Event.TYPE, event.type)
                            .build()
                    )
                }

            } else {
                // edit existing raw contact

                val rawContactSelection =
                    "${ContactsContract.Data.RAW_CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} = ?"

                operations.add(
                    ContentProviderOperation.newDelete(ContactsContract.Data.CONTENT_URI)
                        .withSelection(
                            rawContactSelection,
                            arrayOf(
                                rawId.toString(),
                                ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE
                            )
                        )
                        .build()
                )
                if (!rawContact.firstName.isNullOrBlank() || !rawContact.lastName.isNullOrBlank() || !rawContact.middleName.isNullOrBlank()) {
                    operations.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                            .withValue(
                                ContactsContract.Data.MIMETYPE,
                                ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE
                            )
                            .withValue(
                                ContactsContract.CommonDataKinds.StructuredName.GIVEN_NAME,
                                rawContact.firstName
                            )
                            .withValue(
                                ContactsContract.CommonDataKinds.StructuredName.MIDDLE_NAME,
                                rawContact.middleName
                            )
                            .withValue(
                                ContactsContract.CommonDataKinds.StructuredName.FAMILY_NAME,
                                rawContact.lastName
                            )
                            .build()
                    )
                }

                operations.add(
                    ContentProviderOperation.newDelete(ContactsContract.Data.CONTENT_URI)
                        .withSelection(
                            rawContactSelection,
                            arrayOf(
                                rawId.toString(),
                                ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE
                            )
                        )
                        .build()
                )
                if (!rawContact.company.isNullOrEmpty()) {
                    operations.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                            .withValue(
                                ContactsContract.Data.MIMETYPE,
                                ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE
                            )
                            .withValue(
                                ContactsContract.CommonDataKinds.Organization.COMPANY,
                                rawContact.company
                            )
                            .build()
                    )
                }

                // photo removed in the editor, or replaced by a readable one
                if (rawContact.photoString == null || pfpByteArray != null) {
                    operations.add(
                        ContentProviderOperation.newDelete(ContactsContract.Data.CONTENT_URI)
                            .withSelection(
                                rawContactSelection,
                                arrayOf(
                                    rawId.toString(),
                                    ContactsContract.CommonDataKinds.Photo.CONTENT_ITEM_TYPE
                                )
                            )
                            .build()
                    )
                }
                if (pfpByteArray != null) {
                    operations.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                            .withValue(
                                ContactsContract.Data.MIMETYPE,
                                ContactsContract.CommonDataKinds.Photo.CONTENT_ITEM_TYPE
                            )
                            .withValue(ContactsContract.CommonDataKinds.Photo.PHOTO, pfpByteArray)
                            .build()
                    )
                }

                operations.add(
                    ContentProviderOperation.newDelete(ContactsContract.Data.CONTENT_URI)
                        .withSelection(
                            rawContactSelection,
                            arrayOf(
                                rawId.toString(),
                                ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE
                            )
                        )
                        .build()
                )
                rawContact.phoneNumbers.forEach { phone ->
                    operations.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                            .withValue(
                                ContactsContract.Data.MIMETYPE,
                                ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE
                            )
                            .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, phone.number)
                            .withValue(ContactsContract.CommonDataKinds.Phone.TYPE, phone.type)
                            .withValue(
                                ContactsContract.CommonDataKinds.Phone.IS_PRIMARY,
                                if (phone.isDefault) 1 else 0
                            )
                            .build()
                    )
                }

                operations.add(
                    ContentProviderOperation.newDelete(ContactsContract.Data.CONTENT_URI)
                        .withSelection(
                            rawContactSelection,
                            arrayOf(
                                rawId.toString(),
                                ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE
                            )
                        )
                        .build()
                )
                rawContact.emails.forEach { email ->
                    operations.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                            .withValue(
                                ContactsContract.Data.MIMETYPE,
                                ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE
                            )
                            .withValue(ContactsContract.CommonDataKinds.Email.ADDRESS, email.email)
                            .withValue(ContactsContract.CommonDataKinds.Email.TYPE, email.type)
                            .withValue(
                                ContactsContract.CommonDataKinds.Email.IS_PRIMARY,
                                if (email.isDefault) 1 else 0
                            )
                            .build()
                    )
                }

                operations.add(
                    ContentProviderOperation.newDelete(ContactsContract.Data.CONTENT_URI)
                        .withSelection(
                            rawContactSelection,
                            arrayOf(
                                rawId.toString(),
                                ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE
                            )
                        )
                        .build()
                )
                rawContact.addresses.forEach { address ->
                    operations.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                            .withValue(
                                ContactsContract.Data.MIMETYPE,
                                ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE
                            )
                            .withValue(
                                ContactsContract.CommonDataKinds.StructuredPostal.FORMATTED_ADDRESS,
                                address.address
                            )
                            .withValue(
                                ContactsContract.CommonDataKinds.StructuredPostal.TYPE,
                                address.type
                            )
                            .withValue(
                                ContactsContract.CommonDataKinds.StructuredPostal.IS_PRIMARY,
                                if (address.isDefault) 1 else 0
                            )
                            .build()
                    )
                }

                operations.add(
                    ContentProviderOperation.newDelete(ContactsContract.Data.CONTENT_URI)
                        .withSelection(
                            rawContactSelection,
                            arrayOf(
                                rawId.toString(),
                                ContactsContract.CommonDataKinds.Website.CONTENT_ITEM_TYPE
                            )
                        )
                        .build()
                )
                rawContact.websites.forEach { website ->
                    operations.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                            .withValue(
                                ContactsContract.Data.MIMETYPE,
                                ContactsContract.CommonDataKinds.Website.CONTENT_ITEM_TYPE
                            )
                            .withValue(ContactsContract.CommonDataKinds.Website.URL, website)
                            .build()
                    )
                }

                operations.add(
                    ContentProviderOperation.newDelete(ContactsContract.Data.CONTENT_URI)
                        .withSelection(
                            rawContactSelection,
                            arrayOf(
                                rawId.toString(),
                                ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE
                            )
                        )
                        .build()
                )
                rawContact.events.forEach { event ->
                    operations.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                            .withValue(
                                ContactsContract.Data.MIMETYPE,
                                ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE
                            )
                            .withValue(
                                ContactsContract.CommonDataKinds.Event.START_DATE,
                                event.date
                            )
                            .withValue(ContactsContract.CommonDataKinds.Event.TYPE, event.type)
                            .build()
                    )
                }

                operations.add(
                    ContentProviderOperation.newDelete(ContactsContract.Data.CONTENT_URI)
                        .withSelection(
                            rawContactSelection,
                            arrayOf(
                                rawId.toString(),
                                ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE
                            )
                        )
                        .build()
                )
                if (!rawContact.note.isNullOrBlank()) {
                    operations.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                            .withValue(
                                ContactsContract.Data.MIMETYPE,
                                ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE
                            )
                            .withValue(ContactsContract.CommonDataKinds.Note.NOTE, rawContact.note)
                            .build()
                    )
                }
            }

            context.contentResolver.applyBatch(ContactsContract.AUTHORITY, operations)
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    private fun uriToByteArray(uri: Uri?): ByteArray? {

        if (uri == null || uri == Uri.EMPTY) return null

        context.contentResolver.openInputStream(uri)?.use {
            return it.readBytes()
        }

        return null
    }

    /**
     * @return [Result.success] if every contact was deleted, otherwise [Result.failure] with
     * the thrown exception, or a [ContactsDeletionException] listing the ids that weren't deleted
     */
    suspend fun deleteContacts(contactIds: List<Long>): Result<Unit> = withContext(Dispatchers.IO) {

        try {
            val ops = ArrayList<ContentProviderOperation>()
            contactIds.fastForEach { id ->
                ops.add(
                    ContentProviderOperation
                        .newDelete(ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, id))
                        .build()
                )
            }
            val results = context.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)

            val failedIds = contactIds.filterIndexed { index, _ ->
                (results.getOrNull(index)?.count ?: 0) == 0
            }

            if (failedIds.isEmpty()) {
                Result.success(Unit)
            } else {
                Result.failure(ContactsDeletionException(failedIds))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            e.printStackTrace()
            Result.failure(e)
        }

    }

    suspend fun toggleFavorite(contacts: List<CuteContact>) = withContext(Dispatchers.IO) {

        val ops = ArrayList<ContentProviderOperation>()

        contacts.fastForEach { contact ->
            val id = contact.id
            val isFavorite = contact.isFavorite
            val uri = Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_URI, id.toString())
            ops.add(
                ContentProviderOperation.newUpdate(uri)
                    .withValue(ContactsContract.Contacts.STARRED, if (isFavorite) 0 else 1)
                    .build()
            )
        }
        context.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
    }

    suspend fun blockContact(
        phones: List<String>,
        emails: List<String> = emptyList()
    ): Boolean = context.blockNumbers(phones + emails)

    companion object {
        private val CONTACT_PROJECTION = arrayOf(
            ContactsContract.Contacts._ID,
            ContactsContract.Contacts.DISPLAY_NAME_PRIMARY,
            ContactsContract.Contacts.PHOTO_THUMBNAIL_URI,
            ContactsContract.Contacts.PHOTO_URI,
            ContactsContract.Contacts.STARRED
        )
    }
}

private class AddressBookIndex(
    private val titles: Array<String>,
    private val counts: IntArray
) {
    fun titleAt(position: Int): String? {
        if (position < 0) return null
        var end = 0
        for (i in counts.indices) {
            end += counts[i]
            if (position < end) return titles[i]
        }
        return null
    }

    companion object {
        fun parse(cursor: Cursor): AddressBookIndex? {
            val extras = cursor.extras ?: return null
            val titles = extras.getStringArray(
                ContactsContract.Contacts.EXTRA_ADDRESS_BOOK_INDEX_TITLES
            ) ?: return null
            val counts = extras.getIntArray(
                ContactsContract.Contacts.EXTRA_ADDRESS_BOOK_INDEX_COUNTS
            ) ?: return null
            if (titles.size != counts.size || counts.sum() != cursor.count) return null
            return AddressBookIndex(titles, counts)
        }
    }
}
