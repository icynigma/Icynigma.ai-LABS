package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Shared gentle breathing curve (0f -> 1f -> 0f) for subtle pulsing neon halos.
 */
@Composable
fun rememberNeonPulseFactor(
    durationMs: Int = 1900,
    label: String = "icynigma_neon_pulse"
): Float {
    val transition = rememberInfiniteTransition(label = label)
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "${label}_factor"
    )
    return pulse
}

/**
 * Subtle layered neon halo rendered behind active route indicators and primary action buttons.
 * Uses pure Compose Canvas rounded-rect layers so it runs smoothly across hardware GPUs
 * and software/Robolectric canvases alike with zero BlurMaskFilter crashes.
 */
fun Modifier.subtleNeonGlow(
    glowColor: Color,
    cornerRadius: Dp = 26.dp,
    enabled: Boolean = true,
    maxSpreadDp: Dp = 7.dp,
    minAlpha: Float = 0.10f,
    maxAlpha: Float = 0.34f,
    durationMs: Int = 1900
): Modifier = if (!enabled) {
    this
} else {
    composed {
        val pulse = rememberNeonPulseFactor(durationMs = durationMs, label = "neon_glow_halo")
        val spreadFactor = 0.55f + (0.45f * pulse)
        val peakAlpha = minAlpha + ((maxAlpha - minAlpha) * pulse)

        this.drawBehind {
            val baseSpread = maxSpreadDp.toPx() * spreadFactor
            val baseRadius = cornerRadius.toPx()

            // Outer ambient veil
            val outerSpread = baseSpread
            drawRoundRect(
                color = glowColor.copy(alpha = peakAlpha * 0.42f),
                topLeft = Offset(-outerSpread, -outerSpread),
                size = Size(size.width + outerSpread * 2f, size.height + outerSpread * 2f),
                cornerRadius = CornerRadius(baseRadius + outerSpread, baseRadius + outerSpread)
            )

            // Mid glow cushion
            val midSpread = baseSpread * 0.58f
            drawRoundRect(
                color = glowColor.copy(alpha = peakAlpha * 0.68f),
                topLeft = Offset(-midSpread, -midSpread),
                size = Size(size.width + midSpread * 2f, size.height + midSpread * 2f),
                cornerRadius = CornerRadius(baseRadius + midSpread, baseRadius + midSpread)
            )

            // Inner neon edge rim
            val innerSpread = baseSpread * 0.24f
            drawRoundRect(
                color = glowColor.copy(alpha = peakAlpha),
                topLeft = Offset(-innerSpread, -innerSpread),
                size = Size(size.width + innerSpread * 2f, size.height + innerSpread * 2f),
                cornerRadius = CornerRadius(baseRadius + innerSpread, baseRadius + innerSpread)
            )
        }
    }
}

/**
 * Compact breathing neon status indicator dot for the active AI route and VPN/mesh badges.
 */
@Composable
fun PulsingNeonDot(
    color: Color,
    size: Dp = 8.dp,
    modifier: Modifier = Modifier
) {
    val pulse = rememberNeonPulseFactor(durationMs = 1750, label = "neon_route_dot")
    Canvas(modifier = modifier.size(size * 2f)) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val coreRadius = (size.toPx() / 2f) * (0.86f + 0.14f * pulse)
        val outerRadius = (this.size.minDimension / 2f) * (0.68f + 0.32f * pulse)
        val outerAlpha = 0.14f + 0.28f * (1f - pulse * 0.35f)

        drawCircle(
            color = color.copy(alpha = outerAlpha),
            radius = outerRadius,
            center = center
        )
        drawCircle(
            color = color.copy(alpha = 0.45f + 0.25f * pulse),
            radius = coreRadius * 1.32f,
            center = center
        )
        drawCircle(
            color = color,
            radius = coreRadius,
            center = center
        )
    }
}
