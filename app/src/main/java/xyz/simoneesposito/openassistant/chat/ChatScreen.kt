/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.chat

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import xyz.simoneesposito.openassistant.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    onNavigateToSettings: () -> Unit,
    onNavigateToLive: () -> Unit = {}
) {
    val context = LocalContext.current
    val messages by viewModel.messages.collectAsState()
    val isProcessing by viewModel.isProcessing.collectAsState()
    val isListening by viewModel.isListening.collectAsState()
    val isSpeaking by viewModel.isSpeaking.collectAsState()
    val partialText by viewModel.partialText.collectAsState()
    val conversations by viewModel.conversations.collectAsState()
    val currentConversationId by viewModel.currentConversationId.collectAsState()
    val pendingImageUri by viewModel.pendingImageUri.collectAsState()
    val transcribedText by viewModel.transcribedText.collectAsState()
    val listState = rememberLazyListState()

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    var showImagePicker by remember { mutableStateOf(false) }
    var fullScreenImageUri by remember { mutableStateOf<String?>(null) }

    // Gallery picker
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { viewModel.attachImage(it) }
    }

    // Camera picker — TakePicturePreview returns a Bitmap directly, no FileProvider needed
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap: Bitmap? ->
        if (bitmap != null) {
            viewModel.attachCameraBitmap(bitmap)
        }
    }

    // Image picker dialog
    if (showImagePicker) {
        AlertDialog(
            onDismissRequest = { showImagePicker = false },
            title = { Text(stringResource(R.string.chat_attach_image_title)) },
            text = {
                Column {
                    TextButton(
                        onClick = {
                            showImagePicker = false
                            cameraLauncher.launch(null)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.chat_take_photo))
                    }
                    TextButton(
                        onClick = {
                            showImagePicker = false
                            galleryLauncher.launch("image/*")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.chat_choose_gallery))
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showImagePicker = false }) { Text(stringResource(R.string.chat_cancel)) }
            }
        )
    }

    // Auto-scroll to bottom
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ConversationDrawer(
                conversations = conversations,
                currentConversationId = currentConversationId,
                onNewChat = {
                    viewModel.startNewConversation()
                    scope.launch { drawerState.close() }
                },
                onSelectConversation = { id ->
                    viewModel.switchConversation(id)
                    scope.launch { drawerState.close() }
                },
                onDeleteConversation = { id ->
                    viewModel.deleteConversation(id)
                },
                onNavigateToSettings = {
                    scope.launch { drawerState.close() }
                    onNavigateToSettings()
                }
            )
        }
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.ime,
            topBar = {
                ChatTopBar(
                    isSpeaking = isSpeaking,
                    onStopSpeaking = { viewModel.stopSpeaking() },
                    onOpenDrawer = { scope.launch { drawerState.open() } }
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                // Messages
                if (messages.isEmpty() && !isListening) {
                    EmptyState(modifier = Modifier.weight(1f))
                } else {
                    MessageList(
                        messages = messages,
                        isProcessing = isProcessing,
                        listState = listState,
                        onImageClick = { uri -> fullScreenImageUri = uri },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Live transcript banner (shown while listening)
                LiveTranscriptBanner(
                    isListening = isListening,
                    partialText = partialText
                )

                // Input bar
                InputBar(
                    onSend = {
                        viewModel.sendMessage(it)
                        viewModel.clearTranscription()
                    },
                    onMicToggle = { viewModel.toggleListening() },
                    isProcessing = isProcessing,
                    isListening = isListening,
                    onAttachImage = {
                        if (viewModel.visionEngine.isAvailable()) {
                            showImagePicker = true
                        } else {
                            @Suppress("LocalContextGetResourceValueCall")
                            Toast.makeText(
                                context,
                                context.getString(R.string.chat_vision_model_required),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    pendingImageUri = pendingImageUri,
                    onRemoveAttachment = { viewModel.clearAttachment() },
                    onNavigateToLive = onNavigateToLive,
                    transcribedText = transcribedText,
                    onTranscriptionConsumed = { viewModel.clearTranscription() }
                )
            }
        }
    }

    // Full-screen image preview dialog
    fullScreenImageUri?.let { uriStr ->
        FullScreenImageDialog(
            uriStr = uriStr,
            onDismiss = { fullScreenImageUri = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatTopBar(
    isSpeaking: Boolean,
    onStopSpeaking: () -> Unit,
    onOpenDrawer: () -> Unit
) {
    CenterAlignedTopAppBar(
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(R.drawable.ic_launcher_foreground),
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.chat_title))
            }
        },
        navigationIcon = {
            IconButton(onClick = onOpenDrawer) {
                Icon(Icons.Rounded.Menu, contentDescription = stringResource(R.string.cd_menu))
            }
        },
        actions = {
            // Stop speaking button
            AnimatedVisibility(visible = isSpeaking) {
                IconButton(onClick = onStopSpeaking) {
                    Icon(
                        Icons.AutoMirrored.Rounded.VolumeOff,
                        stringResource(R.string.cd_stop_speaking),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            scrolledContainerColor = Color.Unspecified,
            navigationIconContentColor = Color.Unspecified,
            titleContentColor = Color.Unspecified,
            actionIconContentColor = Color.Unspecified
        )
    )
}

@Composable
private fun MessageList(
    messages: List<ChatMessage>,
    isProcessing: Boolean,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onImageClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(messages, key = { it.id }) { message ->
            MessageBubble(
                message = message,
                onImageClick = onImageClick
            )
        }
        // Thinking indicator while processing
        if (isProcessing) {
            item(key = "processing_indicator") {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp).padding(vertical = 4.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun LiveTranscriptBanner(
    isListening: Boolean,
    partialText: String
) {
    AnimatedVisibility(
        visible = isListening && partialText.isNotBlank(),
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut()
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
            )
        ) {
            Text(
                text = partialText,
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
private fun FullScreenImageDialog(
    uriStr: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable { onDismiss() }
        ) {
            // Close button top-right
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
            ) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_close),
                    tint = Color.White
                )
            }

            // Image centered (sampled to screen size to avoid OOM)
            val bitmap = remember(uriStr) {
                ImageUtils.decodeSampledBitmap(context, uriStr, maxWidth = 1200, maxHeight = 1200)
            }
            bitmap?.let {
                Image(
                    bitmap = it.asImageBitmap(),
                    contentDescription = stringResource(R.string.cd_full_image),
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.Center),
                    contentScale = ContentScale.Fit
                )
            }
        }
    }
}

@Composable
private fun EmptyState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = null,
            modifier = Modifier.size(120.dp),
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.chat_empty_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.chat_empty_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.chat_empty_examples),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            textAlign = TextAlign.Center
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(message: ChatMessage, onImageClick: (String) -> Unit = {}) {
    val containerWidth = LocalWindowInfo.current.containerSize.width
    val maxWidth = with(LocalDensity.current) { (containerWidth * 0.8f).toDp() }
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    var showCopyMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start
    ) {
        Box {
        Card(
            modifier = Modifier
                .widthIn(max = maxWidth)
                .animateContentSize()
                .combinedClickable(
                    onClick = { },
                    onLongClick = { showCopyMenu = true }
                ),
            shape = RoundedCornerShape(
                topStart = 16.dp, topEnd = 16.dp,
                bottomStart = if (message.isUser) 16.dp else 4.dp,
                bottomEnd = if (message.isUser) 4.dp else 16.dp
            ),
            colors = CardDefaults.cardColors(
                containerColor = if (message.isUser)
                    MaterialTheme.colorScheme.primary
                else
                    MaterialTheme.colorScheme.surfaceContainerHigh
            )
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                // Image thumbnail (if attached)
                message.imageUri?.let { uriStr ->
                    val bitmap = remember(uriStr) {
                        ImageUtils.decodeSampledBitmap(context, uriStr, maxWidth = 400, maxHeight = 400)
                    }
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = stringResource(R.string.cd_attached_image),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 200.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onImageClick(uriStr) },
                            contentScale = ContentScale.Crop
                        )
                        Spacer(Modifier.height(4.dp))
                    }
                }

                if (message.isProcessing) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            message.text,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                } else {
                    val textColor = if (message.isUser)
                        MaterialTheme.colorScheme.onPrimary
                    else
                        MaterialTheme.colorScheme.onSurface
                    MarkdownText(
                        text = message.displayText + if (message.isRevealing) "▌" else "",
                        color = textColor,
                        style = MaterialTheme.typography.bodyMedium
                    )

                    // Show action indicator
                    message.actionType?.let { type ->
                        if (type != "Speak" && type != "Error") {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = actionLabel(type),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
        DropdownMenu(
            expanded = showCopyMenu,
            onDismissRequest = { showCopyMenu = false }
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.chat_copy)) },
                onClick = {
                    clipboardManager.setText(AnnotatedString(message.displayText))
                    showCopyMenu = false
                },
                leadingIcon = {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                }
            )
        }
        }
    }
}

@Composable
private fun actionLabel(actionType: String): String = when (actionType) {
    "ShowMap" -> stringResource(R.string.label_show_map)
    "CreateCalendarEvent" -> stringResource(R.string.label_create_calendar_event)
    "CreateContact" -> stringResource(R.string.label_create_contact)
    "SendEmail" -> stringResource(R.string.label_send_email)
    "MakeCall" -> stringResource(R.string.label_make_call)
    "SendSms" -> stringResource(R.string.label_send_sms)
    "SetFlashlight" -> stringResource(R.string.label_set_flashlight)
    "OpenWifiSettings" -> stringResource(R.string.label_open_wifi_settings)
    "OpenBluetoothSettings" -> stringResource(R.string.label_open_bluetooth_settings)
    "SetAlarm" -> stringResource(R.string.label_set_alarm)
    "SetTimer" -> stringResource(R.string.label_set_timer)
    "OpenApp" -> stringResource(R.string.label_open_app)
    "WebSearch" -> stringResource(R.string.label_web_search)
    "PlayMusic" -> stringResource(R.string.label_play_music)
    "MediaControl" -> stringResource(R.string.label_media_control)
    "SetVolume" -> stringResource(R.string.label_set_volume)
    "SetBrightness" -> stringResource(R.string.label_set_brightness)
    "SetDoNotDisturb" -> stringResource(R.string.label_set_do_not_disturb)
    "SetReminder" -> stringResource(R.string.label_set_reminder)
    "Calculate" -> stringResource(R.string.label_calculate)
    "Weather" -> stringResource(R.string.label_weather)
    "Convert" -> stringResource(R.string.label_convert)
    "ReadNotifications" -> stringResource(R.string.label_read_notifications)
    "RunRoutine" -> stringResource(R.string.label_run_routine)
    "ShowResult" -> stringResource(R.string.label_show_result)
    else -> ""
}

@Composable
private fun InputBar(
    onSend: (String) -> Unit,
    onMicToggle: () -> Unit,
    isProcessing: Boolean,
    isListening: Boolean,
    onAttachImage: () -> Unit,
    pendingImageUri: Uri?,
    onRemoveAttachment: () -> Unit,
    onNavigateToLive: () -> Unit = {},
    transcribedText: String = "",
    onTranscriptionConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    var text by remember { mutableStateOf("") }

    // When transcription arrives, fill the text field
    LaunchedEffect(transcribedText) {
        if (transcribedText.isNotBlank()) {
            text = transcribedText
            onTranscriptionConsumed()
        }
    }

    val hasText = text.isNotBlank()

    // Pulsing scale when listening
    val infiniteTransition = rememberInfiniteTransition(label = "mic_pulse")
    val micScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isListening) 1.1f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mic_scale"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(top = 8.dp, bottom = 16.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 2.dp
        ) {
            Column(modifier = Modifier.padding(4.dp)) {
                // Attachment preview inside the box
                if (pendingImageUri != null) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val bitmap = remember(pendingImageUri) {
                            ImageUtils.decodeSampledBitmap(context, pendingImageUri.toString(), maxWidth = 112, maxHeight = 112)
                        }
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = stringResource(R.string.cd_attached_image),
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Crop
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(
                            onClick = onRemoveAttachment,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_remove),
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Text field
                BasicTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .heightIn(min = 24.dp, max = 120.dp),
                    enabled = !isListening,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (text.isNotBlank() || pendingImageUri != null) {
                                onSend(text)
                                text = ""
                            }
                        }
                    ),
                    decorationBox = { innerTextField ->
                        if (text.isEmpty()) {
                            Text(
                                text = if (isListening) stringResource(R.string.chat_input_listening_hint)
                                else stringResource(R.string.chat_hint),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                        }
                        innerTextField()
                    }
                )

                // Bottom action row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left: Attachment button
                    IconButton(
                        onClick = onAttachImage,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.cd_attach),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.weight(1f))

                    // Right side: Mic + Live OR Send
                    AnimatedVisibility(
                        visible = !hasText,
                        enter = fadeIn() + scaleIn(),
                        exit = fadeOut() + scaleOut()
                    ) {
                        Row {
                            // Mic button
                            IconButton(
                                onClick = onMicToggle,
                                modifier = Modifier
                                    .size(40.dp)
                                    .scale(micScale)
                            ) {
                                Icon(
                                    if (isListening) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                    contentDescription = if (isListening)
                                        stringResource(R.string.cd_mic_stop)
                                    else
                                        stringResource(R.string.cd_mic_start),
                                    tint = if (isListening)
                                        MaterialTheme.colorScheme.error
                                    else
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            // Live mode button
                            IconButton(
                                onClick = onNavigateToLive,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.GraphicEq,
                                    contentDescription = stringResource(R.string.cd_live_mode),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = hasText,
                        enter = fadeIn() + scaleIn(),
                        exit = fadeOut() + scaleOut()
                    ) {
                        FilledIconButton(
                            onClick = {
                                onSend(text)
                                text = ""
                            },
                            enabled = !isProcessing,
                            modifier = Modifier.size(40.dp),
                            shape = CircleShape
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Send,
                                contentDescription = stringResource(R.string.cd_send),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
