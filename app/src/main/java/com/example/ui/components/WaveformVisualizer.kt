package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.StudioBorderBright
import kotlin.math.PI
import kotlin.math.sin

/**
 * Interactive waveform visualizer rendered from real extracted PCM WAV amplitudes.
 */
@Composable
fun WaveformVisualizer(
    amplitudes: List<Float>,
    progressFraction: Float,
    modifier: Modifier = Modifier,
    height: Dp = 64.dp,
    onSeek: ((Float) -> Unit)? = null
) {
    val safeProgress = progressFraction.coerceIn(0f, 1f)
    val bars = if (amplitudes.isNotEmpty()) amplitudes else List(56) { 0.12f }

    val gestureModifier = if (onSeek != null) {
        Modifier
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    if (size.width > 0) {
                        onSeek((offset.x / size.width.toFloat()).coerceIn(0f, 1f))
                    }
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    if (size.width > 0) {
                        onSeek((change.position.x / size.width.toFloat()).coerceIn(0f, 1f))
                    }
                }
            }
    } else {
        Modifier
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .semantics { contentDescription = "Audio waveform seek bar" }
            .then(gestureModifier)
    ) {
        val count = bars.size
        if (count == 0) return@Canvas

        val totalWidth = size.width
        val totalHeight = size.height
        val slotWidth = totalWidth / count
        val barWidth = (slotWidth * 0.58f).coerceAtLeast(2.5f)
        val centerY = totalHeight / 2f

        val activeBrush = Brush.horizontalGradient(
            colors = listOf(ElectricViolet, ElectricBlue),
            startX = 0f,
            endX = totalWidth
        )

        bars.forEachIndexed { index, rawAmp ->
            val amp = rawAmp.coerceIn(0.08f, 1f)
            val barHeight = (amp * totalHeight * 0.9f).coerceAtLeast(6f)
            val x = index * slotWidth + (slotWidth - barWidth) / 2f
            val fraction = (index + 0.5f) / count
            val isPlayed = fraction <= safeProgress

            if (isPlayed) {
                drawRoundRect(
                    brush = activeBrush,
                    topLeft = Offset(x, centerY - barHeight / 2f),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            } else {
                drawRoundRect(
                    color = StudioBorderBright.copy(alpha = 0.72f),
                    topLeft = Offset(x, centerY - barHeight / 2f),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            }
        }

        // Playhead indicator
        if (amplitudes.isNotEmpty()) {
            val headX = (safeProgress * totalWidth).coerceIn(2f, totalWidth - 2f)
            drawLine(
                color = Color.White,
                start = Offset(headX, 2f),
                end = Offset(headX, totalHeight - 2f),
                strokeWidth = 3f
            )
            drawCircle(
                color = ElectricBlue,
                radius = 6f,
                center = Offset(headX, centerY)
            )
        }
    }
}

/**
 * Animated studio equalizer shown while real TTS synthesis is actively running.
 */
@Composable
fun LiveEqualizerPulse(
    isActive: Boolean,
    modifier: Modifier = Modifier,
    height: Dp = 24.dp,
    barCount: Int = 12
) {
    val transition = rememberInfiniteTransition(label = "eq_pulse")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "eq_phase"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .semantics { contentDescription = "Synthesis active indicator" }
    ) {
        val slot = size.width / barCount
        val barW = (slot * 0.55f).coerceAtLeast(3f)
        val centerY = size.height / 2f
        val brush = Brush.horizontalGradient(listOf(ElectricViolet, ElectricBlue))

        for (i in 0 until barCount) {
            val wave = if (isActive) {
                (0.28f + 0.65f * ((sin(phase + i * 0.65f) + 1f) / 2f))
            } else {
                0.15f
            }
            val barH = (wave * size.height).coerceAtLeast(4f)
            val x = i * slot + (slot - barW) / 2f
            drawRoundRect(
                brush = brush,
                topLeft = Offset(x, centerY - barH / 2f),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
            )
        }
    }
}
