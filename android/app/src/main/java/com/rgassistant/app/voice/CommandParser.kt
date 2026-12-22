package com.rgassistant.app.voice

import com.rgassistant.app.data.model.ParsedCommand

/**
 * Pure-Kotlin calling command parser supporting Hindi, English, and Hinglish.
 * RG Assistant only performs calling tasks — unrelated queries return Unsupported.
 */
object CommandParser {

    private val wakePrefixRegex = Regex(
        pattern = "^(?:hey\\s+rg|hi\\s+rg|hello\\s+rg|ok\\s+rg|okay\\s+rg|he\\s+rg|hey\\s+ar\\s*jee|hey\\s+r\\s+g|rg|हे\\s*आरजी|हे\\s*आर\\s*जी|हाय\\s*आरजी)[,\\s.:!?-]*",
        option = RegexOption.IGNORE_CASE
    )

    private val cancelWords = setOf(
        "cancel", "stop", "no", "never mind", "nevermind", "abort",
        "nahi", "nahin", "ruko", "band karo", "rehne do", "mat karo",
        "रद्द", "रुको", "नहीं", "मत करो", "रहने दो"
    )

    private val confirmWords = setOf(
        "yes", "yeah", "yep", "sure", "confirm", "call", "dial", "ok", "okay",
        "haan", "han", "ha", "ji", "ji haan", "theek hai", "thik hai", "lagao", "karo",
        "हाँ", "हां", "जी", "ठीक है", "लगाओ", "करो"
    )

    // Hinglish & Hindi suffix patterns: "<name> ko call lagao", "<name> ko phone karo please"
    private val trailingActionPatterns = listOf(
        Regex("^(.+?)\\s+(?:ko|ka|ki|ke)?\\s*(?:call|phone|fon|dial|ring|kol)\\s*(?:lagao|laga\\s*do|karo|kar\\s*do|mila\\s*do|milao)?(?:\\s+(?:please|plz|ji|abhi|now))?$", RegexOption.IGNORE_CASE),
        Regex("^(.+?)\\s+को\\s*(?:कॉल|फोन|फ़ोन|डायल)\\s*(?:लगाओ|लगा\\s*दो|करो|कर\\s*दो|मिलाओ|मिला\\s*दो)?(?:\\s+(?:प्लीज|प्लीज़|जी))?$"),
        Regex("^(.+?)\\s+(?:कॉल|फोन|फ़ोन)\\s*(?:लगाओ|लगा\\s*दो|करो|मिलाओ)(?:\\s+(?:प्लीज|प्लीज़|जी))?$")
    )

    // English & Hindi/Hinglish prefix patterns: "call <name>", "call lagao mummy ko"
    private val leadingActionPatterns = listOf(
        Regex("^(?:please\\s+|kindly\\s+)?(?:call|phone|kol)\\s+(?:lagao|laga\\s*do|karo|kar\\s*do|mila\\s*do|milao)\\s+(.+?)$", RegexOption.IGNORE_CASE),
        Regex("^(?:please\\s+|kindly\\s+)?(?:call|phone|dial|ring|make\\s+a\\s+call\\s+to|place\\s+a\\s+call\\s+to)\\s+(?:to\\s+)?(.+?)(?:\\s+please|\\s+plz|\\s+now)?$", RegexOption.IGNORE_CASE),
        Regex("^(?:कॉल|फोन|फ़ोन)\\s*(?:लगाओ|लगा\\s*दो|करो|मिलाओ)\\s+(.+?)$")
    )

    private val fillerSuffixRegex = Regex(
        "\\s+(?:please|plz|ko|को|now|number|no|जी|प्लीज|प्लीज़)$",
        RegexOption.IGNORE_CASE
    )

    private val ordinalMap = mapOf(
        "1" to 1, "one" to 1, "first" to 1, "1st" to 1, "pehla" to 1, "pahla" to 1, "pehle" to 1, "ek" to 1, "पहला" to 1, "एक" to 1,
        "2" to 2, "two" to 2, "second" to 2, "2nd" to 2, "doosra" to 2, "dusra" to 2, "doosre" to 2, "do" to 2, "दूसरा" to 2, "दो" to 2,
        "3" to 3, "three" to 3, "third" to 3, "3rd" to 3, "teesra" to 3, "tisra" to 3, "teen" to 3, "तीसरा" to 3, "तीन" to 3,
        "4" to 4, "four" to 4, "fourth" to 4, "4th" to 4, "chautha" to 4, "char" to 4, "चौथा" to 4, "चार" to 4,
        "5" to 5, "five" to 5, "fifth" to 5, "5th" to 5, "paanchva" to 5, "panch" to 5, "पांचवां" to 5, "पांच" to 5
    )

    private val typeKeywords = mapOf(
        "mobile" to "mobile",
        "cell" to "mobile",
        "personal" to "mobile",
        "मोबाइल" to "mobile",
        "home" to "home",
        "ghar" to "home",
        "house" to "home",
        "घर" to "home",
        "work" to "work",
        "office" to "work",
        "ऑफिस" to "work",
        "दफ्तर" to "work",
        "landline" to "landline"
    )

    fun containsWakePhrase(utterance: String): Boolean {
        val cleaned = utterance.trim().lowercase()
        return cleaned.contains("hey rg") ||
            cleaned.contains("hi rg") ||
            cleaned.contains("ok rg") ||
            cleaned.contains("okay rg") ||
            cleaned.contains("hey arjee") ||
            cleaned.contains("hey r g") ||
            cleaned.contains("हे आरजी") ||
            cleaned.contains("हे आर जी") ||
            cleaned.contains("हाय आरजी")
    }

    fun stripWakePhrase(utterance: String): String {
        return utterance.trim().replace(wakePrefixRegex, "").trim()
    }

    fun parse(rawUtterance: String, awaitingClarification: Boolean = false, awaitingConfirmation: Boolean = false): ParsedCommand {
        val trimmed = rawUtterance.trim()
        if (trimmed.isEmpty()) return ParsedCommand.Unsupported(rawUtterance)

        val withoutWake = stripWakePhrase(trimmed)
        val normalized = withoutWake.lowercase().replace(Regex("[.,!?]+"), " ").replace(Regex("\\s+"), " ").trim()

        if (normalized in cancelWords || cancelWords.any { normalized == it }) {
            return ParsedCommand.Cancel
        }

        if (awaitingConfirmation) {
            if (normalized in confirmWords || confirmWords.any { normalized.startsWith("$it ") }) {
                return ParsedCommand.ConfirmYes
            }
        }

        if (awaitingClarification) {
            // Check ordinal replies: "first", "pehla", "2", "option 2"
            val strippedOption = normalized
                .removePrefix("option ")
                .removePrefix("number ")
                .removePrefix("no ")
                .removePrefix("wala ")
                .removeSuffix(" wala")
                .removeSuffix(" number")
                .removeSuffix(" option")
                .trim()

            ordinalMap[strippedOption]?.let { idx ->
                return ParsedCommand.ClarificationIndex(idx, rawUtterance)
            }

            // Check phone type replies: "home", "mobile", "work", "office", "ghar wala"
            val typeCandidate = typeKeywords.entries.firstOrNull { (k, _) ->
                strippedOption == k || normalized.contains(k)
            }
            if (typeCandidate != null) {
                return ParsedCommand.ClarificationType(typeCandidate.value, rawUtterance)
            }
        }

        // Parse leading action patterns first ("call Mummy", "dial Rohit Sharma")
        for (regex in leadingActionPatterns) {
            val match = regex.find(withoutWake)
            if (match != null) {
                val name = cleanExtractedName(match.groupValues[1])
                if (name.isNotEmpty()) {
                    return ParsedCommand.CallByName(name, rawUtterance)
                }
            }
        }

        // Parse trailing Hindi / Hinglish patterns ("Mummy ko call lagao", "Papa ko phone karo")
        for (regex in trailingActionPatterns) {
            val match = regex.find(withoutWake)
            if (match != null) {
                val name = cleanExtractedName(match.groupValues[1])
                if (name.isNotEmpty()) {
                    return ParsedCommand.CallByName(name, rawUtterance)
                }
            }
        }

        // If user is directly clarifying by speaking a full saved contact name (e.g., "Rahul Verma")
        if (awaitingClarification && withoutWake.split(" ").size <= 4) {
            return ParsedCommand.CallByName(cleanExtractedName(withoutWake), rawUtterance)
        }

        return ParsedCommand.Unsupported(rawUtterance)
    }

    private fun cleanExtractedName(raw: String): String {
        var result = raw.trim().replace(Regex("[\"'.,!?]+"), "").trim()
        while (fillerSuffixRegex.containsMatchIn(result)) {
            result = result.replace(fillerSuffixRegex, "").trim()
        }
        return result
    }
}
