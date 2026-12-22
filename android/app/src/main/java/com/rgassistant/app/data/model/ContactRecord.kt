package com.rgassistant.app.data.model

/**
 * Represents a single verified contact phone-number record read directly
 * from the SAME row of Android's ContactsContract.CommonDataKinds.Phone cursor.
 *
 * Keeping contactId, displayName, and phoneNumber immutable on the same object
 * guarantees that a contact's name can never drift onto another person's number.
 */
data class ContactRecord(
    val contactId: Long,
    val displayName: String,
    val phoneNumber: String,
    val normalizedNumber: String,
    val numberTypeLabel: String,
    val isPrimary: Boolean = false
)
