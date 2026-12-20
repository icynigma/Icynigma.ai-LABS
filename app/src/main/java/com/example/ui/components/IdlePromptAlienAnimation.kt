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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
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
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

private data class StarSpec(
    val x: Float,
    val y: Float,
    val radius: Float,
    val phaseOffset: Float
)

/**
 * Interactive flying-UFO alien abduction & laser shooting canvas shown above the empty
 * chat prompt input when the user is idle.
 *
 * Features:
 * - A patrolling abductor mothership banking smoothly left/right with a pulsing tractor beam
 *   that lifts miniature targets (critter, crystal pod, mini bot) off the alien horizon into the hull.
 * - An agile interceptor saucer flying a figure-8 dogfight loop with ion trails and shooting
 *   rapid plasma laser bolts with hit sparks across the sky.
 * - Distant parallax scout pod, twinkling starfield, ringed exoplanet, and alien terrain ridge.
 * - Tap or drag anywhere to fire an instant laser blast & mini abduction ring from the nearest UFO.
 *
 * Built strictly with Compose infinite transitions + Animatable bursts so it remains 60fps
 * and idle-safe under Robolectric UI tests.
 */
@Composable
fun IdlePromptAlienAnimation(
    modifier: Modifier = Modifier,
    palette: PromptAnimationPalette? = null,
    statusBadge: String? = null,
    embeddedInInput: Boolean = false
) {
    val glassTokens = LocalIcynigmaGlassTokens.current
    val primaryColor = palette?.primary ?: MaterialTheme.colorScheme.primary
    val secondaryColor = palette?.secondary ?: MaterialTheme.colorScheme.secondary
    val tertiaryColor = palette?.tertiary ?: MaterialTheme.colorScheme.tertiary
    val outlineColor = palette?.outline ?: MaterialTheme.colorScheme.outline
    val surfaceColor = palette?.surface ?: MaterialTheme.colorScheme.surfaceContainerLowest
    val onSurfaceVariantColor = palette?.onSurfaceVariant ?: MaterialTheme.colorScheme.onSurfaceVariant
    val alienGlow = palette?.glow ?: glassTokens.statusPositiveColor
    val isLight = palette?.isLight ?: glassTokens.isLight
    val speed = (palette?.speedMultiplier ?: 1.0f).coerceIn(0.45f, 1.8f)

    val stars = remember {
        listOf(
            StarSpec(0.05f, 0.20f, 1.7f, 0.0f),
            StarSpec(0.12f, 0.60f, 1.3f, 1.1f),
            StarSpec(0.20f, 0.24f, 2.0f, 2.3f),
            StarSpec(0.29f, 0.70f, 1.3f, 0.7f),
            StarSpec(0.37f, 0.16f, 1.7f, 1.9f),
            StarSpec(0.46f, 0.34f, 1.4f, 3.1f),
            StarSpec(0.54f, 0.20f, 2.0f, 0.4f),
            StarSpec(0.62f, 0.62f, 1.4f, 2.7f),
            StarSpec(0.70f, 0.18f, 1.8f, 1.5f),
            StarSpec(0.78f, 0.72f, 1.3f, 0.9f),
            StarSpec(0.86f, 0.26f, 2.1f, 2.1f),
            StarSpec(0.94f, 0.56f, 1.5f, 1.3f)
        )
    }

    val infinite = rememberInfiniteTransition(label = "idle_alien_abduction_shoot")
    // Sweeping flight patrol (0 -> 2PI) for the Abductor Mothership
    val patrolAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = (7_600 / speed).toInt(), easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "mothership_patrol"
    )
    // Agile figure-8 flight path for the Interceptor Shooter saucer
    val fighterAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = (5_200 / speed).toInt(), easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "fighter_flight"
    )
    // Continuous abduction tractor-beam cycle (0 -> 1)
    val abductCycle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = (3_400 / speed).toInt(), easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "abduction_cycle"
    )
    // Rapid laser shooting volley cycle (0 -> 1)
    val laserCycle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = (1_900 / speed).toInt(), easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "laser_volley_cycle"
    )
    // Twinkle & rim-light pulse
    val twinkleOsc by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = (2_400 / speed).toInt(), easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "alien_twinkle"
    )

    val scope = rememberCoroutineScope()
    val blastBurst = remember { Animatable(0f) }
    var blastX by remember { mutableFloatStateOf(0.5f) }
    var blastY by remember { mutableFloatStateOf(0.5f) }
    var hitCount by remember { mutableIntStateOf(0) }
    var hasInteracted by remember { mutableStateOf(false) }

    fun triggerLaserBlast(normX: Float, normY: Float) {
        hasInteracted = true
        blastX = normX.coerceIn(0.06f, 0.94f)
        blastY = normY.coerceIn(0.16f, 0.84f)
        hitCount = (hitCount + 1) % 1000
        scope.launch {
            blastBurst.snapTo(1f)
            blastBurst.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
            )
        }
    }

    val sceneBody: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val w = size.width.coerceAtLeast(1)
                        val h = size.height.coerceAtLeast(1)
                        triggerLaserBlast(offset.x / w, offset.y / h)
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        val w = size.width.coerceAtLeast(1)
                        val h = size.height.coerceAtLeast(1)
                        triggerLaserBlast(change.position.x / w, change.position.y / h)
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                if (w < 48f || h < 28f) return@Canvas

                val scale = (h / 66f).coerceIn(0.76f, 1.25f)
                val horizonY = h * 0.85f
                val blastProgress = blastBurst.value

                // Deep nebula atmosphere gradient tuned for dark & light Liquid Glass themes
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = if (isLight) 0.10f else 0.18f),
                            alienGlow.copy(alpha = if (isLight) 0.06f else 0.11f),
                            tertiaryColor.copy(alpha = if (isLight) 0.11f else 0.18f)
                        )
                    )
                )

                // Twinkling starfield
                stars.forEach { star ->
                    val pulse = 0.35f + 0.65f * ((sin(twinkleOsc + star.phaseOffset) + 1f) * 0.5f)
                    val starColor = when {
                        star.phaseOffset > 2.0f -> tertiaryColor
                        star.phaseOffset > 1.0f -> primaryColor
                        else -> alienGlow
                    }
                    drawCircle(
                        color = starColor.copy(alpha = pulse * (if (glassTokens.isLight) 0.55f else 0.82f)),
                        radius = star.radius * (0.85f + pulse * 0.32f),
                        center = Offset(star.x * w, star.y * h)
                    )
                }

                // Distant ringed exoplanet drifting slowly
                val planetX = w * (0.50f + sin(patrolAngle * 0.5f) * 0.04f)
                val planetY = h * 0.36f
                val planetRadius = minOf(h * 0.22f, 15f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            tertiaryColor.copy(alpha = 0.36f),
                            primaryColor.copy(alpha = 0.18f),
                            Color.Transparent
                        ),
                        center = Offset(planetX - planetRadius * 0.25f, planetY - planetRadius * 0.25f),
                        radius = planetRadius * 1.4f
                    ),
                    radius = planetRadius,
                    center = Offset(planetX, planetY)
                )
                drawOval(
                    color = alienGlow.copy(alpha = 0.30f),
                    topLeft = Offset(planetX - planetRadius * 1.7f, planetY - planetRadius * 0.32f),
                    size = Size(planetRadius * 3.4f, planetRadius * 0.64f),
                    style = Stroke(width = 1.4f)
                )

                // Distant parallax scout pod zipping silently across the upper sky
                val scoutT = (abductCycle + 0.35f) % 1f
                val scoutX = w * (1.06f - scoutT * 1.12f)
                val scoutY = h * (0.20f + sin(scoutT * 4.0 * PI).toFloat() * 0.04f)
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(primaryColor.copy(alpha = 0.38f), Color.Transparent),
                        startX = scoutX + 4f,
                        endX = scoutX + 34f
                    ),
                    start = Offset(scoutX + 4f, scoutY),
                    end = Offset(scoutX + 34f, scoutY),
                    strokeWidth = 1.8f,
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = primaryColor.copy(alpha = 0.62f),
                    radius = 2.4f * scale,
                    center = Offset(scoutX, scoutY)
                )

                // Rolling alien horizon hills
                val ridgePath = Path().apply {
                    moveTo(0f, h)
                    lineTo(0f, horizonY)
                    quadraticTo(w * 0.18f, horizonY - 8f * scale, w * 0.36f, horizonY + 1f)
                    quadraticTo(w * 0.56f, horizonY - 10f * scale, w * 0.74f, horizonY)
                    quadraticTo(w * 0.90f, horizonY - 7f * scale, w, horizonY + 2f)
                    lineTo(w, h)
                    close()
                }
                drawPath(
                    path = ridgePath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            alienGlow.copy(alpha = if (glassTokens.isLight) 0.18f else 0.16f),
                            primaryColor.copy(alpha = if (glassTokens.isLight) 0.10f else 0.22f)
                        ),
                        startY = horizonY - 10f * scale,
                        endY = h
                    )
                )
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, alienGlow.copy(alpha = 0.42f), Color.Transparent)
                    ),
                    start = Offset(w * 0.03f, horizonY),
                    end = Offset(w * 0.97f, horizonY),
                    strokeWidth = 1.2f,
                    cap = StrokeCap.Round
                )

                // --- 1. Flying Abductor Mothership (wide sweeping arc across left-center) ---
                val motherX = w * (0.28f + sin(patrolAngle) * 0.14f)
                val motherY = h * (0.29f + cos(patrolAngle * 2f) * 0.06f)
                val motherTiltDeg = cos(patrolAngle) * 11f
                val motherOrigin = Offset(motherX, motherY)

                // Pulsing tractor beam sweeping straight down to the horizon
                val beamStrength = if (abductCycle < 0.85f) {
                    0.82f + 0.18f * sin(twinkleOsc * 3f)
                } else {
                    (1f - (abductCycle - 0.85f) / 0.15f).coerceIn(0f, 1f)
                }
                val beamHalfSpread = (17f + beamStrength * 5f + blastProgress * 4f) * scale
                drawAbductionTractorBeam(
                    origin = Offset(motherX, motherY + 5f * scale),
                    horizonY = horizonY + 3f,
                    halfSpread = beamHalfSpread,
                    beamPhase = abductCycle,
                    strength = beamStrength,
                    color = alienGlow
                )

                // Abductee floating steadily upward into the mothership hatch
                val liftT = (abductCycle / 0.86f).coerceIn(0f, 1f)
                val easedLift = liftT * liftT * (3f - 2f * liftT)
                val targetY = horizonY - 4f * scale - easedLift * (horizonY - motherY - 10f * scale)
                val targetX = motherX + sin(liftT * 4.0 * PI).toFloat() * (4.5f * scale) * (1f - liftT * 0.6f)
                val targetScale = (1f - easedLift * 0.55f) * scale
                val targetAlpha = if (abductCycle > 0.84f) {
                    ((1f - abductCycle) / 0.16f).coerceIn(0f, 1f)
                } else {
                    1f
                }
                val abducteeKind = ((patrolAngle / PI).toInt()) % 3
                drawAbductee(
                    center = Offset(targetX, targetY),
                    scale = targetScale,
                    tiltDeg = sin(twinkleOsc * 2.4f) * 18f,
                    kind = abducteeKind,
                    glowColor = alienGlow,
                    accentColor = tertiaryColor,
                    alpha = targetAlpha
                )
                // Brief hatch swallow flash when abductee enters hull
                if (abductCycle > 0.82f && abductCycle < 0.96f) {
                    val flash = sin(((abductCycle - 0.82f) / 0.14f) * PI).toFloat()
                    drawCircle(
                        color = alienGlow.copy(alpha = flash * 0.7f),
                        radius = (8f + flash * 8f) * scale,
                        center = Offset(motherX, motherY + 5f * scale)
                    )
                }

                // Ground silhouettes waiting calmly along the ridge outside the beam
                drawAbductee(
                    center = Offset(w * 0.09f, horizonY - 3f * scale),
                    scale = 0.78f * scale,
                    tiltDeg = 0f,
                    kind = 1,
                    glowColor = primaryColor,
                    accentColor = tertiaryColor,
                    alpha = 0.65f
                )
                drawAbductee(
                    center = Offset(w * 0.90f, horizonY - 3f * scale),
                    scale = 0.78f * scale,
                    tiltDeg = 0f,
                    kind = 2,
                    glowColor = alienGlow,
                    accentColor = secondaryColor,
                    alpha = 0.65f
                )

                // --- 2. Agile Flying Interceptor Saucer (figure-8 flight path + shooting lasers!) ---
                val fighterX = w * (0.74f + sin(fighterAngle) * 0.16f)
                val fighterY = h * (0.44f + sin(fighterAngle * 2f) * 0.18f)
                val prevFighterX = w * (0.74f + sin(fighterAngle - 0.24f) * 0.16f)
                val prevFighterY = h * (0.44f + sin((fighterAngle - 0.24f) * 2f) * 0.18f)
                val fighterTiltDeg = cos(fighterAngle) * 16f
                val fighterOrigin = Offset(fighterX, fighterY)

                // Ion flight trail behind the interceptor
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.Transparent, tertiaryColor.copy(alpha = 0.55f)),
                        start = Offset(prevFighterX, prevFighterY),
                        end = fighterOrigin
                    ),
                    start = Offset(prevFighterX, prevFighterY),
                    end = fighterOrigin,
                    strokeWidth = 3.2f * scale,
                    cap = StrokeCap.Round
                )

                // --- 3. Rapid Laser Shooting Exchange between UFOs ---
                // Shot A: Interceptor fires plasma bolt toward Mothership
                val shotAT = laserCycle
                if (shotAT < 0.72f) {
                    val norm = shotAT / 0.72f
                    val start = fighterOrigin
                    val end = Offset(motherX + 12f * scale, motherY + 2f * scale)
                    drawLaserBolt(
                        from = start,
                        to = end,
                        progress = norm,
                        color = secondaryColor,
                        scale = scale
                    )
                } else {
                    // Impact spark burst on shield side of mothership
                    val sparkP = (shotAT - 0.72f) / 0.28f
                    drawLaserImpact(
                        center = Offset(motherX + 12f * scale, motherY + 2f * scale),
                        progress = sparkP,
                        color = secondaryColor,
                        scale = scale
                    )
                }

                // Shot B: Return counter-bolt staggered halfway through the cycle
                val shotBT = (laserCycle + 0.5f) % 1f
                if (shotBT < 0.72f) {
                    val norm = shotBT / 0.72f
                    val start = Offset(motherX + 10f * scale, motherY + 2f * scale)
                    val end = fighterOrigin
                    drawLaserBolt(
                        from = start,
                        to = end,
                        progress = norm,
                        color = alienGlow,
                        scale = scale
                    )
                } else {
                    val sparkP = (shotBT - 0.72f) / 0.28f
                    drawLaserImpact(
                        center = fighterOrigin,
                        progress = sparkP,
                        color = alienGlow,
                        scale = scale
                    )
                }

                // --- 4. Interactive User Tap/Drag Laser Blast ---
                if (blastProgress > 0.01f) {
                    val target = Offset(blastX * w, blastY * h)
                    val distMother = (target - motherOrigin).getDistance()
                    val distFighter = (target - fighterOrigin).getDistance()
                    val shooter = if (distMother <= distFighter) motherOrigin else fighterOrigin
                    val beamColor = if (distMother <= distFighter) alienGlow else secondaryColor

                    // Core laser beam from nearest UFO to tap location
                    drawLine(
                        color = beamColor.copy(alpha = blastProgress * 0.90f),
                        start = shooter,
                        end = target,
                        strokeWidth = (2.6f + blastProgress * 2.8f) * scale,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color.White.copy(alpha = blastProgress * 0.75f),
                        start = shooter,
                        end = target,
                        strokeWidth = 1.2f * scale,
                        cap = StrokeCap.Round
                    )
                    // Expanding blast shockwave + flying sparks
                    drawCircle(
                        color = beamColor.copy(alpha = blastProgress * 0.78f),
                        radius = ((1f - blastProgress) * 32f + 5f) * scale,
                        center = target,
                        style = Stroke(width = 2.2f * scale)
                    )
                    drawLaserImpact(
                        center = target,
                        progress = 1f - blastProgress,
                        color = beamColor,
                        scale = scale * 1.3f
                    )
                }

                // --- 5. Draw both flying saucers on top with banking rotation ---
                val motherFiring = if (shotBT < 0.16f || (blastProgress > 0.2f && blastX < 0.5f)) 1f else 0f
                val fighterFiring = if (shotAT < 0.16f || (blastProgress > 0.2f && blastX >= 0.5f)) 1f else 0f

                drawFlyingUfo(
                    center = motherOrigin,
                    scale = scale * 1.06f,
                    tiltDeg = motherTiltDeg,
                    hullColor = primaryColor,
                    domeColor = alienGlow,
                    lightPhase = twinkleOsc,
                    firingPulse = motherFiring
                )
                drawFlyingUfo(
                    center = fighterOrigin,
                    scale = scale * 0.86f,
                    tiltDeg = fighterTiltDeg,
                    hullColor = tertiaryColor,
                    domeColor = secondaryColor,
                    lightPhase = twinkleOsc + 1.6f,
                    firingPulse = fighterFiring
                )
            }

            // Minimal telemetry pill (top-end when embedded inside the prompt bar)
            Surface(
                color = surfaceColor.copy(alpha = if (embeddedInInput) 0.72f else 0.80f),
                border = BorderStroke(1.dp, outlineColor.copy(alpha = 0.36f)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .align(if (embeddedInInput) Alignment.TopEnd else Alignment.TopCenter)
                    .padding(top = 4.dp, end = if (embeddedInInput) 6.dp else 0.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = if (embeddedInInput) 6.dp else 8.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when {
                            blastBurst.value > 0.25f -> "PEW!"
                            abductCycle > 0.72f -> "BEAMING!"
                            !statusBadge.isNullOrBlank() -> statusBadge
                            else -> "SECTOR 09"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            blastBurst.value > 0.25f -> secondaryColor
                            abductCycle > 0.72f -> alienGlow
                            else -> primaryColor
                        }
                    )
                    if (hitCount > 0) {
                        Text(
                            text = "• $hitCount",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = tertiaryColor
                        )
                    }
                }
            }

            // Subtle idle hint that fades after first interaction (standalone mode only)
            if (!embeddedInInput) {
                AnimatedVisibility(
                    visible = !hasInteracted,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 3.dp)
                ) {
                    Text(
                        text = "Tap or swipe to shoot alien lasers",
                        style = MaterialTheme.typography.labelSmall,
                        color = onSurfaceVariantColor.copy(alpha = 0.72f)
                    )
                }
            }
        }
    }

    if (embeddedInInput) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .semantics {
                    contentDescription = "Interactive alien UFO abduction and laser shooting animation. Hits: $hitCount."
                }
                .testTag("idle_prompt_alien_animation")
        ) {
            sceneBody()
        }
    } else {
        Surface(
            color = surfaceColor,
            border = BorderStroke(1.dp, glassTokens.specularBorderBrush),
            shape = RoundedCornerShape(14.dp),
            modifier = modifier
                .fillMaxWidth()
                .height(72.dp)
                .semantics {
                    contentDescription = "Interactive alien UFO abduction and laser shooting animation. Hits: $hitCount. Tap or drag to shoot plasma blasts."
                }
                .testTag("idle_prompt_alien_animation")
        ) {
            sceneBody()
        }
    }
}

private fun DrawScope.drawAbductionTractorBeam(
    origin: Offset,
    horizonY: Float,
    halfSpread: Float,
    beamPhase: Float,
    strength: Float,
    color: Color
) {
    val cone = Path().apply {
        moveTo(origin.x - 4.5f, origin.y)
        lineTo(origin.x + 4.5f, origin.y)
        lineTo(origin.x + halfSpread, horizonY)
        lineTo(origin.x - halfSpread, horizonY)
        close()
    }
    drawPath(
        path = cone,
        brush = Brush.verticalGradient(
            colors = listOf(
                color.copy(alpha = 0.30f * strength),
                color.copy(alpha = 0.14f * strength),
                Color.Transparent
            ),
            startY = origin.y,
            endY = horizonY
        )
    )

    // Rising anti-gravity energy rings inside the beam cone
    val span = (horizonY - origin.y).coerceAtLeast(1f)
    for (i in 0..2) {
        val ringT = (beamPhase * 2.4f + i / 3f) % 1f
        val y = horizonY - ringT * span
        val widthRatio = 1f - ringT * 0.78f
        val rw = halfSpread * 1.9f * widthRatio
        val rh = 3.5f * widthRatio + 1.2f
        drawOval(
            color = color.copy(alpha = (1f - ringT) * 0.55f * strength),
            topLeft = Offset(origin.x - rw * 0.5f, y - rh * 0.5f),
            size = Size(rw, rh),
            style = Stroke(width = 1.2f)
        )
    }
}

private fun DrawScope.drawAbductee(
    center: Offset,
    scale: Float,
    tiltDeg: Float,
    kind: Int,
    glowColor: Color,
    accentColor: Color,
    alpha: Float
) {
    if (alpha <= 0.02f || scale <= 0.1f) return
    rotate(degrees = tiltDeg, pivot = center) {
        when (kind) {
            0 -> {
                // Tiny glowing alien critter / space creature
                drawCircle(
                    color = glowColor.copy(alpha = alpha * 0.9f),
                    radius = 4.2f * scale,
                    center = center
                )
                drawLine(
                    color = glowColor.copy(alpha = alpha * 0.85f),
                    start = Offset(center.x - 1.8f * scale, center.y - 3.6f * scale),
                    end = Offset(center.x - 3.4f * scale, center.y - 6.8f * scale),
                    strokeWidth = 1.3f * scale,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = glowColor.copy(alpha = alpha * 0.85f),
                    start = Offset(center.x + 1.8f * scale, center.y - 3.6f * scale),
                    end = Offset(center.x + 3.4f * scale, center.y - 6.8f * scale),
                    strokeWidth = 1.3f * scale,
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = Color.Black.copy(alpha = alpha),
                    radius = 0.9f * scale,
                    center = Offset(center.x - 1.5f * scale, center.y - 0.5f * scale)
                )
                drawCircle(
                    color = Color.Black.copy(alpha = alpha),
                    radius = 0.9f * scale,
                    center = Offset(center.x + 1.5f * scale, center.y - 0.5f * scale)
                )
            }
            1 -> {
                // Glowing alien energy crystal crate
                val s = 7.5f * scale
                drawRoundRect(
                    color = accentColor.copy(alpha = alpha * 0.85f),
                    topLeft = Offset(center.x - s * 0.5f, center.y - s * 0.5f),
                    size = Size(s, s),
                    cornerRadius = CornerRadius(1.8f * scale, 1.8f * scale)
                )
                drawCircle(
                    color = Color.White.copy(alpha = alpha * 0.82f),
                    radius = 1.6f * scale,
                    center = center
                )
            }
            else -> {
                // Miniature wandering scout bot
                val w = 8f * scale
                val h = 6f * scale
                drawRoundRect(
                    color = glowColor.copy(alpha = alpha * 0.82f),
                    topLeft = Offset(center.x - w * 0.5f, center.y - h * 0.5f),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(2f * scale, 2f * scale)
                )
                drawCircle(
                    color = Color.White.copy(alpha = alpha * 0.9f),
                    radius = 1.2f * scale,
                    center = Offset(center.x, center.y)
                )
            }
        }
    }
}

private fun DrawScope.drawLaserBolt(
    from: Offset,
    to: Offset,
    progress: Float,
    color: Color,
    scale: Float
) {
    val headT = progress.coerceIn(0f, 1f)
    val tailT = (progress - 0.16f).coerceIn(0f, 1f)
    val head = Offset(from.x + (to.x - from.x) * headT, from.y + (to.y - from.y) * headT)
    val tail = Offset(from.x + (to.x - from.x) * tailT, from.y + (to.y - from.y) * tailT)
    val angle = atan2(to.y - from.y, to.x - from.x)

    // Outer plasma glow streak
    drawLine(
        brush = Brush.linearGradient(
            colors = listOf(Color.Transparent, color.copy(alpha = 0.88f)),
            start = tail,
            end = head
        ),
        start = tail,
        end = head,
        strokeWidth = 4.2f * scale,
        cap = StrokeCap.Round
    )
    // Bright white hot core
    drawLine(
        color = Color.White.copy(alpha = 0.92f),
        start = Offset(head.x - cos(angle) * 6f * scale, head.y - sin(angle) * 6f * scale),
        end = head,
        strokeWidth = 1.8f * scale,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawLaserImpact(
    center: Offset,
    progress: Float,
    color: Color,
    scale: Float
) {
    val p = progress.coerceIn(0f, 1f)
    val alpha = (1f - p).coerceIn(0f, 1f)
    drawCircle(
        color = color.copy(alpha = alpha * 0.65f),
        radius = (3f + p * 14f) * scale,
        center = center,
        style = Stroke(width = 1.8f * scale)
    )
    for (i in 0..5) {
        val angle = (i * (PI / 3.0)) + p * 1.4
        val dist = (4f + p * 18f) * scale
        drawCircle(
            color = if (i % 2 == 0) color.copy(alpha = alpha * 0.95f) else Color.White.copy(alpha = alpha * 0.85f),
            radius = 1.8f * scale,
            center = Offset(
                center.x + (cos(angle) * dist).toFloat(),
                center.y + (sin(angle) * dist).toFloat()
            )
        )
    }
}

private fun DrawScope.drawFlyingUfo(
    center: Offset,
    scale: Float,
    tiltDeg: Float,
    hullColor: Color,
    domeColor: Color,
    lightPhase: Float,
    firingPulse: Float
) {
    rotate(degrees = tiltDeg, pivot = center) {
        val hullW = 30f * scale
        val hullH = 9.5f * scale
        val domeW = 16f * scale
        val domeH = 11f * scale

        if (firingPulse > 0.05f) {
            drawCircle(
                color = domeColor.copy(alpha = firingPulse * 0.30f),
                radius = 19f * scale,
                center = center
            )
        }

        // Translucent cockpit dome with tiny alien pilot
        drawOval(
            color = domeColor.copy(alpha = 0.34f + firingPulse * 0.25f),
            topLeft = Offset(center.x - domeW * 0.5f, center.y - domeH * 0.92f),
            size = Size(domeW, domeH)
        )
        drawOval(
            color = domeColor.copy(alpha = 0.85f),
            topLeft = Offset(center.x - domeW * 0.5f, center.y - domeH * 0.92f),
            size = Size(domeW, domeH),
            style = Stroke(width = 1.3f * scale)
        )
        val alienY = center.y - domeH * 0.36f
        drawCircle(
            color = domeColor.copy(alpha = 0.92f),
            radius = 2.5f * scale,
            center = Offset(center.x, alienY)
        )
        drawCircle(color = Color.Black, radius = 0.8f * scale, center = Offset(center.x - 1f * scale, alienY))
        drawCircle(color = Color.Black, radius = 0.8f * scale, center = Offset(center.x + 1f * scale, alienY))

        // Metallic flying saucer body
        drawOval(
            brush = Brush.verticalGradient(
                colors = listOf(Color.White.copy(alpha = 0.62f), hullColor, hullColor.copy(alpha = 0.72f)),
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
                color = if (i % 2 == 0) domeColor.copy(alpha = blink) else Color.White.copy(alpha = blink * 0.92f),
                radius = (1.5f + firingPulse * 0.6f) * scale,
                center = Offset(lx, ly)
            )
        }
    }
}
