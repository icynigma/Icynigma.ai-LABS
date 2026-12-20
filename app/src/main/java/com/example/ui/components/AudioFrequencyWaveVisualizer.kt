package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.NigmaLiveState
import com.example.ui.theme.LocalIcynigmaGlassTokens
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Real-time reactive audio frequency wave & symmetrical spectrum canvas for LiveView
 * (both turn-based Voice Stage and full-duplex Face-to-Face Live) and voice recording states.
 *
 * Driven purely by Compose infinite transitions + spring-smoothed RMS energy so it stays
 * fluid at 60fps across all 4 Liquid Glass 3D themes and remains idle-safe in Robolectric UI tests.
 */
@Composable
fun AudioFrequencyWaveVisualizer(
    liveState: NigmaLiveState,
    rmsLevel: Float,
    modifier: Modifier = Modifier,
    isRecordingActive: Boolean = liveState == NigmaLiveState.LISTENING,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    secondaryAccentColor: Color = MaterialTheme.colorScheme.tertiary
) {
    val glassTokens = LocalIcynigmaGlassTokens.current
    val surfaceColor = glassTokens.panelContainerColor
    val surfaceLowest = MaterialTheme.colorScheme.surfaceContainerLowest
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val outlineColor = MaterialTheme.colorScheme.outline

    val targetAccent = when (liveState) {
        NigmaLiveState.IDLE -> if (isRecordingActive) glassTokens.statusPositiveColor else accentColor
        NigmaLiveState.LISTENING -> glassTokens.statusPositiveColor
        NigmaLiveState.THINKING -> glassTokens.statusWarningColor
        NigmaLiveState.SPEAKING -> MaterialTheme.colorScheme.secondary
    }
    val activeAccent by animateColorAsState(
        targetValue = targetAccent,
        animationSpec = tween(durationMillis = 280),
        label = "audio_wave_accent"
    )
    val secondaryGlow by animateColorAsState(
        targetValue = when (liveState) {
            NigmaLiveState.LISTENING -> accentColor
            NigmaLiveState.SPEAKING -> secondaryAccentColor
            NigmaLiveState.THINKING -> accentColor
            NigmaLiveState.IDLE -> secondaryAccentColor
        },
        animationSpec = tween(durationMillis = 320),
        label = "audio_wave_secondary"
    )

    val clampedRms = rmsLevel.coerceIn(0f, 1f)
    val targetEnergy = when (liveState) {
        NigmaLiveState.IDLE -> if (isRecordingActive) (0.20f + clampedRms * 0.80f) else clampedRms.coerceAtLeast(0.08f)
        NigmaLiveState.LISTENING -> (0.24f + clampedRms * 0.76f).coerceIn(0.24f, 1f)
        NigmaLiveState.THINKING -> (0.34f + clampedRms * 0.36f).coerceIn(0.30f, 0.75f)
        NigmaLiveState.SPEAKING -> (0.38f + clampedRms * 0.62f).coerceIn(0.38f, 1f)
    }

    val smoothEnergy by animateFloatAsState(
        targetValue = targetEnergy,
        animationSpec = spring(
            dampingRatio = 0.68f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "audio_wave_energy"
    )
    val smoothRms by animateFloatAsState(
        targetValue = clampedRms,
        animationSpec = spring(
            dampingRatio = 0.75f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "audio_wave_rms"
    )

    val infinite = rememberInfiniteTransition(label = "audio_frequency_wave")
    val primaryPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (liveState) {
                    NigmaLiveState.SPEAKING -> 1_350
                    NigmaLiveState.LISTENING -> 1_650
                    NigmaLiveState.THINKING -> 2_100
                    NigmaLiveState.IDLE -> 3_800
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "audio_wave_primary_phase"
    )
    val secondaryPhase by infinite.animateFloat(
        initialValue = (2.0 * PI).toFloat(),
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (liveState) {
                    NigmaLiveState.SPEAKING -> 1_900
                    NigmaLiveState.LISTENING -> 2_300
                    NigmaLiveState.THINKING -> 2_800
                    NigmaLiveState.IDLE -> 4_900
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "audio_wave_secondary_phase"
    )
    val pulseDot by infinite.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 780, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "audio_wave_pulse_dot"
    )

    val isLive = liveState != NigmaLiveState.IDLE || isRecordingActive
    val statusLabel = when {
        liveState == NigmaLiveState.LISTENING -> "LIVE MIC"
        liveState == NigmaLiveState.SPEAKING -> "VOICE OUTPUT"
        liveState == NigmaLiveState.THINKING -> "PROCESSING"
        isRecordingActive -> "MIC READY"
        else -> "STANDBY"
    }
    val levelPercent = (smoothRms * 100f).roundToInt().coerceIn(0, 100)
    val dbLabel = if (isLive && smoothRms > 0.03f) {
        val db = (20.0 * log10(smoothRms.toDouble())).coerceIn(-36.0, 0.0)
        "${String.format(Locale.US, "%.1f", db)} dB"
    } else if (isLive) {
        "-36.0 dB"
    } else {
        "QUIET"
    }

    val borderBrush = if (isLive) {
        Brush.linearGradient(
            colors = listOf(
                activeAccent.copy(alpha = 0.85f),
                secondaryGlow.copy(alpha = 0.45f),
                outlineColor.copy(alpha = 0.55f)
            )
        )
    } else {
        glassTokens.specularBorderBrush
    }

    Surface(
        color = surfaceColor,
        border = BorderStroke(1.dp, borderBrush),
        shadowElevation = if (glassTokens.isLight) 4.dp else 2.dp,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = "Audio frequency wave visualizer: $statusLabel, level $levelPercent percent"
            }
            .testTag("audio_frequency_wave_canvas")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            surfaceColor,
                            surfaceLowest.copy(alpha = if (glassTokens.isLight) 0.55f else 0.72f)
                        )
                    )
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Compact live telemetry header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(activeAccent.copy(alpha = if (isLive) pulseDot else 0.45f))
                    )
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isLive) activeAccent else onSurfaceVariant
                    )
                }

                Text(
                    text = if (isLive) "$levelPercent% • $dbLabel" else dbLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace
                    ),
                    color = if (isLive) onSurfaceColor else onSurfaceVariant
                )
            }

            // Layered harmonic wave + symmetrical frequency spectrum canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(78.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                surfaceLowest.copy(alpha = if (glassTokens.isLight) 0.45f else 0.55f),
                                activeAccent.copy(alpha = if (isLive) 0.08f else 0.03f),
                                surfaceLowest.copy(alpha = if (glassTokens.isLight) 0.45f else 0.55f)
                            )
                        )
                    )
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawReactiveAudioFrequencyScene(
                        liveState = liveState,
                        energy = smoothEnergy,
                        primaryPhase = primaryPhase,
                        secondaryPhase = secondaryPhase,
                        primaryColor = activeAccent,
                        secondaryColor = secondaryGlow,
                        gridColor = outlineColor.copy(alpha = if (glassTokens.isLight) 0.30f else 0.24f),
                        highlightColor = onSurfaceColor.copy(alpha = if (glassTokens.isLight) 0.28f else 0.42f),
                        isLight = glassTokens.isLight
                    )
                }
            }
        }
    }
}

/**
 * Compact inline reactive wave strip for voice recording / active call action docks.
 */
@Composable
fun VoiceRecordingWaveStrip(
    liveState: NigmaLiveState,
    rmsLevel: Float,
    modifier: Modifier = Modifier,
    barCount: Int = 18
) {
    val glassTokens = LocalIcynigmaGlassTokens.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val accentColor = when (liveState) {
        NigmaLiveState.LISTENING -> glassTokens.statusPositiveColor
        NigmaLiveState.SPEAKING -> MaterialTheme.colorScheme.secondary
        NigmaLiveState.THINKING -> glassTokens.statusWarningColor
        NigmaLiveState.IDLE -> primaryColor
    }
    val smoothEnergy by animateFloatAsState(
        targetValue = (0.20f + rmsLevel.coerceIn(0f, 1f) * 0.80f),
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
        label = "strip_smooth_energy"
    )
    val infinite = rememberInfiniteTransition(label = "voice_strip_wave")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_150, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "strip_wave_phase"
    )

    val labelText = when (liveState) {
        NigmaLiveState.LISTENING -> "Recording"
        NigmaLiveState.SPEAKING -> "Speaking"
        NigmaLiveState.THINKING -> "Thinking"
        NigmaLiveState.IDLE -> "Ready"
    }

    Surface(
        color = accentColor.copy(alpha = if (glassTokens.isLight) 0.12f else 0.15f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
            .height(32.dp)
            .semantics {
                contentDescription = "Voice activity indicator: $labelText"
            }
            .testTag("voice_recording_wave_strip")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Canvas(
                modifier = Modifier
                    .size(width = 76.dp, height = 18.dp)
            ) {
                val count = barCount.coerceAtLeast(8)
                val step = size.width / count
                val barW = (step * 0.56f).coerceAtLeast(1.8f)
                val centerY = size.height / 2f
                val maxHalfH = size.height * 0.46f

                for (i in 0 until count) {
                    val norm = i.toFloat() / (count - 1).coerceAtLeast(1)
                    val envelope = sin(norm * PI).toFloat().coerceAtLeast(0.18f)
                    val osc = 0.5f + 0.5f * sin((phase + i * 0.62f).toDouble()).toFloat()
                    val halfH = (maxHalfH * envelope * smoothEnergy * (0.35f + 0.65f * osc))
                        .coerceIn(1.5f, maxHalfH)
                    val x = i * step + (step - barW) / 2f
                    drawRoundRect(
                        color = if (i % 2 == 0) accentColor else primaryColor,
                        topLeft = Offset(x, centerY - halfH),
                        size = Size(barW, halfH * 2f),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                    )
                }
            }

            Text(
                text = labelText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = accentColor
            )
        }
    }
}

private fun DrawScope.drawReactiveAudioFrequencyScene(
    liveState: NigmaLiveState,
    energy: Float,
    primaryPhase: Float,
    secondaryPhase: Float,
    primaryColor: Color,
    secondaryColor: Color,
    gridColor: Color,
    highlightColor: Color,
    isLight: Boolean
) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return
    val centerY = h * 0.5f

    // Subtle ambient center radial energy aura
    val auraRadius = (w * 0.34f).coerceAtLeast(h * 0.85f) * (0.72f + energy * 0.42f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                primaryColor.copy(alpha = (0.06f + energy * 0.16f).coerceIn(0f, 0.24f)),
                secondaryColor.copy(alpha = (0.03f + energy * 0.08f).coerceIn(0f, 0.12f)),
                Color.Transparent
            ),
            center = Offset(w * 0.5f, centerY),
            radius = auraRadius
        ),
        radius = auraRadius,
        center = Offset(w * 0.5f, centerY)
    )

    // Subtle reference gridlines
    val gridTop = h * 0.22f
    val gridBottom = h * 0.78f
    drawLine(
        color = gridColor.copy(alpha = gridColor.alpha * 0.65f),
        start = Offset(0f, gridTop),
        end = Offset(w, gridTop),
        strokeWidth = 1f
    )
    drawLine(
        color = gridColor,
        start = Offset(0f, centerY),
        end = Offset(w, centerY),
        strokeWidth = 1.2f
    )
    drawLine(
        color = gridColor.copy(alpha = gridColor.alpha * 0.65f),
        start = Offset(0f, gridBottom),
        end = Offset(w, gridBottom),
        strokeWidth = 1f
    )

    // Symmetrical center-mirrored frequency spectrum bars (32 bands)
    val barCount = 32
    val horizontalInset = w * 0.03f
    val usableW = (w - horizontalInset * 2f).coerceAtLeast(1f)
    val slotW = usableW / barCount
    val barW = (slotW * 0.54f).coerceAtLeast(2.2f)
    val maxBarHalfH = h * 0.40f

    val freqFactor = when (liveState) {
        NigmaLiveState.SPEAKING -> 0.58f
        NigmaLiveState.LISTENING -> 0.46f
        NigmaLiveState.THINKING -> 0.72f
        NigmaLiveState.IDLE -> 0.32f
    }

    for (i in 0 until barCount) {
        val t = i.toFloat() / (barCount - 1).coerceAtLeast(1)
        val distFromCenter = abs(t - 0.5f) * 2f
        // Realistic speech formant envelope (stronger low-mid energy near center, soft tapered edges)
        val formant = (1f - distFromCenter * distFromCenter * 0.82f).coerceAtLeast(0.16f)
        val waveA = 0.5f + 0.5f * sin((primaryPhase * 2f + i * freqFactor).toDouble()).toFloat()
        val waveB = 0.5f + 0.5f * sin((secondaryPhase * 1.5f - i * (freqFactor * 0.68f)).toDouble()).toFloat()
        val combined = waveA * 0.64f + waveB * 0.36f
        val barHalfH = (maxBarHalfH * formant * energy * (0.28f + 0.72f * combined))
            .coerceIn(2.0f, maxBarHalfH)
        val x = horizontalInset + i * slotW + (slotW - barW) / 2f

        val barBrush = Brush.verticalGradient(
            colors = listOf(
                secondaryColor.copy(alpha = if (isLight) 0.52f else 0.62f),
                primaryColor.copy(alpha = if (isLight) 0.72f else 0.82f),
                secondaryColor.copy(alpha = if (isLight) 0.52f else 0.62f)
            ),
            startY = centerY - barHalfH,
            endY = centerY + barHalfH
        )
        drawRoundRect(
            brush = barBrush,
            topLeft = Offset(x, centerY - barHalfH),
            size = Size(barW, barHalfH * 2f),
            cornerRadius = CornerRadius(barW / 2f, barW / 2f)
        )

        // Subtle floating peak caps during active vocal energy
        if (energy > 0.22f && barHalfH > maxBarHalfH * 0.24f) {
            val peakGap = 3.5f
            val peakRadius = (barW * 0.36f).coerceIn(1.2f, 2.4f)
            val topPeakY = (centerY - barHalfH - peakGap).coerceAtLeast(peakRadius + 1f)
            val bottomPeakY = (centerY + barHalfH + peakGap).coerceAtMost(h - peakRadius - 1f)
            drawCircle(
                color = highlightColor,
                radius = peakRadius,
                center = Offset(x + barW / 2f, topPeakY)
            )
            drawCircle(
                color = highlightColor.copy(alpha = highlightColor.alpha * 0.72f),
                radius = peakRadius,
                center = Offset(x + barW / 2f, bottomPeakY)
            )
        }
    }

    // Layered smooth harmonic sine waves with Hann edge tapering
    val waveCyclesPrimary = when (liveState) {
        NigmaLiveState.SPEAKING -> 3.4f
        NigmaLiveState.LISTENING -> 2.8f
        NigmaLiveState.THINKING -> 4.2f
        NigmaLiveState.IDLE -> 1.9f
    }
    val maxWaveAmp = h * 0.42f * energy

    drawHarmonicWave(
        centerY = centerY,
        amplitude = maxWaveAmp,
        cycles = waveCyclesPrimary,
        phase = primaryPhase,
        strokeColor = primaryColor,
        strokeWidth = 3.0f,
        fillBrush = Brush.verticalGradient(
            colors = listOf(
                primaryColor.copy(alpha = if (isLight) 0.16f else 0.22f),
                Color.Transparent
            ),
            startY = centerY - maxWaveAmp,
            endY = centerY + maxWaveAmp
        )
    )
    drawHarmonicWave(
        centerY = centerY,
        amplitude = maxWaveAmp * 0.72f,
        cycles = waveCyclesPrimary * 1.65f,
        phase = secondaryPhase + 0.9f,
        strokeColor = secondaryColor.copy(alpha = 0.85f),
        strokeWidth = 2.0f,
        fillBrush = null
    )
    drawHarmonicWave(
        centerY = centerY,
        amplitude = maxWaveAmp * 0.46f,
        cycles = waveCyclesPrimary * 2.45f,
        phase = primaryPhase * 2f - 0.6f,
        strokeColor = highlightColor.copy(alpha = (highlightColor.alpha + 0.22f).coerceAtMost(0.85f)),
        strokeWidth = 1.35f,
        fillBrush = null
    )
}

private fun DrawScope.drawHarmonicWave(
    centerY: Float,
    amplitude: Float,
    cycles: Float,
    phase: Float,
    strokeColor: Color,
    strokeWidth: Float,
    fillBrush: Brush?
) {
    val w = size.width
    val segments = 64
    val stepX = w / segments
    val linePath = Path()
    val fillPath = if (fillBrush != null) Path() else null

    for (i in 0..segments) {
        val t = i.toFloat() / segments
        val x = i * stepX
        // Smooth Hann window keeps both edges pinned cleanly to the baseline
        val window = sin(t * PI).toFloat()
        val envelope = window * window
        val yOffset = sin((t * cycles * 2.0 * PI + phase).toDouble()).toFloat() * amplitude * envelope
        val y = centerY + yOffset

        if (i == 0) {
            linePath.moveTo(x, y)
            fillPath?.moveTo(x, centerY)
            fillPath?.lineTo(x, y)
        } else {
            linePath.lineTo(x, y)
            fillPath?.lineTo(x, y)
        }
    }

    if (fillPath != null && fillBrush != null) {
        fillPath.lineTo(w, centerY)
        fillPath.close()
        drawPath(path = fillPath, brush = fillBrush)
    }

    drawPath(
        path = linePath,
        color = strokeColor,
        style = Stroke(
            width = strokeWidth,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
}
