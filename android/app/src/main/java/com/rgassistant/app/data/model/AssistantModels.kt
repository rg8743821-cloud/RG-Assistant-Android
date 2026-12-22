package com.rgassistant.app.data.model

enum class SpeechLanguage(val tag: String, val displayLabel: String) {
    HINGLISH_AUTO("en-IN", "Hinglish / Auto (India)"),
    HINDI_IN("hi-IN", "Hindi (India)"),
    ENGLISH_IN("en-IN", "English (India)")
}

data class AssistantSettings(
    val wakeWordEnabled: Boolean = true,
    val language: SpeechLanguage = SpeechLanguage.HINGLISH_AUTO,
    val preferOfflineRecognition: Boolean = true,
    val confirmBeforeDialing: Boolean = false,
    val voiceSpeechRate: Float = 0.94f,
    val voicePitch: Float = 0.88f
)

data class PermissionSnapshot(
    val readContactsGranted: Boolean = false,
    val callPhoneGranted: Boolean = false,
    val recordAudioGranted: Boolean = false,
    val ignoringBatteryOptimizations: Boolean = false
) {
    val canListen: Boolean get() = recordAudioGranted
    val canReadContacts: Boolean get() = readContactsGranted
    val canDirectCall: Boolean get() = callPhoneGranted
}

enum class AssistantMode {
    IDLE,
    WAKE_LISTENING,
    COMMAND_LISTENING,
    MATCHING_CONTACT,
    CLARIFYING,
    CONFIRMING_CALL,
    CALL_DISPATCHED,
    ERROR
}

sealed interface ParsedCommand {
    data class CallByName(val spokenName: String, val rawUtterance: String) : ParsedCommand
    data class ClarificationIndex(val indexOneBased: Int, val rawUtterance: String) : ParsedCommand
    data class ClarificationType(val typeKeyword: String, val rawUtterance: String) : ParsedCommand
    data object ConfirmYes : ParsedCommand
    data object Cancel : ParsedCommand
    data class Unsupported(val rawUtterance: String) : ParsedCommand
}

sealed interface ContactMatchResult {
    data class ExactMatch(val record: ContactRecord) : ContactMatchResult
    data class MultipleContacts(
        val spokenName: String,
        val contactGroups: List<ContactGroup>
    ) : ContactMatchResult
    data class MultipleNumbers(
        val contactId: Long,
        val displayName: String,
        val options: List<ContactRecord>
    ) : ContactMatchResult
    data class NotFound(val spokenName: String) : ContactMatchResult
}

data class ContactGroup(
    val contactId: Long,
    val displayName: String,
    val records: List<ContactRecord>
)

sealed interface CallOutcome {
    data class DirectCallStarted(val record: ContactRecord) : CallOutcome
    data class DialerOpened(val record: ContactRecord, val reason: String) : CallOutcome
    data class Failed(val message: String) : CallOutcome
}

data class AssistantUiState(
    val mode: AssistantMode = AssistantMode.IDLE,
    val settings: AssistantSettings = AssistantSettings(),
    val permissions: PermissionSnapshot = PermissionSnapshot(),
    val wakeServiceRunning: Boolean = false,
    val statusTitle: String = "Ready",
    val statusDetail: String = "Tap the mic or say \"Hey RG\" to place a call.",
    val lastHeardText: String = "",
    val spokenResponse: String = "",
    val activeContact: ContactRecord? = null,
    val clarificationOptions: List<ContactRecord> = emptyList(),
    val clarificationHeading: String? = null,
    val offlineTtsVoiceName: String? = null,
    val offlineRecognitionAvailable: Boolean = false,
    val contactsCountLoaded: Int? = null
)
