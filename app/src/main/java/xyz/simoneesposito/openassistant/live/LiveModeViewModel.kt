/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.live

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import xyz.simoneesposito.openassistant.OpenAssistantApp
import xyz.simoneesposito.openassistant.R

enum class LiveState { IDLE, LISTENING, PROCESSING, SPEAKING }

class LiveModeViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as OpenAssistantApp
    private val engine = app.assistantEngine
    private val speechRecognition = app.speechRecognition
    private val tts = app.textToSpeech
    private val visionEngine = app.visionEngine

    private val _state = MutableStateFlow(LiveState.IDLE)
    val state: StateFlow<LiveState> = _state.asStateFlow()

    private val _transcript = MutableStateFlow("")
    val transcript: StateFlow<String> = _transcript.asStateFlow()

    private val _lastResponse = MutableStateFlow("")
    val lastResponse: StateFlow<String> = _lastResponse.asStateFlow()

    private val _isCameraOn = MutableStateFlow(false)
    val isCameraOn: StateFlow<Boolean> = _isCameraOn.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    val partialText = speechRecognition.partialText

    // Camera frame path — set by the UI when capturing
    private var _lastCapturedFramePath: String? = null
    private var lastFrameTime: Long = 0L

    fun onFrameCaptured(path: String) {
        val now = System.currentTimeMillis()
        if (now - lastFrameTime >= 500L) {
            lastFrameTime = now
            _lastCapturedFramePath = path
        }
    }

    private var isSessionActive = false
    private var processingJob: Job? = null
    private var speechResultsJob: Job? = null

    fun startSession() {
        if (isSessionActive) return
        isSessionActive = true
        _state.value = LiveState.LISTENING
        _transcript.value = ""
        _lastResponse.value = ""

        // Initialize engines
        viewModelScope.launch { engine.initialize() }
        viewModelScope.launch { speechRecognition.initModel() }

        // Collect recognized speech for the duration of this session
        speechResultsJob?.cancel()
        speechResultsJob = viewModelScope.launch {
            speechRecognition.speechResults.collect { text ->
                if (text.isNotBlank() && isSessionActive) {
                    handleUserSpeech(text)
                }
            }
        }

        // Watch for TTS completion → auto-restart listening
        viewModelScope.launch {
            tts.isSpeaking.collect { speaking ->
                if (!speaking && _state.value == LiveState.SPEAKING && isSessionActive) {
                    // AI finished speaking → start listening again
                    _state.value = LiveState.LISTENING
                    if (!_isMuted.value) {
                        speechRecognition.startListening()
                    }
                }
            }
        }

        // Start listening — isModelReady.collect handles the not-yet-ready case
        viewModelScope.launch {
            if (speechRecognition.isModelReady.value) {
                speechRecognition.startListening()
            } else {
                // Wait for model to become ready, then start listening once
                speechRecognition.isModelReady.first { it }
                if (_state.value == LiveState.LISTENING) {
                    speechRecognition.startListening()
                }
            }
        }
    }

    private fun handleUserSpeech(text: String) {
        processingJob?.cancel()
        tts.stop()
        speechRecognition.stopListening()

        _state.value = LiveState.PROCESSING
        _transcript.value = text
        _lastResponse.value = ""

        processingJob = viewModelScope.launch {
            try {
                val hasVision = _isCameraOn.value && visionEngine.isAvailable() && _lastCapturedFramePath != null

                val result = if (hasVision) {
                    val framePath = _lastCapturedFramePath ?: return@launch
                    val desc = visionEngine.describeImage(framePath, text)
                    val prompt = "Image description: $desc\n\nUser question: ${text.ifBlank { "What do you see?" }}"
                    engine.chatDirectly(prompt)
                } else {
                    engine.processMessage(text)
                }

                if (!isSessionActive) return@launch

                if (_state.value == LiveState.PROCESSING) {
                    _lastResponse.value = result.response
                    _state.value = LiveState.SPEAKING
                    tts.speak(result.response)
                }
            } catch (_: CancellationException) {
                // Job canceled — do nothing
            } catch (_: Exception) {
                if (isSessionActive) {
                    _lastResponse.value = getApplication<OpenAssistantApp>().getString(R.string.engine_ai_trouble)
                    _state.value = LiveState.LISTENING
                    if (!_isMuted.value) speechRecognition.startListening()
                }
            }
        }
    }

    fun toggleCamera() {
        _isCameraOn.value = !_isCameraOn.value
    }

    fun toggleMute() {
        _isMuted.value = !_isMuted.value
        if (_isMuted.value) {
            speechRecognition.stopListening()
        } else if (_state.value == LiveState.LISTENING) {
            speechRecognition.startListening()
        }
    }

    private val _isPaused = MutableStateFlow(false)
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

    private var prePauseState: LiveState = LiveState.LISTENING

    fun togglePause() {
        if (_isPaused.value) {
            _isPaused.value = false
            _state.value = prePauseState
            if (prePauseState == LiveState.LISTENING && !_isMuted.value) {
                speechRecognition.startListening()
            }
        } else {
            prePauseState = _state.value.takeIf { it != LiveState.IDLE } ?: LiveState.LISTENING
            _isPaused.value = true
            processingJob?.cancel()
            processingJob = null
            speechRecognition.stopListening()
            tts.stop()
            _state.value = LiveState.IDLE
        }
    }

    fun forceStopAndListen() {
        processingJob?.cancel()
        processingJob = null
        tts.stop()
        _state.value = LiveState.LISTENING
        if (!_isMuted.value && isSessionActive && !_isPaused.value) {
            speechRecognition.startListening()
        }
    }

    fun endSession() {
        isSessionActive = false
        processingJob?.cancel()
        processingJob = null
        speechRecognition.stopListening()
        tts.stop()
        _state.value = LiveState.IDLE
        speechResultsJob?.cancel()
        speechResultsJob = null
    }

    override fun onCleared() {
        super.onCleared()
        endSession()
    }
}
