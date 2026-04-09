/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.assistant

import android.graphics.Rect
import android.view.ViewTreeObserver
import kotlinx.coroutines.delay
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import xyz.simoneesposito.openassistant.R

@Composable
fun AssistantOverlay(
    onDismiss: () -> Unit,
    onSendMessage: (String) -> Unit,
    onMicToggle: () -> Unit = {},
    onStopListening: () -> Unit = {},
    onLiveMode: () -> Unit = {},
    isListening: Boolean = false,
    isProcessing: Boolean = false,
    partialText: String = "",
    responseText: String? = null,
    onOpenApp: () -> Unit = {}
) {
    var inputText by remember { mutableStateOf("") }
    val hasText = inputText.isNotBlank()

    // Keyboard height detection
    val view = LocalView.current
    var kbHeight by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    DisposableEffect(view) {
        val listener = ViewTreeObserver.OnGlobalLayoutListener {
            val r = Rect()
            view.getWindowVisibleDisplayFrame(r)
            val screenH = view.rootView.height
            val diff = screenH - r.bottom
            kbHeight = if (diff > 200) diff else 0
        }
        view.viewTreeObserver.addOnGlobalLayoutListener(listener)
        onDispose { view.viewTreeObserver.removeOnGlobalLayoutListener(listener) }
    }
    val kbDp = with(density) { kbHeight.toDp() }

    val surfaceColor = MaterialTheme.colorScheme.surfaceContainer
    val pillColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val primaryColor = MaterialTheme.colorScheme.primary
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val dimColor = MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { onDismiss() }
    ) {
        Card(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, bottom = kbDp + 30.dp)
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { },
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = surfaceColor)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(painter = painterResource(R.drawable.ic_launcher_foreground), contentDescription = null, tint = primaryColor, modifier = Modifier.size(32.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.labelLarge, color = onSurfaceColor, modifier = Modifier.weight(1f))
                    Text(
                        stringResource(R.string.overlay_open_app),
                        style = MaterialTheme.typography.labelSmall,
                        color = primaryColor,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onOpenApp() }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Rounded.Close, stringResource(R.string.cd_close), tint = dimColor, modifier = Modifier.size(18.dp).clickable { onDismiss() })
                }

                var revealedResponse by remember { mutableStateOf<String?>(null) }
                LaunchedEffect(responseText) {
                    if (responseText != null) {
                        revealedResponse = ""
                        var i = 0
                        while (i < responseText.length) {
                            i = (i + 3).coerceAtMost(responseText.length)
                            revealedResponse = responseText.substring(0, i)
                            delay(15)
                        }
                        revealedResponse = responseText
                    } else {
                        revealedResponse = null
                    }
                }

                val hasContent = isProcessing || revealedResponse != null || (isListening && partialText.isNotBlank())
                if (hasContent) {
                    Spacer(Modifier.height(10.dp))
                    if (isProcessing) {
                        CircularProgressIndicator(color = primaryColor, modifier = Modifier.align(Alignment.CenterHorizontally).size(22.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.height(6.dp))
                    }
                    val displayText = when {
                        isListening && partialText.isNotBlank() -> partialText
                        revealedResponse != null -> revealedResponse!! + if (revealedResponse != responseText) "▌" else ""
                        isProcessing -> stringResource(R.string.overlay_processing)
                        else -> ""
                    }
                    if (displayText.isNotBlank()) {
                        Text(displayText, style = MaterialTheme.typography.bodyMedium, color = onSurfaceColor, modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp))
                    }
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(pillColor, RoundedCornerShape(24.dp))
                        .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicTextField(
                        value = inputText,
                        onValueChange = { newText: String ->
                            if (newText.isNotEmpty() && isListening) onStopListening()
                            inputText = newText
                        },
                        modifier = Modifier.weight(1f).padding(vertical = 8.dp),
                        enabled = !isProcessing,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = onSurfaceColor),
                        cursorBrush = SolidColor(primaryColor),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (inputText.isNotBlank()) { onSendMessage(inputText); inputText = "" }
                            }
                        ),
                        decorationBox = { innerTextField ->
                            if (inputText.isEmpty()) {
                                Text(stringResource(R.string.overlay_ask_placeholder), color = dimColor, style = MaterialTheme.typography.bodyMedium)
                            }
                            innerTextField()
                        }
                    )

                    if (hasText) {
                        IconButton(onClick = { onSendMessage(inputText); inputText = "" }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.AutoMirrored.Rounded.Send, stringResource(R.string.cd_send), tint = primaryColor, modifier = Modifier.size(18.dp))
                        }
                    } else {
                        IconButton(onClick = onMicToggle, modifier = Modifier.size(36.dp)) {
                            Icon(
                                if (isListening) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                stringResource(if (isListening) R.string.cd_mic_stop else R.string.cd_mic_start),
                                tint = if (isListening) primaryColor else onSurfaceColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Box(
                            modifier = Modifier.size(32.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest).clickable { onLiveMode() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.GraphicEq, stringResource(R.string.cd_live_mode), tint = onSurfaceColor, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(4.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun SetupRequiredOverlay(
    onOpenApp: () -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.4f))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { onDismiss() }
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp)
                .align(Alignment.Center),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier.padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    Icons.Rounded.Warning,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.primary
                )

                Spacer(Modifier.height(16.dp))

                Text(
                    stringResource(R.string.overlay_setup_needed),
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    stringResource(R.string.overlay_setup_message),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(24.dp))

                Button(
                    onClick = onOpenApp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.overlay_open_app))
                }
            }
        }
    }
}
