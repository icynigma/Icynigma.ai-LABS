package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.domain.CyberAvatars
import com.example.domain.DuplexTelemetry
import com.example.domain.LivePersonaMode
import com.example.domain.NigmaLiveState
import com.example.ui.AppUiState
import com.example.ui.components.AudioFrequencyWaveVisualizer
import com.example.ui.components.CyberAvatarPortrait
import com.example.ui.components.IcynigmaCameraSnapshotBridge
import com.example.ui.components.IcynigmaFlowDuplexStage
import com.example.ui.components.Nigma01LiveAvatar
import com.example.ui.components.VoiceRecordingWaveStrip
import com.example.ui.theme.LocalIcynigmaGlassTokens

@Composable
fun LiveScreen(
    state: AppUiState,
    liveState: NigmaLiveState,
    duplexTelemetry: DuplexTelemetry,
    rmsLevel: Float,
    partialTranscript: String,
    ttsBackendLabel: String,
    voiceError: String?,
    snapshotBridge: IcynigmaCameraSnapshotBridge,
    onSelectAvatar: (Int) -> Unit,
    onSelectLivePersonaMode: (LivePersonaMode) -> Unit,
    onStartListening: () -> Unit,
    onStopLive: () -> Unit,
    onStartDuplexCall: () -> Unit,
    onBargeIn: () -> Unit,
    onToggleDuplexCamera: (Boolean) -> Unit,
    onToggleHandsFreeBargeIn: (Boolean) -> Unit,
    onUpdateCameraLuma: (Int) -> Unit,
    onToggleAutoSpeak: (Boolean) -> Unit,
    onToggleLiveSubtitles: (Boolean) -> Unit = {},
    onOpenFaceEvolution: () -> Unit,
    onOpenImeAuth: (String?) -> Unit,
    onVoicePermissionDenied: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val glassTokens = LocalIcynigmaGlassTokens.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val surfaceColor = glassTokens.panelContainerColor
    val surfaceVariantColor = MaterialTheme.colorScheme.surfaceVariant
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant
    val outlineColor = MaterialTheme.colorScheme.outline
    val positiveColor = glassTokens.statusPositiveColor
    val warningColor = glassTokens.statusWarningColor
    val activeAvatarId = state.activeAccount?.avatarId ?: 1

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (granted) {
                if (state.livePersonaMode == LivePersonaMode.ICYNIGMA_DUPLEX) {
                    onStartDuplexCall()
                } else {
                    onStartListening()
                }
            } else {
                if (state.isImeSignedIn) {
                    onVoicePermissionDenied("Microphone permission denied. Allow mic access in Android App Settings to use voice input.")
                } else {
                    onOpenImeAuth("Microphone permission is required for Live Voice interaction.")
                }
            }
        }
    )

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (granted) {
                onToggleDuplexCamera(true)
            } else {
                onOpenImeAuth("Camera permission is required for live face-to-face Vision.")
            }
        }
    )

    val statusColor by animateColorAsState(
        targetValue = when (liveState) {
            NigmaLiveState.IDLE -> primaryColor
            NigmaLiveState.LISTENING -> positiveColor
            NigmaLiveState.THINKING -> warningColor
            NigmaLiveState.SPEAKING -> secondaryColor
        },
        animationSpec = tween(260),
        label = "live_status_color"
    )

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        if (!state.isImeSignedIn) {
            // Strict Guest Lock Gate
            Surface(
                color = surfaceColor,
                border = BorderStroke(1.dp, secondaryColor.copy(alpha = 0.55f)),
                shadowElevation = if (glassTokens.isLight) 6.dp else 2.dp,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .padding(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        color = secondaryColor.copy(alpha = 0.14f),
                        shape = CircleShape,
                        modifier = Modifier.size(64.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "NIGMA-01 Live Mode locked for guests",
                                tint = secondaryColor,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                    Text(
                        text = "3D LIVE VOICE & VISION",
                        style = MaterialTheme.typography.titleLarge,
                        color = onSurfaceColor,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Sign in to talk face-to-face with your animated 3D companion with active eye contact, live voice, and personal memory.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = onSurfaceVariantColor,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = { onOpenImeAuth("Sign in to start a Live Voice or Face-to-Face session.") },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = primaryColor,
                            contentColor = onPrimaryColor
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("live_unlock_ime_button")
                    ) {
                        Text("Sign In to Continue", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        } else {
            val latestAssistant = state.messages.lastOrNull { it.role == "assistant" }?.content.orEmpty()

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 660.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Top Telemetry + Persona Mode Switcher
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = surfaceVariantColor,
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f)),
                        shape = MaterialTheme.shapes.small
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.GraphicEq,
                                contentDescription = null,
                                tint = statusColor,
                                modifier = Modifier.size(16.dp)
                            )
                            AnimatedContent(
                                targetState = liveState,
                                transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(180)) },
                                label = "live_state_pill_text"
                            ) { currentLive ->
                                val prefix = if (state.livePersonaMode == LivePersonaMode.ICYNIGMA_DUPLEX) {
                                    "FLOW"
                                } else {
                                    "NIGMA-01"
                                }
                                Text(
                                    text = "$prefix • ${currentLive.name}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = statusColor
                                )
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onOpenFaceEvolution,
                            border = BorderStroke(1.dp, tertiaryColor.copy(alpha = 0.65f)),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("live_evolve_face_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "Evolve AI 3D Face from usage",
                                tint = tertiaryColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Evolve Face",
                                style = MaterialTheme.typography.labelMedium,
                                color = onSurfaceColor
                            )
                        }

                        OutlinedButton(
                            onClick = { onToggleAutoSpeak(!state.preferences.voiceAutoSpeak) },
                            border = BorderStroke(1.dp, outlineColor),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("live_autospeak_toggle")
                        ) {
                            Icon(
                                imageVector = if (state.preferences.voiceAutoSpeak) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                                contentDescription = "Toggle voice auto-speak",
                                tint = if (state.preferences.voiceAutoSpeak) primaryColor else onSurfaceVariantColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (state.preferences.voiceAutoSpeak) "Voice On" else "Muted",
                                style = MaterialTheme.typography.labelMedium,
                                color = onSurfaceColor
                            )
                        }
                    }
                }

                // Segmented Mode Toggle: NIGMA-01 vs FLOW DUPLX (Nuance-style Full-Duplex Clone with Unique Icynigma Flow Face)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LivePersonaMode.entries.forEach { mode ->
                        val selected = state.livePersonaMode == mode
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectLivePersonaMode(mode) },
                            label = {
                                Text(
                                    text = if (mode == LivePersonaMode.ICYNIGMA_DUPLEX) {
                                        "FACE-TO-FACE LIVE"
                                    } else {
                                        "VOICE STAGE"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = surfaceVariantColor.copy(alpha = 0.72f),
                                labelColor = onSurfaceVariantColor,
                                selectedContainerColor = primaryColor.copy(alpha = 0.18f),
                                selectedLabelColor = primaryColor
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = outlineColor,
                                selectedBorderColor = primaryColor.copy(alpha = 0.75f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("live_mode_${mode.name.lowercase()}")
                        )
                    }
                }

                val customFacePath = state.preferences.customFacePath.ifBlank { null }
                // Center Avatar Stage
                AnimatedContent(
                    targetState = state.livePersonaMode,
                    transitionSpec = { fadeIn(tween(280)) togetherWith fadeOut(tween(200)) },
                    label = "live_stage_mode_transition"
                ) { mode ->
                    if (mode == LivePersonaMode.ICYNIGMA_DUPLEX) {
                        IcynigmaFlowDuplexStage(
                            liveState = liveState,
                            telemetry = duplexTelemetry,
                            rmsLevel = rmsLevel,
                            avatarId = activeAvatarId,
                            snapshotBridge = snapshotBridge,
                            onBargeIn = onBargeIn,
                            onCameraLumaUpdated = onUpdateCameraLuma,
                            customFacePath = customFacePath
                        )
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Nigma01LiveAvatar(
                                liveState = liveState,
                                rmsLevel = rmsLevel,
                                avatarId = activeAvatarId,
                                customFacePath = customFacePath,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(264.dp)
                            )

                            // Live 8-Avatar State Switcher Strip
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(horizontal = 2.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(CyberAvatars.all, key = { it.id }) { avatar ->
                                    val isSelected = avatar.id == activeAvatarId
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                if (isSelected) primaryColor.copy(alpha = 0.16f) else surfaceVariantColor
                                            )
                                            .border(
                                                width = if (isSelected) 1.5.dp else 1.dp,
                                                color = if (isSelected) primaryColor else outlineColor,
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .clickable { onSelectAvatar(avatar.id) }
                                            .padding(horizontal = 8.dp, vertical = 6.dp)
                                            .testTag("live_avatar_state_${avatar.id}")
                                    ) {
                                        CyberAvatarPortrait(
                                            avatarId = avatar.id,
                                            modifier = Modifier.size(36.dp),
                                            isSelected = isSelected
                                        )
                                        Text(
                                            text = avatar.name.substringBefore(" "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isSelected) primaryColor else onSurfaceVariantColor,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Real-time Reactive Audio Frequency Wave Canvas (visible in both Voice Stage & Face-to-Face Live)
                AudioFrequencyWaveVisualizer(
                    liveState = liveState,
                    rmsLevel = rmsLevel,
                    isRecordingActive = liveState == NigmaLiveState.LISTENING || duplexTelemetry.isDuplexSessionActive,
                    accentColor = primaryColor,
                    secondaryAccentColor = tertiaryColor
                )

                // Voice Priority Header + Toggleable Subtitles Card
                Surface(
                    color = surfaceColor,
                    border = BorderStroke(1.dp, glassTokens.specularBorderBrush),
                    shadowElevation = if (glassTokens.isLight) 4.dp else 1.dp,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("live_transcript_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (state.preferences.liveSubtitlesEnabled) {
                                        "Live Subtitles On"
                                    } else {
                                        "Spoken Voice Priority"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = primaryColor,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (state.preferences.elevenLabsApiKey.isNotBlank() &&
                                        state.livePersonaMode == LivePersonaMode.NIGMA_TURN
                                    ) {
                                        "Expressive Voice Active"
                                    } else {
                                        ttsBackendLabel
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = onSurfaceVariantColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            FilterChip(
                                selected = state.preferences.liveSubtitlesEnabled,
                                onClick = { onToggleLiveSubtitles(!state.preferences.liveSubtitlesEnabled) },
                                label = {
                                    Text(
                                        text = if (state.preferences.liveSubtitlesEnabled) "Subtitles: ON" else "Subtitles: OFF",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = surfaceVariantColor.copy(alpha = 0.72f),
                                    labelColor = onSurfaceVariantColor,
                                    selectedContainerColor = primaryColor.copy(alpha = 0.18f),
                                    selectedLabelColor = primaryColor
                                ),
                                modifier = Modifier.testTag("live_subtitles_toggle")
                            )
                        }

                        if (!voiceError.isNullOrBlank()) {
                            Text(
                                text = voiceError,
                                style = MaterialTheme.typography.bodyMedium,
                                color = warningColor
                            )
                        }

                        if (state.preferences.liveSubtitlesEnabled) {
                            if (partialTranscript.isNotBlank()) {
                                Text(
                                    text = "You: \"$partialTranscript\"",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = positiveColor
                                )
                            }

                            Text(
                                text = latestAssistant.ifBlank {
                                    if (state.livePersonaMode == LivePersonaMode.ICYNIGMA_DUPLEX) {
                                        "Tap the call button for a natural face-to-face conversation."
                                    } else {
                                        "Tap the microphone below to talk with Icynigma."
                                    }
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = onSurfaceColor,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Text(
                                text = if (duplexTelemetry.isCameraEnabled) {
                                    "Voice-first mode with active eye contact. Turn on Subtitles above to read captions."
                                } else {
                                    "Voice-first mode is active. Turn on Subtitles above if you prefer on-screen text."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = onSurfaceVariantColor
                            )
                        }
                    }
                }

                // Bottom Controls Dock
                if (state.livePersonaMode == LivePersonaMode.ICYNIGMA_DUPLEX) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AnimatedVisibility(
                            visible = duplexTelemetry.isDuplexSessionActive || liveState != NigmaLiveState.IDLE,
                            enter = fadeIn(tween(220)),
                            exit = fadeOut(tween(180))
                        ) {
                            VoiceRecordingWaveStrip(
                                liveState = liveState,
                                rmsLevel = rmsLevel
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Live Camera Vision Toggle
                            IconButton(
                                onClick = {
                                    if (duplexTelemetry.isCameraEnabled) {
                                        onToggleDuplexCamera(false)
                                    } else {
                                        val hasCam = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.CAMERA
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (hasCam) {
                                            onToggleDuplexCamera(true)
                                        } else {
                                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (duplexTelemetry.isCameraEnabled) primaryColor.copy(alpha = 0.2f) else surfaceVariantColor
                                    )
                                    .border(
                                        1.dp,
                                        if (duplexTelemetry.isCameraEnabled) primaryColor else outlineColor,
                                        CircleShape
                                    )
                                    .testTag("duplex_camera_toggle_button")
                            ) {
                                Icon(
                                    imageVector = if (duplexTelemetry.isCameraEnabled) Icons.Default.Videocam else Icons.Default.VideocamOff,
                                    contentDescription = "Toggle full-duplex live camera vision",
                                    tint = if (duplexTelemetry.isCameraEnabled) primaryColor else onSurfaceVariantColor
                                )
                            }

                            // Primary Full-Duplex Call Start / End Button
                            val inCall = duplexTelemetry.isDuplexSessionActive
                            Button(
                                onClick = {
                                    if (inCall) {
                                        onStopLive()
                                    } else {
                                        val hasMic = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (hasMic) {
                                            onStartDuplexCall()
                                        } else {
                                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    }
                                },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (inCall) secondaryColor else positiveColor,
                                    contentColor = onPrimaryColor
                                ),
                                modifier = Modifier
                                    .size(72.dp)
                                    .testTag("duplex_call_action_button")
                            ) {
                                Icon(
                                    imageVector = if (inCall) Icons.Default.CallEnd else Icons.Default.Call,
                                    contentDescription = if (inCall) "End full-duplex flow call" else "Start full-duplex flow call",
                                    modifier = Modifier.size(30.dp)
                                )
                            }

                            // Manual Barge-In ("Cut In") Button
                            val canCutIn = duplexTelemetry.isDuplexSessionActive &&
                                (liveState == NigmaLiveState.SPEAKING || liveState == NigmaLiveState.THINKING)
                            IconButton(
                                onClick = onBargeIn,
                                enabled = canCutIn,
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (canCutIn) warningColor.copy(alpha = 0.22f) else surfaceVariantColor
                                    )
                                    .border(
                                        1.dp,
                                        if (canCutIn) warningColor else outlineColor,
                                        CircleShape
                                    )
                                    .testTag("duplex_cut_in_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.RecordVoiceOver,
                                    contentDescription = "Interrupt and speak immediately",
                                    tint = if (canCutIn) warningColor else onSurfaceVariantColor
                                )
                            }
                        }

                        FilterChip(
                            selected = duplexTelemetry.isHandsFreeBargeInEnabled,
                            onClick = { onToggleHandsFreeBargeIn(!duplexTelemetry.isHandsFreeBargeInEnabled) },
                            label = {
                                Text(
                                    text = if (duplexTelemetry.isHandsFreeBargeInEnabled) {
                                        "Hands-Free AEC Barge-In: ON (${duplexTelemetry.turnCount} turns)"
                                    } else {
                                        "Hands-Free Barge-In: OFF (Tap Cut-In)"
                                    },
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = surfaceVariantColor.copy(alpha = 0.72f),
                                labelColor = onSurfaceVariantColor,
                                selectedContainerColor = positiveColor.copy(alpha = 0.16f),
                                selectedLabelColor = positiveColor
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = duplexTelemetry.isHandsFreeBargeInEnabled,
                                borderColor = outlineColor,
                                selectedBorderColor = positiveColor.copy(alpha = 0.75f)
                            ),
                            modifier = Modifier.testTag("duplex_barge_in_toggle")
                        )
                    }
                } else {
                    // Standard NIGMA-01 Turn Voice Orb
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val isActive = liveState != NigmaLiveState.IDLE
                        AnimatedVisibility(
                            visible = isActive,
                            enter = fadeIn(tween(220)),
                            exit = fadeOut(tween(180))
                        ) {
                            VoiceRecordingWaveStrip(
                                liveState = liveState,
                                rmsLevel = rmsLevel
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                        Button(
                            onClick = {
                                if (isActive) {
                                    onStopLive()
                                } else {
                                    val hasMic = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (hasMic) {
                                        onStartListening()
                                    } else {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isActive) secondaryColor else primaryColor,
                                contentColor = if (isActive) MaterialTheme.colorScheme.onSecondary else onPrimaryColor
                            ),
                            modifier = Modifier
                                .size(72.dp)
                                .testTag("live_mic_action_button")
                        ) {
                            Icon(
                                imageVector = if (isActive) Icons.Default.Stop else Icons.Default.Mic,
                                contentDescription = if (isActive) "Stop NIGMA-01 interaction" else "Start speaking to NIGMA-01",
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        }
                    }
                }
            }
        }
    }
}
