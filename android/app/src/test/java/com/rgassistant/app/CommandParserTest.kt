package com.rgassistant.app

import com.rgassistant.app.data.model.ParsedCommand
import com.rgassistant.app.voice.CommandParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandParserTest {

    @Test
    fun detectsWakePhraseAcrossVariants() {
        assertTrue(CommandParser.containsWakePhrase("Hey RG, Mummy ko call lagao"))
        assertTrue(CommandParser.containsWakePhrase("hey r g call papa"))
        assertTrue(CommandParser.containsWakePhrase("हे आरजी पापा को कॉल लगाओ"))
        assertFalse(CommandParser.containsWakePhrase("what is the weather today"))
    }

    @Test
    fun parsesHinglishCallingCommand() {
        val result = CommandParser.parse("Hey RG, Mummy ko call lagao")
        assertTrue(result is ParsedCommand.CallByName)
        assertEquals("Mummy", (result as ParsedCommand.CallByName).spokenName)
    }

    @Test
    fun parsesEnglishCallingCommand() {
        val result = CommandParser.parse("Call Rohit Sharma please")
        assertTrue(result is ParsedCommand.CallByName)
        assertEquals("Rohit Sharma", (result as ParsedCommand.CallByName).spokenName)
    }

    @Test
    fun parsesHindiDevanagariCommand() {
        val result = CommandParser.parse("हे आरजी मम्मी को कॉल लगाओ")
        assertTrue(result is ParsedCommand.CallByName)
        assertEquals("मम्मी", (result as ParsedCommand.CallByName).spokenName)
    }

    @Test
    fun parsesPoliteAndLeadingHinglishCommands() {
        val polite = CommandParser.parse("Mummy ko call lagao please")
        assertTrue(polite is ParsedCommand.CallByName)
        assertEquals("Mummy", (polite as ParsedCommand.CallByName).spokenName)

        val leading = CommandParser.parse("Call lagao Papa ko")
        assertTrue(leading is ParsedCommand.CallByName)
        assertEquals("Papa", (leading as ParsedCommand.CallByName).spokenName)
    }

    @Test
    fun parsesClarificationChoices() {
        val ordinal = CommandParser.parse("doosra", awaitingClarification = true)
        assertTrue(ordinal is ParsedCommand.ClarificationIndex)
        assertEquals(2, (ordinal as ParsedCommand.ClarificationIndex).indexOneBased)

        val phoneType = CommandParser.parse("home wala", awaitingClarification = true)
        assertTrue(phoneType is ParsedCommand.ClarificationType)
        assertEquals("home", (phoneType as ParsedCommand.ClarificationType).typeKeyword)
    }

    @Test
    fun rejectsNonCallingRequests() {
        val result = CommandParser.parse("Tell me a joke about cricket")
        assertTrue(result is ParsedCommand.Unsupported)
    }
}
