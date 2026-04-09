/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import xyz.simoneesposito.openassistant.R
import com.google.ai.edge.litertlm.Backend
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import xyz.simoneesposito.openassistant.data.AppDatabase
import xyz.simoneesposito.openassistant.engine.AssistantEngine
import xyz.simoneesposito.openassistant.mcp.MCPManager
import xyz.simoneesposito.openassistant.model.ModelDownloadManager
import xyz.simoneesposito.openassistant.routines.RoutineManager
import xyz.simoneesposito.openassistant.settings.AssistantPreferences
import xyz.simoneesposito.openassistant.setup.SetupManager
import xyz.simoneesposito.openassistant.skills.SkillManager
import xyz.simoneesposito.openassistant.vision.VisionEngine
import xyz.simoneesposito.openassistant.voice.SpeechRecognitionManager
import xyz.simoneesposito.openassistant.voice.TextToSpeechManager

class OpenAssistantApp : Application() {

    companion object {
        const val CHANNEL_DOWNLOADS = "downloads"
        const val CHANNEL_ASSISTANT = "assistant"
    }

    val setupManager: SetupManager by lazy { SetupManager(this) }
    val modelDownloadManager: ModelDownloadManager by lazy { ModelDownloadManager(this) }
    val assistantPreferences: AssistantPreferences by lazy { AssistantPreferences(this) }
    val assistantEngine: AssistantEngine by lazy { AssistantEngine(this) }
    val speechRecognition: SpeechRecognitionManager by lazy { SpeechRecognitionManager(this) }
    val textToSpeech: TextToSpeechManager by lazy { TextToSpeechManager(this) }
    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val routineManager: RoutineManager by lazy { RoutineManager(this) }
    val mcpManager: MCPManager by lazy { MCPManager(this) }
    val skillManager: SkillManager by lazy { SkillManager(this) }
    val visionEngine: VisionEngine by lazy { VisionEngine(this) }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()

        val backendName = try {
            runBlocking {
                assistantPreferences.aiBackend.first()
            }
        } catch (_: Exception) { "cpu" }
        val backend = when (backendName) {
            "gpu" -> Backend.GPU()
            "npu" -> Backend.NPU()
            else -> Backend.CPU()
        }
        assistantEngine.preferredBackend = backend
        visionEngine.preferredBackend = backend
        assistantEngine.routineManager = routineManager
        assistantEngine.mcpManager = mcpManager
        assistantEngine.skillManager = skillManager
    }

    private fun createNotificationChannels() {
        val downloadChannel = NotificationChannel(
            CHANNEL_DOWNLOADS,
            "Model Downloads",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_downloads_desc)
        }

        val assistantChannel = NotificationChannel(
            CHANNEL_ASSISTANT,
            "Assistant",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = getString(R.string.notification_channel_assistant_desc)
        }

        val notificationManager = getSystemService(NotificationManager::class.java)
        notificationManager.createNotificationChannel(downloadChannel)
        notificationManager.createNotificationChannel(assistantChannel)
    }

    override fun onTerminate() {
        super.onTerminate()
        runBlocking {
            assistantEngine.release()
        }
        speechRecognition.release()
        textToSpeech.release()
    }
}
