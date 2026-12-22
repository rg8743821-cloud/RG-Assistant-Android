package com.rgassistant.app.contacts

import com.rgassistant.app.data.model.ContactGroup
import com.rgassistant.app.data.model.ContactMatchResult
import com.rgassistant.app.data.model.ContactRecord
import kotlin.math.abs
import kotlin.math.min

/**
 * Pure-Kotlin contact matcher with zero Android dependencies so it can be thoroughly unit-tested.
 *
 * Safety guarantees:
 * - Only matches against the real ContactRecord list read from ContactsContract.
 * - Never fabricates, alters, or guesses phone numbers.
 * - Requests clarification when multiple contacts match OR one contact has multiple distinct numbers.
 * - Returns NotFound rather than picking an unrelated person when similarity is too weak.
 */
object ContactMatcher {

    /**
     * Relation aliases help match how users speak in Hindi / Hinglish / English
     * against how they saved the contact on their phone.
     * These NEVER invent contacts — a match only succeeds if the saved contact exists.
     */
    private val aliasGroups: List<Set<String>> = listOf(
        setOf("mummy", "mummi", "mom", "maa", "ma", "mata", "ammi", "mother", "मम्मी", "माँ", "मां", "ममी"),
        setOf("papa", "dad", "daddy", "pitaji", "pita", "abbu", "father", "पापा", "डैड", "पिताजी"),
        setOf("bhai", "bhaiya", "bhaiyya", "bro", "brother", "भाई", "भैया"),
        setOf("didi", "di", "sister", "sis", "behen", "दीदी", "बहन"),
        setOf("dada", "dadaji", "grandfather", "दादा", "दादाजी"),
        setOf("dadi", "dadiji", "grandmother", "दादी", "दादीजी"),
        setOf("nana", "nanaji", "नाना", "नानाजी"),
        setOf("nani", "naniji", "नानी", "नानीजी"),
        setOf("chacha", "chachaji", "चाचा", "चाचाजी"),
        setOf("mama", "mamaji", "मामा", "मामाजी"),
        setOf("bhabhi", "bhabhiji", "भाभी", "भाभीजी"),
        setOf("wife", "biwi", "patni", "बीवी", "पत्नी"),
        setOf("ghar", "home", "घर")
    )

    fun match(spokenName: String, allRecords: List<ContactRecord>): ContactMatchResult {
        val rawQuery = spokenName.trim()
        val query = normalizeText(rawQuery)
        if (query.isEmpty() || allRecords.isEmpty()) {
            return ContactMatchResult.NotFound(rawQuery)
        }

        val queryVariants = expandAliases(query)

        // Tier 1: Exact normalized full-name match (highest safety)
        val exactHits = allRecords.filter { record ->
            val candidate = normalizeText(record.displayName)
            candidate in queryVariants
        }
        if (exactHits.isNotEmpty()) {
            return resolveHits(rawQuery, exactHits)
        }

        // Tier 2: Full token match (e.g., "Rohit" matches "Rohit Sharma" or "Sharma Rohit")
        val queryTokens = query.split(" ").filter { it.isNotBlank() }
        val tokenHits = allRecords.filter { record ->
            val candidateTokens = normalizeText(record.displayName).split(" ").filter { it.isNotBlank() }
            if (candidateTokens.isEmpty()) return@filter false

            // Every query token (or its alias) must match a candidate token exactly
            queryTokens.all { qToken ->
                val qVariants = expandAliases(qToken)
                candidateTokens.any { cToken -> cToken in qVariants }
            }
        }
        if (tokenHits.isNotEmpty()) {
            return resolveHits(rawQuery, tokenHits)
        }

        // Tier 3: Substring prefix match on full name for 4+ char queries (e.g. "mummy home")
        if (query.length >= 4) {
            val prefixHits = allRecords.filter { record ->
                val candidate = normalizeText(record.displayName)
                queryVariants.any { q -> candidate.startsWith(q) || candidate.split(" ").any { it.startsWith(q) } }
            }
            if (prefixHits.isNotEmpty()) {
                return resolveHits(rawQuery, prefixHits)
            }
        }

        // Tier 4: Strict fuzzy match only for minor speech-to-text typos (distance <= 1 for short, <= 2 for long)
        val scored = allRecords.mapNotNull { record ->
            val candidate = normalizeText(record.displayName)
            val bestScore = bestFuzzySimilarity(queryVariants, candidate)
            if (bestScore >= 0.80) {
                record to bestScore
            } else {
                null
            }
        }

        if (scored.isNotEmpty()) {
            val maxScore = scored.maxOf { it.second }
            val topRecords = scored.filter { abs(it.second - maxScore) <= 0.08 }.map { it.first }
            return resolveHits(rawQuery, topRecords)
        }

        return ContactMatchResult.NotFound(rawQuery)
    }

    private fun resolveHits(spokenName: String, hits: List<ContactRecord>): ContactMatchResult {
        val groupedByContact = hits.groupBy { it.contactId }.values.map { recordsForContact ->
            val distinctNumbers = recordsForContact.distinctBy { canonicalDigits(it.normalizedNumber) }
            ContactGroup(
                contactId = distinctNumbers.first().contactId,
                displayName = distinctNumbers.first().displayName,
                records = distinctNumbers
            )
        }

        return when {
            groupedByContact.isEmpty() -> ContactMatchResult.NotFound(spokenName)
            groupedByContact.size > 1 -> ContactMatchResult.MultipleContacts(spokenName, groupedByContact)
            else -> {
                val singleGroup = groupedByContact.first()
                if (singleGroup.records.size == 1) {
                    ContactMatchResult.ExactMatch(singleGroup.records.first())
                } else {
                    ContactMatchResult.MultipleNumbers(
                        contactId = singleGroup.contactId,
                        displayName = singleGroup.displayName,
                        options = singleGroup.records
                    )
                }
            }
        }
    }

    private fun bestFuzzySimilarity(queryVariants: Set<String>, candidate: String): Double {
        val candidateTokens = candidate.split(" ").filter { it.isNotBlank() }
        var best = 0.0

        for (q in queryVariants) {
            if (q.length < 3) continue
            val fullSim = similarity(q, candidate)
            if (fullSim > best) best = fullSim

            for (token in candidateTokens) {
                if (token.length < 3) continue
                // Guard against unrelated short names colliding
                val maxAllowedDistance = if (min(q.length, token.length) <= 4) 1 else 2
                val dist = levenshtein(q, token)
                if (dist <= maxAllowedDistance) {
                    val sim = 1.0 - dist.toDouble() / maxOf(q.length, token.length).toDouble()
                    if (sim > best) best = sim
                }
            }
        }
        return best
    }

    private fun expandAliases(normalized: String): Set<String> {
        val result = mutableSetOf(normalized)
        for (group in aliasGroups) {
            if (normalized in group) {
                result.addAll(group)
            }
        }
        return result
    }

    fun normalizeText(input: String): String {
        val transliterated = transliterateDevanagari(input.lowercase())
        return transliterated
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    /**
     * Compact Devanagari transliteration so Hindi ASR output (e.g. "मम्मी", "रोहित")
     * can safely match Latin-script saved contacts ("Mummy", "Rohit") and vice versa.
     */
    private fun transliterateDevanagari(text: String): String {
        // Direct match common relation tokens first
        var s = text
            .replace("मम्मी", "mummy")
            .replace("ममी", "mummy")
            .replace("माँ", "maa")
            .replace("मां", "maa")
            .replace("पापा", "papa")
            .replace("पिताजी", "pitaji")
            .replace("डैड", "dad")
            .replace("भैया", "bhaiya")
            .replace("भाई", "bhai")
            .replace("दीदी", "didi")
            .replace("बहन", "behen")
            .replace("दादाजी", "dadaji")
            .replace("दादा", "dada")
            .replace("दादीजी", "dadiji")
            .replace("दादी", "dadi")
            .replace("नानाजी", "nanaji")
            .replace("नाना", "nana")
            .replace("नानीजी", "naniji")
            .replace("नानी", "nani")
            .replace("चाचाजी", "chachaji")
            .replace("चाचा", "chacha")
            .replace("मामाजी", "mamaji")
            .replace("मामा", "mama")
            .replace("भाभी", "bhabhi")
            .replace("पत्नी", "patni")
            .replace("बीवी", "biwi")
            .replace("घर", "ghar")
            // Handle both decomposed (ड+़, ढ+़) and precomposed (ड़, ढ़) forms before Char map
            .replace("ड़", "r")
            .replace("ढ़", "rh")
            .replace("\u095C", "r")
            .replace("\u095D", "rh")
            .replace("\u093C", "")

        if (s.none { it in '\u0900'..'\u097F' }) return s

        val map = mapOf(
            'अ' to "a", 'आ' to "a", 'इ' to "i", 'ई' to "i", 'उ' to "u", 'ऊ' to "u",
            'ए' to "e", 'ऐ' to "ai", 'ओ' to "o", 'औ' to "au",
            'ा' to "a", 'ि' to "i", 'ी' to "i", 'ु' to "u", 'ू' to "u",
            'े' to "e", 'ै' to "ai", 'ो' to "o", 'ौ' to "au",
            'ं' to "n", 'ँ' to "n", '्' to "",
            'क' to "k", 'ख' to "kh", 'ग' to "g", 'घ' to "gh",
            'च' to "ch", 'छ' to "chh", 'ज' to "j", 'झ' to "jh",
            'ट' to "t", 'ठ' to "th", 'ड' to "d", 'ढ' to "dh", 'ण' to "n",
            'त' to "t", 'थ' to "th", 'द' to "d", 'ध' to "dh", 'न' to "n",
            'प' to "p", 'फ' to "ph", 'ब' to "b", 'भ' to "bh", 'म' to "m",
            'य' to "y", 'र' to "r", 'ल' to "l", 'व' to "v",
            'श' to "sh", 'ष' to "sh", 'स' to "s", 'ह' to "h"
        )

        val sb = StringBuilder(s.length)
        for (ch in s) {
            sb.append(map[ch] ?: ch)
        }
        s = sb.toString()
        return s
    }

    private fun canonicalDigits(number: String): String {
        val digits = number.filter { it.isDigit() }
        // Treat "+91 9876543210" and "9876543210" as same Indian mobile number when deduplicating
        return if (digits.length > 10 && digits.startsWith("91")) {
            digits.takeLast(10)
        } else {
            digits
        }
    }

    private fun similarity(a: String, b: String): Double {
        if (a == b) return 1.0
        val maxLen = maxOf(a.length, b.length)
        if (maxLen == 0) return 0.0
        return 1.0 - levenshtein(a, b).toDouble() / maxLen.toDouble()
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length

        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)

        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = minOf(
                    curr[j - 1] + 1,
                    prev[j] + 1,
                    prev[j - 1] + cost
                )
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[b.length]
    }
}
