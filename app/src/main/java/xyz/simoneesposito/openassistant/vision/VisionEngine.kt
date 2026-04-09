/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.vision

import android.content.Context
import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import xyz.simoneesposito.openassistant.model.ModelDownloadManager
import java.io.File

/**
 * Vision engine using FastVLM-0.5B via LiteRT-LM.
 * Describes images and answers visual questions.
 * Optional — only available if the user downloads the vision model.
 */
class VisionEngine(private val context: Context) {

    companion object {
        private const val TAG = "VisionEngine"
    }

    private val modelManager = ModelDownloadManager(context)
    private var engine: Engine? = null
    private var _isAvailable = false
    internal var preferredBackend: Backend = Backend.CPU()

    /**
     * Check if vision is available. If model was downloaded after init, check file exists.
     */
    fun isAvailable(): Boolean {
        if (_isAvailable) return true
        val modelPath = modelManager.getModelPath("fastvlm_05b")
        return modelPath != null && File(modelPath).exists()
    }

    private suspend fun ensureLoaded() {
        if (engine != null) return
        initialize()
    }

    suspend fun initialize() = withContext(Dispatchers.IO) {
        try {
            val modelPath = modelManager.getModelPath("fastvlm_05b")
            if (modelPath != null && File(modelPath).exists()) {
                Log.i(TAG, "Loading FastVLM from $modelPath")
                engine = Engine(EngineConfig(
                    modelPath = modelPath,
                    backend = preferredBackend,
                    visionBackend = if (preferredBackend is Backend.CPU) Backend.GPU() else preferredBackend,
                    cacheDir = context.cacheDir.absolutePath
                ))
                engine!!.initialize()
                _isAvailable = true
                Log.i(TAG, "FastVLM loaded successfully")
            } else {
                Log.i(TAG, "FastVLM model not downloaded — vision features disabled")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize FastVLM", e)
            // Retry with CPU-only if GPU fails
            try {
                val modelPath = modelManager.getModelPath("fastvlm_05b") ?: return@withContext
                engine = Engine(EngineConfig(
                    modelPath = modelPath,
                    backend = Backend.CPU(),
                    cacheDir = context.cacheDir.absolutePath
                ))
                engine!!.initialize()
                _isAvailable = true
                Log.i(TAG, "FastVLM loaded (CPU fallback)")
            } catch (e2: Exception) {
                Log.e(TAG, "FastVLM CPU fallback also failed", e2)
                _isAvailable = false
            }
        }
    }

    /**
     * Describe an image using FastVLM.
     * Sends actual image data via Content.ImageFile + Content.Text multimodal API.
     */
    suspend fun describeImage(imagePath: String, userPrompt: String = "Describe this image in detail."): String = withContext(Dispatchers.IO) {
        ensureLoaded()
        val eng =
            engine ?: return@withContext "Vision model not available. Download it from Settings."

        try {
            eng.createConversation(
                ConversationConfig(
                    samplerConfig = SamplerConfig(topK = 40, topP = 0.9, temperature = 0.0)
                )
            ).use { conversation ->
                val message = Contents.of(
                    Content.ImageFile(imagePath),
                    Content.Text(userPrompt)
                )
                val response = conversation.sendMessage(message)
                response.toString().trim()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Image description failed with multimodal API", e)
            try {
                eng.createConversation(
                    ConversationConfig(
                        samplerConfig = SamplerConfig(topK = 40, topP = 0.9, temperature = 0.0)
                    )
                ).use { conversation ->
                    val imageBytes = File(imagePath).readBytes()
                    val message = Contents.of(
                        Content.ImageBytes(imageBytes),
                        Content.Text(userPrompt)
                    )
                    val response = conversation.sendMessage(message)
                    response.toString().trim()
                }
            } catch (e2: Exception) {
                Log.e(TAG, "Image description fallback also failed", e2)
                "I couldn't analyze this image: ${e2.message}"
            }
        }
    }

    fun release() {
        try {
            engine?.close()
        } catch (e: Exception) {
            Log.e(TAG, "Error closing vision engine", e)
        }
        engine = null
        _isAvailable = false
    }
}
