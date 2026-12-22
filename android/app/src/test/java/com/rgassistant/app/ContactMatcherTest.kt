package com.rgassistant.app

import com.rgassistant.app.contacts.ContactMatcher
import com.rgassistant.app.data.model.ContactMatchResult
import com.rgassistant.app.data.model.ContactRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactMatcherTest {

    // Test fixture records solely for unit testing ContactMatcher logic (never shipped to app runtime)
    private val fixtures = listOf(
        ContactRecord(1L, "Mummy", "+919000000001", "+919000000001", "Mobile"),
        ContactRecord(2L, "Papa", "+919000000002", "+919000000002", "Mobile"),
        ContactRecord(2L, "Papa", "+911120000002", "+911120000002", "Home"),
        ContactRecord(3L, "Rohit Sharma", "+919000000003", "+919000000003", "Mobile"),
        ContactRecord(4L, "Rohit Verma", "+919000000004", "+919000000004", "Mobile")
    )

    @Test
    fun exactMatchPreservesExactContactIdAndNumber() {
        val result = ContactMatcher.match("Mummy", fixtures)
        assertTrue(result is ContactMatchResult.ExactMatch)
        val record = (result as ContactMatchResult.ExactMatch).record
        assertEquals(1L, record.contactId)
        assertEquals("Mummy", record.displayName)
        assertEquals("+919000000001", record.phoneNumber)
    }

    @Test
    fun hindiRelationMatchesSavedContactWithoutMixingNumbers() {
        val result = ContactMatcher.match("मम्मी", fixtures)
        assertTrue(result is ContactMatchResult.ExactMatch)
        assertEquals("+919000000001", (result as ContactMatchResult.ExactMatch).record.phoneNumber)
    }

    @Test
    fun multipleNumbersForSameContactRequestsClarification() {
        val result = ContactMatcher.match("Papa", fixtures)
        assertTrue(result is ContactMatchResult.MultipleNumbers)
        val multi = result as ContactMatchResult.MultipleNumbers
        assertEquals(2L, multi.contactId)
        assertEquals(2, multi.options.size)
    }

    @Test
    fun multipleContactsWithSameFirstNameRequestsClarification() {
        val result = ContactMatcher.match("Rohit", fixtures)
        assertTrue(result is ContactMatchResult.MultipleContacts)
        val multi = result as ContactMatchResult.MultipleContacts
        assertEquals(2, multi.contactGroups.size)
    }

    @Test
    fun unknownContactReturnsNotFoundInsteadOfGuessing() {
        val result = ContactMatcher.match("Anjali Kapoor", fixtures)
        assertTrue(result is ContactMatchResult.NotFound)
    }

    @Test
    fun normalizesDevanagariNuktaWithoutCrashing() {
        val normalized = ContactMatcher.normalizeText("बड़ा घर")
        assertTrue(normalized.contains("r"))
    }
}
