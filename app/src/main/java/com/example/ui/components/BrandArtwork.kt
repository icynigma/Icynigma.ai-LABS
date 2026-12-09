package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.AvatarSpec
import com.example.domain.CyberAvatars
import com.example.domain.DuplexExpression
import com.example.domain.NigmaLiveState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import androidx.compose.material3.MaterialTheme
import com.example.ui.theme.AbyssalObsidian
import com.example.ui.theme.CryoCyan
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.GraphiteAlloy
import com.example.ui.theme.RogueCrimson
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.UltravioletCore
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class PortraitAnimKey(
    val avatarId: Int,
    val isSelected: Boolean
)

private data class NigmaTransitionKey(
    val liveState: NigmaLiveState,
    val avatarId: Int
)

@Composable
fun IcynigmaLogoMark(
    modifier: Modifier = Modifier.size(32.dp)
) {
    val ringColor = MaterialTheme.colorScheme.tertiary
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(AbyssalObsidian)
            .border(1.2.dp, ringColor.copy(alpha = 0.72f), CircleShape)
            .semantics {
                contentDescription = "Icynigma.ai 3D orbital core emblem"
            },
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_icynigma_logo_icon_1796413830612),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.16f
                    scaleY = 1.16f
                }
        )
    }
}

/**
 * Living 3D Humanized Icynigma.ai Portrait (defaulting to the humanized 3D character image,
 * or rendering a user-evolved AI face PNG from disk) with organic breathing motion, subtle 3D
 * head tilt/nod per [DuplexExpression], natural blink veil, specular sheen, and voice RMS pulse.
 */
@Composable
fun Living3DIcynigmaPortrait(
    liveState: NigmaLiveState,
    rmsLevel: Float,
    stateAccent: Color,
    crestAccent: Color,
    modifier: Modifier = Modifier,
    expression: DuplexExpression = DuplexExpression.NEUTRAL,
    customFacePath: String? = null
) {
    val customBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = customFacePath) {
        value = if (customFacePath.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(customFacePath)
                    if (file.exists() && file.length() > 0L) {
                        BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
                    } else {
                        null
                    }
                }.getOrNull()
            }
        }
    }

    val stateTransition = updateTransition(
        targetState = liveState to expression,
        label = "living_3d_face_transition"
    )
    val tiltDeg by stateTransition.animateFloat(
        transitionSpec = { spring(dampingRatio = 0.68f, stiffness = 240f) },
        label = "face_3d_tilt"
    ) { (_, expr) ->
        when (expr) {
            DuplexExpression.CURIOUS_BROW -> -3.5f
            DuplexExpression.THINKING_GLANCE -> 3.0f
            DuplexExpression.SPEAKING_CADENCE -> -1.0f
            else -> 0f
        }
    }
    val lookX by stateTransition.animateFloat(
        transitionSpec = { spring(dampingRatio = 0.72f, stiffness = 220f) },
        label = "face_3d_pan_x"
    ) { (state, expr) ->
        when {
            expr == DuplexExpression.THINKING_GLANCE -> 6f
            state == NigmaLiveState.THINKING -> 4f
            expr == DuplexExpression.CURIOUS_BROW -> -4f
            else -> 0f
        }
    }

    val infinite = rememberInfiniteTransition(label = "living_3d_face_motion")
    val breathScale by infinite.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.032f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (liveState) {
                    NigmaLiveState.SPEAKING -> 1_100
                    NigmaLiveState.LISTENING -> 1_800
                    NigmaLiveState.THINKING -> 1_500
                    NigmaLiveState.IDLE -> 2_900
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "face_breath_scale"
    )
    val subtleNodY by infinite.animateFloat(
        initialValue = -2.5f,
        targetValue = 2.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (expression == DuplexExpression.ATTENTIVE_NOD ||
                    expression == DuplexExpression.BACKCHANNEL_MHM
                ) 850 else 2_600,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "face_nod_y"
    )
    val blinkVeil by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 3_600
                0f at 0
                0f at 3_250
                0.78f at 3_360
                0f at 3_500
            }
        ),
        label = "face_natural_blink"
    )
    val sheenProgress by infinite.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3_800, easing = LinearEasing)
        ),
        label = "face_holo_sheen"
    )

    val smoothRms by animateFloatAsState(
        targetValue = rmsLevel.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = 400f),
        label = "face_rms_smooth"
    )

    val density = LocalDensity.current
    val cameraDistancePx = with(density) { 12.dp.toPx() }
    val voicePulseScale = if (liveState == NigmaLiveState.SPEAKING) 1f + smoothRms * 0.045f else 1f
    val rotYDeg = lookX * 0.9f

    val themePrimary = MaterialTheme.colorScheme.primary
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        stateAccent.copy(alpha = 0.28f + smoothRms * 0.24f),
                        crestAccent.copy(alpha = 0.14f),
                        AbyssalObsidian
                    )
                )
            )
            .border(
                width = if (liveState == NigmaLiveState.SPEAKING || liveState == NigmaLiveState.LISTENING) 2.5.dp else 1.6.dp,
                brush = Brush.sweepGradient(
                    colors = listOf(stateAccent, crestAccent, themePrimary, stateAccent)
                ),
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        val imageModifier = Modifier
            .fillMaxSize()
            .padding(3.dp)
            .clip(CircleShape)
            .graphicsLayer {
                scaleX = breathScale * voicePulseScale * 1.03f
                scaleY = breathScale * voicePulseScale * 1.03f
                rotationZ = tiltDeg
                rotationY = rotYDeg
                translationX = lookX
                translationY = subtleNodY
                cameraDistance = cameraDistancePx
            }

        val activeCustom = customBitmap
        if (activeCustom != null) {
            Image(
                bitmap = activeCustom,
                contentDescription = "AI self-evolved Icynigma 3D face",
                contentScale = ContentScale.Crop,
                modifier = imageModifier
            )
        } else {
            Image(
                painter = painterResource(id = R.drawable.img_icynigma_face_default_1796413810352),
                contentDescription = "Icynigma.ai humanized 3D living default face",
                contentScale = ContentScale.Crop,
                modifier = imageModifier
            )
        }

        // Subtle 3D rim light, holographic specular sweep, natural blink shimmer & vocal aura
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            if (liveState == NigmaLiveState.SPEAKING || liveState == NigmaLiveState.LISTENING) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Transparent,
                            stateAccent.copy(alpha = 0.18f + smoothRms * 0.34f)
                        )
                    ),
                    radius = w * 0.5f,
                    center = Offset(w / 2f, h / 2f)
                )
            }

            if (liveState != NigmaLiveState.IDLE) {
                val sweepX = w * sheenProgress
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.08f),
                            stateAccent.copy(alpha = 0.12f),
                            Color.Transparent
                        ),
                        start = Offset(sweepX - w * 0.25f, 0f),
                        end = Offset(sweepX + w * 0.25f, h)
                    ),
                    start = Offset(sweepX - w * 0.15f, 0f),
                    end = Offset(sweepX + w * 0.15f, h),
                    strokeWidth = w * 0.18f
                )
            }

            if (blinkVeil > 0.04f) {
                drawOval(
                    color = AbyssalObsidian.copy(alpha = blinkVeil * 0.52f),
                    topLeft = Offset(w * 0.26f, h * 0.34f),
                    size = Size(w * 0.48f, h * 0.11f * blinkVeil)
                )
            }
        }
    }
}


@Composable
fun CyberAvatarPortrait(
    avatarId: Int,
    modifier: Modifier = Modifier.size(48.dp),
    isSelected: Boolean = false
) {
    val spec = CyberAvatars.byId(avatarId)
    val stateTransition = updateTransition(
        targetState = PortraitAnimKey(spec.id, isSelected),
        label = "cyber_avatar_portrait_transition"
    )

    val animatedPrimary by stateTransition.animateColor(
        transitionSpec = { tween(durationMillis = 360) },
        label = "portrait_primary"
    ) { key -> CyberAvatars.byId(key.avatarId).primaryColor }

    val animatedAccent by stateTransition.animateColor(
        transitionSpec = { tween(durationMillis = 360) },
        label = "portrait_accent"
    ) { key -> CyberAvatars.byId(key.avatarId).accentColor }

    val crestScale by stateTransition.animateFloat(
        transitionSpec = { spring(dampingRatio = 0.62f, stiffness = 360f) },
        label = "portrait_crest_scale"
    ) { key -> if (key.isSelected) 1.09f else 0.96f }

    val auraAlpha by stateTransition.animateFloat(
        transitionSpec = { tween(durationMillis = 320) },
        label = "portrait_aura_alpha"
    ) { key -> if (key.isSelected) 0.42f else 0.22f }

    val infinite = rememberInfiniteTransition(label = "portrait_ambient_${spec.id}")
    val ambientAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isSelected) 4_800 else 10_000,
                easing = LinearEasing
            )
        ),
        label = "portrait_sigil_spin"
    )
    val breathePulse by infinite.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isSelected) 1_100 else 2_100,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "portrait_visor_pulse"
    )

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        animatedPrimary.copy(alpha = auraAlpha * breathePulse),
                        GraphiteAlloy,
                        AbyssalObsidian
                    )
                )
            )
            .border(
                width = if (isSelected) 2.dp else 1.2.dp,
                color = animatedPrimary.copy(alpha = if (isSelected) 0.95f else 0.65f),
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .semantics { contentDescription = "${spec.name} cyber avatar" }
        ) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f

            // State-driven animated archetype backplate halo / wings / sigil
            drawAvatarArchetypeCrest(
                specId = spec.id,
                cx = cx,
                cy = cy,
                w = w * crestScale,
                h = h * crestScale,
                primary = animatedPrimary,
                accent = animatedAccent,
                orbitDeg = ambientAngle,
                pulse = breathePulse
            )

            // Stylized obsidian bust shoulders
            val shoulders = Path().apply {
                moveTo(cx - w * 0.34f, h * 0.96f)
                lineTo(cx - w * 0.24f, h * 0.66f)
                lineTo(cx + w * 0.24f, h * 0.66f)
                lineTo(cx + w * 0.34f, h * 0.96f)
                close()
            }
            drawPath(shoulders, color = ElevatedSlate)

            // Stylized head silhouette (angular male vs sleek tapered female)
            val isFemale = spec.gender == "Female"
            val headYOffset = if (isSelected) (breathePulse - 0.86f) * h * 0.08f else 0f
            val headPath = Path().apply {
                moveTo(cx, cy - h * 0.30f + headYOffset)
                lineTo(cx + w * (if (isFemale) 0.20f else 0.22f), cy - h * 0.12f + headYOffset)
                lineTo(cx + w * (if (isFemale) 0.16f else 0.19f), cy + h * 0.14f + headYOffset)
                lineTo(cx, cy + h * 0.27f + headYOffset)
                lineTo(cx - w * (if (isFemale) 0.16f else 0.19f), cy + h * 0.14f + headYOffset)
                lineTo(cx - w * (if (isFemale) 0.20f else 0.22f), cy - h * 0.12f + headYOffset)
                close()
            }
            drawPath(headPath, color = AbyssalObsidian)
            drawPath(headPath, color = animatedPrimary, style = Stroke(width = w * 0.04f))

            // Animated cyber visor / LED eyes
            val eyeH = h * 0.052f * (0.85f + breathePulse * 0.22f)
            drawRoundRect(
                color = animatedPrimary.copy(alpha = breathePulse),
                topLeft = Offset(cx - w * 0.14f, cy - eyeH / 2f - h * 0.03f + headYOffset),
                size = Size(w * 0.11f, eyeH),
                cornerRadius = CornerRadius(4f, 4f)
            )
            drawRoundRect(
                color = animatedAccent.copy(alpha = breathePulse),
                topLeft = Offset(cx + w * 0.03f, cy - eyeH / 2f - h * 0.03f + headYOffset),
                size = Size(w * 0.11f, eyeH),
                cornerRadius = CornerRadius(4f, 4f)
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawAvatarArchetypeCrest(
    specId: Int,
    cx: Float,
    cy: Float,
    w: Float,
    h: Float,
    primary: Color,
    accent: Color,
    orbitDeg: Float,
    pulse: Float
) {
    when (specId) {
        1, 7 -> { // Susanoo storm horns / astral wings (subtle wing flap with pulse)
            val lift = (pulse - 0.72f) * h * 0.12f
            val wingL = Path().apply {
                moveTo(cx - w * 0.12f, cy - h * 0.05f)
                lineTo(cx - w * 0.45f, cy - h * 0.35f - lift)
                lineTo(cx - w * 0.32f, cy + h * 0.08f)
                close()
            }
            val wingR = Path().apply {
                moveTo(cx + w * 0.12f, cy - h * 0.05f)
                lineTo(cx + w * 0.45f, cy - h * 0.35f - lift)
                lineTo(cx + w * 0.32f, cy + h * 0.08f)
                close()
            }
            drawPath(wingL, accent.copy(alpha = 0.55f + 0.25f * pulse))
            drawPath(wingR, accent.copy(alpha = 0.55f + 0.25f * pulse))
        }
        2, 6 -> { // Alien / Void crown arc (gently tilted orbit)
            rotate(degrees = sin(orbitDeg * PI / 180.0).toFloat() * 14f, pivot = Offset(cx, cy)) {
                drawArc(
                    color = primary.copy(alpha = 0.55f + 0.3f * pulse),
                    startAngle = 200f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = Offset(cx - w * 0.36f, cy - h * 0.42f),
                    size = Size(w * 0.72f, h * 0.45f),
                    style = Stroke(width = w * 0.05f, cap = StrokeCap.Round)
                )
            }
        }
        3, 8 -> { // Esoteric / Time sigil rotating ring
            rotate(degrees = orbitDeg, pivot = Offset(cx, cy)) {
                drawCircle(
                    color = accent.copy(alpha = 0.52f),
                    radius = w * 0.39f,
                    center = Offset(cx, cy),
                    style = Stroke(width = w * 0.035f)
                )
                drawCircle(
                    color = primary,
                    radius = w * 0.045f,
                    center = Offset(cx, cy - w * 0.39f)
                )
            }
        }
        else -> { // Tactical / Solar flare rays (slow telemetry spin)
            rotate(degrees = orbitDeg * 0.5f, pivot = Offset(cx, cy)) {
                for (i in 0 until 6) {
                    val angle = (i * 60f) * (PI / 180f)
                    drawLine(
                        color = primary.copy(alpha = 0.35f + 0.35f * pulse),
                        start = Offset(cx + (w * 0.24f * cos(angle)).toFloat(), cy + (h * 0.24f * sin(angle)).toFloat()),
                        end = Offset(cx + (w * 0.42f * cos(angle)).toFloat(), cy + (h * 0.42f * sin(angle)).toFloat()),
                        strokeWidth = w * 0.035f,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

/**
 * State-driven NIGMA-01 live avatar powered by Jetpack Compose updateTransition across
 * both Voice Lifecycle states (IDLE, LISTENING, THINKING, SPEAKING) and the 8 Cyber Aura Identities,
 * showcasing the living 3D humanized Icynigma.ai default face (or AI-evolved custom face).
 */
@Composable
fun Nigma01LiveAvatar(
    liveState: NigmaLiveState,
    rmsLevel: Float,
    modifier: Modifier = Modifier,
    avatarId: Int = 1,
    customFacePath: String? = null
) {
    val avatarSpec: AvatarSpec = CyberAvatars.byId(avatarId)
    val transition = updateTransition(
        targetState = NigmaTransitionKey(liveState, avatarSpec.id),
        label = "nigma_01_state_transition"
    )

    val stateAccent by transition.animateColor(
        transitionSpec = { tween(durationMillis = 420) },
        label = "nigma_state_accent"
    ) { key ->
        when (key.liveState) {
            NigmaLiveState.IDLE -> CyberAvatars.byId(key.avatarId).primaryColor
            NigmaLiveState.LISTENING -> SignalEmerald
            NigmaLiveState.THINKING -> UltravioletCore
            NigmaLiveState.SPEAKING -> RogueCrimson
        }
    }

    val crestAccent by transition.animateColor(
        transitionSpec = { tween(durationMillis = 420) },
        label = "nigma_crest_accent"
    ) { key -> CyberAvatars.byId(key.avatarId).accentColor }

    val haloScale by transition.animateFloat(
        transitionSpec = { spring(dampingRatio = 0.60f, stiffness = 280f) },
        label = "nigma_halo_scale"
    ) { key ->
        when (key.liveState) {
            NigmaLiveState.IDLE -> 1.0f
            NigmaLiveState.LISTENING -> 1.14f
            NigmaLiveState.THINKING -> 1.06f
            NigmaLiveState.SPEAKING -> 1.20f
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "nigma_01_motion")
    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (liveState) {
                    NigmaLiveState.THINKING -> 2_600
                    NigmaLiveState.SPEAKING -> 4_000
                    NigmaLiveState.LISTENING -> 5_200
                    NigmaLiveState.IDLE -> 9_000
                },
                easing = LinearEasing
            )
        ),
        label = "shard_orbit"
    )
    val smoothRms by animateFloatAsState(
        targetValue = rmsLevel.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = 380f),
        label = "smooth_rms"
    )

    val themePrimary = MaterialTheme.colorScheme.primary
    Box(
        modifier = modifier.semantics {
            contentDescription = "NIGMA-01 ${avatarSpec.name} living 3D avatar in ${liveState.name.lowercase()} state"
        },
        contentAlignment = Alignment.Center
    ) {
        // Outer orbital telemetry shards + 24-bar audio-reactive waveform
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h * 0.43f
            val haloRadius = minOf(w, h) * (0.36f * haloScale + smoothRms * 0.06f)

            for (i in 0 until 3) {
                val angleDeg = orbitAngle + i * 120f
                val rad = angleDeg * (PI / 180.0)
                val orbitX = cx + (haloRadius * cos(rad)).toFloat()
                val orbitY = cy + (haloRadius * 0.42f * sin(rad)).toFloat()
                val shardSize = minOf(w, h) * 0.042f
                rotate(degrees = angleDeg, pivot = Offset(orbitX, orbitY)) {
                    val shard = Path().apply {
                        moveTo(orbitX, orbitY - shardSize)
                        lineTo(orbitX + shardSize * 0.85f, orbitY)
                        lineTo(orbitX, orbitY + shardSize)
                        lineTo(orbitX - shardSize * 0.85f, orbitY)
                        close()
                    }
                    drawPath(
                        shard,
                        color = when (i) {
                            0 -> stateAccent
                            1 -> crestAccent
                            else -> themePrimary
                        }
                    )
                }
            }

            // 24-bar audio-reactive waveform below the 3D portrait
            val barCount = 24
            val barAreaWidth = w * 0.76f
            val barStep = barAreaWidth / barCount
            val baseLineY = h * 0.90f
            val startX = cx - barAreaWidth / 2f
            for (i in 0 until barCount) {
                val distFromCenter = kotlin.math.abs(i - (barCount - 1) / 2f) / (barCount / 2f)
                val envelope = (1f - distFromCenter * 0.65f).coerceAtLeast(0.18f)
                val wave = kotlin.math.abs(
                    sin((orbitAngle * 0.07f + i * 0.55f).toDouble())
                ).toFloat()
                val dynamicAmp = when (liveState) {
                    NigmaLiveState.IDLE -> 0.14f + wave * 0.12f
                    NigmaLiveState.THINKING -> 0.25f + wave * 0.35f
                    NigmaLiveState.LISTENING, NigmaLiveState.SPEAKING ->
                        (0.20f + smoothRms * 0.85f * wave)
                }
                val barH = (h * 0.13f) * envelope * dynamicAmp
                val x = startX + i * barStep + barStep * 0.25f
                drawLine(
                    color = if (i % 3 == 0) crestAccent else stateAccent,
                    start = Offset(x, baseLineY - barH / 2f),
                    end = Offset(x, baseLineY + barH / 2f),
                    strokeWidth = (barStep * 0.48f).coerceAtLeast(4f),
                    cap = StrokeCap.Round
                )
            }
        }

        // Centered Living 3D Humanized Face
        Living3DIcynigmaPortrait(
            liveState = liveState,
            rmsLevel = rmsLevel,
            stateAccent = stateAccent,
            crestAccent = crestAccent,
            customFacePath = customFacePath,
            modifier = Modifier
                .padding(bottom = 26.dp)
                .size(204.dp)
        )
    }
}
