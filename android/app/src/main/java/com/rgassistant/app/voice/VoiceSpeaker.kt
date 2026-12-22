package com.rgassistant.app.voice

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.rgassistant.app.data.model.SpeechLanguage
import java.util.Locale
import java.util.UUID

/**
 * Natural, mature male voice output using Android TextToSpeech with preference
 * for offline Indian English (en-IN) / Hindi (hi-IN) voice packs.
 * No audio is uploaded or saved.
 */
class VoiceSpeaker(
    context: Context,
    private val onReadyChanged: (selectedVoiceName: String?) -> Unit = {}
) {
    private var tts: TextToSpeech? = null
    private var isInitialized = false
    private var currentSpeechRate = 0.94f
    private var currentPitch = 0.88f
    private var currentLanguage = SpeechLanguage.HINGLISH_AUTO
    private var activeVoiceName: String? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isInitialized = true
                configureVoice(currentLanguage, currentSpeechRate, currentPitch)
            } else {
                isInitialized = false
                onReadyChanged(null)
            }
        }
    }

    fun configureVoice(language: SpeechLanguage, speechRate: Float, pitch: Float) {
        currentLanguage = language
        currentSpeechRate = speechRate.coerceIn(0.75f, 1.25f)
        currentPitch = pitch.coerceIn(0.72f, 1.15f)

        val engine = tts ?: return
        if (!isInitialized) return

        val desiredLocale = when (language) {
            SpeechLanguage.HINDI_IN -> Locale.forLanguageTag("hi-IN")
            SpeechLanguage.ENGLISH_IN,
            SpeechLanguage.HINGLISH_AUTO -> Locale.forLanguageTag("en-IN")
        }

        val langResult = engine.setLanguage(desiredLocale)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale.forLanguageTag("en-IN"))
        }

        val chosenVoice = pickBestOfflineMaleVoice(engine, desiredLocale)
        if (chosenVoice != null) {
            engine.voice = chosenVoice
            activeVoiceName = "${chosenVoice.name} (${chosenVoice.locale.toLanguageTag()})" +
                if (!chosenVoice.isNetworkConnectionRequired) " · Offline" else " · Network"
        } else {
            activeVoiceName = "${desiredLocale.toLanguageTag()} Default"
        }

        // Slightly deeper pitch and calm, natural speaking rate for mature male clarity
        engine.setSpeechRate(currentSpeechRate)
        engine.setPitch(currentPitch)
        onReadyChanged(activeVoiceName)
    }

    /**
     * Ranks available Android TTS voices preferring:
     * 1. Offline voice packs (isNetworkConnectionRequired == false)
     * 2. Matching Indian locale (hi-IN or en-IN)
     * 3. Known male voice identifiers / higher voice quality score
     */
    private fun pickBestOfflineMaleVoice(engine: TextToSpeech, targetLocale: Locale): Voice? {
        val voices = engine.voices ?: return null
        val maleHints = listOf("male", "-end-", "-enc-", "-ene-", "-hid-", "-hie-", "man", "baritone", "guy")
        val femaleHints = listOf("female", "-ena-", "-enb-", "-hia-", "-hib-", "woman", "samantha", "karen")

        return voices
            .filter { it.locale.language.equals(targetLocale.language, ignoreCase = true) }
            .sortedByDescending { voice ->
                var score = 0
                if (!voice.isNetworkConnectionRequired) score += 100
                if (voice.locale.country.equals("IN", ignoreCase = true)) score += 60
                if (voice.quality >= Voice.QUALITY_HIGH) score += 25
                val lower = voice.name.lowercase(Locale.ROOT)
                val features = voice.features?.joinToString(" ")?.lowercase(Locale.ROOT).orEmpty()
                if (maleHints.any { lower.contains(it) || features.contains(it) }) score += 45
                if (femaleHints.any { lower.contains(it) }) score -= 40
                score
            }
            .firstOrNull()
    }

    fun speak(text: String, onDone: (() -> Unit)? = null) {
        val engine = tts ?: run {
            onDone?.invoke()
            return
        }
        if (!isInitialized) {
            onDone?.invoke()
            return
        }

        val utteranceId = UUID.randomUUID().toString()
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) = Unit
            override fun onDone(id: String?) {
                if (id == utteranceId) onDone?.invoke()
            }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) {
                if (id == utteranceId) onDone?.invoke()
            }
            override fun onError(id: String?, errorCode: Int) {
                if (id == utteranceId) onDone?.invoke()
            }
        })

        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
        }
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
    }

    fun stop() {
        tts?.stop()
    }

    fun getVoiceSummary(): String? = activeVoiceName

    fun release() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        isInitialized = false
    }
}
