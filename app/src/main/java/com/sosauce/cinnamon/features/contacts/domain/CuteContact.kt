package com.sosauce.cinnamon.features.contacts.domain

import android.net.Uri
import androidx.compose.ui.util.fastForEach
import androidx.core.net.toUri

data class CuteContact(
    val id: Long = 0,
    val displayName: String = "",
    val thumbnail: Uri? = null,
    /**
     * Full quality photo, only use where a large avatar is shown, prefer [thumbnail] otherwise
     */
    val photo: Uri? = null,
    val isFavorite: Boolean = false,
    val accountName: String = "",
    val accountType: String? = null,
    val phoneNumbers: List<ContactPhone> = emptyList()
)

data class CuteRawContact(
    val id: Long,
    val accountName: String
)

data class CuteContactDetails(
    val photoString: String? = null,
    val emails: List<ContactEmail> = emptyList(),
    val addresses: List<ContactAddress> = emptyList(),
    val events: List<ContactEvent> = emptyList(),
    val websites: List<String> = emptyList(),
    val company: String? = null,
    val firstName: String? = null,
    val middleName: String? = null,
    val lastName: String? = null,
    val note: String? = null,
    /**
     * null = default system one
     */
    val ringtone: Uri? = null,
    val ringtoneName: String? = null,
    val sendToVoicemail: Boolean = false
) {
    val photo = photoString?.toUri()
}

data class ContactPhone(
    val number: String,
    val type: Int,
    val isDefault: Boolean,
    val isBlocked: Boolean = false
)

data class ContactEmail(
    val email: String,
    val type: Int,
    val isDefault: Boolean,
    val isBlocked: Boolean = false
)

data class BlockedContact(
    val id: Long,
    val displayName: String,
    val thumbnail: Uri?,
    val blockedValues: List<String>
)

data class BlockedEntries(
    val contacts: List<BlockedContact> = emptyList(),
    val others: List<String> = emptyList()
)

data class ContactAddress(
    val address: String,
    val type: Int,
    val isDefault: Boolean
)

data class ContactEvent(
    val date: String,
    val type: Int
)

class CuteContactDetailsBuilder {
    private var note: String? = null
    private var company: String? = null
    private var firstName: String? = null
    private var middleName: String? = null
    private var lastName: String? = null

    private var photo: String? = null
    private var ringtone: Uri? = null

    private var ringtoneName: String? = null
    private var sendToVoicemail = false


    private val emails = mutableListOf<ContactEmail>()
    private val addresses = mutableListOf<ContactAddress>()
    private val websites = mutableListOf<String>()
    private val events = mutableListOf<ContactEvent>()

    fun addEmail(email: ContactEmail) = emails.add(email)
    fun addAddress(address: ContactAddress) = addresses.add(address)
    fun addWebsite(website: String) = websites.add(website)
    fun addEvent(event: ContactEvent) = events.add(event)

    fun setNote(contactNote: String?) {
        note = contactNote
    }

    fun setCompany(contactCompany: String?) {
        company = contactCompany
    }

    fun setFirstName(contactFirstName: String?) {
        firstName = contactFirstName
    }

    fun setMiddleName(contactMiddleName: String?) {
        middleName = contactMiddleName
    }

    fun setLastName(contactLastName: String?) {
        lastName = contactLastName
    }

    fun setPhoto(contactPhoto: String?) {
        photo = contactPhoto
    }

    fun setRingtone(contactRingtone: Uri?) {
        ringtone = contactRingtone
    }

    fun setRingtoneName(name: String?) {
        ringtoneName = name
    }

    fun setSendToVoicemail(enabled: Boolean) {
        sendToVoicemail = enabled
    }


    fun build(): CuteContactDetails {
        return CuteContactDetails(
            emails = emails.toList(),
            addresses = addresses.toList(),
            websites = websites.toList(),
            events = events.toList(),
            note = note,
            company = company,
            firstName = firstName,
            middleName = middleName,
            lastName = lastName,
            photoString = photo,
            ringtone = ringtone,
            ringtoneName = ringtoneName,
            sendToVoicemail = sendToVoicemail
        )
    }
}
