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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Shared chrome for rotating idle prompt mini-scenes so every scene supports tap bursts,
 * adaptive mood palettes, status badges, and idle-safe Compose animations.
 */
@Composable
private fun PromptSceneFrame(
    tag: String,
    sceneTitle: String,
    statusBadge: String,
    hintText: String,
    palette: PromptAnimationPalette,
    burstActive: Boolean,
    hitCount: Int,
    hasInteracted: Boolean,
    onTapNormalized: (Float, Float) -> Unit,
    drawScene: DrawScope.() -> Unit,
    embeddedInInput: Boolean = false,
    modifier: Modifier = Modifier
) {
    val content: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val w = size.width.coerceAtLeast(1)
                        val h = size.height.coerceAtLeast(1)
                        onTapNormalized(offset.x / w, offset.y / h)
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize(), onDraw = drawScene)

            Surface(
                color = palette.surface.copy(alpha = if (embeddedInInput) 0.72f else 0.82f),
                border = BorderStroke(1.dp, palette.outline.copy(alpha = 0.36f)),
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
                        text = if (burstActive) "PULSE!" else statusBadge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (burstActive) palette.glow else palette.primary
                    )
                    if (hitCount > 0) {
                        Text(
                            text = "• $hitCount",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.tertiary
                        )
                    }
                }
            }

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
                        text = hintText,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.onSurfaceVariant.copy(alpha = 0.72f)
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
                    contentDescription = "$sceneTitle interactive animation ($statusBadge). Pulses: $hitCount."
                }
                .testTag(tag)
        ) {
            content()
        }
    } else {
        Surface(
            color = palette.surface,
            border = BorderStroke(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(palette.primary.copy(alpha = 0.72f), palette.tertiary.copy(alpha = 0.48f), palette.outline)
                )
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = modifier
                .fillMaxWidth()
                .height(72.dp)
                .semantics {
                    contentDescription = "$sceneTitle interactive animation ($statusBadge). Pulses: $hitCount."
                }
                .testTag(tag)
        ) {
            content()
        }
    }
}

/** Scene 1: Orbital Signal Dish sweeping telemetry packets to orbiting satellites. */
@Composable
fun OrbitalRelayPromptScene(
    palette: PromptAnimationPalette,
    statusBadge: String,
    embeddedInInput: Boolean = false,
    modifier: Modifier = Modifier
) {
    val speed = palette.speedMultiplier.coerceIn(0.4f, 1.8f)
    val infinite = rememberInfiniteTransition(label = "orbital_relay_scene")
    val orbit by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween((5_800 / speed).toInt(), easing = LinearEasing)),
        label = "satellite_orbit"
    )
    val packet by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween((1_800 / speed).toInt(), easing = LinearEasing)),
        label = "relay_packet"
    )
    val scope = rememberCoroutineScope()
    val pulse = remember { Animatable(0f) }
    var tapX by remember { mutableFloatStateOf(0.5f) }
    var tapY by remember { mutableFloatStateOf(0.5f) }
    var hits by remember { mutableIntStateOf(0) }
    var interacted by remember { mutableStateOf(false) }

    PromptSceneFrame(
        tag = "idle_prompt_scene_orbital",
        sceneTitle = "Orbital Signal Relay",
        statusBadge = statusBadge,
        hintText = "Tap to transmit orbital relay ping",
        palette = palette,
        burstActive = pulse.value > 0.25f,
        hitCount = hits,
        hasInteracted = interacted,
        embeddedInInput = embeddedInInput,
        modifier = modifier,
        onTapNormalized = { x, y ->
            interacted = true
            tapX = x
            tapY = y
            hits = (hits + 1) % 1000
            scope.launch {
                pulse.snapTo(1f)
                pulse.animateTo(0f, tween(480, easing = FastOutSlowInEasing))
            }
        },
        drawScene = {
            val w = size.width
            val h = size.height
            drawRect(
                Brush.horizontalGradient(
                    listOf(
                        palette.primary.copy(alpha = if (palette.isLight) 0.08f else 0.14f),
                        palette.glow.copy(alpha = 0.06f),
                        palette.tertiary.copy(alpha = if (palette.isLight) 0.09f else 0.15f)
                    )
                )
            )
            // Orbital rings
            drawOval(
                color = palette.outline.copy(alpha = 0.35f),
                topLeft = Offset(w * 0.12f, h * 0.16f),
                size = Size(w * 0.76f, h * 0.68f),
                style = Stroke(width = 1.2f)
            )
            // Ground dish station
            val dish = Offset(w * 0.50f, h * 0.86f)
            drawArc(
                color = palette.primary,
                startAngle = 200f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(dish.x - 16f, dish.y - 12f),
                size = Size(32f, 22f),
                style = Stroke(width = 2.6f, cap = StrokeCap.Round)
            )
            // Two orbiting satellites
            val satA = Offset(w * (0.50f + cos(orbit) * 0.36f), h * (0.48f + sin(orbit) * 0.30f))
            val satB = Offset(w * (0.50f + cos(orbit + PI.toFloat()) * 0.34f), h * (0.48f + sin(orbit + PI.toFloat()) * 0.28f))
            drawLine(palette.primary.copy(alpha = 0.40f), dish, satA, strokeWidth = 1.4f)
            drawLine(palette.tertiary.copy(alpha = 0.32f), dish, satB, strokeWidth = 1.2f)
            drawLine(palette.glow.copy(alpha = 0.28f), satA, satB, strokeWidth = 1.0f)

            // Moving telemetry packet dots
            val pA = Offset(dish.x + (satA.x - dish.x) * packet, dish.y + (satA.y - dish.y) * packet)
            val pB = Offset(satA.x + (satB.x - satA.x) * packet, satA.y + (satB.y - satA.y) * packet)
            drawCircle(palette.glow, radius = 3.2f, center = pA)
            drawCircle(palette.secondary, radius = 2.6f, center = pB)

            // Satellite bodies
            listOf(satA to palette.primary, satB to palette.tertiary).forEach { (pos, col) ->
                drawRect(col, topLeft = Offset(pos.x - 10f, pos.y - 2.2f), size = Size(20f, 4.4f))
                drawCircle(Color.White.copy(alpha = 0.9f), radius = 2.4f, center = pos)
            }
            if (pulse.value > 0.02f) {
                val target = Offset(tapX * w, tapY * h)
                drawLine(palette.glow.copy(alpha = pulse.value * 0.85f), dish, target, strokeWidth = 2.2f)
                drawCircle(
                    palette.glow.copy(alpha = pulse.value * 0.75f),
                    radius = (1f - pulse.value) * 32f + 4f,
                    center = target,
                    style = Stroke(width = 2f)
                )
            }
        }
    )
}

/** Scene 2: Quantum Core Reactor with rotating orbital lattice & shockwave pulses. */
@Composable
fun QuantumReactorPromptScene(
    palette: PromptAnimationPalette,
    statusBadge: String,
    embeddedInInput: Boolean = false,
    modifier: Modifier = Modifier
) {
    val speed = palette.speedMultiplier.coerceIn(0.4f, 1.8f)
    val infinite = rememberInfiniteTransition(label = "quantum_reactor_scene")
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween((6_400 / speed).toInt(), easing = LinearEasing)),
        label = "reactor_spin"
    )
    val breathe by infinite.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween((1_600 / speed).toInt(), easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "reactor_breathe"
    )
    val scope = rememberCoroutineScope()
    val pulse = remember { Animatable(0f) }
    var hits by remember { mutableIntStateOf(0) }
    var interacted by remember { mutableStateOf(false) }

    PromptSceneFrame(
        tag = "idle_prompt_scene_quantum",
        sceneTitle = "Quantum Core Reactor",
        statusBadge = statusBadge,
        hintText = "Tap to trigger quantum pulse",
        palette = palette,
        burstActive = pulse.value > 0.25f,
        hitCount = hits,
        hasInteracted = interacted,
        embeddedInInput = embeddedInInput,
        modifier = modifier,
        onTapNormalized = { _, _ ->
            interacted = true
            hits = (hits + 1) % 1000
            scope.launch {
                pulse.snapTo(1f)
                pulse.animateTo(0f, tween(520, easing = FastOutSlowInEasing))
            }
        },
        drawScene = {
            val w = size.width
            val h = size.height
            val c = Offset(w * 0.5f, h * 0.52f)
            drawRect(
                Brush.radialGradient(
                    listOf(palette.glow.copy(alpha = 0.20f), palette.primary.copy(alpha = 0.06f), Color.Transparent),
                    center = c,
                    radius = w * 0.48f
                )
            )
            // Three tilted spinning orbital rings + orbiting electrons
            listOf(0f, 60f, -60f).forEachIndexed { idx, tilt ->
                val ringColor = when (idx) {
                    0 -> palette.primary
                    1 -> palette.tertiary
                    else -> palette.secondary
                }
                rotate(degrees = tilt + spin * (if (idx % 2 == 0) 0.5f else -0.4f), pivot = c) {
                    val rw = w * 0.42f * breathe
                    val rh = h * 0.28f
                    drawOval(
                        color = ringColor.copy(alpha = 0.58f),
                        topLeft = Offset(c.x - rw * 0.5f, c.y - rh * 0.5f),
                        size = Size(rw, rh),
                        style = Stroke(width = 1.6f)
                    )
                    val angle = (spin + idx * 120f) * PI / 180.0
                    val ex = c.x + (cos(angle) * rw * 0.5).toFloat()
                    val ey = c.y + (sin(angle) * rh * 0.5).toFloat()
                    drawCircle(ringColor, radius = 3.6f, center = Offset(ex, ey))
                    drawCircle(Color.White.copy(alpha = 0.9f), radius = 1.4f, center = Offset(ex, ey))
                }
            }
            // Reactor nucleus
            val coreR = (8.5f * breathe) + pulse.value * 5f
            drawCircle(palette.glow.copy(alpha = 0.34f), radius = coreR * 1.9f, center = c)
            drawCircle(palette.glow, radius = coreR, center = c)
            drawCircle(Color.White.copy(alpha = 0.9f), radius = coreR * 0.42f, center = c)
            if (pulse.value > 0.02f) {
                drawCircle(
                    color = palette.glow.copy(alpha = pulse.value * 0.8f),
                    radius = (1f - pulse.value) * (w * 0.44f) + 12f,
                    center = c,
                    style = Stroke(width = 2.4f)
                )
            }
        }
    )
}

/** Scene 3: Cyber Asteroid Runner with a darting ship firing pulse bolts at drifting rocks. */
@Composable
fun AsteroidRunnerPromptScene(
    palette: PromptAnimationPalette,
    statusBadge: String,
    embeddedInInput: Boolean = false,
    modifier: Modifier = Modifier
) {
    val speed = palette.speedMultiplier.coerceIn(0.4f, 1.8f)
    val infinite = rememberInfiniteTransition(label = "asteroid_runner_scene")
    val scroll by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween((4_400 / speed).toInt(), easing = LinearEasing)),
        label = "asteroid_scroll"
    )
    val dodge by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween((2_900 / speed).toInt(), easing = LinearEasing)),
        label = "ship_dodge"
    )
    val scope = rememberCoroutineScope()
    val shot = remember { Animatable(0f) }
    var hits by remember { mutableIntStateOf(0) }
    var interacted by remember { mutableStateOf(false) }

    PromptSceneFrame(
        tag = "idle_prompt_scene_asteroid",
        sceneTitle = "Cyber Asteroid Runner",
        statusBadge = statusBadge,
        hintText = "Tap to fire forward cannon",
        palette = palette,
        burstActive = shot.value > 0.25f,
        hitCount = hits,
        hasInteracted = interacted,
        embeddedInInput = embeddedInInput,
        modifier = modifier,
        onTapNormalized = { _, _ ->
            interacted = true
            hits = (hits + 1) % 1000
            scope.launch {
                shot.snapTo(1f)
                shot.animateTo(0f, tween(380, easing = FastOutSlowInEasing))
            }
        },
        drawScene = {
            val w = size.width
            val h = size.height
            drawRect(
                Brush.horizontalGradient(
                    listOf(palette.primary.copy(alpha = 0.14f), Color.Transparent, palette.secondary.copy(alpha = 0.14f))
                )
            )
            // Speed lines
            for (i in 0..5) {
                val lx = ((1f - ((scroll * 1.8f + i * 0.17f) % 1f)) * w)
                val ly = h * (0.16f + (i % 5) * 0.17f)
                drawLine(palette.outline.copy(alpha = 0.35f), Offset(lx, ly), Offset(lx + 24f, ly), strokeWidth = 1.2f)
            }
            // Ship gliding up/down on left
            val ship = Offset(w * 0.14f, h * (0.50f + sin(dodge) * 0.22f))
            val shipPath = Path().apply {
                moveTo(ship.x + 14f, ship.y)
                lineTo(ship.x - 10f, ship.y - 7f)
                lineTo(ship.x - 6f, ship.y)
                lineTo(ship.x - 10f, ship.y + 7f)
                close()
            }
            drawLine(palette.glow.copy(alpha = 0.7f), Offset(ship.x - 24f, ship.y), Offset(ship.x - 8f, ship.y), strokeWidth = 3.2f, cap = StrokeCap.Round)
            drawPath(shipPath, color = palette.primary)
            // Auto pulse bolt
            val boltT = (scroll * 2.5f) % 1f
            val bx = ship.x + 14f + boltT * (w * 0.78f)
            drawLine(palette.glow, Offset(bx - 16f, ship.y), Offset(bx, ship.y), strokeWidth = 2.8f, cap = StrokeCap.Round)
            // Extra user blast beam
            if (shot.value > 0.02f) {
                drawLine(palette.secondary.copy(alpha = shot.value), Offset(ship.x + 14f, ship.y), Offset(w * 0.96f, ship.y), strokeWidth = 4.2f * shot.value)
            }
            // Drifting wireframe asteroids
            listOf(0.0f to 0.28f, 0.33f to 0.68f, 0.67f to 0.42f).forEachIndexed { idx, (offset, ry) ->
                val ax = ((1f - ((scroll + offset) % 1f)) * (w + 40f)) - 20f
                val ay = h * ry
                val r = 8f + (idx % 2) * 3.5f
                rotate(degrees = scroll * 360f * (if (idx % 2 == 0) 1f else -1f), pivot = Offset(ax, ay)) {
                    val poly = Path().apply {
                        for (v in 0..5) {
                            val a = v * (PI / 3.0)
                            val rad = r * (if (v % 2 == 0) 1f else 0.76f)
                            val px = ax + (cos(a) * rad).toFloat()
                            val py = ay + (sin(a) * rad).toFloat()
                            if (v == 0) moveTo(px, py) else lineTo(px, py)
                        }
                        close()
                    }
                    drawPath(poly, color = palette.tertiary.copy(alpha = 0.22f))
                    drawPath(poly, color = palette.tertiary, style = Stroke(width = 1.6f))
                }
            }
        }
    )
}

/** Scene 4: Deep-Space Radar Sonar Sweep lighting up coordinate blips. */
@Composable
fun RadarSonarPromptScene(
    palette: PromptAnimationPalette,
    statusBadge: String,
    embeddedInInput: Boolean = false,
    modifier: Modifier = Modifier
) {
    val speed = palette.speedMultiplier.coerceIn(0.4f, 1.8f)
    val infinite = rememberInfiniteTransition(label = "radar_sonar_scene")
    val sweep by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween((3_400 / speed).toInt(), easing = LinearEasing)),
        label = "radar_sweep"
    )
    val scope = rememberCoroutineScope()
    val ping = remember { Animatable(0f) }
    var pingX by remember { mutableFloatStateOf(0.5f) }
    var pingY by remember { mutableFloatStateOf(0.5f) }
    var hits by remember { mutableIntStateOf(0) }
    var interacted by remember { mutableStateOf(false) }

    val blips = remember {
        listOf(
            Offset(0.28f, 0.34f),
            Offset(0.68f, 0.26f),
            Offset(0.76f, 0.68f),
            Offset(0.36f, 0.72f),
            Offset(0.60f, 0.56f)
        )
    }

    PromptSceneFrame(
        tag = "idle_prompt_scene_radar",
        sceneTitle = "Deep-Space Sonar Radar",
        statusBadge = statusBadge,
        hintText = "Tap anywhere to drop sonar ping",
        palette = palette,
        burstActive = ping.value > 0.25f,
        hitCount = hits,
        hasInteracted = interacted,
        embeddedInInput = embeddedInInput,
        modifier = modifier,
        onTapNormalized = { x, y ->
            interacted = true
            pingX = x
            pingY = y
            hits = (hits + 1) % 1000
            scope.launch {
                ping.snapTo(1f)
                ping.animateTo(0f, tween(580, easing = FastOutSlowInEasing))
            }
        },
        drawScene = {
            val w = size.width
            val h = size.height
            val c = Offset(w * 0.5f, h * 0.5f)
            // Faint tactical coordinate grid
            drawLine(palette.outline.copy(alpha = 0.25f), Offset(0f, c.y), Offset(w, c.y), strokeWidth = 1f)
            drawLine(palette.outline.copy(alpha = 0.25f), Offset(c.x, 0f), Offset(c.x, h), strokeWidth = 1f)
            listOf(0.30f, 0.60f, 0.90f).forEach { f ->
                drawCircle(palette.outline.copy(alpha = 0.32f), radius = h * 0.48f * f, center = c, style = Stroke(width = 1.1f))
            }
            // Rotating radar sweep line + trailing cone
            val armR = w * 0.48f
            val tip = Offset(c.x + cos(sweep) * armR, c.y + sin(sweep) * (h * 0.48f))
            drawLine(palette.glow.copy(alpha = 0.85f), c, tip, strokeWidth = 2.0f, cap = StrokeCap.Round)
            // Signal blips brighten near sweep
            blips.forEach { b ->
                val p = Offset(b.x * w, b.y * h)
                val angle = kotlin.math.atan2((p.y - c.y).toDouble(), (p.x - c.x).toDouble()).toFloat()
                val normDiff = (((sweep - angle) % (2 * PI).toFloat()) + (2 * PI).toFloat()) % (2 * PI).toFloat()
                val intensity = (1f - (normDiff / (PI * 1.4f).toFloat())).coerceIn(0.18f, 1f)
                drawCircle(palette.glow.copy(alpha = intensity * 0.32f), radius = 6.5f * intensity, center = p)
                drawCircle(palette.glow.copy(alpha = intensity), radius = 2.8f, center = p)
            }
            if (ping.value > 0.02f) {
                val target = Offset(pingX * w, pingY * h)
                drawCircle(
                    palette.primary.copy(alpha = ping.value * 0.85f),
                    radius = (1f - ping.value) * 40f + 5f,
                    center = target,
                    style = Stroke(width = 2.2f)
                )
            }
        }
    )
}
