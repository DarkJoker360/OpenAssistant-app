/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

/**
 * Text-to-Speech manager using Android's built-in TTS engine.
 *
 * Works on AOSP/GrapheneOS without Google Play Services.
 * Uses whatever TTS engine is installed on the device (usually eSpeak or Pico).
 *
 * Usage:
 * 1. Create the manager (initialization is automatic)
 * 2. Call speak(text) to read text aloud
 * 3. Call stop() to interrupt
 * 4. Call release() when done
 */
class TextToSpeechManager(context: Context) {

    companion object {
        private const val TAG = "TTS"
        private const val SPEECH_RATE = 1.05f
    }

    private var tts: TextToSpeech? = null

    private val _isReady = MutableStateFlow(false)

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    init {
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val result = tts?.setLanguage(Locale.US)
                if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    // Fall back to default locale
                    tts?.language = Locale.getDefault()
                    Log.w(TAG, "US English not available, using default locale")
                }

                // Set speech rate slightly faster for natural feel
                tts?.setSpeechRate(SPEECH_RATE)
                tts?.setPitch(1.0f)

                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        _isSpeaking.value = false
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                        Log.e(TAG, "TTS error for utterance $utteranceId")
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        _isSpeaking.value = false
                        Log.e(TAG, "TTS error $errorCode for utterance $utteranceId")
                    }
                })

                _isReady.value = true
                Log.i(TAG, "TTS initialized successfully")
            } else {
                Log.e(TAG, "TTS initialization failed with status $status")
            }
        }
    }

    /**
     * Speak the given text aloud.
     * If already speaking, queues the text.
     */
    fun speak(text: String, flush: Boolean = true) {
        if (!_isReady.value) {
            Log.w(TAG, "TTS not ready, skipping: $text")
            return
        }

        val mode = if (flush) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        val utteranceId = UUID.randomUUID().toString()
        tts?.speak(text, mode, null, utteranceId)
    }

    /**
     * Stop any ongoing speech.
     */
    fun stop() {
        tts?.stop()
        _isSpeaking.value = false
    }

    /**
     * Check if a TTS engine is available on the device.
     */
    fun isAvailable(): Boolean = _isReady.value

    /**
     * Release TTS resources.
     */
    fun release() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        _isReady.value = false
        _isSpeaking.value = false
    }
}
