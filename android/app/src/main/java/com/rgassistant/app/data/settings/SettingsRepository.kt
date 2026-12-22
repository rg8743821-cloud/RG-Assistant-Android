package com.rgassistant.app.data.settings

import android.content.Context
import android.content.SharedPreferences
import com.rgassistant.app.data.model.AssistantSettings
import com.rgassistant.app.data.model.SpeechLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Persists user preferences locally on-device via SharedPreferences.
 * No contact data, transcripts, or audio recordings are ever stored here.
 */
class SettingsRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(readFromPrefs())
    val settings: StateFlow<AssistantSettings> = _settings.asStateFlow()

    private fun readFromPrefs(): AssistantSettings {
        val langTag = prefs.getString(KEY_LANGUAGE, SpeechLanguage.HINGLISH_AUTO.name)
        val language = SpeechLanguage.entries.firstOrNull { it.name == langTag }
            ?: SpeechLanguage.HINGLISH_AUTO

        return AssistantSettings(
            wakeWordEnabled = prefs.getBoolean(KEY_WAKE_ENABLED, true),
            language = language,
            preferOfflineRecognition = prefs.getBoolean(KEY_PREFER_OFFLINE, true),
            confirmBeforeDialing = prefs.getBoolean(KEY_CONFIRM_BEFORE_DIAL, false),
            voiceSpeechRate = prefs.getFloat(KEY_SPEECH_RATE, 0.94f).coerceIn(0.75f, 1.25f),
            voicePitch = prefs.getFloat(KEY_SPEECH_PITCH, 0.88f).coerceIn(0.72f, 1.15f)
        )
    }

    fun updateWakeWordEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_WAKE_ENABLED, enabled).apply()
        _settings.value = _settings.value.copy(wakeWordEnabled = enabled)
    }

    fun updateLanguage(language: SpeechLanguage) {
        prefs.edit().putString(KEY_LANGUAGE, language.name).apply()
        _settings.value = _settings.value.copy(language = language)
    }

    fun updatePreferOffline(preferOffline: Boolean) {
        prefs.edit().putBoolean(KEY_PREFER_OFFLINE, preferOffline).apply()
        _settings.value = _settings.value.copy(preferOfflineRecognition = preferOffline)
    }

    fun updateConfirmBeforeDialing(confirm: Boolean) {
        prefs.edit().putBoolean(KEY_CONFIRM_BEFORE_DIAL, confirm).apply()
        _settings.value = _settings.value.copy(confirmBeforeDialing = confirm)
    }

    fun updateVoiceSpeechRate(rate: Float) {
        val clamped = rate.coerceIn(0.75f, 1.25f)
        prefs.edit().putFloat(KEY_SPEECH_RATE, clamped).apply()
        _settings.value = _settings.value.copy(voiceSpeechRate = clamped)
    }

    fun updateVoicePitch(pitch: Float) {
        val clamped = pitch.coerceIn(0.72f, 1.15f)
        prefs.edit().putFloat(KEY_SPEECH_PITCH, clamped).apply()
        _settings.value = _settings.value.copy(voicePitch = clamped)
    }

    companion object {
        private const val PREFS_NAME = "rg_assistant_local_settings"
        private const val KEY_WAKE_ENABLED = "wake_word_enabled"
        private const val KEY_LANGUAGE = "speech_language"
        private const val KEY_PREFER_OFFLINE = "prefer_offline_recognition"
        private const val KEY_CONFIRM_BEFORE_DIAL = "confirm_before_dialing"
        private const val KEY_SPEECH_RATE = "voice_speech_rate"
        private const val KEY_SPEECH_PITCH = "voice_pitch"
    }
}
