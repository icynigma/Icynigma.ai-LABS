package com.example.ui.components

import android.util.Log
import android.view.Surface
import android.view.ViewGroup
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.camera.CameraFrameTelemetry
import com.example.camera.CameraXVisionManager
import com.example.camera.CapturedCameraFrame
import com.example.ui.theme.AbyssalObsidian
import com.example.ui.theme.CryoCyan
import com.example.ui.theme.LocalIcynigmaGlassTokens
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.TextPrimary
import java.util.concurrent.Executors

private const val TAG = "CameraXVisionDialog"

@Composable
fun CameraXVisionDialog(
    onDismiss: () -> Unit,
    onAttachFrameOnly: (CapturedCameraFrame) -> Unit,
    onAnalyzeFrameWithGemini: (CapturedCameraFrame, String) -> Unit,
    onPickFromGalleryFallback: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var torchEnabled by remember { mutableStateOf(false) }
    var hasFlashUnit by remember { mutableStateOf(false) }
    var isCapturing by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var telemetry by remember { mutableStateOf(CameraFrameTelemetry()) }
    var visionPrompt by remember { mutableStateOf("Analyze this camera frame in detail.") }

    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var cameraProviderRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var imageCaptureUseCase by remember { mutableStateOf<ImageCapture?>(null) }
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
            runCatching { cameraProviderRef?.unbindAll() }
            cameraExecutor.shutdown()
        }
    }

    LaunchedEffect(lensFacing) {
        cameraError = null
        torchEnabled = false
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        cameraProviderFuture.addListener({
            try {
                val cameraProvider = cameraProviderFuture.get()
                cameraProviderRef = cameraProvider
                val selector = CameraSelector.Builder()
                    .requireLensFacing(lensFacing)
                    .build()

                if (!cameraProvider.hasCamera(selector)) {
                    cameraError = "Selected camera lens is unavailable on this device."
                    return@addListener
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
                    .also { imageAnalysis ->
                        imageAnalysis.setAnalyzer(cameraExecutor) { imageProxy ->
                            val nextTelemetry = CameraXVisionManager.extractTelemetry(
                                imageProxy = imageProxy,
                                previousCount = telemetry.frameCount
                            )
                            ContextCompat.getMainExecutor(context).execute {
                                telemetry = nextTelemetry
                            }
                        }
                    }

                cameraProvider.unbindAll()
                val camera = cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    selector,
                    preview,
                    capture,
                    analysis
                )
                boundCamera = camera
                imageCaptureUseCase = capture
                hasFlashUnit = camera.cameraInfo.hasFlashUnit()
            } catch (e: Exception) {
                Log.e(TAG, "CameraX bind failed", e)
                cameraError = e.localizedMessage ?: "Unable to start CameraX preview."
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun captureFrameAndHandle(analyzeDirectly: Boolean) {
        val capture = imageCaptureUseCase
        if (capture == null || isCapturing) return
        isCapturing = true
        cameraError = null

        capture.takePicture(
            cameraExecutor,
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    val result = CameraXVisionManager.processAndSaveCapturedFrame(
                        context = context,
                        imageProxy = image,
                        isFrontCamera = lensFacing == CameraSelector.LENS_FACING_FRONT
                    )
                    ContextCompat.getMainExecutor(context).execute {
                        isCapturing = false
                        result.onSuccess { frame ->
                            if (analyzeDirectly) {
                                onAnalyzeFrameWithGemini(
                                    frame,
                                    visionPrompt.trim().ifBlank { "Analyze this camera frame in detail." }
                                )
                            } else {
                                onAttachFrameOnly(frame)
                            }
                        }.onFailure { err ->
                            cameraError = err.localizedMessage ?: "Failed to process captured frame."
                        }
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    Log.e(TAG, "CameraX frame capture failed", exception)
                    ContextCompat.getMainExecutor(context).execute {
                        isCapturing = false
                        cameraError = exception.localizedMessage ?: "CameraX capture failed."
                    }
                }
            }
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AbyssalObsidian)
        ) {
            // Live CameraX PreviewView
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize()
            )

            // Cyber Viewfinder Reticle Overlay
            Canvas(modifier = Modifier.fillMaxSize()) {
                val bracketLen = 28.dp.toPx()
                val stroke = 2.5.dp.toPx()
                val marginX = size.width * 0.14f
                val topY = size.height * 0.18f
                val bottomY = size.height * 0.56f
                val rightX = size.width - marginX
                val color = CryoCyan.copy(alpha = 0.72f)

                // Top-left
                drawLine(color, Offset(marginX, topY), Offset(marginX + bracketLen, topY), stroke)
                drawLine(color, Offset(marginX, topY), Offset(marginX, topY + bracketLen), stroke)
                // Top-right
                drawLine(color, Offset(rightX, topY), Offset(rightX - bracketLen, topY), stroke)
                drawLine(color, Offset(rightX, topY), Offset(rightX, topY + bracketLen), stroke)
                // Bottom-left
                drawLine(color, Offset(marginX, bottomY), Offset(marginX + bracketLen, bottomY), stroke)
                drawLine(color, Offset(marginX, bottomY), Offset(marginX, bottomY - bracketLen), stroke)
                // Bottom-right
                drawLine(color, Offset(rightX, bottomY), Offset(rightX - bracketLen, bottomY), stroke)
                drawLine(color, Offset(rightX, bottomY), Offset(rightX, bottomY - bracketLen), stroke)
            }

            // Top HUD Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = AbyssalObsidian.copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, CryoCyan.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                        Text(
                            text = "CAMERAX // GEMINI VISION",
                            style = MaterialTheme.typography.labelSmall,
                            color = CryoCyan,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${telemetry.resolutionLabel} • Frame #${telemetry.frameCount} • Luma ${telemetry.averageLuma}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SignalEmerald
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (hasFlashUnit) {
                        IconButton(
                            onClick = {
                                val next = !torchEnabled
                                torchEnabled = next
                                boundCamera?.cameraControl?.enableTorch(next)
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .background(AbyssalObsidian.copy(alpha = 0.75f), CircleShape)
                                .testTag("camera_torch_button")
                        ) {
                            Icon(
                                imageVector = if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                                contentDescription = stringResource(R.string.cd_camera_torch),
                                tint = if (torchEnabled) CryoCyan else TextPrimary
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                                CameraSelector.LENS_FACING_FRONT
                            } else {
                                CameraSelector.LENS_FACING_BACK
                            }
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .background(AbyssalObsidian.copy(alpha = 0.75f), CircleShape)
                            .testTag("camera_switch_lens_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Cameraswitch,
                            contentDescription = stringResource(R.string.cd_camera_switch),
                            tint = TextPrimary
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .background(AbyssalObsidian.copy(alpha = 0.75f), CircleShape)
                            .testTag("camera_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.cd_camera_close),
                            tint = TextPrimary
                        )
                    }
                }
            }

            // Bottom Vision Prompt & Capture Deck
            val glassTokens = LocalIcynigmaGlassTokens.current
            val primaryColor = MaterialTheme.colorScheme.primary
            val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
            val errorColor = MaterialTheme.colorScheme.error
            val surfaceColor = glassTokens.panelContainerColor
            val surfaceVariantColor = MaterialTheme.colorScheme.surfaceVariant
            val surfaceLowestColor = MaterialTheme.colorScheme.surfaceContainerLowest
            val onSurfaceColor = MaterialTheme.colorScheme.onSurface
            val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant
            val outlineColor = MaterialTheme.colorScheme.outline

            Surface(
                color = surfaceColor.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, glassTokens.specularBorderBrush),
                shadowElevation = if (glassTokens.isLight) 8.dp else 2.dp,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!cameraError.isNullOrBlank()) {
                        Surface(
                            color = errorColor.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, errorColor.copy(alpha = 0.5f)),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = cameraError.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = onSurfaceColor,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = {
                                        onDismiss()
                                        onPickFromGalleryFallback()
                                    },
                                    border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.6f)),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = primaryColor)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Gallery", color = primaryColor)
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val presets = listOf(
                            "Analyze this camera frame in detail.",
                            "Extract all text, labels, or code visible.",
                            "Identify components, issues, and next actions."
                        )
                        presets.forEachIndexed { idx, preset ->
                            val shortTitle = when (idx) {
                                0 -> "Analyze Scene"
                                1 -> "Read Text / Code"
                                else -> "Inspect Hardware"
                            }
                            AssistChip(
                                onClick = { visionPrompt = preset },
                                label = { Text(shortTitle) },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = surfaceVariantColor,
                                    labelColor = primaryColor
                                )
                            )
                        }
                    }

                    OutlinedTextField(
                        value = visionPrompt,
                        onValueChange = { visionPrompt = it },
                        label = { Text("Vision Analysis Prompt") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = onSurfaceColor,
                            unfocusedTextColor = onSurfaceColor,
                            focusedContainerColor = surfaceLowestColor,
                            unfocusedContainerColor = surfaceLowestColor,
                            focusedBorderColor = primaryColor,
                            unfocusedBorderColor = outlineColor,
                            focusedLabelColor = primaryColor,
                            unfocusedLabelColor = onSurfaceVariantColor
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("camera_vision_prompt_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { captureFrameAndHandle(analyzeDirectly = false) },
                            enabled = !isCapturing && imageCaptureUseCase != null,
                            border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("camera_attach_frame_button")
                        ) {
                            Icon(Icons.Default.AttachFile, contentDescription = null, tint = primaryColor)
                            Spacer(Modifier.width(6.dp))
                            Text("Attach Frame", color = primaryColor)
                        }

                        Button(
                            onClick = { captureFrameAndHandle(analyzeDirectly = true) },
                            enabled = !isCapturing && imageCaptureUseCase != null,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = primaryColor,
                                contentColor = onPrimaryColor
                            ),
                            modifier = Modifier
                                .weight(1.3f)
                                .height(48.dp)
                                .testTag("camera_analyze_gemini_button")
                        ) {
                            if (isCapturing) {
                                CircularProgressIndicator(
                                    color = onPrimaryColor,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text("Capture & Analyze", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}
