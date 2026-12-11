package com.example.ui.components

import android.util.Log
import android.view.Surface
import android.view.ViewGroup
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.camera.CameraFrameTelemetry
import com.example.camera.CameraXVisionManager
import com.example.camera.CapturedCameraFrame
import com.example.domain.CyberAvatars
import com.example.domain.DuplexExpression
import com.example.domain.DuplexTelemetry
import com.example.domain.NigmaLiveState
import com.example.ui.theme.AbyssalObsidian
import com.example.ui.theme.CryoCyan
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.LocalIcynigmaGlassTokens
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.WarningAmber
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private const val TAG = "IcynigmaFlowStage"

private data class IcynigmaFaceKey(
    val liveState: NigmaLiveState,
    val expression: DuplexExpression,
    val avatarId: Int
)

/**
 * Allows the full-duplex orchestrator to silently snapshot the active
 * CameraX frame when the user finishes a spoken turn with Camera Vision enabled.
 */
class IcynigmaCameraSnapshotBridge {
    internal var captureExecutor: (((CapturedCameraFrame?) -> Unit) -> Unit)? = null

    fun captureLatestFrame(onResult: (CapturedCameraFrame?) -> Unit) {
        val exec = captureExecutor
        if (exec == null) {
            onResult(null)
        } else {
            exec(onResult)
        }
    }
}

/**
 * Original Icynigma.ai Flowing Cyber-Crystalline Face for Full-Duplex mode:
 * - Articulated obsidian & cryo-glass mask with floating temple/cheek plates
 * - Continuous flowing neural bezier ribbons sweeping across the face, crown, and jawline
 * - Fractured-diamond prism eyes with autonomous blinking, gaze saccades & brow-fin lift
 * - Harmonic twin-ribbon voice mouth synced to live speech RMS amplitude
 * - Active listening backchannel HUD + instant tap-to-barge-in + CameraX PiP bridge
 */
@Composable
fun IcynigmaFlowDuplexStage(
    liveState: NigmaLiveState,
    telemetry: DuplexTelemetry,
    rmsLevel: Float,
    avatarId: Int,
    snapshotBridge: IcynigmaCameraSnapshotBridge,
    onBargeIn: () -> Unit,
    onCameraLumaUpdated: (Int) -> Unit,
    modifier: Modifier = Modifier,
    customFacePath: String? = null
) {
    val glassTokens = LocalIcynigmaGlassTokens.current
    val themePrimary = MaterialTheme.colorScheme.primary
    val themeSecondary = MaterialTheme.colorScheme.secondary
    val themeTertiary = MaterialTheme.colorScheme.tertiary
    val avatarSpec = remember(avatarId) { CyberAvatars.byId(avatarId) }
    val transition = updateTransition(
        targetState = IcynigmaFaceKey(liveState, telemetry.expression, avatarSpec.id),
        label = "icynigma_flow_face_transition"
    )

    val flowPrimary by transition.animateColor(
        transitionSpec = { tween(360) },
        label = "flow_primary"
    ) { key ->
        when (key.liveState) {
            NigmaLiveState.IDLE -> if (glassTokens.isLight) themePrimary else CyberAvatars.byId(key.avatarId).primaryColor
            NigmaLiveState.LISTENING -> SignalEmerald
            NigmaLiveState.THINKING -> WarningAmber
            NigmaLiveState.SPEAKING -> themePrimary
        }
    }

    val flowSecondary by transition.animateColor(
        transitionSpec = { tween(380) },
        label = "flow_secondary"
    ) { key ->
        when (key.liveState) {
            NigmaLiveState.SPEAKING -> themeSecondary
            NigmaLiveState.THINKING -> themeTertiary
            else -> if (glassTokens.isLight) themeTertiary else CyberAvatars.byId(key.avatarId).accentColor
        }
    }

    val gazeX by transition.animateFloat(
        transitionSpec = { spring(dampingRatio = 0.68f, stiffness = 260f) },
        label = "flow_gaze_x"
    ) { key ->
        when (key.expression) {
            DuplexExpression.THINKING_GLANCE -> 0.22f
            DuplexExpression.CURIOUS_BROW -> -0.07f
            else -> 0f
        }
    }

    val gazeY by transition.animateFloat(
        transitionSpec = { spring(dampingRatio = 0.68f, stiffness = 260f) },
        label = "flow_gaze_y"
    ) { key ->
        when (key.expression) {
            DuplexExpression.THINKING_GLANCE -> -0.18f
            DuplexExpression.ATTENTIVE_NOD, DuplexExpression.BACKCHANNEL_MHM -> 0.06f
            else -> 0f
        }
    }

    val browFinLift by transition.animateFloat(
        transitionSpec = { spring(dampingRatio = 0.58f, stiffness = 320f) },
        label = "flow_brow_fin"
    ) { key ->
        when (key.expression) {
            DuplexExpression.CURIOUS_BROW -> 1.0f
            DuplexExpression.BACKCHANNEL_MHM -> 0.65f
            DuplexExpression.SPEAKING_CADENCE -> 0.40f
            else -> 0f
        }
    }

    val cheekExpansion by transition.animateFloat(
        transitionSpec = { spring(dampingRatio = 0.64f, stiffness = 280f) },
        label = "flow_cheek_expansion"
    ) { key ->
        when (key.liveState) {
            NigmaLiveState.IDLE -> 1.0f
            NigmaLiveState.LISTENING -> 1.05f
            NigmaLiveState.THINKING -> 0.94f
            NigmaLiveState.SPEAKING -> 1.10f
        }
    }

    val headTiltDeg by transition.animateFloat(
        transitionSpec = { spring(dampingRatio = 0.70f, stiffness = 220f) },
        label = "flow_head_tilt"
    ) { key ->
        when (key.expression) {
            DuplexExpression.CURIOUS_BROW -> -3.8f
            DuplexExpression.THINKING_GLANCE -> 3.2f
            else -> 0f
        }
    }

    val infinite = rememberInfiniteTransition(label = "icynigma_flow_ribbons")

    // Continuous liquid-light phase for flowing ribbons
    val flowPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (liveState) {
                    NigmaLiveState.SPEAKING -> 1_650
                    NigmaLiveState.THINKING -> 1_900
                    NigmaLiveState.LISTENING -> 2_600
                    NigmaLiveState.IDLE -> 4_200
                },
                easing = LinearEasing
            )
        ),
        label = "liquid_flow_phase"
    )

    // Natural shutter-blink every 3.5s
    val eyeOpenRatio by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 3500
                1f at 0
                1f at 3200
                0.06f at 3310
                1f at 3460
            }
        ),
        label = "icynigma_shutter_blink"
    )

    val nodWave by infinite.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 880, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "icynigma_nod_wave"
    )

    val smoothRms by animateFloatAsState(
        targetValue = rmsLevel.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = 440f),
        label = "icynigma_smooth_rms"
    )

    val canBargeIn = telemetry.isDuplexSessionActive &&
        (liveState == NigmaLiveState.SPEAKING || liveState == NigmaLiveState.THINKING)

    Surface(
        color = glassTokens.panelContainerColor,
        border = BorderStroke(1.2.dp, glassTokens.specularBorderBrush),
        shadowElevation = if (glassTokens.isLight) 6.dp else 2.dp,
        shape = MaterialTheme.shapes.large,
        modifier = modifier
            .fillMaxWidth()
            .height(336.dp)
            .testTag("icynigma_flow_duplex_stage")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            flowPrimary.copy(alpha = 0.22f + smoothRms * 0.14f),
                            flowSecondary.copy(alpha = 0.12f),
                            if (glassTokens.isLight) MaterialTheme.colorScheme.surfaceContainerHigh else AbyssalObsidian
                        )
                    )
                )
                .clickable(enabled = canBargeIn, onClick = onBargeIn)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .semantics {
                        contentDescription = "Icynigma.ai original flowing cyber-crystalline face in ${telemetry.expression.label} state"
                    }
            ) {
                val w = size.width
                val h = size.height
                val cx = w * 0.5f
                val nodOffset = when (telemetry.expression) {
                    DuplexExpression.ATTENTIVE_NOD, DuplexExpression.BACKCHANNEL_MHM -> nodWave * h * 0.020f
                    else -> sin(flowPhase.toDouble()).toFloat() * h * 0.010f
                }
                val cy = h * 0.46f + nodOffset
                val maskR = minOf(w, h) * 0.255f

                // 1. Background Flowing Energy Streamlines (dual sinusoidal aurora ribbons behind mask)
                for (streamIdx in 0 until 4) {
                    val streamPath = Path()
                    val yBase = cy - maskR * 0.72f + streamIdx * maskR * 0.48f
                    val amp = maskR * (0.14f + smoothRms * 0.18f)
                    val phaseShift = flowPhase + streamIdx * 1.15f
                    val startX = cx - w * 0.44f
                    val endX = cx + w * 0.44f
                    val steps = 22
                    for (s in 0..steps) {
                        val t = s / steps.toFloat()
                        val x = startX + (endX - startX) * t
                        val envelope = sin(t * PI).toFloat()
                        val y = yBase + sin((t * 4.5 + phaseShift)).toFloat() * amp * envelope
                        if (s == 0) streamPath.moveTo(x, y) else streamPath.lineTo(x, y)
                    }
                    drawPath(
                        streamPath,
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                flowPrimary.copy(alpha = 0.34f + smoothRms * 0.28f),
                                flowSecondary.copy(alpha = 0.36f + smoothRms * 0.24f),
                                Color.Transparent
                            )
                        ),
                        style = Stroke(width = 2.6f, cap = StrokeCap.Round)
                    )
                }

                // 2. Sculpted Obsidian Collar & Conduit Shoulders
                val collarPath = Path().apply {
                    moveTo(cx - maskR * 1.25f, h * 0.99f)
                    lineTo(cx - maskR * 0.85f, cy + maskR * 0.86f)
                    lineTo(cx - maskR * 0.32f, cy + maskR * 0.74f)
                    lineTo(cx, cy + maskR * 0.94f)
                    lineTo(cx + maskR * 0.32f, cy + maskR * 0.74f)
                    lineTo(cx + maskR * 0.85f, cy + maskR * 0.86f)
                    lineTo(cx + maskR * 1.25f, h * 0.99f)
                    close()
                }
                drawPath(
                    collarPath,
                    brush = Brush.verticalGradient(colors = listOf(ElevatedSlate, AbyssalObsidian))
                )
                drawPath(collarPath, color = flowPrimary.copy(alpha = 0.45f), style = Stroke(width = 2.2f))

                // 3. Outer Floating Crown Shards & Orbital Energy Halo framing the Living 3D Face
                rotate(degrees = headTiltDeg, pivot = Offset(cx, cy)) {
                    for (i in -1..1) {
                        val drift = sin(flowPhase + i * 1.4f).toFloat() * maskR * 0.05f
                        val sx = cx + i * maskR * 0.66f
                        val sy = cy - maskR * (1.28f - abs(i) * 0.14f) + drift - browFinLift * maskR * 0.06f
                        val shard = Path().apply {
                            moveTo(sx, sy - maskR * 0.14f)
                            lineTo(sx + maskR * 0.10f, sy)
                            lineTo(sx, sy + maskR * 0.12f)
                            lineTo(sx - maskR * 0.10f, sy)
                            close()
                        }
                        drawPath(
                            shard,
                            color = if (i == 0) flowSecondary else flowPrimary
                        )
                    }

                    // Dual Outer Resonance Arcs flanking the 3D portrait sphere
                    val haloSize = maskR * 2.28f * cheekExpansion
                    drawArc(
                        brush = Brush.sweepGradient(listOf(flowPrimary, flowSecondary, Color.Transparent, flowPrimary)),
                        startAngle = (flowPhase * 180f / PI.toFloat()) % 360f,
                        sweepAngle = 140f,
                        useCenter = false,
                        topLeft = Offset(cx - haloSize / 2f, cy - haloSize / 2f),
                        size = Size(haloSize, haloSize),
                        style = Stroke(width = 3.2f, cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = Brush.sweepGradient(listOf(flowSecondary, flowPrimary, Color.Transparent, flowSecondary)),
                        startAngle = ((flowPhase * 180f / PI.toFloat()) + 180f) % 360f,
                        sweepAngle = 120f,
                        useCenter = false,
                        topLeft = Offset(cx - haloSize / 2f, cy - haloSize / 2f),
                        size = Size(haloSize, haloSize),
                        style = Stroke(width = 2.4f, cap = StrokeCap.Round)
                    )
                }

                // 4. Lower Radial Acoustic Flow Arc
                val arcCount = 18
                val arcRadius = maskR * 1.30f
                for (i in 0 until arcCount) {
                    val frac = i / (arcCount - 1f)
                    val angleDeg = 32f + frac * 116f
                    val rad = angleDeg * (PI / 180.0)
                    val pulse = if (liveState == NigmaLiveState.LISTENING || liveState == NigmaLiveState.SPEAKING) {
                        0.28f + smoothRms * 0.72f * abs(sin(flowPhase * 1.6f + i * 0.55f)).toFloat()
                    } else {
                        0.20f + 0.14f * abs(sin(flowPhase + i * 0.4f)).toFloat()
                    }
                    val len = 6f + 18f * pulse
                    val sx = cx + (arcRadius * cos(rad)).toFloat()
                    val sy = cy + (arcRadius * sin(rad)).toFloat()
                    val ex = cx + ((arcRadius + len) * cos(rad)).toFloat()
                    val ey = cy + ((arcRadius + len) * sin(rad)).toFloat()
                    drawLine(
                        color = if (i % 2 == 0) flowPrimary.copy(alpha = 0.72f) else flowSecondary.copy(alpha = 0.72f),
                        start = Offset(sx, sy),
                        end = Offset(ex, ey),
                        strokeWidth = 3.2f,
                        cap = StrokeCap.Round
                    )
                }
            }

            // Center 3D Anime-Inspired Companion Face with Active Eye Contact
            Living3DIcynigmaPortrait(
                liveState = liveState,
                rmsLevel = rmsLevel,
                stateAccent = flowPrimary,
                crestAccent = flowSecondary,
                expression = telemetry.expression,
                customFacePath = customFacePath,
                isCameraEnabled = telemetry.isCameraEnabled,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(214.dp)
                    .testTag("icynigma_living_3d_face")
            )

            // Top-Left Active Icynigma Flow & Backchannel Pill
            Surface(
                color = AbyssalObsidian.copy(alpha = 0.84f),
                border = BorderStroke(1.dp, flowPrimary.copy(alpha = 0.55f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (telemetry.isDuplexSessionActive) SignalEmerald else flowPrimary
                                )
                        )
                        Text(
                            text = "ICYNIGMA FLOW • ${avatarSpec.name}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    AnimatedContent(
                        targetState = telemetry.backchannelCue,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
                        label = "icynigma_backchannel_cue"
                    ) { cue ->
                        Text(
                            text = cue,
                            style = MaterialTheme.typography.labelSmall,
                            color = flowPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Bottom-Left Latency & Vision Telemetry Pills
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                telemetry.firstAudioLatencyMs?.let { ms ->
                    Surface(
                        color = AbyssalObsidian.copy(alpha = 0.84f),
                        border = BorderStroke(1.dp, SignalEmerald.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "${ms}ms",
                            style = MaterialTheme.typography.labelSmall,
                            color = SignalEmerald,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                if (telemetry.isCameraEnabled) {
                    Surface(
                        color = AbyssalObsidian.copy(alpha = 0.84f),
                        border = BorderStroke(1.dp, CryoCyan.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Visibility,
                                contentDescription = "Eye contact active",
                                tint = CryoCyan,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "Eye Contact Active",
                                style = MaterialTheme.typography.labelSmall,
                                color = CryoCyan
                            )
                        }
                    }
                }
            }

            // Top-Right Picture-in-Picture CameraX Self-View (when Camera Vision enabled)
            AnimatedVisibility(
                visible = telemetry.isCameraEnabled,
                enter = scaleIn(spring(dampingRatio = 0.72f, stiffness = 360f)) + fadeIn(),
                exit = scaleOut() + fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
            ) {
                IcynigmaCameraPipCard(
                    snapshotBridge = snapshotBridge,
                    onLumaUpdated = onCameraLumaUpdated
                )
            }
        }
    }
}

@Composable
private fun IcynigmaCameraPipCard(
    snapshotBridge: IcynigmaCameraSnapshotBridge,
    onLumaUpdated: (Int) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_FRONT) }
    var frameCounter by remember { mutableStateOf(0L) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var cameraProviderRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }

    val previewView = remember {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(Unit) {
        onDispose {
            snapshotBridge.captureExecutor = null
            runCatching { cameraProviderRef?.unbindAll() }
            cameraExecutor.shutdown()
        }
    }

    LaunchedEffect(lensFacing) {
        cameraError = null
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                val provider = future.get()
                cameraProviderRef = provider
                val selector = CameraSelector.Builder()
                    .requireLensFacing(lensFacing)
                    .build()
                val chosenSelector = if (provider.hasCamera(selector)) {
                    selector
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }

                val rotation = previewView.display?.rotation ?: Surface.ROTATION_0
                val preview = Preview.Builder()
                    .setTargetRotation(rotation)
                    .build()
                    .also { it.surfaceProvider = previewView.surfaceProvider }

                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .setTargetRotation(rotation)
                    .build()

                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setTargetRotation(rotation)
                    .build()
                    .also { imgAnalysis ->
                        imgAnalysis.setAnalyzer(cameraExecutor) { proxy ->
                            val telemetry: CameraFrameTelemetry = CameraXVisionManager.extractTelemetry(
                                imageProxy = proxy,
                                previousCount = frameCounter
                            )
                            frameCounter = telemetry.frameCount
                            if (telemetry.frameCount % 10L == 0L) {
                                ContextCompat.getMainExecutor(context).execute {
                                    onLumaUpdated(telemetry.averageLuma)
                                }
                            }
                        }
                    }

                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, chosenSelector, preview, capture, analysis)

                snapshotBridge.captureExecutor = { callback ->
                    capture.takePicture(
                        cameraExecutor,
                        object : ImageCapture.OnImageCapturedCallback() {
                            override fun onCaptureSuccess(image: ImageProxy) {
                                val res = CameraXVisionManager.processAndSaveCapturedFrame(
                                    context = context,
                                    imageProxy = image,
                                    isFrontCamera = lensFacing == CameraSelector.LENS_FACING_FRONT
                                )
                                ContextCompat.getMainExecutor(context).execute {
                                    callback(res.getOrNull())
                                }
                            }

                            override fun onError(exception: ImageCaptureException) {
                                Log.w(TAG, "Icynigma PiP snapshot failed: ${exception.message}")
                                ContextCompat.getMainExecutor(context).execute {
                                    callback(null)
                                }
                            }
                        }
                    )
                }
            } catch (e: Exception) {
                Log.w(TAG, "Icynigma PiP CameraX bind failed", e)
                cameraError = e.localizedMessage ?: "Camera unavailable"
            }
        }, ContextCompat.getMainExecutor(context))
    }

    Surface(
        color = AbyssalObsidian,
        border = BorderStroke(1.5.dp, CryoCyan.copy(alpha = 0.75f)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .width(102.dp)
            .height(138.dp)
            .testTag("icynigma_camera_pip")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (cameraError == null) {
                AndroidView(
                    factory = { previewView },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Cam Unavailable",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarningAmber
                    )
                }
            }

            IconButton(
                onClick = {
                    lensFacing = if (lensFacing == CameraSelector.LENS_FACING_FRONT) {
                        CameraSelector.LENS_FACING_BACK
                    } else {
                        CameraSelector.LENS_FACING_FRONT
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .minimumInteractiveComponentSize()
                    .background(AbyssalObsidian.copy(alpha = 0.65f), CircleShape)
                    .testTag("icynigma_camera_flip_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Cameraswitch,
                    contentDescription = "Flip Icynigma vision camera",
                    tint = TextPrimary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
