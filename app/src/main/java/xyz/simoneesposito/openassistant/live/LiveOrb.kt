/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.live

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun LiveOrb(
    state: LiveState,
    modifier: Modifier = Modifier,
    size: Dp = 120.dp
) {
    val coreColor by animateColorAsState(
        targetValue = when (state) {
            LiveState.IDLE -> Color(0xFF6B6B6B)
            LiveState.LISTENING -> Color(0xFF8AB4F8)
            LiveState.PROCESSING -> Color(0xFFBB86FC)
            LiveState.SPEAKING -> Color(0xFF81C784)
        },
        animationSpec = tween(400),
        label = "orb_core_color"
    )

    val glowColor by animateColorAsState(
        targetValue = when (state) {
            LiveState.IDLE -> Color(0xFF3A3A3A)
            LiveState.LISTENING -> Color(0xFF1E3A5F)
            LiveState.PROCESSING -> Color(0xFF3D1A6B)
            LiveState.SPEAKING -> Color(0xFF1A3D1E)
        },
        animationSpec = tween(400),
        label = "orb_glow_color"
    )

    val pulseDuration = when (state) {
        LiveState.IDLE -> 0
        LiveState.LISTENING -> 1400
        LiveState.PROCESSING -> 700
        LiveState.SPEAKING -> 1100
    }

    val infiniteTransition = rememberInfiniteTransition(label = "orb_pulse")

    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (state == LiveState.IDLE) 1f else 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (pulseDuration > 0) pulseDuration else 1000,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_scale"
    )

    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = if (state == LiveState.IDLE) 0.35f else 0.75f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (pulseDuration > 0) pulseDuration else 1000,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_glow_alpha"
    )

    val haloSize = size * 1.7f

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(haloSize)
                .scale(if (state != LiveState.IDLE) pulseScale else 1f)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            glowColor.copy(alpha = glowAlpha),
                            glowColor.copy(alpha = glowAlpha * 0.5f),
                            Color.Transparent
                        )
                    ),
                    shape = CircleShape
                )
        )

        Box(
            modifier = Modifier
                .size(size)
                .scale(if (state != LiveState.IDLE) pulseScale * 0.95f else 1f)
                .clip(CircleShape)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            coreColor.copy(alpha = 0.95f),
                            coreColor.copy(alpha = 0.70f)
                        )
                    )
                )
        )
    }
}
