package com.rgassistant.app.contacts

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.rgassistant.app.data.model.ContactRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Reads real contacts strictly from Android's local ContactsContract.CommonDataKinds.Phone
 * content provider. Every ContactRecord pulls contactId, displayName, and phoneNumber
 * together from the EXACT same cursor row.
 *
 * No data ever leaves the device. No dummy, generated, or guessed numbers are ever created.
 */
class ContactsRepository(private val context: Context) {

    suspend fun loadPhoneRecords(): List<ContactRecord> = withContext(Dispatchers.IO) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED

        if (!granted) {
            return@withContext emptyList()
        }

        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.NORMALIZED_NUMBER,
            ContactsContract.CommonDataKinds.Phone.TYPE,
            ContactsContract.CommonDataKinds.Phone.LABEL,
            ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY
        )

        val records = mutableListOf<ContactRecord>()
        val seenPairs = mutableSetOf<String>()

        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection,
            "${ContactsContract.CommonDataKinds.Phone.HAS_PHONE_NUMBER} = 1",
            null,
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY} COLLATE NOCASE ASC"
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
            val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
            val numberIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
            val normalizedIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NORMALIZED_NUMBER)
            val typeIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.TYPE)
            val labelIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.LABEL)
            val primaryIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY)

            while (cursor.moveToNext()) {
                val contactId = cursor.getLong(idIdx)
                val displayName = cursor.getString(nameIdx)?.trim().orEmpty()
                val rawNumber = cursor.getString(numberIdx)?.trim().orEmpty()

                if (displayName.isEmpty() || rawNumber.isEmpty()) continue

                val cursorNormalized = if (normalizedIdx >= 0) cursor.getString(normalizedIdx) else null
                val normalizedNumber = normalizePhoneNumber(cursorNormalized ?: rawNumber)

                // Deduplicate identical (contactId, normalizedNumber) rows returned by synced accounts
                val dedupeKey = "$contactId|$normalizedNumber"
                if (!seenPairs.add(dedupeKey)) continue

                val typeCode = cursor.getInt(typeIdx)
                val customLabel = cursor.getString(labelIdx)
                val typeLabel = ContactsContract.CommonDataKinds.Phone
                    .getTypeLabel(context.resources, typeCode, customLabel)
                    .toString()
                    .ifBlank { "Phone" }

                val isPrimary = cursor.getInt(primaryIdx) == 1

                records.add(
                    ContactRecord(
                        contactId = contactId,
                        displayName = displayName,
                        phoneNumber = rawNumber,
                        normalizedNumber = normalizedNumber,
                        numberTypeLabel = typeLabel,
                        isPrimary = isPrimary
                    )
                )
            }
        }

        records
    }

    companion object {
        fun normalizePhoneNumber(number: String): String {
            val cleaned = number.filter { it.isDigit() || it == '+' }
            // Keep E.164 '+' if present; for Indian 10-digit comparison keep digits cleanly
            return cleaned
        }
    }
}
