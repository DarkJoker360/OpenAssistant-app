/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.live

import android.app.Activity
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import xyz.simoneesposito.openassistant.R
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.viewmodel.compose.viewModel

private val BackgroundColor = Color(0xFF0F1318)
private val TextPrimary = Color(0xFFE3E3E3)
private val TextSecondary = Color(0xFFB0B0B0)
private val AccentBlue = Color(0xFF8AB4F8)
private val EndCallRed = Color(0xFFCF6679)
private val DarkSurface = Color(0xFF2A2D33)
private val InterruptOrange = Color(0xFFFF6B35)

@Composable
fun LiveModeScreen(
    onExit: () -> Unit,
    viewModel: LiveModeViewModel = viewModel()
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val liveState by viewModel.state.collectAsState()
    val transcript by viewModel.transcript.collectAsState()
    val partialText by viewModel.partialText.collectAsState()
    val lastResponse by viewModel.lastResponse.collectAsState()
    val isCameraOn by viewModel.isCameraOn.collectAsState()
    val isMuted by viewModel.isMuted.collectAsState()
    val isPaused by viewModel.isPaused.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.startSession()
    }

    DisposableEffect(activity) {
        val win = activity?.window
        val insetsController = win?.let { WindowInsetsControllerCompat(it, it.decorView) }
        val originalSystemBarsBehavior = insetsController?.systemBarsBehavior

        if (win != null && insetsController != null) {
            win.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            WindowCompat.setDecorFitsSystemWindows(win, false)
            insetsController.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        onDispose {
            if (win != null && insetsController != null) {
                win.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                WindowCompat.setDecorFitsSystemWindows(win, true)
                originalSystemBarsBehavior?.let { insetsController.systemBarsBehavior = it }
            }
            viewModel.endSession()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundColor)
            .statusBarsPadding()
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.End
        ) {
            IconButton(onClick = {
                viewModel.endSession()
                onExit()
            }) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_end_live),
                    tint = TextSecondary
                )
            }
        }

        val lastFrameTime = remember { mutableLongStateOf(0L) }
        if (isCameraOn) {
            CameraPreviewView(
                onFrameCaptured = { path ->
                    val now = System.currentTimeMillis()
                    if (now - lastFrameTime.longValue >= 500L) {
                        lastFrameTime.longValue = now
                        viewModel.onFrameCaptured(path)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.4f)
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            LiveOrb(state = liveState)

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = when (liveState) {
                    LiveState.LISTENING -> stringResource(R.string.live_listening)
                    LiveState.PROCESSING -> stringResource(R.string.live_processing)
                    LiveState.SPEAKING -> stringResource(R.string.live_speaking)
                    LiveState.IDLE -> ""
                },
                style = MaterialTheme.typography.titleMedium,
                color = AccentBlue,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(16.dp))

            val displayTranscript = when {
                transcript.isNotBlank() -> transcript
                partialText.isNotBlank() -> partialText
                else -> ""
            }
            if (displayTranscript.isNotBlank()) {
                Text(
                    text = displayTranscript,
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextPrimary.copy(alpha = 0.70f),
                    textAlign = TextAlign.Center
                )
            }

            if (lastResponse.isNotBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = lastResponse,
                    style = MaterialTheme.typography.bodyMedium,
                    color = AccentBlue,
                    textAlign = TextAlign.Center
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 32.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledIconButton(
                onClick = { viewModel.toggleCamera() },
                modifier = Modifier.size(56.dp),
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = if (isCameraOn)
                        AccentBlue.copy(alpha = 0.25f)
                    else
                        DarkSurface
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.CameraAlt,
                    contentDescription = if (isCameraOn) stringResource(R.string.cd_camera_off) else stringResource(R.string.cd_camera_on),
                    tint = if (isCameraOn) AccentBlue else TextSecondary,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(20.dp))

            FilledIconButton(
                onClick = { viewModel.toggleMute() },
                modifier = Modifier.size(56.dp),
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = if (isMuted)
                        EndCallRed.copy(alpha = 0.25f)
                    else
                        DarkSurface
                )
            ) {
                Icon(
                    imageVector = if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                    contentDescription = if (isMuted) stringResource(R.string.cd_unmute) else stringResource(R.string.cd_mute),
                    tint = if (isMuted) EndCallRed else TextSecondary,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(20.dp))

            FilledIconButton(
                onClick = { viewModel.togglePause() },
                modifier = Modifier.size(56.dp),
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = if (isPaused)
                        AccentBlue.copy(alpha = 0.25f)
                    else
                        DarkSurface
                )
            ) {
                Icon(
                    imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    contentDescription = if (isPaused) stringResource(R.string.cd_resume) else stringResource(R.string.cd_pause),
                    tint = if (isPaused) AccentBlue else TextSecondary,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(20.dp))

            val canForceStop = liveState == LiveState.SPEAKING || liveState == LiveState.PROCESSING
            FilledIconButton(
                onClick = { viewModel.forceStopAndListen() },
                enabled = canForceStop,
                modifier = Modifier.size(56.dp),
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = InterruptOrange,
                    disabledContainerColor = DarkSurface
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Stop,
                    contentDescription = stringResource(R.string.cd_stop_ai_listen),
                    tint = if (canForceStop) Color.White else TextSecondary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(20.dp))

            FilledIconButton(
                onClick = {
                    viewModel.endSession()
                    onExit()
                },
                modifier = Modifier.size(56.dp),
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = EndCallRed
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_end_session),
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}
