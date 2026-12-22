package com.rgassistant.app.voice

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.SpeechRecognizer
import com.rgassistant.app.data.model.SpeechLanguage

/**
 * Local wake-word engine interface so an ultra-low-power custom DSP model
 * (such as a local Vosk small Indian-English model or offline Porcupine .ppn file
 * bundled in assets/hey_rg_model/) can be plugged in without changing the service
 * or controller code.
 */
interface WakeWordEngine {
    fun start(
        language: SpeechLanguage,
        preferOffline: Boolean,
        onWakeDetected: (trailingCommand: String?) -> Unit,
        onStatusChanged: (String) -> Unit
    )
    fun pause()
    fun resume()
    fun stop()
}

/**
 * Zero-cloud built-in wake-word detector using Android's local on-device
 * SpeechRecognizer loop to detect "Hey RG" (plus immediate trailing commands
 * like "Hey RG, Mummy ko call lagao" in a single breath!).
 *
 * Audio stays on-device and is never saved or uploaded.
 */
class OnDeviceWakeWordEngine(context: Context) : WakeWordEngine {

    private val recognizer = OfflineSpeechRecognizer(context)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var active = false
    private var paused = false
    private var language = SpeechLanguage.HINGLISH_AUTO
    private var preferOffline = true
    private var onWakeCallback: ((String?) -> Unit)? = null
    private var onStatusCallback: ((String) -> Unit)? = null

    private val restartRunnable = Runnable {
        if (active && !paused) {
            listenCycle()
        }
    }

    override fun start(
        language: SpeechLanguage,
        preferOffline: Boolean,
        onWakeDetected: (trailingCommand: String?) -> Unit,
        onStatusChanged: (String) -> Unit
    ) {
        this.language = language
        this.preferOffline = preferOffline
        this.onWakeCallback = onWakeDetected
        this.onStatusCallback = onStatusChanged
        active = true
        paused = false
        onStatusChanged("Listening locally for \"Hey RG\"")
        listenCycle()
    }

    override fun pause() {
        paused = true
        mainHandler.removeCallbacks(restartRunnable)
        recognizer.stop()
    }

    override fun resume() {
        if (!active) return
        paused = false
        onStatusCallback?.invoke("Listening locally for \"Hey RG\"")
        mainHandler.removeCallbacks(restartRunnable)
        mainHandler.postDelayed(restartRunnable, 350L)
    }

    override fun stop() {
        active = false
        paused = false
        mainHandler.removeCallbacks(restartRunnable)
        recognizer.release()
    }

    private fun listenCycle() {
        if (!active || paused) return

        recognizer.startListening(
            language = language,
            preferOffline = preferOffline,
            onPartial = { partial ->
                if (!active || paused) return@startListening
                // Fast check only if user explicitly said just "Hey RG" with no trailing words
                if (CommandParser.containsWakePhrase(partial)) {
                    val trailing = CommandParser.stripWakePhrase(partial)
                    if (trailing.split(" ").size >= 3) {
                        // Let onResults finalize the full phrase cleanly
                        return@startListening
                    }
                }
            },
            onResult = { matches ->
                if (!active || paused) return@startListening
                val wakeHit = matches.firstOrNull { CommandParser.containsWakePhrase(it) }
                if (wakeHit != null) {
                    val trailing = CommandParser.stripWakePhrase(wakeHit).ifBlank { null }
                    paused = true
                    onWakeCallback?.invoke(trailing)
                } else {
                    scheduleRestart(300L)
                }
            },
            onError = { code, _ ->
                if (!active || paused) return@startListening
                val delayMs = when (code) {
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> 900L
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        active = false
                        onStatusCallback?.invoke("Microphone permission required")
                        return@startListening
                    }
                    else -> 450L
                }
                scheduleRestart(delayMs)
            }
        )
    }

    private fun scheduleRestart(delayMs: Long) {
        mainHandler.removeCallbacks(restartRunnable)
        if (active && !paused) {
            mainHandler.postDelayed(restartRunnable, delayMs)
        }
    }
}
