/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.assistant

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.service.voice.VoiceInteractionSession
import android.util.Log
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.flow.MutableStateFlow
import android.view.View
import android.view.WindowManager
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import xyz.simoneesposito.openassistant.MainActivity
import xyz.simoneesposito.openassistant.OpenAssistantApp
import xyz.simoneesposito.openassistant.ui.theme.OpenAssistantTheme

class OpenAssistantSession(context: Context) : VoiceInteractionSession(context),
    LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

    companion object {
        private const val TAG = "OASession"
        private const val EXTRA_NAVIGATE_TO = "navigate_to"
        private const val NAV_TARGET_LIVE = "live"
    }

    private val app = context.applicationContext as OpenAssistantApp
    private val sessionScope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateRegistryController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry
    override val viewModelStore: ViewModelStore get() = store

    init {
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
    }

    private val showCount = MutableStateFlow(0)

    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        Log.i(TAG, "Assistant overlay shown")

        sessionScope.coroutineContext.cancelChildren()
        app.speechRecognition.stopListening()
        app.textToSpeech.stop()

        showCount.value++

        sessionScope.launch { app.assistantEngine.initialize() }
        sessionScope.launch {
            app.speechRecognition.initModel()
            if (app.speechRecognition.isModelReady.value) {
                app.speechRecognition.startListening()
            }
        }
    }

    override fun onCreateContentView(): View {
        Log.i(TAG, "Creating overlay content view")

        window?.window?.let { w ->
            @Suppress("DEPRECATION")
            w.setSoftInputMode(
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN
            )
            androidx.core.view.WindowCompat.setDecorFitsSystemWindows(w, false)
        }

        return ComposeView(context).apply {
            setViewTreeLifecycleOwner(this@OpenAssistantSession)
            setViewTreeViewModelStoreOwner(this@OpenAssistantSession)
            setViewTreeSavedStateRegistryOwner(this@OpenAssistantSession)

            setContent {
                OpenAssistantTheme(dynamicColor = true) {
                    if (!app.setupManager.isModelsDownloaded) {
                        SetupRequiredOverlay(
                            onOpenApp = {
                                val intent = Intent(context, MainActivity::class.java).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(intent)
                                hide()
                            },
                            onDismiss = { hide() }
                        )
                    } else {
                        val sessionKey by showCount.collectAsState()
                        key(sessionKey) {
                            val isListening by app.speechRecognition.isListening.collectAsState()
                            val partialText by app.speechRecognition.partialText.collectAsState()
                            val isModelReady by app.speechRecognition.isModelReady.collectAsState()
                            var isProcessing by remember { mutableStateOf(false) }
                            var responseText by remember { mutableStateOf<String?>(null) }
                            val isSpeaking by app.textToSpeech.isSpeaking.collectAsState()

                            LaunchedEffect(isModelReady, isProcessing, isSpeaking) {
                                if (isModelReady && !isListening && !isProcessing && !isSpeaking) {
                                    app.speechRecognition.startListening()
                                }
                            }

                            LaunchedEffect(isSpeaking) {
                                if (!isSpeaking && !isProcessing && isModelReady && !isListening) {
                                    app.speechRecognition.startListening()
                                }
                            }

                            LaunchedEffect(Unit) {
                                app.speechRecognition.speechResults.collect { text ->
                                    if (text.isNotBlank()) {
                                        app.speechRecognition.stopListening()
                                        isProcessing = true
                                        responseText = null
                                        sessionScope.launch {
                                            val result = app.assistantEngine.processMessage(text)
                                            responseText = result.response
                                            if (app.textToSpeech.isAvailable() && result.response.isNotBlank()) {
                                                app.textToSpeech.speak(result.response)
                                            }
                                            isProcessing = false
                                        }
                                    }
                                }
                            }

                            AssistantOverlay(
                                onDismiss = { hide() },
                                onOpenApp = {
                                    val intent = Intent(context, MainActivity::class.java).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    context.startActivity(intent)
                                    hide()
                                },
                                onSendMessage = { message ->
                                    if (app.speechRecognition.isListening.value) {
                                        app.speechRecognition.stopListening()
                                    }
                                    isProcessing = true
                                    responseText = null
                                    sessionScope.launch {
                                        val result = app.assistantEngine.processMessage(message)
                                        responseText = result.response
                                        isProcessing = false
                                    }
                                },
                                onMicToggle = {
                                    if (isListening) {
                                        app.speechRecognition.stopListening()
                                    } else if (!isProcessing && !isSpeaking) {
                                        app.speechRecognition.startListening()
                                    }
                                },
                                onStopListening = {
                                    app.speechRecognition.stopListening()
                                },
                                onLiveMode = {
                                    val intent = Intent(context, MainActivity::class.java).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        putExtra(EXTRA_NAVIGATE_TO, NAV_TARGET_LIVE)
                                    }
                                    context.startActivity(intent)
                                    hide()
                                },
                                isListening = isListening,
                                isProcessing = isProcessing,
                                partialText = partialText,
                                responseText = responseText
                            )
                        }
                    }
                }
            }
        }
    }

    private var displayWidth = 0
    private var displayHeight = 0

    override fun onComputeInsets(outInsets: Insets) {
        super.onComputeInsets(outInsets)
        if (displayWidth == 0) {
            val metrics = context.resources.displayMetrics
            displayWidth = metrics.widthPixels
            displayHeight = metrics.heightPixels
        }
        outInsets.contentInsets.set(0, 0, displayWidth, displayHeight)
        outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_REGION
        outInsets.touchableRegion.set(0, 0, displayWidth, displayHeight)
    }

    override fun onHide() {
        super.onHide()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        app.speechRecognition.stopListening()
        app.textToSpeech.stop()
        sessionScope.coroutineContext.cancelChildren()
        Log.i(TAG, "Assistant overlay hidden")
    }

    override fun onDestroy() {
        super.onDestroy()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        app.speechRecognition.release()
        app.textToSpeech.release()
        runBlocking { app.assistantEngine.release() }
        app.visionEngine.release()
        store.clear()
        sessionScope.cancel()
    }
}
