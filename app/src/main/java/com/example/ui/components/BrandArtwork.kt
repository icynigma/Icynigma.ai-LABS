package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
 * Expressive 3D Anime-Inspired Living Companion Portrait (Nuance AI Labs MIAI style):
 * renders a dimensional anime character face with active camera eye contact,
 * dual specular iris catchlights, natural eyelid blinking, cheek blush, head tilt/nod,
 * RMS voice lip-sync, or a user-evolved custom 3D portrait from disk.
 */
@Composable
fun Living3DIcynigmaPortrait(
    liveState: NigmaLiveState,
    rmsLevel: Float,
    stateAccent: Color,
    crestAccent: Color,
    modifier: Modifier = Modifier,
    expression: DuplexExpression = DuplexExpression.NEUTRAL,
    customFacePath: String? = null,
    isCameraEnabled: Boolean = false
) {
    var matrixBurstTrigger by remember { mutableIntStateOf(0) }
    val matrixBurstProgress = remember { Animatable(0f) }
    LaunchedEffect(matrixBurstTrigger) {
        if (matrixBurstTrigger > 0) {
            matrixBurstProgress.snapTo(0f)
            matrixBurstProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1200, easing = FastOutSlowInEasing)
            )
            matrixBurstProgress.snapTo(0f)
        }
    }
    val isMatrixBurstActive = matrixBurstProgress.value > 0f && matrixBurstProgress.value < 1f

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
        targetState = Triple(liveState, expression, isCameraEnabled),
        label = "living_3d_face_transition"
    )
    val tiltDeg by stateTransition.animateFloat(
        transitionSpec = { spring(dampingRatio = 0.68f, stiffness = 240f) },
        label = "face_3d_tilt"
    ) { (_, expr, cam) ->
        when {
            expr == DuplexExpression.CURIOUS_BROW -> -3.5f
            cam && expr == DuplexExpression.ATTENTIVE_NOD -> -1.5f
            expr == DuplexExpression.THINKING_GLANCE -> 3.0f
            expr == DuplexExpression.SPEAKING_CADENCE -> -1.0f
            else -> 0f
        }
    }
    val lookX by stateTransition.animateFloat(
        transitionSpec = { spring(dampingRatio = 0.72f, stiffness = 220f) },
        label = "face_3d_pan_x"
    ) { (state, expr, cam) ->
        when {
            cam && (state == NigmaLiveState.LISTENING || state == NigmaLiveState.SPEAKING) -> 0f
            expr == DuplexExpression.THINKING_GLANCE -> 5f
            state == NigmaLiveState.THINKING -> 3.5f
            expr == DuplexExpression.CURIOUS_BROW -> -3.5f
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
        initialValue = -2.2f,
        targetValue = 2.2f,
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
                0f at 3_240
                0.92f at 3_350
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
        animationSpec = spring(stiffness = 420f),
        label = "face_rms_smooth"
    )

    val density = LocalDensity.current
    val cameraDistancePx = with(density) { 12.dp.toPx() }
    val voicePulseScale = if (liveState == NigmaLiveState.SPEAKING) 1f + smoothRms * 0.045f else 1f
    val rotYDeg = lookX * 0.85f
    val themePrimary = MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier
            .clip(CircleShape)
            .clickable { matrixBurstTrigger += 1 }
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        stateAccent.copy(alpha = 0.28f + smoothRms * 0.24f),
                        crestAccent.copy(alpha = 0.16f),
                        AbyssalObsidian
                    )
                )
            )
            .border(
                width = if (liveState == NigmaLiveState.SPEAKING || isCameraEnabled) 2.6.dp else 1.6.dp,
                brush = Brush.sweepGradient(
                    colors = listOf(stateAccent, crestAccent, themePrimary, stateAccent)
                ),
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        val activeCustom = customBitmap
        if (activeCustom != null) {
            Image(
                bitmap = activeCustom,
                contentDescription = "Evolved 3D companion face",
                contentScale = ContentScale.Crop,
                modifier = Modifier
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
            )
        } else {
            // Expressive 3D Anime-Inspired Companion Avatar with Active Eye Contact & Lip-Sync
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
                    .clip(CircleShape)
                    .graphicsLayer {
                        scaleX = breathScale * voicePulseScale
                        scaleY = breathScale * voicePulseScale
                        rotationZ = tiltDeg
                        rotationY = rotYDeg
                        translationX = lookX
                        translationY = subtleNodY
                        cameraDistance = cameraDistancePx
                    }
                    .semantics {
                        contentDescription = if (isCameraEnabled) {
                            "Icynigma 3D anime avatar looking back at you"
                        } else {
                            "Icynigma 3D anime avatar"
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                val cx = w * 0.5f
                val cy = h * 0.52f

                // Atmospheric studio halo behind anime hair & shoulders
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            stateAccent.copy(alpha = 0.42f),
                            crestAccent.copy(alpha = 0.24f),
                            Color(0xFF0A1022)
                        ),
                        center = Offset(cx, cy * 0.85f),
                        radius = w * 0.58f
                    )
                )

                // Back anime hair silhouette (glossy obsidian-indigo gradient)
                val backHair = Path().apply {
                    moveTo(cx - w * 0.38f, h * 0.92f)
                    cubicTo(cx - w * 0.44f, h * 0.52f, cx - w * 0.40f, h * 0.14f, cx, h * 0.10f)
                    cubicTo(cx + w * 0.40f, h * 0.14f, cx + w * 0.44f, h * 0.52f, cx + w * 0.38f, h * 0.92f)
                    close()
                }
                drawPath(
                    backHair,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF1F2B4D), Color(0xFF12182E), Color(0xFF0B0E1D))
                    )
                )

                // Shoulders & sleek 3D collar jacket
                val shoulders = Path().apply {
                    moveTo(cx - w * 0.36f, h)
                    cubicTo(cx - w * 0.28f, h * 0.78f, cx - w * 0.14f, h * 0.74f, cx, h * 0.78f)
                    cubicTo(cx + w * 0.14f, h * 0.74f, cx + w * 0.28f, h * 0.78f, cx + w * 0.36f, h)
                    close()
                }
                drawPath(
                    shoulders,
                    brush = Brush.verticalGradient(listOf(stateAccent.copy(alpha = 0.48f), Color(0xFF131B32)))
                )
                drawPath(shoulders, color = stateAccent.copy(alpha = 0.65f), style = Stroke(width = 2.4f))

                // Soft neck shadow
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(Color(0xFFD9A693), Color(0xFFF3C6B6))),
                    topLeft = Offset(cx - w * 0.08f, cy + h * 0.15f),
                    size = Size(w * 0.16f, h * 0.14f),
                    cornerRadius = CornerRadius(14f, 14f)
                )

                // 3D Anime Head / Face contour (cel-shaded soft peach glow)
                val facePath = Path().apply {
                    moveTo(cx, cy - h * 0.28f)
                    cubicTo(cx + w * 0.26f, cy - h * 0.28f, cx + w * 0.25f, cy + h * 0.04f, cx + w * 0.17f, cy + h * 0.16f)
                    cubicTo(cx + w * 0.10f, cy + h * 0.23f, cx + w * 0.04f, cy + h * 0.24f, cx, cy + h * 0.24f)
                    cubicTo(cx - w * 0.04f, cy + h * 0.24f, cx - w * 0.10f, cy + h * 0.23f, cx - w * 0.17f, cy + h * 0.16f)
                    cubicTo(cx - w * 0.25f, cy + h * 0.04f, cx - w * 0.26f, cy - h * 0.28f, cx, cy - h * 0.28f)
                    close()
                }
                drawPath(
                    facePath,
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFFEFE6), Color(0xFFFCD8C8), Color(0xFFEBB6A4)),
                        center = Offset(cx, cy - h * 0.04f),
                        radius = w * 0.34f
                    )
                )

                // Soft warm cheek blush (brighter during listening / speaking / eye contact)
                val blushAlpha = if (isCameraEnabled || liveState == NigmaLiveState.SPEAKING) 0.42f else 0.24f
                drawOval(
                    color = Color(0xFFFF7A96).copy(alpha = blushAlpha),
                    topLeft = Offset(cx - w * 0.19f, cy + h * 0.045f),
                    size = Size(w * 0.11f, h * 0.055f)
                )
                drawOval(
                    color = Color(0xFFFF7A96).copy(alpha = blushAlpha),
                    topLeft = Offset(cx + w * 0.08f, cy + h * 0.045f),
                    size = Size(w * 0.11f, h * 0.055f)
                )

                // Expressive Anime Eyes (with direct camera eye contact & gaze offset)
                val irisOffsetX = when {
                    isCameraEnabled -> 0f // locked straight onto user camera lens!
                    expression == DuplexExpression.THINKING_GLANCE -> w * 0.018f
                    expression == DuplexExpression.CURIOUS_BROW -> -w * 0.012f
                    else -> 0f
                }
                val irisOffsetY = when {
                    isCameraEnabled -> 0f
                    expression == DuplexExpression.THINKING_GLANCE -> -h * 0.012f
                    else -> 0f
                }
                val eyeScaleY = (1f - blinkVeil * 0.92f).coerceIn(0.08f, 1f)
                val eyeY = cy - h * 0.025f
                val eyeW = w * 0.115f
                val eyeH = h * 0.115f * eyeScaleY

                listOf(-1f, 1f).forEach { side ->
                    val ex = cx + side * w * 0.115f
                    // Upper lash arc
                    val lashStartX = ex - eyeW * 0.56f
                    val lashEndX = ex + eyeW * 0.56f
                    drawOval(
                        color = Color(0xFFFCFDFE),
                        topLeft = Offset(ex - eyeW * 0.5f, eyeY - eyeH * 0.5f),
                        size = Size(eyeW, eyeH)
                    )
                    // Glossy anime iris
                    val irisR = minOf(eyeW, eyeH) * 0.42f
                    val irisCenter = Offset(ex + irisOffsetX, eyeY + irisOffsetY)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(crestAccent, stateAccent, Color(0xFF14213D)),
                            center = irisCenter,
                            radius = irisR
                        ),
                        radius = irisR,
                        center = irisCenter
                    )
                    // Deep pupil
                    drawCircle(
                        color = Color(0xFF0A0F1F),
                        radius = irisR * 0.46f,
                        center = irisCenter
                    )
                    // Dual specular catchlights for unmistakable human eye contact
                    if (eyeScaleY > 0.35f) {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.95f),
                            radius = irisR * 0.28f,
                            center = Offset(irisCenter.x - irisR * 0.28f, irisCenter.y - irisR * 0.28f)
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.78f),
                            radius = irisR * 0.13f,
                            center = Offset(irisCenter.x + irisR * 0.30f, irisCenter.y + irisR * 0.28f)
                        )
                    }
                    // Upper eyeliner stroke
                    drawLine(
                        color = Color(0xFF1B1F3A),
                        start = Offset(lashStartX, eyeY - eyeH * 0.38f),
                        end = Offset(lashEndX, eyeY - eyeH * 0.38f),
                        strokeWidth = w * 0.018f,
                        cap = StrokeCap.Round
                    )
                    // Expressive eyebrow
                    val browLift = if (expression == DuplexExpression.CURIOUS_BROW && side > 0f) -h * 0.02f else 0f
                    drawLine(
                        color = Color(0xFF28325B),
                        start = Offset(ex - eyeW * 0.42f, eyeY - h * 0.085f + browLift),
                        end = Offset(ex + eyeW * 0.42f, eyeY - h * 0.092f + browLift),
                        strokeWidth = w * 0.012f,
                        cap = StrokeCap.Round
                    )
                }

                // Delicate anime nose dot shadow
                drawCircle(
                    color = Color(0xFFD99582).copy(alpha = 0.65f),
                    radius = w * 0.008f,
                    center = Offset(cx, cy + h * 0.055f)
                )

                // Voice RMS Lip-Synced Mouth
                val mouthY = cy + h * 0.125f
                if (liveState == NigmaLiveState.SPEAKING || smoothRms > 0.12f) {
                    val mouthOpenH = (h * 0.024f + smoothRms * h * 0.068f).coerceAtMost(h * 0.095f)
                    val mouthW = w * (0.095f + smoothRms * 0.035f)
                    drawOval(
                        color = Color(0xFF8B2E45),
                        topLeft = Offset(cx - mouthW / 2f, mouthY - mouthOpenH / 2f),
                        size = Size(mouthW, mouthOpenH)
                    )
                    drawOval(
                        color = Color(0xFFFF8BA0).copy(alpha = 0.72f),
                        topLeft = Offset(cx - mouthW * 0.32f, mouthY),
                        size = Size(mouthW * 0.64f, mouthOpenH * 0.42f)
                    )
                } else {
                    val smilePath = Path().apply {
                        moveTo(cx - w * 0.052f, mouthY)
                        quadraticTo(cx, mouthY + h * 0.026f, cx + w * 0.052f, mouthY)
                    }
                    drawPath(
                        smilePath,
                        color = Color(0xFFB54E63),
                        style = Stroke(width = w * 0.013f, cap = StrokeCap.Round)
                    )
                }

                // Stylized Front Anime Fringe / Bangs with luminous cryo highlight
                val bangsPath = Path().apply {
                    moveTo(cx - w * 0.27f, cy - h * 0.10f)
                    quadraticTo(cx - w * 0.20f, cy - h * 0.27f, cx - w * 0.09f, cy - h * 0.14f)
                    lineTo(cx - w * 0.04f, cy - h * 0.23f)
                    lineTo(cx + w * 0.01f, cy - h * 0.11f)
                    lineTo(cx + w * 0.08f, cy - h * 0.23f)
                    quadraticTo(cx + w * 0.18f, cy - h * 0.27f, cx + w * 0.27f, cy - h * 0.10f)
                    cubicTo(cx + w * 0.24f, cy - h * 0.38f, cx - w * 0.24f, cy - h * 0.38f, cx - w * 0.27f, cy - h * 0.10f)
                    close()
                }
                drawPath(
                    bangsPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF283868), Color(0xFF1A2447))
                    )
                )
                drawArc(
                    color = stateAccent.copy(alpha = 0.45f),
                    startAngle = 215f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = Offset(cx - w * 0.22f, cy - h * 0.27f),
                    size = Size(w * 0.44f, h * 0.16f),
                    style = Stroke(width = w * 0.016f, cap = StrokeCap.Round)
                )
            }
        }

        // Ambient vocal aura + holographic specular sweep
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
                    strokeWidth = w * 0.16f
                )
            }
        }

        if (isMatrixBurstActive) {
            Canvas(modifier = Modifier.fillMaxSize().clip(CircleShape)) {
                val cx = size.width * 0.5f
                val cy = size.height * 0.5f
                val progress = matrixBurstProgress.value.coerceIn(0f, 1f)
                val radius = size.width * 0.48f * progress
                drawCircle(
                    color = Color(0xFF00FF88).copy(alpha = 0.5f * (1f - progress)),
                    radius = radius,
                    center = Offset(cx, cy),
                    style = Stroke(width = 6f)
                )
                for (i in 0..14) {
                    val angle = (i * 25.7) * (PI / 180.0)
                    val dist = radius * (0.6f + progress * 0.4f)
                    val px = cx + (dist * cos(angle)).toFloat()
                    val py = cy + (dist * sin(angle)).toFloat()
                    drawCircle(color = Color(0xFF00E5FF), radius = 4.5f, center = Offset(px, py))
                }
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
