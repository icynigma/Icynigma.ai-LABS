package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.camera.CapturedCameraFrame
import com.example.data.local.ChatMessageEntity
import com.example.data.local.PromptTemplateEntity
import com.example.domain.CrewMember
import com.example.domain.IcynigmaDefaults
import com.example.domain.PersonaColorTags
import com.example.domain.RouteOrigin
import com.example.ui.AppUiState
import com.example.ui.components.AdaptiveIdlePromptStage
import com.example.ui.components.CameraXVisionDialog
import com.example.ui.components.CyberAvatarPortrait
import com.example.ui.components.IcynigmaLogoMark
import com.example.ui.components.PulsingNeonDot
import com.example.ui.components.SavedPromptTemplatesSheet
import com.example.ui.components.subtleNeonGlow
import com.example.ui.theme.LocalIcynigmaGlassTokens
import com.example.voice.TtsPlaybackState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    state: AppUiState,
    ttsState: TtsPlaybackState,
    onComposerChange: (String) -> Unit,
    onSendPrompt: () -> Unit,
    onStopGeneration: () -> Unit,
    onToggleWebSearch: () -> Unit,
    onToggleCouncil: () -> Unit,
    onSelectCrewLock: (CrewMember?) -> Unit,
    onSelectCustomPersona: (String?) -> Unit = {},
    onOpenTapTempo: () -> Unit,
    onRecordTap: () -> Unit,
    onResetTaps: () -> Unit,
    onInsertTapBpm: () -> Unit,
    onDismissTapTempo: () -> Unit,
    onToggleChatAutoSpeak: (Boolean) -> Unit,
    onToggleSpeakMessage: (Long, String) -> Unit,
    onAttachImage: (Uri) -> Unit,
    onAttachCameraXFrame: (CapturedCameraFrame) -> Unit,
    onAnalyzeCameraXWithGemini: (CapturedCameraFrame, String) -> Unit,
    onAttachDocument: (Uri) -> Unit,
    onClearAttachment: () -> Unit,
    onSelectThread: (Long) -> Unit,
    onNewThread: () -> Unit,
    onDeleteThread: (Long) -> Unit,
    onOpenImeAuth: (String?) -> Unit,
    onNavigateToLive: () -> Unit,
    onOpenTerminal: () -> Unit = {},
    onOpenWorkflows: () -> Unit = {},
    onSelectStarterModel: (String) -> Unit = {},
    onApplyTemplate: (PromptTemplateEntity) -> Unit = { tpl -> onComposerChange(tpl.content) },
    onSaveTemplate: (String, String, String) -> Unit = { _, _, _ -> },
    onUpdateTemplate: (PromptTemplateEntity, String, String, String) -> Unit = { _, _, _, _ -> },
    onDeleteTemplate: (PromptTemplateEntity) -> Unit = {},
    onRestoreTemplatePresets: () -> Unit = {},
    onDismissBanner: () -> Unit,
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
    val errorColor = MaterialTheme.colorScheme.error
    var showThreadsSheet by remember { mutableStateOf(false) }
    var showCameraXDialog by remember { mutableStateOf(false) }
    var showTemplatesSheet by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    var knownMessageIds by remember(state.activeThreadId) {
        mutableStateOf(state.messages.map { it.id }.toSet())
    }
    var typewriterMessageId by remember(state.activeThreadId) { mutableStateOf<Long?>(null) }
    var typewriterRevealedLength by remember(state.activeThreadId) { mutableIntStateOf(0) }

    val activeTypewriterMessage = remember(state.messages, typewriterMessageId) {
        typewriterMessageId?.let { id -> state.messages.firstOrNull { it.id == id } }
    }

    LaunchedEffect(state.messages.map { it.id }) {
        val newestAssistant = state.messages.lastOrNull {
            it.role == "assistant" && it.content.isNotBlank() && it.id !in knownMessageIds
        }
        if (newestAssistant != null) {
            typewriterMessageId = newestAssistant.id
            typewriterRevealedLength = 0
        }
        knownMessageIds = state.messages.map { it.id }.toSet()
    }

    LaunchedEffect(activeTypewriterMessage?.id, activeTypewriterMessage?.content?.length) {
        val targetMsg = activeTypewriterMessage ?: return@LaunchedEffect
        val fullText = targetMsg.content
        if (fullText.isBlank()) return@LaunchedEffect
        while (typewriterMessageId == targetMsg.id && typewriterRevealedLength < fullText.length) {
            val remaining = fullText.length - typewriterRevealedLength
            val baseChunk = when {
                fullText.length > 900 -> 16
                fullText.length > 400 -> 9
                fullText.length > 140 -> 5
                else -> 3
            }
            val nextIndex = (typewriterRevealedLength + baseChunk).coerceAtMost(fullText.length)
            typewriterRevealedLength = nextIndex
            val lastChar = fullText.getOrNull(nextIndex - 1)
            val pauseMs = when (lastChar) {
                '.', '!', '?', '\n' -> 42L
                ',', ';', ':' -> 26L
                else -> 16L
            }
            if (remaining > 0) delay(pauseMs)
        }
        if (typewriterMessageId == targetMsg.id && !state.isGenerating && typewriterRevealedLength >= fullText.length) {
            typewriterMessageId = null
        }
    }

    val scrollBucket = if (typewriterMessageId != null) typewriterRevealedLength / 120 else 0
    LaunchedEffect(state.messages.size, state.messages.lastOrNull()?.content?.length, scrollBucket) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> uri?.let(onAttachImage) }
    )

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> uri?.let(onAttachDocument) }
    )

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (granted) {
                showCameraXDialog = true
            } else {
                onOpenImeAuth("Camera permission was denied. Enable Camera access in Android Settings to use CameraX Vision.")
            }
        }
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
        ) {
            // Top Telemetry Bar
            ChatHeaderBar(
                state = state,
                onOpenThreads = { showThreadsSheet = true },
                onOpenTerminal = onOpenTerminal,
                onOpenWorkflows = onOpenWorkflows,
                onOpenImeAuth = { onOpenImeAuth(null) }
            )

            // Status / Error Banner
            AnimatedVisibility(visible = !state.errorMessage.isNullOrBlank() || !state.statusBanner.isNullOrBlank()) {
                val isError = !state.errorMessage.isNullOrBlank()
                val bannerAccent = if (isError) errorColor else glassTokens.statusPositiveColor
                Surface(
                    color = bannerAccent.copy(alpha = 0.14f),
                    border = BorderStroke(
                        1.dp,
                        bannerAccent.copy(alpha = 0.5f)
                    ),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = state.errorMessage ?: state.statusBanner.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = onSurfaceColor,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onDismissBanner,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Dismiss banner", tint = onSurfaceVariantColor)
                        }
                    }
                }
            }

            // Message Feed / Empty State
            if (state.messages.isEmpty()) {
                EmptyChatState(
                    isImeSignedIn = state.isImeSignedIn,
                    onQuickPrompt = { prompt ->
                        onComposerChange(prompt)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.messages, key = { it.id }) { msg ->
                        val isSpeakingThis = ttsState.isSpeaking && ttsState.activeMessageId == msg.id
                        val isTypewritingThis = typewriterMessageId == msg.id &&
                            typewriterRevealedLength < msg.content.length
                        val displayedContent = if (isTypewritingThis) {
                            msg.content.take(typewriterRevealedLength)
                        } else {
                            msg.content
                        }
                        ChatMessageCard(
                            message = msg,
                            displayedContent = displayedContent,
                            isTypewriting = isTypewritingThis,
                            onSkipTypewriter = {
                                typewriterRevealedLength = msg.content.length
                                typewriterMessageId = null
                            },
                            isSpeaking = isSpeakingThis,
                            onToggleSpeak = { onToggleSpeakMessage(msg.id, msg.content) }
                        )
                    }
                }
            }

            // Pending Attachment Preview
            AnimatedVisibility(visible = state.pendingAttachment != null) {
                val attachment = state.pendingAttachment
                if (attachment != null) {
                    Surface(
                        color = surfaceVariantColor,
                        border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.5f)),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (attachment.isImage) {
                                AsyncImage(
                                    model = Uri.parse(attachment.uriString),
                                    contentDescription = "Attached preview image",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.AttachFile,
                                    contentDescription = "Attached document",
                                    tint = primaryColor
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = attachment.displayName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = onSurfaceColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (attachment.isImage) "Multimodal Vision Payload" else "Document Context Attached",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = primaryColor
                                )
                            }
                            IconButton(
                                onClick = onClearAttachment,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("clear_attachment_button")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Remove attachment", tint = onSurfaceVariantColor)
                            }
                        }
                    }
                }
            }

            // Composer Dock
            Surface(
                color = surfaceColor,
                border = BorderStroke(1.dp, glassTokens.specularBorderBrush),
                shadowElevation = if (glassTokens.isLight) 6.dp else 2.dp,
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Persona Focus Selector
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = state.lockedCrew == null && state.activeCustomPersona == null,
                            onClick = { onSelectCrewLock(null) },
                            label = { Text("Auto (${state.activeCrew.codename.removePrefix("THE ")})") },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = surfaceVariantColor.copy(alpha = 0.72f),
                                labelColor = onSurfaceVariantColor,
                                selectedContainerColor = primaryColor.copy(alpha = 0.18f),
                                selectedLabelColor = primaryColor
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = state.lockedCrew == null && state.activeCustomPersona == null,
                                borderColor = outlineColor,
                                selectedBorderColor = primaryColor.copy(alpha = 0.75f)
                            ),
                            modifier = Modifier.testTag("crew_chip_auto")
                        )
                        CrewMember.entries.forEach { member ->
                            val isLocked = state.lockedCrew == member && state.activeCustomPersona == null
                            FilterChip(
                                selected = isLocked,
                                onClick = { onSelectCrewLock(if (isLocked) null else member) },
                                label = { Text(member.codename.removePrefix("THE ")) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = surfaceVariantColor.copy(alpha = 0.72f),
                                    labelColor = onSurfaceVariantColor,
                                    selectedContainerColor = tertiaryColor.copy(alpha = 0.20f),
                                    selectedLabelColor = primaryColor
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isLocked,
                                    borderColor = outlineColor,
                                    selectedBorderColor = primaryColor.copy(alpha = 0.75f)
                                ),
                                modifier = Modifier.testTag("crew_chip_${member.id}")
                            )
                        }
                        state.customPersonas.forEach { persona ->
                            val isSelected = state.activeCustomPersona?.id == persona.id
                            val tagColor = Color(PersonaColorTags.toColorLong(persona.colorHex))
                            FilterChip(
                                selected = isSelected,
                                onClick = { onSelectCustomPersona(if (isSelected) null else persona.id) },
                                label = { Text(persona.codename) },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(tagColor)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = surfaceVariantColor.copy(alpha = 0.72f),
                                    labelColor = onSurfaceVariantColor,
                                    selectedContainerColor = tagColor.copy(alpha = 0.22f),
                                    selectedLabelColor = onSurfaceColor
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isSelected,
                                    borderColor = tagColor.copy(alpha = 0.45f),
                                    selectedBorderColor = tagColor
                                ),
                                modifier = Modifier.testTag("custom_persona_chip_${persona.id}")
                            )
                        }
                    }

                    // Quick Mode / Gating Strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = state.webSearchToggleForNextPrompt,
                                onClick = onToggleWebSearch,
                                label = { Text("Web") },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.Public,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = surfaceVariantColor.copy(alpha = 0.72f),
                                    labelColor = onSurfaceVariantColor,
                                    iconColor = onSurfaceVariantColor,
                                    selectedContainerColor = primaryColor.copy(alpha = 0.18f),
                                    selectedLabelColor = primaryColor,
                                    selectedLeadingIconColor = primaryColor
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = state.webSearchToggleForNextPrompt,
                                    borderColor = outlineColor,
                                    selectedBorderColor = primaryColor.copy(alpha = 0.75f)
                                ),
                                modifier = Modifier.testTag("toggle_web_search_chip")
                            )
                            FilterChip(
                                selected = state.councilModeNextPrompt,
                                onClick = onToggleCouncil,
                                label = { Text("Council") },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = surfaceVariantColor.copy(alpha = 0.72f),
                                    labelColor = onSurfaceVariantColor,
                                    selectedContainerColor = secondaryColor.copy(alpha = 0.18f),
                                    selectedLabelColor = secondaryColor
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = state.councilModeNextPrompt,
                                    borderColor = outlineColor,
                                    selectedBorderColor = secondaryColor.copy(alpha = 0.75f)
                                ),
                                modifier = Modifier.testTag("toggle_council_chip")
                            )
                            FilterChip(
                                selected = showTemplatesSheet,
                                onClick = { showTemplatesSheet = true },
                                label = { Text("Templates") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = surfaceVariantColor.copy(alpha = 0.72f),
                                    labelColor = onSurfaceVariantColor,
                                    iconColor = primaryColor,
                                    selectedContainerColor = primaryColor.copy(alpha = 0.18f),
                                    selectedLabelColor = primaryColor,
                                    selectedLeadingIconColor = primaryColor
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = showTemplatesSheet,
                                    borderColor = outlineColor,
                                    selectedBorderColor = primaryColor.copy(alpha = 0.75f)
                                ),
                                modifier = Modifier.testTag("open_prompt_templates_chip")
                            )
                            FilterChip(
                                selected = false,
                                onClick = onOpenTapTempo,
                                label = { Text("Tap BPM") },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = surfaceVariantColor.copy(alpha = 0.72f),
                                    labelColor = onSurfaceVariantColor
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = false,
                                    borderColor = outlineColor
                                ),
                                modifier = Modifier.testTag("open_tap_tempo_chip")
                            )
                            FilterChip(
                                selected = state.preferences.chatAutoSpeak,
                                onClick = { onToggleChatAutoSpeak(!state.preferences.chatAutoSpeak) },
                                label = { Text("Speak") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (state.preferences.chatAutoSpeak) {
                                            Icons.AutoMirrored.Filled.VolumeUp
                                        } else {
                                            Icons.AutoMirrored.Filled.VolumeOff
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = surfaceVariantColor.copy(alpha = 0.72f),
                                    labelColor = onSurfaceVariantColor,
                                    iconColor = onSurfaceVariantColor,
                                    selectedContainerColor = glassTokens.statusPositiveColor.copy(alpha = 0.16f),
                                    selectedLabelColor = glassTokens.statusPositiveColor,
                                    selectedLeadingIconColor = glassTokens.statusPositiveColor
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = state.preferences.chatAutoSpeak,
                                    borderColor = outlineColor,
                                    selectedBorderColor = glassTokens.statusPositiveColor.copy(alpha = 0.75f)
                                ),
                                modifier = Modifier.testTag("toggle_chat_autospeak_chip")
                            )
                            if (!state.isImeSignedIn) {
                                Surface(
                                    color = glassTokens.statusWarningColor.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .clickable { onOpenImeAuth(null) }
                                        .testTag("guest_cap_badge")
                                ) {
                                    Text(
                                        text = "${state.composerText.length} / 7,000",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (state.isGuestOverLimit) secondaryColor else glassTokens.statusWarningColor,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        // Attachment & Live Voice Action Icons
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    if (!state.isImeSignedIn) {
                                        onOpenImeAuth("Image uploads are unlocked for signed-in IME Accounts.")
                                    } else {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("attach_photo_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Image,
                                    contentDescription = stringResource(R.string.cd_attach_photo),
                                    tint = if (state.isImeSignedIn) primaryColor else glassTokens.textMutedColor
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (!state.isImeSignedIn) {
                                        onOpenImeAuth("Camera Vision capture requires a signed-in IME Account.")
                                    } else {
                                        val hasCam = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.CAMERA
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (hasCam) {
                                            showCameraXDialog = true
                                        } else {
                                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("capture_camera_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CameraAlt,
                                    contentDescription = stringResource(R.string.cd_capture_camera),
                                    tint = if (state.isImeSignedIn) primaryColor else glassTokens.textMutedColor
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (!state.isImeSignedIn) {
                                        onOpenImeAuth("Document uploads require a signed-in IME Account.")
                                    } else {
                                        documentPickerLauncher.launch(arrayOf("text/*", "application/json", "application/pdf"))
                                    }
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("attach_file_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AttachFile,
                                    contentDescription = stringResource(R.string.cd_attach_file),
                                    tint = if (state.isImeSignedIn) primaryColor else glassTokens.textMutedColor
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (!state.isImeSignedIn) {
                                        onOpenImeAuth("NIGMA-01 Live Voice is exclusive to signed-in IME Accounts.")
                                    } else {
                                        onNavigateToLive()
                                    }
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("quick_live_button")
                            ) {
                                Icon(
                                    imageVector = if (state.isImeSignedIn) Icons.Default.GraphicEq else Icons.Default.Lock,
                                    contentDescription = stringResource(R.string.cd_live_voice),
                                    tint = if (state.isImeSignedIn) secondaryColor else glassTokens.textMutedColor
                                )
                            }
                        }
                    }

                    // Input + Send / Stop Row (animation lives inside the empty prompt bar and disappears as soon as user types)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = state.composerText.isEmpty(),
                                    enter = fadeIn(animationSpec = tween(220)),
                                    exit = fadeOut(animationSpec = tween(100)),
                                    modifier = Modifier.matchParentSize()
                                ) {
                                    AdaptiveIdlePromptStage(
                                        userPromptCount = state.preferences.userPromptCount,
                                        isInternetOnline = state.isInternetOnline,
                                        forceOfflineMode = state.forceOfflineMode,
                                        activeRouteOrigin = state.activeRouteOrigin,
                                        selectedModelId = state.preferences.selectedModelId,
                                        hackerThemeEnabled = state.preferences.isDeveloperUnlocked && state.preferences.hackerThemeEnabled,
                                        embeddedInInput = true,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }

                                OutlinedTextField(
                                    value = state.composerText,
                                    onValueChange = onComposerChange,
                                    placeholder = {
                                        Text(
                                            text = when {
                                                state.isImeSignedIn && state.preferences.isDeveloperUnlocked ->
                                                    "Message Icynigma, !cmd or @web..."
                                                state.isImeSignedIn ->
                                                    "Message Icynigma or @web..."
                                                else ->
                                                    "Ask Icynigma..."
                                            },
                                            color = glassTokens.textMutedColor,
                                            maxLines = 1
                                        )
                                    },
                                    maxLines = 4,
                                    isError = state.isGuestOverLimit,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = onSurfaceColor,
                                        unfocusedTextColor = onSurfaceColor,
                                        focusedContainerColor = Color.Transparent,
                                        unfocusedContainerColor = Color.Transparent,
                                        focusedBorderColor = primaryColor,
                                        unfocusedBorderColor = outlineColor,
                                        errorBorderColor = secondaryColor,
                                        cursorColor = primaryColor
                                    ),
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("chat_composer_input")
                                )
                            }
                        }

                        val sendGlowColor = if (state.isGenerating) secondaryColor else primaryColor
                        val sendEnabled = state.isGenerating || state.composerText.isNotBlank()
                        Surface(
                            color = sendGlowColor,
                            shape = CircleShape,
                            modifier = Modifier
                                .size(52.dp)
                                .subtleNeonGlow(
                                    glowColor = sendGlowColor,
                                    cornerRadius = 26.dp,
                                    enabled = sendEnabled,
                                    maxSpreadDp = 6.dp,
                                    minAlpha = 0.12f,
                                    maxAlpha = 0.36f
                                )
                                .clickable(enabled = sendEnabled) {
                                    if (state.isGenerating) onStopGeneration() else onSendPrompt()
                                }
                                .testTag("chat_send_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (state.isGenerating) Icons.Default.Stop else Icons.AutoMirrored.Filled.Send,
                                    contentDescription = stringResource(R.string.cd_send_message),
                                    tint = if (state.isGenerating) MaterialTheme.colorScheme.onSecondary else onPrimaryColor
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTemplatesSheet) {
        SavedPromptTemplatesSheet(
            templates = state.promptTemplates,
            onSelectTemplate = { template ->
                onApplyTemplate(template)
                showTemplatesSheet = false
            },
            onSaveNewTemplate = onSaveTemplate,
            onUpdateTemplate = onUpdateTemplate,
            onDeleteTemplate = onDeleteTemplate,
            onRestorePresets = onRestoreTemplatePresets,
            onDismiss = { showTemplatesSheet = false },
            isCloudSignedIn = state.isCloudSignedIn
        )
    }

    if (showThreadsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showThreadsSheet = false },
            containerColor = surfaceColor,
            contentColor = onSurfaceColor
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Conversations", style = MaterialTheme.typography.titleLarge)
                    TextButton(
                        onClick = {
                            onNewThread()
                            showThreadsSheet = false
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("new_thread_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = primaryColor)
                        Spacer(Modifier.width(4.dp))
                        Text("New Chat", color = primaryColor)
                    }
                }
                state.threads.forEach { thread ->
                    val isSelected = thread.id == state.activeThreadId
                    Surface(
                        color = if (isSelected) primaryColor.copy(alpha = 0.12f) else surfaceVariantColor,
                        border = BorderStroke(1.dp, if (isSelected) primaryColor else outlineColor),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectThread(thread.id)
                                showThreadsSheet = false
                            }
                            .testTag("thread_item_${thread.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = thread.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = onSurfaceColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (state.threads.size > 1) {
                                IconButton(
                                    onClick = { onDeleteThread(thread.id) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        Icons.Default.DeleteOutline,
                                        contentDescription = "Delete session",
                                        tint = onSurfaceVariantColor
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCameraXDialog) {
        CameraXVisionDialog(
            onDismiss = { showCameraXDialog = false },
            onAttachFrameOnly = { frame ->
                showCameraXDialog = false
                onAttachCameraXFrame(frame)
            },
            onAnalyzeFrameWithGemini = { frame, prompt ->
                showCameraXDialog = false
                onAnalyzeCameraXWithGemini(frame, prompt)
            },
            onPickFromGalleryFallback = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }
        )
    }

    if (state.showTapTempoDialog) {
        AlertDialog(
            onDismissRequest = onDismissTapTempo,
            containerColor = surfaceColor,
            title = {
                Text("THE STUDIO — TAP TEMPO", color = primaryColor)
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = state.tapBpmResult?.let { "$it BPM" } ?: "Tap 4–8 times to the beat",
                        style = MaterialTheme.typography.headlineMedium,
                        color = onSurfaceColor
                    )
                    Text(
                        text = "${state.tapTimestampsMs.size} / 8 taps recorded",
                        style = MaterialTheme.typography.labelMedium,
                        color = onSurfaceVariantColor
                    )
                    Button(
                        onClick = onRecordTap,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = primaryColor,
                            contentColor = onPrimaryColor
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .subtleNeonGlow(
                                glowColor = primaryColor,
                                cornerRadius = 32.dp,
                                maxSpreadDp = 6.dp,
                                minAlpha = 0.10f,
                                maxAlpha = 0.30f
                            )
                            .testTag("studio_tap_pad_button")
                    ) {
                        Text("TAP BEAT", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onResetTaps,
                        border = BorderStroke(1.dp, outlineColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Reset Taps", color = onSurfaceVariantColor)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = onInsertTapBpm,
                    enabled = state.tapBpmResult != null,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = glassTokens.statusPositiveColor,
                        contentColor = onPrimaryColor
                    )
                ) {
                    Text("Send Grid to Chat")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissTapTempo) { Text("Close") }
            }
        )
    }

    // Users land directly on the working iEnigma AI Default with zero blocking dialog.
}

@Composable
private fun ChatHeaderBar(
    state: AppUiState,
    onOpenThreads: () -> Unit,
    onOpenTerminal: () -> Unit,
    onOpenWorkflows: () -> Unit,
    onOpenImeAuth: () -> Unit
) {
    val glassTokens = LocalIcynigmaGlassTokens.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        color = glassTokens.panelContainerColor.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, glassTokens.specularBorderBrush),
        shadowElevation = if (glassTokens.isLight) 4.dp else 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                IcynigmaLogoMark(modifier = Modifier.size(30.dp))
                Column {
                    Text(
                        text = "Icynigma.ai",
                        style = MaterialTheme.typography.titleMedium,
                        color = onSurfaceColor
                    )
                    val routeColor = when (state.activeRouteOrigin) {
                        RouteOrigin.NATIVE_LOCAL_LLAMA -> glassTokens.statusPositiveColor
                        RouteOrigin.OLLAMA_PRIMARY -> glassTokens.statusPositiveColor
                        RouteOrigin.OLLAMA_QWEN_FALLBACK -> glassTokens.statusWarningColor
                        RouteOrigin.UNIVERSAL_API -> primaryColor
                        RouteOrigin.FREE_CLOUD_OPEN -> glassTokens.statusPositiveColor
                        RouteOrigin.GEMINI_CLOUD_FALLBACK -> primaryColor
                        RouteOrigin.LOCAL_OFFLINE_AGENT -> primaryColor
                        RouteOrigin.TOOL_BRIDGE -> tertiaryColor
                    }
                    val focusLabel = when {
                        state.preferences.isDeveloperUnlocked && state.preferences.hackerThemeEnabled -> "HACKER MODE • ROOT"
                        state.lockedCrew != null -> state.lockedCrew.codename
                        state.preferences.selectedModelId == IcynigmaDefaults.DEFAULT_IENIGMA_MODEL_ID ->
                            "${IcynigmaDefaults.IENIGMA_DISPLAY_NAME} • Always-On Default"
                        else -> "Personal Companion"
                    }
                    Surface(
                        color = routeColor.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, routeColor.copy(alpha = 0.42f)),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .subtleNeonGlow(
                                glowColor = routeColor,
                                cornerRadius = 16.dp,
                                maxSpreadDp = 4.dp,
                                minAlpha = 0.08f,
                                maxAlpha = 0.26f,
                                durationMs = 2100
                            )
                            .testTag("active_route_indicator")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            PulsingNeonDot(color = routeColor, size = 6.dp)
                            Text(
                                text = focusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = routeColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (state.preferences.isDeveloperUnlocked) {
                    IconButton(
                        onClick = onOpenTerminal,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("chat_open_terminal_button")
                    ) {
                        Icon(Icons.Default.Terminal, contentDescription = "Open Linux Terminal", tint = primaryColor)
                    }
                }
                IconButton(
                    onClick = onOpenWorkflows,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("chat_open_workflows_button")
                ) {
                    Icon(Icons.Default.Hub, contentDescription = "Open Visual Workflow Builder", tint = primaryColor)
                }
                IconButton(
                    onClick = onOpenThreads,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("threads_menu_button")
                ) {
                    Icon(Icons.Default.Forum, contentDescription = "Switch conversations", tint = onSurfaceVariantColor)
                }

                Surface(
                    color = if (state.isImeSignedIn) MaterialTheme.colorScheme.surfaceVariant else primaryColor.copy(alpha = 0.14f),
                    border = BorderStroke(
                        1.dp,
                        if (state.isImeSignedIn) MaterialTheme.colorScheme.outlineVariant else primaryColor
                    ),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .clickable(onClick = onOpenImeAuth)
                        .testTag("header_ime_profile_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val active = state.activeAccount
                        if (active != null) {
                            CyberAvatarPortrait(
                                avatarId = active.avatarId,
                                modifier = Modifier.size(24.dp),
                                isSelected = true
                            )
                            Text(
                                text = "@${active.handle}",
                                style = MaterialTheme.typography.labelMedium,
                                color = onSurfaceColor,
                                maxLines = 1
                            )
                        } else {
                            Text(
                                text = "Guest • Sign In",
                                style = MaterialTheme.typography.labelMedium,
                                color = primaryColor,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyChatState(
    isImeSignedIn: Boolean,
    onQuickPrompt: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val glassTokens = LocalIcynigmaGlassTokens.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant

    val starterPrompts = listOf(
        "Help me organize my goals for today",
        "/pulse Give me an amapiano beat idea in F minor",
        "/terminal",
        "/help"
    )
    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(
                            primaryColor.copy(alpha = 0.22f),
                            tertiaryColor.copy(alpha = 0.12f),
                            glassTokens.panelContainerColor
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            IcynigmaLogoMark(modifier = Modifier.size(52.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "ICYNIGMA.AI",
            style = MaterialTheme.typography.headlineMedium,
            color = onSurfaceColor
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (isImeSignedIn) {
                "Your personal AI companion — learns how you work from a clean slate with voice, vision, universal APIs, and a live Linux terminal."
            } else {
                "Ask anything right away, or sign in to build your private personal memory, live 3D voice companion, and tools."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = onSurfaceVariantColor
        )
        Spacer(Modifier.height(20.dp))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(horizontal = 4.dp)
        ) {
            items(starterPrompts) { prompt ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, glassTokens.specularBorderBrush),
                    shadowElevation = if (glassTokens.isLight) 3.dp else 1.dp,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .widthIn(max = 220.dp)
                        .clickable { onQuickPrompt(prompt) }
                        .testTag("empty_quick_prompt_${starterPrompts.indexOf(prompt)}")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = primaryColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = prompt,
                            style = MaterialTheme.typography.bodyMedium,
                            color = onSurfaceColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatMessageCard(
    message: ChatMessageEntity,
    displayedContent: String = message.content,
    isTypewriting: Boolean = false,
    onSkipTypewriter: () -> Unit = {},
    isSpeaking: Boolean,
    onToggleSpeak: () -> Unit
) {
    val glassTokens = LocalIcynigmaGlassTokens.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val isUser = message.role == "user"
    val userContainerColor = if (glassTokens.isLight) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
    } else {
        primaryColor.copy(alpha = 0.16f)
    }
    val bubbleTextColor = if (isUser && glassTokens.isLight) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = if (isUser) userContainerColor else glassTokens.panelContainerColor,
            border = if (isUser) {
                BorderStroke(1.dp, primaryColor.copy(alpha = 0.55f))
            } else {
                BorderStroke(1.dp, glassTokens.specularBorderBrush)
            },
            shadowElevation = if (glassTokens.isLight) 4.dp else 1.dp,
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp
            ),
            modifier = Modifier.widthIn(max = 560.dp)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (isUser) "YOU" else "ICYNIGMA",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isUser) primaryColor else secondaryColor,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (!isUser && !message.providerTag.isNullOrBlank()) {
                            Text(
                                text = "• ${message.providerTag}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (!isUser && isTypewriting) {
                            TextButton(
                                onClick = onSkipTypewriter,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("skip_typewriter_button")
                            ) {
                                Text(
                                    text = "Skip",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = primaryColor,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        if (!isUser && message.content.isNotBlank()) {
                            IconButton(
                                onClick = onToggleSpeak,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("speak_message_${message.id}")
                            ) {
                                Icon(
                                    imageVector = if (isSpeaking) {
                                        Icons.Default.StopCircle
                                    } else {
                                        Icons.AutoMirrored.Filled.VolumeUp
                                    },
                                    contentDescription = if (isSpeaking) {
                                        stringResource(R.string.cd_stop_speaking)
                                    } else {
                                        stringResource(R.string.cd_speak_message)
                                    },
                                    tint = if (isSpeaking) secondaryColor else primaryColor
                                )
                            }
                        }
                    }
                }

                if (!message.toolTrace.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "Tools: ${message.toolTrace}",
                            style = MaterialTheme.typography.labelSmall,
                            color = primaryColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                if (!message.imageUri.isNullOrBlank()) {
                    AsyncImage(
                        model = Uri.parse(message.imageUri),
                        contentDescription = "Uploaded vision image",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                }

                val cursorAlpha = if (isTypewriting) {
                    val transition = rememberInfiniteTransition(label = "typewriter_cursor")
                    val animated by transition.animateFloat(
                        initialValue = 1f,
                        targetValue = 0.15f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 520, easing = LinearEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "typewriter_cursor_alpha"
                    )
                    animated
                } else {
                    0f
                }

                val bodyText = if (isTypewriting) {
                    buildAnnotatedString {
                        append(displayedContent)
                        withStyle(SpanStyle(color = primaryColor.copy(alpha = cursorAlpha))) {
                            append(" ▌")
                        }
                    }
                } else {
                    buildAnnotatedString {
                        append(message.content.ifBlank { "Thinking..." })
                    }
                }

                Text(
                    text = bodyText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = bubbleTextColor
                )
            }
        }
    }
}
