/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.chat

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import xyz.simoneesposito.openassistant.R
import java.io.File
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import xyz.simoneesposito.openassistant.OpenAssistantApp
import xyz.simoneesposito.openassistant.data.ConversationEntity
import xyz.simoneesposito.openassistant.data.toEntity
import xyz.simoneesposito.openassistant.data.toMessage
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as OpenAssistantApp
    private val engine = app.assistantEngine
    val visionEngine = app.visionEngine
    private val speechRecognition = app.speechRecognition
    private val tts = app.textToSpeech
    private val dao = app.database.chatMessageDao()
    private val conversationDao = app.database.conversationDao()

    private val _currentConversationId = MutableStateFlow(UUID.randomUUID().toString())
    val currentConversationId: StateFlow<String> = _currentConversationId.asStateFlow()

    val conversations: StateFlow<List<ConversationEntity>> = conversationDao
        .getAllConversations()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val dbMessages = _currentConversationId
        .flatMapLatest { id ->
            dao.getMessagesByConversation(id)
                .map { entities -> entities.map { it.toMessage() } }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()
    private val messagesMutex = Mutex()

    private val _isProcessing = MutableStateFlow(false)
    val isProcessing: StateFlow<Boolean> = _isProcessing.asStateFlow()

    val isListening = speechRecognition.isListening
    val partialText = speechRecognition.partialText
    val isSpeaking = tts.isSpeaking

    private val _pendingImageUri = MutableStateFlow<Uri?>(null)
    val pendingImageUri: StateFlow<Uri?> = _pendingImageUri.asStateFlow()

    private val _transcribedText = MutableStateFlow("")
    val transcribedText: StateFlow<String> = _transcribedText.asStateFlow()

    init {
        viewModelScope.launch {
            engine.initialize()
        }

        viewModelScope.launch {
            visionEngine.initialize()
        }

        viewModelScope.launch {
            speechRecognition.initModel()
        }

        viewModelScope.launch {
            dbMessages.collect { loaded ->
                messagesMutex.withLock {
                    val currentlyRevealing = _messages.value.any { it.isRevealing }
                    if (!currentlyRevealing) {
                        _messages.value = loaded
                    }
                }
            }
        }

        viewModelScope.launch {
            speechRecognition.speechResults.collect { text ->
                if (text.isNotBlank()) {
                    _transcribedText.value = text
                    speechRecognition.stopListening()
                }
            }
        }
    }

    fun attachImage(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val imageFile = File(app.filesDir, "images/${UUID.randomUUID()}.jpg")
                imageFile.parentFile?.mkdirs()
                app.contentResolver.openInputStream(uri)?.use { inputStream ->
                    imageFile.outputStream().use { out -> inputStream.copyTo(out) }
                }
                _pendingImageUri.value = Uri.fromFile(imageFile)
            } catch (e: Exception) {
                Log.e("ChatViewModel", "Failed to copy image", e)
                _pendingImageUri.value = null
            }
        }
    }

    fun clearAttachment() {
        _pendingImageUri.value = null
    }

    fun clearTranscription() { _transcribedText.value = "" }

    fun attachCameraBitmap(bitmap: Bitmap) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val file = File(
                    getApplication<OpenAssistantApp>().filesDir,
                    "images/${UUID.randomUUID()}.jpg"
                )
                file.parentFile?.mkdirs()
                file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
                _pendingImageUri.value = Uri.fromFile(file)
            } catch (e: Exception) {
                Log.e("ChatViewModel", "Failed to save camera bitmap", e)
            }
        }
    }

    fun sendMessage(text: String, fromMic: Boolean = false) {
        if ((text.isBlank() && _pendingImageUri.value == null) || _isProcessing.value) return

        val conversationId = _currentConversationId.value
        val isFirstMessage = _messages.value.none { it.isUser }

        val imageUri = _pendingImageUri.value
        val imageUriStr = imageUri?.toString()
        _pendingImageUri.value = null

        val userMessage = ChatMessage(text = text, isUser = true, imageUri = imageUriStr)
        _messages.update { current -> current + userMessage }
        _isProcessing.value = true

        viewModelScope.launch {
            if (isFirstMessage) {
                val now = System.currentTimeMillis()
                conversationDao.insert(
                    ConversationEntity(
                        id = conversationId,
                        title = text.take(50).ifBlank { "Image" },
                        createdAt = now,
                        updatedAt = now
                    )
                )
            } else {
                conversationDao.updateTitleAndTime(
                    id = conversationId,
                    title = conversations.value
                        .firstOrNull { it.id == conversationId }?.title ?: "Chat",
                    updatedAt = System.currentTimeMillis()
                )
            }

            dao.insert(userMessage.toEntity(conversationId))

            val processText = if (imageUriStr != null && visionEngine.isAvailable()) {
                val imagePath = imageUri.path ?: imageUriStr
                val description = visionEngine.describeImage(
                    imagePath,
                    text.ifBlank { app.getString(R.string.chat_vision_default_prompt) }
                )
                if (text.isBlank()) description
                else "Image description: $description\n\nUser question: $text"
            } else {
                text
            }

            val result = engine.processMessage(processText)
            val messageId = UUID.randomUUID().toString()
            val assistantMessage = ChatMessage(
                id = messageId,
                text = result.response,
                isUser = false,
                actionType = result.action::class.simpleName
            )

            dao.insert(assistantMessage.toEntity(conversationId))

            _messages.update { current ->
                current + assistantMessage.copy(revealedLength = 0)
            }

            _isProcessing.value = false

            val fullLength = result.response.length
            var revealed = 0
            while (revealed < fullLength) {
                revealed = (revealed + 3).coerceAtMost(fullLength)
                _messages.update { current ->
                    current.map { msg ->
                        if (msg.id == messageId) msg.copy(revealedLength = revealed) else msg
                    }
                }
                delay(15)
            }

            _messages.update { current ->
                current.map { msg ->
                    if (msg.id == messageId) msg.copy(revealedLength = null) else msg
                }
            }

            if (fromMic && tts.isAvailable() && result.response.isNotBlank()) {
                tts.speak(result.response)
            }
        }
    }

    fun startNewConversation() {
        val newId = UUID.randomUUID().toString()
        _currentConversationId.value = newId
        _messages.value = emptyList()
        _pendingImageUri.value = null
        viewModelScope.launch { engine.resetConversation() }
    }

    fun switchConversation(id: String) {
        if (id == _currentConversationId.value) return
        _messages.value = emptyList()
        _pendingImageUri.value = null
        _currentConversationId.value = id
        viewModelScope.launch { engine.resetConversation() }
    }

    fun deleteConversation(id: String) {
        viewModelScope.launch {
            conversationDao.deleteById(id)
            dao.deleteByConversation(id)

            if (id == _currentConversationId.value) {
                startNewConversation()
            }
        }
    }

    fun toggleListening() {
        if (speechRecognition.isListening.value) {
            speechRecognition.stopListening()
        } else {
            speechRecognition.startListening()
        }
    }

    fun stopSpeaking() {
        tts.stop()
    }

    override fun onCleared() {
        super.onCleared()
        speechRecognition.stopListening()
        tts.stop()
    }
}
