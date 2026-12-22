package com.rgassistant.app.controller

import android.content.Context
import android.speech.SpeechRecognizer
import com.rgassistant.app.calling.CallManager
import com.rgassistant.app.contacts.ContactMatcher
import com.rgassistant.app.contacts.ContactsRepository
import com.rgassistant.app.data.model.AssistantMode
import com.rgassistant.app.data.model.AssistantUiState
import com.rgassistant.app.data.model.CallOutcome
import com.rgassistant.app.data.model.ContactMatchResult
import com.rgassistant.app.data.model.ContactRecord
import com.rgassistant.app.data.model.ParsedCommand
import com.rgassistant.app.data.model.SpeechLanguage
import com.rgassistant.app.data.settings.SettingsRepository
import com.rgassistant.app.permissions.PermissionManager
import com.rgassistant.app.service.WakeWordService
import com.rgassistant.app.voice.CommandParser
import com.rgassistant.app.voice.OfflineSpeechRecognizer
import com.rgassistant.app.voice.OnDeviceWakeWordEngine
import com.rgassistant.app.voice.VoiceSpeaker
import com.rgassistant.app.voice.WakeWordEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Orchestrates the local voice calling workflow:
 * 1. Wake phrase ("Hey RG") or manual microphone tap.
 * 2. Offline-first Hindi/English/Hinglish speech recognition.
 * 3. Real ContactsContract row lookup (ID, name, and number kept together).
 * 4. Duplicate contact & multi-number clarification.
 * 5. Real ACTION_CALL / ACTION_DIAL initiation with zero fake success states.
 */
class AssistantController(
    private val context: Context,
    private val settingsRepository: SettingsRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val contactsRepository = ContactsRepository(context)
    private val callManager = CallManager(context)
    private val speechRecognizer = OfflineSpeechRecognizer(context)
    private val wakeWordEngine: WakeWordEngine = OnDeviceWakeWordEngine(context)

    private val _uiState = MutableStateFlow(
        AssistantUiState(
            settings = settingsRepository.settings.value,
            permissions = PermissionManager.snapshot(context),
            offlineRecognitionAvailable = speechRecognizer.isOnDeviceSupported
        )
    )
    val uiState: StateFlow<AssistantUiState> = _uiState.asStateFlow()

    private val voiceSpeaker = VoiceSpeaker(context) { voiceName ->
        _uiState.update { it.copy(offlineTtsVoiceName = voiceName) }
    }

    private var pendingClarification: List<ContactRecord> = emptyList()
    private var pendingConfirmation: ContactRecord? = null

    init {
        scope.launch {
            settingsRepository.settings.collect { settings ->
                voiceSpeaker.configureVoice(
                    language = settings.language,
                    speechRate = settings.voiceSpeechRate,
                    pitch = settings.voicePitch
                )
                _uiState.update { it.copy(settings = settings) }
            }
        }
    }

    fun refreshPermissionsAndContactsCount() {
        val snapshot = PermissionManager.snapshot(context)
        _uiState.update {
            it.copy(
                permissions = snapshot,
                offlineRecognitionAvailable = speechRecognizer.isOnDeviceSupported
            )
        }
        if (snapshot.readContactsGranted) {
            scope.launch {
                val count = contactsRepository.loadPhoneRecords().size
                _uiState.update { it.copy(contactsCountLoaded = count) }
            }
        }
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        settingsRepository.updateWakeWordEnabled(enabled)
        if (enabled) {
            if (PermissionManager.snapshot(context).recordAudioGranted) {
                WakeWordService.start(context)
            } else {
                _uiState.update {
                    it.copy(
                        mode = AssistantMode.ERROR,
                        statusTitle = "Microphone permission needed",
                        statusDetail = "Grant RECORD_AUDIO to enable \"Hey RG\" listening."
                    )
                }
            }
        } else {
            WakeWordService.stop(context)
            stopWakeListening()
        }
    }

    fun startWakeListeningFromService() {
        val settings = settingsRepository.settings.value
        if (!settings.wakeWordEnabled || !PermissionManager.snapshot(context).recordAudioGranted) {
            return
        }
        _uiState.update {
            it.copy(
                wakeServiceRunning = true,
                mode = AssistantMode.WAKE_LISTENING,
                statusTitle = "Hey RG active",
                statusDetail = "Listening locally. Audio is never saved or uploaded."
            )
        }
        wakeWordEngine.start(
            language = settings.language,
            preferOffline = settings.preferOfflineRecognition,
            onWakeDetected = { trailingCommand ->
                handleWakeTriggered(trailingCommand)
            },
            onStatusChanged = { msg ->
                _uiState.update { it.copy(statusDetail = msg) }
            }
        )
    }

    fun stopWakeListening() {
        wakeWordEngine.stop()
        _uiState.update {
            it.copy(
                wakeServiceRunning = false,
                mode = if (it.mode == AssistantMode.WAKE_LISTENING) AssistantMode.IDLE else it.mode,
                statusTitle = if (it.mode == AssistantMode.WAKE_LISTENING) "Ready" else it.statusTitle,
                statusDetail = if (it.mode == AssistantMode.WAKE_LISTENING) {
                    "Wake listening paused. Tap the mic to place a call."
                } else {
                    it.statusDetail
                }
            )
        }
    }

    fun onWakeServiceStopped() {
        wakeWordEngine.stop()
        _uiState.update {
            it.copy(
                wakeServiceRunning = false,
                mode = if (it.mode == AssistantMode.WAKE_LISTENING) AssistantMode.IDLE else it.mode
            )
        }
    }

    fun startManualCommandListening() {
        val perms = PermissionManager.snapshot(context)
        if (!perms.recordAudioGranted) {
            _uiState.update {
                it.copy(
                    mode = AssistantMode.ERROR,
                    statusTitle = "Microphone permission required",
                    statusDetail = "Grant RECORD_AUDIO permission to speak calling commands."
                )
            }
            return
        }
        wakeWordEngine.pause()
        listenForCommand(promptFirst = false)
    }

    fun cancelActiveSession() {
        pendingClarification = emptyList()
        pendingConfirmation = null
        speechRecognizer.stop()
        voiceSpeaker.stop()
        resumeIdleOrWake()
    }

    fun selectClarificationOption(record: ContactRecord) {
        pendingClarification = emptyList()
        if (settingsRepository.settings.value.confirmBeforeDialing) {
            askConfirmation(record)
        } else {
            executeRealCall(record)
        }
    }

    fun confirmPendingCall() {
        val record = pendingConfirmation ?: return
        pendingConfirmation = null
        executeRealCall(record)
    }

    fun testMaleVoice() {
        val sample = when (settingsRepository.settings.value.language) {
            SpeechLanguage.HINDI_IN -> "नमस्ते, मैं आरजी असिस्टेंट हूँ। आप किसे कॉल लगाना चाहते हैं?"
            SpeechLanguage.ENGLISH_IN -> "Hello, I am RG Assistant. Who would you like to call?"
            SpeechLanguage.HINGLISH_AUTO -> "Namaste, main RG Assistant hoon. Kisko call lagana hai?"
        }
        voiceSpeaker.speak(sample)
    }

    private fun handleWakeTriggered(trailingCommand: String?) {
        if (!trailingCommand.isNullOrBlank()) {
            val parsed = CommandParser.parse(trailingCommand)
            if (parsed is ParsedCommand.CallByName) {
                _uiState.update {
                    it.copy(
                        lastHeardText = "Hey RG, $trailingCommand",
                        mode = AssistantMode.MATCHING_CONTACT,
                        statusTitle = "Checking contacts",
                        statusDetail = "Looking up \"${parsed.spokenName}\" locally..."
                    )
                }
                scope.launch { resolveAndActOnContact(parsed.spokenName) }
                return
            }
        }

        val prompt = when (settingsRepository.settings.value.language) {
            SpeechLanguage.HINDI_IN -> "जी, किसे कॉल लगाऊँ?"
            SpeechLanguage.ENGLISH_IN -> "Yes, who should I call?"
            SpeechLanguage.HINGLISH_AUTO -> "Haan, kisko call lagana hai?"
        }
        speakAndThenListen(prompt)
    }

    private fun speakAndThenListen(prompt: String) {
        _uiState.update {
            it.copy(
                spokenResponse = prompt,
                mode = AssistantMode.COMMAND_LISTENING,
                statusTitle = "Listening...",
                statusDetail = prompt
            )
        }
        voiceSpeaker.speak(prompt) {
            scope.launch { listenForCommand(promptFirst = false) }
        }
    }

    private fun listenForCommand(promptFirst: Boolean) {
        val settings = settingsRepository.settings.value
        if (promptFirst) {
            speakAndThenListen("Kisko call lagana hai?")
            return
        }

        _uiState.update {
            it.copy(
                mode = if (pendingClarification.isNotEmpty()) {
                    AssistantMode.CLARIFYING
                } else if (pendingConfirmation != null) {
                    AssistantMode.CONFIRMING_CALL
                } else {
                    AssistantMode.COMMAND_LISTENING
                },
                statusTitle = "Listening for command",
                statusDetail = if (pendingClarification.isNotEmpty()) {
                    "Say the option number, type (Mobile / Home / Work), or tap below."
                } else if (pendingConfirmation != null) {
                    "Say Yes / Haan to call or Cancel / Ruko."
                } else {
                    "Example: \"Mummy ko call lagao\" or \"Call Papa\""
                }
            )
        }

        speechRecognizer.startListening(
            language = settings.language,
            preferOffline = settings.preferOfflineRecognition,
            onPartial = { partial ->
                _uiState.update { it.copy(lastHeardText = partial) }
            },
            onResult = { matches ->
                val best = matches.firstOrNull().orEmpty()
                if (best.isBlank()) {
                    handleNoCommand("Samajh nahi aaya. Dobara boliye.")
                    return@startListening
                }
                _uiState.update { it.copy(lastHeardText = best) }
                handleParsedUtterance(best)
            },
            onError = { code, message ->
                if (code == SpeechRecognizer.ERROR_NO_MATCH || code == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                    _uiState.update {
                        it.copy(
                            statusTitle = "Nothing heard",
                            statusDetail = "Tap the mic or say \"Hey RG\" to try again."
                        )
                    }
                    resumeIdleOrWake()
                } else {
                    _uiState.update {
                        it.copy(
                            mode = AssistantMode.ERROR,
                            statusTitle = "Voice recognition issue",
                            statusDetail = message
                        )
                    }
                    if (settingsRepository.settings.value.wakeWordEnabled &&
                        PermissionManager.snapshot(context).recordAudioGranted
                    ) {
                        wakeWordEngine.resume()
                    }
                }
            }
        )
    }

    private fun handleParsedUtterance(utterance: String) {
        val parsed = CommandParser.parse(
            rawUtterance = utterance,
            awaitingClarification = pendingClarification.isNotEmpty(),
            awaitingConfirmation = pendingConfirmation != null
        )

        when (parsed) {
            is ParsedCommand.Cancel -> {
                pendingClarification = emptyList()
                pendingConfirmation = null
                speakAndResume("Theek hai, call cancel kar diya.")
            }

            is ParsedCommand.ConfirmYes -> {
                val target = pendingConfirmation
                if (target != null) {
                    pendingConfirmation = null
                    executeRealCall(target)
                } else {
                    resumeIdleOrWake()
                }
            }

            is ParsedCommand.ClarificationIndex -> {
                val idx = parsed.indexOneBased - 1
                val choice = pendingClarification.getOrNull(idx)
                if (choice != null) {
                    selectClarificationOption(choice)
                } else {
                    speakAndThenListen("Option ${parsed.indexOneBased} available nahi hai. Dobara batayiye.")
                }
            }

            is ParsedCommand.ClarificationType -> {
                val keyword = parsed.typeKeyword.lowercase()
                val matches = pendingClarification.filter {
                    it.numberTypeLabel.lowercase().contains(keyword)
                }
                if (matches.size == 1) {
                    selectClarificationOption(matches.first())
                } else {
                    speakAndThenListen("Is type ke ek se zyada ya koi number nahi mila. Option number boliye.")
                }
            }

            is ParsedCommand.CallByName -> {
                pendingClarification = emptyList()
                pendingConfirmation = null
                scope.launch { resolveAndActOnContact(parsed.spokenName) }
            }

            is ParsedCommand.Unsupported -> {
                handleNoCommand("Main sirf calling assistant hoon. Kripya boliye kisko call lagana hai.")
            }
        }
    }

    private suspend fun resolveAndActOnContact(spokenName: String) {
        if (!PermissionManager.snapshot(context).readContactsGranted) {
            _uiState.update {
                it.copy(
                    mode = AssistantMode.ERROR,
                    statusTitle = "Contacts permission denied",
                    statusDetail = "Grant READ_CONTACTS so RG Assistant can find saved numbers."
                )
            }
            voiceSpeaker.speak("Contacts permission nahi di gayi hai.") {
                scope.launch {
                    if (settingsRepository.settings.value.wakeWordEnabled) wakeWordEngine.resume()
                }
            }
            return
        }

        val allRecords = contactsRepository.loadPhoneRecords()
        _uiState.update { it.copy(contactsCountLoaded = allRecords.size) }

        when (val result = ContactMatcher.match(spokenName, allRecords)) {
            is ContactMatchResult.ExactMatch -> {
                if (settingsRepository.settings.value.confirmBeforeDialing) {
                    askConfirmation(result.record)
                } else {
                    executeRealCall(result.record)
                }
            }

            is ContactMatchResult.MultipleNumbers -> {
                pendingClarification = result.options
                val desc = result.options.mapIndexed { i, r ->
                    "Option ${i + 1}, ${r.numberTypeLabel}"
                }.joinToString(", ")
                val prompt = "${result.displayName} ke ${result.options.size} number save hain. $desc. Kaunsa number dial karoon?"
                _uiState.update {
                    it.copy(
                        mode = AssistantMode.CLARIFYING,
                        statusTitle = "Select phone number",
                        statusDetail = "Multiple numbers saved for ${result.displayName}",
                        clarificationHeading = "Choose number for ${result.displayName}",
                        clarificationOptions = result.options,
                        spokenResponse = prompt
                    )
                }
                voiceSpeaker.speak(prompt) { scope.launch { listenForCommand(promptFirst = false) } }
            }

            is ContactMatchResult.MultipleContacts -> {
                // Present exact records grouped safely so user selects the exact contact + number
                val options = result.contactGroups.flatMap { it.records }
                pendingClarification = options
                val names = result.contactGroups.mapIndexed { i, g ->
                    "${i + 1}. ${g.displayName}"
                }.joinToString(", ")
                val prompt = "Ek se zyada contact mile: $names. Kaunsa number call karoon?"
                _uiState.update {
                    it.copy(
                        mode = AssistantMode.CLARIFYING,
                        statusTitle = "Clarify contact",
                        statusDetail = "Multiple saved contacts matched \"${result.spokenName}\"",
                        clarificationHeading = "Multiple contacts match \"${result.spokenName}\"",
                        clarificationOptions = options,
                        spokenResponse = prompt
                    )
                }
                voiceSpeaker.speak(prompt) { scope.launch { listenForCommand(promptFirst = false) } }
            }

            is ContactMatchResult.NotFound -> {
                pendingClarification = emptyList()
                pendingConfirmation = null
                val notFoundSpeech = "Contact nahi mila"
                _uiState.update {
                    it.copy(
                        mode = AssistantMode.IDLE,
                        statusTitle = "Contact nahi mila",
                        statusDetail = "No saved contact matched \"${result.spokenName}\". No call placed.",
                        activeContact = null,
                        clarificationOptions = emptyList(),
                        spokenResponse = notFoundSpeech
                    )
                }
                voiceSpeaker.speak(notFoundSpeech) { scope.launch { resumeIdleOrWake() } }
            }
        }
    }

    private fun askConfirmation(record: ContactRecord) {
        pendingConfirmation = record
        val speech = "${record.displayName} ke ${record.numberTypeLabel} number par call karoon?"
        _uiState.update {
            it.copy(
                mode = AssistantMode.CONFIRMING_CALL,
                activeContact = record,
                clarificationOptions = emptyList(),
                statusTitle = "Confirm call",
                statusDetail = "${record.displayName} (${record.numberTypeLabel}) · ${record.phoneNumber}",
                spokenResponse = speech
            )
        }
        voiceSpeaker.speak(speech) { scope.launch { listenForCommand(promptFirst = false) } }
    }

    private fun executeRealCall(record: ContactRecord) {
        val speakText = "${record.displayName} ko call lag raha hai."
        _uiState.update {
            it.copy(
                activeContact = record,
                clarificationOptions = emptyList(),
                spokenResponse = speakText,
                statusTitle = "Starting call...",
                statusDetail = "${record.displayName} · ${record.phoneNumber}"
            )
        }

        // Start real Android intent on the Main thread ONLY after speech finishes
        voiceSpeaker.speak(speakText) {
            scope.launch {
                when (val outcome = callManager.placeCall(record)) {
                    is CallOutcome.DirectCallStarted -> {
                        _uiState.update {
                            it.copy(
                                mode = AssistantMode.CALL_DISPATCHED,
                                statusTitle = "Call intent handed to Android",
                                statusDetail = "ACTION_CALL started for ${outcome.record.displayName} · ${outcome.record.phoneNumber}"
                            )
                        }
                    }

                    is CallOutcome.DialerOpened -> {
                        _uiState.update {
                            it.copy(
                                mode = AssistantMode.CALL_DISPATCHED,
                                statusTitle = "Dialer opened",
                                statusDetail = "${outcome.reason} (${outcome.record.phoneNumber})"
                            )
                        }
                    }

                    is CallOutcome.Failed -> {
                        _uiState.update {
                            it.copy(
                                mode = AssistantMode.ERROR,
                                statusTitle = "Call could not be started",
                                statusDetail = outcome.message
                            )
                        }
                        voiceSpeaker.speak("Call start nahi ho paya.")
                    }
                }
            }
        }
    }

    private fun handleNoCommand(message: String) {
        _uiState.update {
            it.copy(
                mode = AssistantMode.IDLE,
                statusTitle = "Calling command required",
                statusDetail = message,
                spokenResponse = message
            )
        }
        voiceSpeaker.speak(message) { scope.launch { resumeIdleOrWake() } }
    }

    private fun speakAndResume(message: String) {
        _uiState.update { it.copy(spokenResponse = message) }
        voiceSpeaker.speak(message) { scope.launch { resumeIdleOrWake() } }
    }

    private fun resumeIdleOrWake() {
        val perms = PermissionManager.snapshot(context)
        val settings = settingsRepository.settings.value
        if (settings.wakeWordEnabled && perms.recordAudioGranted && _uiState.value.wakeServiceRunning) {
            _uiState.update {
                it.copy(
                    mode = AssistantMode.WAKE_LISTENING,
                    statusTitle = "Hey RG active",
                    statusDetail = "Listening locally. Audio is never saved or uploaded."
                )
            }
            wakeWordEngine.resume()
        } else {
            _uiState.update {
                it.copy(
                    mode = AssistantMode.IDLE,
                    statusTitle = "Ready",
                    statusDetail = "Tap the mic or say \"Hey RG\" to place a call."
                )
            }
        }
    }
}
