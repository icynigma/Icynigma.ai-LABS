package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalIcynigmaGlassTokens
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private data class StarSpec(
    val x: Float,
    val y: Float,
    val radius: Float,
    val phaseOffset: Float
)

/**
 * Interactive miniature alien UFO plasma-volley canvas displayed across the idle chat prompt bar
 * when the user is not typing. Two hovering saucers drift over a twinkling alien starfield and
 * distant ringed planet, firing a glowing energy orb back and forth. Tapping or dragging spawns
 * a tractor-beam zap pulse, alien plasma ring, and increments the live zap counter.
 * Uses pure Compose infinite transitions + Animatable bursts for smooth 60fps & test idleness.
 */
@Composable
fun IdlePromptAlienAnimation(
    modifier: Modifier = Modifier
) {
    val glassTokens = LocalIcynigmaGlassTokens.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val outlineColor = MaterialTheme.colorScheme.outline
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerLowest
    val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant
    val alienGlow = glassTokens.statusPositiveColor

    val stars = remember {
        listOf(
            StarSpec(0.06f, 0.22f, 1.8f, 0.0f),
            StarSpec(0.14f, 0.68f, 1.4f, 1.1f),
            StarSpec(0.22f, 0.26f, 2.1f, 2.3f),
            StarSpec(0.31f, 0.74f, 1.3f, 0.7f),
            StarSpec(0.39f, 0.18f, 1.7f, 1.9f),
            StarSpec(0.47f, 0.80f, 1.6f, 3.1f),
            StarSpec(0.54f, 0.24f, 2.0f, 0.4f),
            StarSpec(0.63f, 0.66f, 1.5f, 2.7f),
            StarSpec(0.71f, 0.20f, 1.8f, 1.5f),
            StarSpec(0.79f, 0.78f, 1.3f, 0.9f),
            StarSpec(0.86f, 0.28f, 2.2f, 2.1f),
            StarSpec(0.94f, 0.62f, 1.5f, 1.3f)
        )
    }

    val infinite = rememberInfiniteTransition(label = "idle_alien_prompt")
    val volleyPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "alien_volley_phase"
    )
    val hoverOsc by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "alien_ufo_hover"
    )
    val twinkleOsc by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "alien_star_twinkle"
    )

    val scope = rememberCoroutineScope()
    val zapBurst = remember { Animatable(0f) }
    var zapX by remember { mutableFloatStateOf(0.5f) }
    var zapY by remember { mutableFloatStateOf(0.5f) }
    var zapCount by remember { mutableIntStateOf(0) }
    var hasInteracted by remember { mutableStateOf(false) }

    fun triggerAlienZap(normX: Float, normY: Float) {
        hasInteracted = true
        zapX = normX.coerceIn(0.06f, 0.94f)
        zapY = normY.coerceIn(0.16f, 0.84f)
        zapCount = (zapCount + 1) % 1000
        scope.launch {
            zapBurst.snapTo(1f)
            zapBurst.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
            )
        }
    }

    Surface(
        color = surfaceColor,
        border = BorderStroke(1.dp, glassTokens.specularBorderBrush),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .semantics {
                contentDescription = "Interactive alien UFO mini animation. Zaps: $zapCount. Tap or drag to fire tractor beams."
            }
            .testTag("idle_prompt_alien_animation")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val w = size.width.coerceAtLeast(1)
                        val h = size.height.coerceAtLeast(1)
                        triggerAlienZap(offset.x / w, offset.y / h)
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        val w = size.width.coerceAtLeast(1)
                        val h = size.height.coerceAtLeast(1)
                        triggerAlienZap(change.position.x / w, change.position.y / h)
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                if (w < 40f || h < 24f) return@Canvas

                // Nebula gradient sweep tuned for both dark & light Liquid Glass themes
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = if (glassTokens.isLight) 0.10f else 0.16f),
                            alienGlow.copy(alpha = if (glassTokens.isLight) 0.06f else 0.11f),
                            tertiaryColor.copy(alpha = if (glassTokens.isLight) 0.11f else 0.18f)
                        )
                    )
                )

                // Twinkling alien starfield
                stars.forEach { star ->
                    val pulse = (0.35f + 0.65f * ((sin(twinkleOsc + star.phaseOffset) + 1f) * 0.5f))
                    val color = if (star.phaseOffset > 1.8f) tertiaryColor else alienGlow
                    drawCircle(
                        color = color.copy(alpha = pulse * (if (glassTokens.isLight) 0.55f else 0.78f)),
                        radius = star.radius * (0.85f + pulse * 0.35f),
                        center = Offset(star.x * w, star.y * h)
                    )
                }

                // Distant ringed exoplanet drifting slowly near center
                val planetX = w * (0.50f + sin(hoverOsc * 0.5f) * 0.025f)
                val planetY = h * 0.50f
                val planetRadius = minOf(h * 0.27f, 18f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            tertiaryColor.copy(alpha = 0.38f),
                            primaryColor.copy(alpha = 0.22f),
                            Color.Transparent
                        ),
                        center = Offset(planetX - planetRadius * 0.25f, planetY - planetRadius * 0.25f),
                        radius = planetRadius * 1.4f
                    ),
                    radius = planetRadius,
                    center = Offset(planetX, planetY)
                )
                drawOval(
                    color = alienGlow.copy(alpha = 0.34f),
                    topLeft = Offset(planetX - planetRadius * 1.7f, planetY - planetRadius * 0.36f),
                    size = Size(planetRadius * 3.4f, planetRadius * 0.72f),
                    style = Stroke(width = 1.6f)
                )

                // Subtle alien surface horizon grid line
                val horizonY = h * 0.86f
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, alienGlow.copy(alpha = 0.35f), Color.Transparent)
                    ),
                    start = Offset(w * 0.04f, horizonY),
                    end = Offset(w * 0.96f, horizonY),
                    strokeWidth = 1.4f,
                    cap = StrokeCap.Round
                )

                // Left & Right hovering Alien UFOs
                val leftUfoX = w * (0.14f + sin(hoverOsc) * 0.03f)
                val leftUfoY = h * (0.44f + cos(hoverOsc * 1.2f) * 0.08f)
                val rightUfoX = w * (0.86f - sin(hoverOsc + 0.8f) * 0.03f)
                val rightUfoY = h * (0.44f + sin(hoverOsc * 1.1f) * 0.08f)

                val ufoScale = (h / 58f).coerceIn(0.75f, 1.2f)
                val zapProgress = zapBurst.value

                // Tractor beam cones below both UFOs
                drawTractorBeam(
                    origin = Offset(leftUfoX, leftUfoY + 5f * ufoScale),
                    horizonY = horizonY,
                    halfSpread = 16f * ufoScale + zapProgress * 6f,
                    color = alienGlow.copy(alpha = 0.14f + zapProgress * 0.16f)
                )
                drawTractorBeam(
                    origin = Offset(rightUfoX, rightUfoY + 5f * ufoScale),
                    horizonY = horizonY,
                    halfSpread = 16f * ufoScale + zapProgress * 6f,
                    color = tertiaryColor.copy(alpha = 0.14f + zapProgress * 0.16f)
                )

                // Plasma energy orb volleying between the two saucers
                val goingRight = volleyPhase < 0.5f
                val legT = if (goingRight) volleyPhase * 2f else (volleyPhase - 0.5f) * 2f
                val orbT = if (goingRight) legT else 1f - legT
                val orbX = leftUfoX + (rightUfoX - leftUfoX) * orbT
                val orbY = leftUfoY + (rightUfoY - leftUfoY) * orbT - sin(legT * PI.toFloat()) * (h * 0.18f)
                val orbColor = if (goingRight) alienGlow else tertiaryColor

                // Energy arc beam connecting orb trail
                val trailT = (orbT + if (goingRight) -0.14f else 0.14f).coerceIn(0f, 1f)
                val trailX = leftUfoX + (rightUfoX - leftUfoX) * trailT
                val trailY = leftUfoY + (rightUfoY - leftUfoY) * trailT - sin(trailT * PI.toFloat()) * (h * 0.16f)
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.Transparent, orbColor.copy(alpha = 0.65f)),
                        start = Offset(trailX, trailY),
                        end = Offset(orbX, orbY)
                    ),
                    start = Offset(trailX, trailY),
                    end = Offset(orbX, orbY),
                    strokeWidth = 4.2f,
                    cap = StrokeCap.Round
                )

                // Glowing plasma orb
                drawCircle(
                    color = orbColor.copy(alpha = 0.34f),
                    radius = 9.5f * ufoScale,
                    center = Offset(orbX, orbY)
                )
                drawCircle(
                    color = orbColor,
                    radius = 4.6f * ufoScale,
                    center = Offset(orbX, orbY)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.9f),
                    radius = 1.9f * ufoScale,
                    center = Offset(orbX - 1f, orbY - 1f)
                )

                // Interactive tap/drag alien zap beam & expanding shockwave ring
                if (zapProgress > 0.01f) {
                    val target = Offset(zapX * w, zapY * h)
                    val nearestUfo = if (zapX < 0.5f) Offset(leftUfoX, leftUfoY) else Offset(rightUfoX, rightUfoY)
                    val beamColor = if (zapX < 0.5f) alienGlow else tertiaryColor
                    drawLine(
                        color = beamColor.copy(alpha = zapProgress * 0.85f),
                        start = nearestUfo,
                        end = target,
                        strokeWidth = 2.8f + zapProgress * 2.5f,
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = beamColor.copy(alpha = zapProgress * 0.72f),
                        radius = (1f - zapProgress) * 34f + 5f,
                        center = target,
                        style = Stroke(width = 2.2f)
                    )
                    // Orbiting plasma sparkles
                    for (i in 0..5) {
                        val angle = (i * (PI / 3.0)) + (1f - zapProgress) * 2.2
                        val dist = (1f - zapProgress) * 28f + 6f
                        drawCircle(
                            color = beamColor.copy(alpha = zapProgress * 0.9f),
                            radius = 2.2f,
                            center = Offset(
                                target.x + (cos(angle) * dist).toFloat(),
                                target.y + (sin(angle) * dist).toFloat()
                            )
                        )
                    }
                }

                // Draw both alien UFO saucers on top
                val leftPulse = if (minOf(volleyPhase, 1f - volleyPhase) < 0.1f) 1f else 0f
                val rightPulse = if (abs(volleyPhase - 0.5f) < 0.1f) 1f else 0f
                drawAlienUfo(
                    center = Offset(leftUfoX, leftUfoY),
                    scale = ufoScale,
                    tiltDeg = sin(hoverOsc) * 0.12f,
                    hullColor = primaryColor,
                    domeColor = alienGlow,
                    lightPhase = twinkleOsc,
                    firingPulse = maxOf(leftPulse, if (zapX < 0.5f) zapProgress else 0f)
                )
                drawAlienUfo(
                    center = Offset(rightUfoX, rightUfoY),
                    scale = ufoScale,
                    tiltDeg = -sin(hoverOsc + 0.8f) * 0.12f,
                    hullColor = tertiaryColor,
                    domeColor = alienGlow,
                    lightPhase = twinkleOsc + 1.4f,
                    firingPulse = maxOf(rightPulse, if (zapX >= 0.5f) zapProgress else 0f)
                )
            }

            // Minimal top-center alien telemetry pill
            Surface(
                color = surfaceColor.copy(alpha = 0.78f),
                border = BorderStroke(1.dp, outlineColor.copy(alpha = 0.36f)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (zapBurst.value > 0.25f) "ZAP!" else "SECTOR 09",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (zapBurst.value > 0.25f) alienGlow else primaryColor
                    )
                    if (zapCount > 0) {
                        Text(
                            text = "• $zapCount",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = tertiaryColor
                        )
                    }
                }
            }

            // Subtle idle hint that fades after first interaction
            AnimatedVisibility(
                visible = !hasInteracted,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 3.dp)
            ) {
                Text(
                    text = "Tap or swipe to fire alien beam",
                    style = MaterialTheme.typography.labelSmall,
                    color = onSurfaceVariantColor.copy(alpha = 0.72f)
                )
            }
        }
    }
}

private fun DrawScope.drawTractorBeam(
    origin: Offset,
    horizonY: Float,
    halfSpread: Float,
    color: Color
) {
    val beamPath = Path().apply {
        moveTo(origin.x - 4f, origin.y)
        lineTo(origin.x + 4f, origin.y)
        lineTo(origin.x + halfSpread, horizonY)
        lineTo(origin.x - halfSpread, horizonY)
        close()
    }
    drawPath(
        path = beamPath,
        brush = Brush.verticalGradient(
            colors = listOf(color.copy(alpha = color.alpha * 1.4f), Color.Transparent),
            startY = origin.y,
            endY = horizonY
        )
    )
}

private fun DrawScope.drawAlienUfo(
    center: Offset,
    scale: Float,
    tiltDeg: Float,
    hullColor: Color,
    domeColor: Color,
    lightPhase: Float,
    firingPulse: Float
) {
    val hullW = 30f * scale
    val hullH = 9.5f * scale
    val domeW = 16f * scale
    val domeH = 11f * scale

    // Ambient halo when firing
    if (firingPulse > 0.05f) {
        drawCircle(
            color = domeColor.copy(alpha = firingPulse * 0.28f),
            radius = 20f * scale,
            center = center
        )
    }

    // Translucent glass cockpit dome with tiny alien silhouette + glowing eyes
    drawOval(
        color = domeColor.copy(alpha = 0.34f + firingPulse * 0.25f),
        topLeft = Offset(center.x - domeW * 0.5f, center.y - domeH * 0.92f),
        size = Size(domeW, domeH)
    )
    drawOval(
        color = domeColor.copy(alpha = 0.85f),
        topLeft = Offset(center.x - domeW * 0.5f, center.y - domeH * 0.92f),
        size = Size(domeW, domeH),
        style = Stroke(width = 1.4f * scale)
    )
    // Tiny alien head & big slanted eyes inside dome
    val alienY = center.y - domeH * 0.36f + tiltDeg * 4f
    drawCircle(
        color = domeColor.copy(alpha = 0.9f),
        radius = 2.6f * scale,
        center = Offset(center.x, alienY)
    )
    drawCircle(color = Color.Black, radius = 0.8f * scale, center = Offset(center.x - 1f * scale, alienY))
    drawCircle(color = Color.Black, radius = 0.8f * scale, center = Offset(center.x + 1f * scale, alienY))

    // Metallic saucer body
    drawOval(
        brush = Brush.verticalGradient(
            colors = listOf(Color.White.copy(alpha = 0.6f), hullColor, hullColor.copy(alpha = 0.72f)),
            startY = center.y - hullH * 0.5f,
            endY = center.y + hullH * 0.6f
        ),
        topLeft = Offset(center.x - hullW * 0.5f, center.y - hullH * 0.35f),
        size = Size(hullW, hullH)
    )

    // Cycling rim navigation lights
    for (i in -2..2) {
        val lx = center.x + i * (hullW * 0.17f)
        val ly = center.y + hullH * 0.12f
        val blink = 0.35f + 0.65f * ((sin(lightPhase * 2f + i * 1.1f) + 1f) * 0.5f)
        drawCircle(
            color = if (i % 2 == 0) domeColor.copy(alpha = blink) else Color.White.copy(alpha = blink * 0.9f),
            radius = (1.5f + firingPulse * 0.6f) * scale,
            center = Offset(lx, ly)
        )
    }
}
