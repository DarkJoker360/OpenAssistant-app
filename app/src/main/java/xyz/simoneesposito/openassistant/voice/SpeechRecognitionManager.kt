/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.voice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.content.ContextCompat
import xyz.simoneesposito.openassistant.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import org.vosk.android.StorageService
import java.io.File
import java.util.zip.ZipInputStream

/**
 * Offline speech recognition using Vosk.
 *
 * Flow:
 * 1. Call initModel() after the Vosk model is downloaded/unpacked
 * 2. Call startListening() when mic button is pressed
 * 3. Observe partialText StateFlow for in-progress results
 * 4. Collect the speechResults SharedFlow to receive final recognized text.
 *    Multiple consumers can collect independently without clobbering each other.
 * 5. Call stopListening() when done
 */
class SpeechRecognitionManager(private val context: Context) : RecognitionListener {

    companion object {
        private const val TAG = "SpeechRecognition"
        private const val SAMPLE_RATE = 16000.0f
    }

    private var model: Model? = null
    private var speechService: SpeechService? = null
    private val _isModelReady = MutableStateFlow(false)
    val isModelReady: StateFlow<Boolean> = _isModelReady.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _partialText = MutableStateFlow("")
    val partialText: StateFlow<String> = _partialText.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    // Final recognized text is emitted here. Multiple consumers can collect
    // independently — no shared mutable callback that one screen can clobber
    // for another.
    private val _speechResults = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val speechResults: SharedFlow<String> = _speechResults.asSharedFlow()

    /**
     * Initialize the Vosk model from the app's internal storage.
     * The model should have been downloaded by ModelDownloadManager.
     */
    suspend fun initModel(languageCode: String = "en") = withContext(Dispatchers.IO) {
        try {
            val modelsDir = File(context.filesDir, "models")
            // Try language-specific paths first, then fallback to original paths
            val langDir = File(modelsDir, "vosk-model-$languageCode")
            val fallbackDir = File(modelsDir, "vosk-model")

            val modelDir: File? = if (langDir.exists() && langDir.isDirectory) langDir
                else if (fallbackDir.exists() && fallbackDir.isDirectory) fallbackDir
                else null

            if (modelDir != null) {
                model = Model(modelDir.absolutePath)
                _isModelReady.value = true
                Log.i(TAG, "Vosk model loaded from ${modelDir.absolutePath}")
            } else {
                // Try to unpack from the downloaded zip
                val langZip = File(modelsDir, "vosk_model_$languageCode.zip")
                val fallbackZip = File(modelsDir, "vosk_model.zip")
                val zipFile: File? = if (langZip.exists()) langZip
                    else if (fallbackZip.exists()) fallbackZip
                    else null

                if (zipFile != null) {
                    Log.i(TAG, "Unpacking Vosk model zip...")
                    unpackModel(zipFile, langDir)
                    model = Model(langDir.absolutePath)
                    _isModelReady.value = true
                    Log.i(TAG, "Vosk model unpacked and loaded")
                } else {
                    // Try assets (if model is bundled)
                    try {
                        StorageService.unpack(context, "model-en-us", "model",
                            { loadedModel ->
                                model = loadedModel
                                _isModelReady.value = true
                                Log.i(TAG, "Vosk model loaded from assets")
                            },
                            { exception ->
                                Log.e(TAG, "Failed to unpack model from assets", exception)
                                _error.value = context.getString(R.string.speech_model_not_available)
                            }
                        )
                    } catch (e: Exception) {
                        Log.e(TAG, "No Vosk model found", e)
                        _error.value = context.getString(R.string.speech_model_not_available)
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize Vosk model", e)
            _error.value = context.getString(R.string.speech_model_load_failed, e.message)
        }
    }

    /**
     * Unpack a downloaded zip into the model directory.
     */
    private fun unpackModel(zipFile: File, targetDir: File) {
        if (!targetDir.mkdirs() && !targetDir.isDirectory) {
            throw IllegalStateException("Failed to create target directory: $targetDir")
        }
        val canonicalTarget = targetDir.canonicalPath
        try {
            ZipInputStream(zipFile.inputStream()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    // Strip the top-level directory from zip entries
                    val name = entry.name.substringAfter("/", entry.name)
                    if (name.isBlank()) {
                        entry = zip.nextEntry
                        continue
                    }
                    val outFile = File(targetDir, name)
                    // Zip slip prevention: ensure extracted path stays within target directory
                    val canonicalOut = outFile.canonicalPath
                    if (!canonicalOut.startsWith(canonicalTarget + File.separator) && canonicalOut != canonicalTarget) {
                        throw SecurityException("Zip entry '$name' would escape target directory")
                    }
                    if (entry.isDirectory) {
                        outFile.mkdirs()
                    } else {
                        outFile.parentFile?.mkdirs()
                        outFile.outputStream().use { out ->
                            zip.copyTo(out)
                        }
                    }
                    entry = zip.nextEntry
                }
            }
        } catch (e: Exception) {
            // Clean up partial extraction on failure
            if (targetDir.exists()) targetDir.deleteRecursively()
            throw e
        }
    }

    /**
     * Start listening for speech.
     * Results arrive via onPartialResult/onResult callbacks → StateFlows.
     */
    fun startListening() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED) {
            _error.value = context.getString(R.string.speech_mic_permission_required)
            return
        }
        if (model == null) {
            _error.value = context.getString(R.string.speech_model_not_loaded)
            return
        }

        try {
            stopListening() // Stop any existing session

            val recognizer = Recognizer(model, SAMPLE_RATE)
            speechService = SpeechService(recognizer, SAMPLE_RATE).also {
                it.startListening(this)
            }

            _isListening.value = true
            _partialText.value = ""
            _error.value = null
            Log.i(TAG, "Started listening")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start listening", e)
            _error.value = context.getString(R.string.speech_mic_failed, e.message)
        }
    }

    /**
     * Stop listening and get the final result.
     */
    fun stopListening() {
        speechService?.let {
            it.stop()
            it.shutdown()
        }
        speechService = null
        _isListening.value = false
        Log.i(TAG, "Stopped listening")
    }

    // --- RecognitionListener callbacks ---

    override fun onPartialResult(hypothesis: String?) {
        hypothesis?.let {
            try {
                val json = JSONObject(it)
                val partial = json.optString("partial", "")
                if (partial.isNotBlank()) {
                    _partialText.value = partial
                }
            } catch (_: Exception) {
                // Not JSON, use raw text
                if (it.isNotBlank()) _partialText.value = it
            }
        }
    }

    /**
     * Parse the Vosk hypothesis JSON (or fall back to raw text) and return the
     * recognized text, or null if there is nothing usable.
     */
    private fun extractText(hypothesis: String?): String? {
        hypothesis ?: return null
        return try {
            val json = JSONObject(hypothesis)
            val text = json.optString("text", "")
            text.ifBlank { null }
        } catch (_: Exception) {
            hypothesis.ifBlank { null }
        }
    }

    override fun onResult(hypothesis: String?) {
        extractText(hypothesis)?.let { text ->
            _partialText.value = ""
            _speechResults.tryEmit(text)
        }
    }

    override fun onFinalResult(hypothesis: String?) {
        extractText(hypothesis)?.let { text ->
            _partialText.value = ""
            _speechResults.tryEmit(text)
        }
        _isListening.value = false
    }

    override fun onError(exception: Exception?) {
        Log.e(TAG, "Recognition error", exception)
        _error.value = exception?.message ?: context.getString(R.string.speech_recognition_error)
        _isListening.value = false
    }

    override fun onTimeout() {
        Log.i(TAG, "Recognition timeout")
        _isListening.value = false
    }

    fun release() {
        stopListening()
        model?.close()
        model = null
        _isModelReady.value = false
    }
}
