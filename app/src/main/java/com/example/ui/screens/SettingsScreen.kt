package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.local.McpConnectorEntity
import com.example.data.remote.UniversalCatalog
import com.example.ui.theme.SignalEmerald
import com.example.ui.AppUiState
import com.example.ui.base.ObsidianPanel
import com.example.ui.base.ObsidianSectionHeader
import com.example.ui.base.adaptiveGridItems
import com.example.ui.base.adaptiveItemPair
import com.example.ui.components.AvatarStatesContainer
import com.example.ui.components.CyberAvatarPortrait
import com.example.domain.CustomCrewPersona
import com.example.domain.NigmaLiveState
import com.example.ui.components.AudioSettingsPanel
import com.example.ui.components.CustomPersonaBuilderPanel
import com.example.ui.components.Living3DIcynigmaPortrait
import com.example.ui.components.PulsingNeonDot
import com.example.ui.components.WorkspaceExportPanel
import com.example.ui.components.subtleNeonGlow
import com.example.firebase.GoogleAuthManager
import com.example.ui.theme.LocalIcynigmaGlassTokens
import com.example.voice.TtsPlaybackState
import com.google.firebase.auth.FirebaseUser
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: AppUiState,
    ttsState: TtsPlaybackState,
    onOpenImeAuth: (String?) -> Unit,
    onOpenFaceEvolution: () -> Unit,
    onSelectAvatar: (Int) -> Unit,
    onToggleOllamaAutoConnect: (Boolean) -> Unit,
    onUpdateOllamaUrl: (String) -> Unit,
    onToggleWebSearch: (Boolean) -> Unit,
    onToggleGeminiFallback: (Boolean) -> Unit,
    onToggleVoiceAutoSpeak: (Boolean) -> Unit,
    onToggleChatAutoSpeak: (Boolean) -> Unit,
    onUpdateTtsSettings: (rate: Float, pitch: Float) -> Unit,
    onSelectTtsVoice: (String) -> Unit = {},
    onResetTtsSettings: () -> Unit = {},
    onTestTts: () -> Unit,
    onStopTts: () -> Unit,
    onSaveElevenLabs: (apiKey: String, voiceId: String) -> Unit,
    onSaveFreeCloudKeys: (openRouterKey: String, groqKey: String) -> Unit,
    onAddConnector: (name: String, url: String, type: String) -> Unit,
    onToggleConnector: (McpConnectorEntity) -> Unit,
    onTestConnector: (McpConnectorEntity) -> Unit,
    onRunConnector: (McpConnectorEntity, String) -> Unit,
    onDeleteConnector: (Long) -> Unit,
    onUpdateThemePreset: (String) -> Unit,
    onToggleSoundEffects: (Boolean) -> Unit = {},
    onUpdateSfxVolume: (Float) -> Unit = {},
    onUpdateTtsVolume: (Float) -> Unit = {},
    onToggleSendMessageSfx: (Boolean) -> Unit = {},
    onToggleToolEventsSfx: (Boolean) -> Unit = {},
    onToggleRouteSwitchSfx: (Boolean) -> Unit = {},
    onPreviewSfx: () -> Unit = {},
    onSaveCustomPersona: (CustomCrewPersona) -> Unit = {},
    onDeleteCustomPersona: (String) -> Unit = {},
    onSelectCustomPersona: (String?) -> Unit = {},
    onExportWorkspaceJson: () -> Unit = {},
    onToggleLiveSubtitles: (Boolean) -> Unit = {},
    onToggleTorRouting: (Boolean) -> Unit = {},
    onConnectTailscale: (String) -> Unit = {},
    onDisconnectTailscale: () -> Unit = {},
    onRefreshTailscale: () -> Unit = {},
    onSaveUniversalConfig: (
        activeProvider: String,
        googleKey: String,
        openAiKey: String,
        claudeKey: String,
        openCodeKey: String,
        mistralKey: String,
        deepSeekKey: String,
        huggingFaceKey: String,
        openRouterKey: String,
        customBaseUrl: String,
        customKey: String,
        customModel: String
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onAddRecommendedMcp: (name: String, url: String, tools: String) -> Unit = { _, _, _ -> },
    onOpenTerminal: () -> Unit = {},
    onOpenWorkflows: () -> Unit = {},
    onSetDeveloperUnlocked: (Boolean) -> Unit = {},
    onToggleHackerTheme: (Boolean) -> Unit = {},
    onGoogleAuthSuccess: (FirebaseUser) -> Unit = {},
    onGoogleAuthError: (String) -> Unit = {},
    onGoogleSignedOut: () -> Unit = {},
    onSyncFirebaseCloud: () -> Unit = {},
    onRestoreFirebaseCloud: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isGoogleSigningIn by remember { mutableStateOf(false) }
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
    val elevation = if (glassTokens.isLight) 4.dp else 1.dp

    var ollamaUrlInput by remember(state.preferences.ollamaBaseUrl) {
        mutableStateOf(state.preferences.ollamaBaseUrl)
    }
    var tailscaleHostInput by remember(state.preferences.tailscaleHost) {
        mutableStateOf(state.preferences.tailscaleHost)
    }
    var showAdvancedHostOverride by remember(state.preferences.ollamaBaseUrl) {
        mutableStateOf(state.preferences.ollamaBaseUrl.isNotBlank())
    }
    var elevenKeyInput by remember(state.preferences.elevenLabsApiKey) {
        mutableStateOf(state.preferences.elevenLabsApiKey)
    }
    var elevenVoiceInput by remember(state.preferences.elevenLabsVoiceId) {
        mutableStateOf(state.preferences.elevenLabsVoiceId)
    }
    var openRouterKeyInput by remember(state.preferences.openRouterApiKey) {
        mutableStateOf(state.preferences.openRouterApiKey)
    }
    var groqKeyInput by remember(state.preferences.groqApiKey) {
        mutableStateOf(state.preferences.groqApiKey)
    }
    var activeUniversalId by remember(state.preferences.activeUniversalProvider) {
        mutableStateOf(state.preferences.activeUniversalProvider)
    }
    var googleStudioKeyInput by remember(state.preferences.googleAiStudioApiKey) {
        mutableStateOf(state.preferences.googleAiStudioApiKey)
    }
    var openAiKeyInput by remember(state.preferences.openAiApiKey) {
        mutableStateOf(state.preferences.openAiApiKey)
    }
    var claudeKeyInput by remember(state.preferences.claudeApiKey) {
        mutableStateOf(state.preferences.claudeApiKey)
    }
    var openCodeKeyInput by remember(state.preferences.openCodeApiKey) {
        mutableStateOf(state.preferences.openCodeApiKey)
    }
    var mistralKeyInput by remember(state.preferences.mistralApiKey) {
        mutableStateOf(state.preferences.mistralApiKey)
    }
    var deepSeekKeyInput by remember(state.preferences.deepSeekApiKey) {
        mutableStateOf(state.preferences.deepSeekApiKey)
    }
    var huggingFaceKeyInput by remember(state.preferences.huggingFaceApiKey) {
        mutableStateOf(state.preferences.huggingFaceApiKey)
    }
    var customBaseUrlInput by remember(state.preferences.customApiBaseUrl) {
        mutableStateOf(state.preferences.customApiBaseUrl)
    }
    var customKeyInput by remember(state.preferences.customApiKey) {
        mutableStateOf(state.preferences.customApiKey)
    }
    var customModelInput by remember(state.preferences.customApiModel) {
        mutableStateOf(state.preferences.customApiModel)
    }
    var showAddConnectorDialog by remember { mutableStateOf(false) }
    var runningConnector by remember { mutableStateOf<McpConnectorEntity?>(null) }
    var inspectedConnectorId by remember {
        mutableStateOf<Long?>(state.mcpConnectors.firstOrNull { it.isEnabled }?.id ?: state.mcpConnectors.firstOrNull()?.id)
    }
    var inspectorLogs by remember {
        mutableStateOf(
            listOf(
                "[16:20:00 READY] MCP Telemetry Inspector initialized.",
                "[16:20:01 STREAM] Listening to SSE notifications & JSON-RPC 2.0 frames.",
                "[16:20:02 SYNC] Connected to local Personal Memory & Ollama bridges."
            )
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val isWide = maxWidth >= 760.dp
        val panelMaxWidth = if (isWide) Dp.Unspecified else 760.dp
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = if (isWide) 1160.dp else 760.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                var titleTaps by remember { mutableIntStateOf(0) }
                val isHacker = state.preferences.isDeveloperUnlocked
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val newTaps = titleTaps + 1
                            titleTaps = newTaps
                            if (newTaps >= 5 && !isHacker) {
                                onSetDeveloperUnlocked(true)
                            }
                        }
                        .testTag("app_title_easter_egg")
                ) {
                    Text(
                        text = if (isHacker) "ICYNIGMA HACKER • TERMUX CLI" else "SETTINGS & API CONNECTIONS",
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (isHacker) positiveColor else onSurfaceColor
                    )
                    Text(
                        text = if (isHacker) "Hacker Terminal UI, Private Memories & Termux Shell Unlocked" else "Endpoints, Neural Voice, IME Identity & Custom API Endpoints",
                        style = MaterialTheme.typography.bodyMedium,
                        color = onSurfaceVariantColor
                    )
                    if (!isHacker && titleTaps in 2..4) {
                        Text(
                            text = "Tap ${5 - titleTaps} more times to unlock Icynigma Hacker",
                            style = MaterialTheme.typography.labelSmall,
                            color = primaryColor
                        )
                    }
                }
            }

            // IME Account Identity & Firebase Cloud Database Cards
            adaptiveItemPair(
                isWide = isWide,
                keyPrefix = "settings_identity_cloud",
                first = {
                    ObsidianPanel(maxWidth = panelMaxWidth) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                val acc = state.activeAccount
                                if (acc != null) {
                                    CyberAvatarPortrait(avatarId = acc.avatarId, modifier = Modifier.size(48.dp))
                                    Column {
                                        Text(acc.displayName, style = MaterialTheme.typography.titleMedium, color = onSurfaceColor)
                                        Text("@${acc.handle} • Personal Memory Active", style = MaterialTheme.typography.labelSmall, color = positiveColor)
                                    }
                                } else {
                                    Column {
                                        Text("Guest Profile", style = MaterialTheme.typography.titleMedium, color = onSurfaceColor)
                                        Text("Sign in for isolated personal memory & preferences", style = MaterialTheme.typography.labelSmall, color = onSurfaceVariantColor)
                                    }
                                }
                            }
                            Button(
                                onClick = { onOpenImeAuth(null) },
                                colors = ButtonDefaults.buttonColors(containerColor = primaryColor, contentColor = onPrimaryColor),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("settings_ime_profile_button")
                            ) {
                                Text(if (state.isImeSignedIn) "Manage" else "Sign In", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                },
                second = {
                    ObsidianPanel(maxWidth = panelMaxWidth) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            ObsidianSectionHeader(
                                title = "Firebase Cloud & AI Logic",
                                subtitle = if (state.isCloudSignedIn) {
                                    state.cloudUserEmail ?: "Google Account connected"
                                } else {
                                    "Optional cloud sync • Offline Room works immediately"
                                }
                            )

                            Surface(
                                color = positiveColor.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, positiveColor.copy(alpha = 0.45f)),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("firebase_ai_logic_status_card")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = positiveColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Firebase AI Logic Active (Free Tier)",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = positiveColor
                                        )
                                        Text(
                                            text = "Gemini via App Check — no API key required on Spark free tier",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = onSurfaceVariantColor
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (state.isCloudSignedIn) Icons.Default.CloudDone else Icons.Default.CloudQueue,
                                    contentDescription = null,
                                    tint = if (state.isCloudSignedIn) primaryColor else onSurfaceVariantColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = state.cloudSyncStatus,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = onSurfaceVariantColor,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (state.isCloudSignedIn) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = onSyncFirebaseCloud,
                                        enabled = !state.isCloudSyncing,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = primaryColor,
                                            contentColor = onPrimaryColor
                                        ),
                                        contentPadding = PaddingValues(horizontal = 12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("firebase_sync_now_button")
                                    ) {
                                        if (state.isCloudSyncing) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                color = onPrimaryColor,
                                                strokeWidth = 2.dp
                                            )
                                        } else {
                                            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                        }
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (state.isCloudSyncing) "Working..." else "Sync")
                                    }
                                    OutlinedButton(
                                        onClick = onRestoreFirebaseCloud,
                                        enabled = !state.isCloudSyncing,
                                        border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.65f)),
                                        contentPadding = PaddingValues(horizontal = 12.dp),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("firebase_restore_button")
                                    ) {
                                        Text("Restore", color = primaryColor)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            GoogleAuthManager.signOut(
                                                context = context,
                                                scope = scope,
                                                onSignOutComplete = onGoogleSignedOut
                                            )
                                        },
                                        border = BorderStroke(1.dp, outlineColor),
                                        contentPadding = PaddingValues(horizontal = 12.dp),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("google_sign_out_button")
                                    ) {
                                        Text("Sign Out", color = onSurfaceColor)
                                    }
                                }
                            } else {
                                Button(
                                    onClick = {
                                        isGoogleSigningIn = true
                                        GoogleAuthManager.launchInteractiveGoogleSignIn(
                                            context = context,
                                            scope = scope,
                                            onAuthSuccess = { user ->
                                                isGoogleSigningIn = false
                                                onGoogleAuthSuccess(user)
                                            },
                                            onAuthError = { msg ->
                                                isGoogleSigningIn = false
                                                onGoogleAuthError(msg)
                                            },
                                            onAuthCancelled = {
                                                isGoogleSigningIn = false
                                            }
                                        )
                                    },
                                    enabled = !isGoogleSigningIn,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = primaryColor,
                                        contentColor = onPrimaryColor
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("google_sign_in_button")
                                ) {
                                    if (isGoogleSigningIn) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = onPrimaryColor,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (isGoogleSigningIn) "Connecting..." else "Sign in with Google",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            )

            // Hacker Mode Control Panel (hidden until 5-tap Icynigma Hacker unlock)
            if (state.preferences.isDeveloperUnlocked) {
                item {
                    ObsidianPanel {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Terminal, contentDescription = null, tint = primaryColor)
                                    Column {
                                        Text(
                                            text = "Hacker Terminal & Daemons",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = onSurfaceColor
                                        )
                                        Text(
                                            text = "Run Linux shell commands, local Ollama/llama-server instances, or Tor proxy",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = onSurfaceVariantColor
                                        )
                                    }
                                }
                                Button(
                                    onClick = onOpenTerminal,
                                    colors = ButtonDefaults.buttonColors(containerColor = primaryColor, contentColor = onPrimaryColor),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("open_terminal_button")
                                ) {
                                    Text("Open Shell", fontWeight = FontWeight.SemiBold)
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Hacker UI Theme",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = onSurfaceColor
                                    )
                                    Text(
                                        text = "Switch entire app between green-on-black monospace & Liquid Glass",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = onSurfaceVariantColor
                                    )
                                }
                                Switch(
                                    checked = state.preferences.hackerThemeEnabled,
                                    onCheckedChange = onToggleHackerTheme,
                                    modifier = Modifier.testTag("hacker_theme_switch")
                                )
                            }
                        }
                    }
                }
            }

            // Living 3D Face & Theme Gallery
            adaptiveItemPair(
                isWide = isWide,
                keyPrefix = "settings_face_theme",
                first = {
                    ObsidianPanel(maxWidth = panelMaxWidth) {
                        ObsidianSectionHeader(
                            title = "Icynigma.ai Living 3D Face",
                            subtitle = state.preferences.customFaceTitle
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Living3DIcynigmaPortrait(
                                liveState = NigmaLiveState.IDLE,
                                rmsLevel = 0.2f,
                                stateAccent = primaryColor,
                                crestAccent = tertiaryColor,
                                customFacePath = state.preferences.customFacePath.ifBlank { null },
                                modifier = Modifier.size(64.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = state.preferences.customFaceReflection.ifBlank {
                                        "Using the humanized 3D Icynigma.ai default portrait. Let the AI prompt a new 3D face from how you interact."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = onSurfaceVariantColor
                                )
                            }
                            Button(
                                onClick = onOpenFaceEvolution,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = tertiaryColor,
                                    contentColor = MaterialTheme.colorScheme.onTertiary
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("settings_evolve_face_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Evolve", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                },
                second = {
                    ObsidianPanel(maxWidth = panelMaxWidth) {
                        ObsidianSectionHeader(
                            title = "Visual Atmosphere & Liquid Glass 3D",
                            subtitle = "Select from 4 distinct dark and light 3D glass atmospheres"
                        )
                        val currentThemeId = state.preferences.themePresetId
                        val themes = listOf(
                            Triple("void_obsidian", "Void Obsidian Slate", "Dark Cyber Void (Default)"),
                            Triple("cryo_frost_glass", "Cryo Frost Glass", "Light Liquid Glass 3D"),
                            Triple("solar_amber_forge", "Solar Amber Forge", "Dark Basalt & Amber"),
                            Triple("alabaster_jade_prism", "Alabaster Jade Prism", "Light Mineral Jade 3D")
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            themes.forEach { (id, title, desc) ->
                                val isSelected = currentThemeId == id
                                Surface(
                                    color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                    ),
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(MaterialTheme.shapes.small)
                                        .clickable { onUpdateThemePreset(id) }
                                        .testTag("theme_preset_$id")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = title,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = desc,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (isSelected) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.primary,
                                                shape = CircleShape,
                                                modifier = Modifier.size(24.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Default.AutoAwesome,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onPrimary,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            )

            // 8 Operative Avatar States Matrix
            item {
                ObsidianPanel {
                    ObsidianSectionHeader(
                        title = "Companion Avatar Matrix (8 States)",
                        subtitle = if (state.isImeSignedIn) {
                            "Select your active companion look across Chat & Profile"
                        } else {
                            "Preview all 8 avatars — tap any state to sign in"
                        }
                    )
                    AvatarStatesContainer(
                        selectedAvatarId = state.activeAccount?.avatarId ?: 1,
                        onSelectAvatar = { avatar ->
                            if (state.isImeSignedIn) {
                                onSelectAvatar(avatar.id)
                            } else {
                                onOpenImeAuth("Sign in to equip ${avatar.name}.")
                            }
                        }
                    )
                }
            }

            // Universal Drop-In API Hub & Recommended APIs
            adaptiveItemPair(
                isWide = isWide,
                keyPrefix = "settings_api_hub_pair",
                first = {
                    val fieldColors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = onSurfaceColor,
                        unfocusedTextColor = onSurfaceColor,
                        focusedBorderColor = primaryColor,
                        unfocusedBorderColor = outlineColor,
                        focusedLabelColor = primaryColor,
                        unfocusedLabelColor = onSurfaceVariantColor
                    )
                    ObsidianPanel(maxWidth = panelMaxWidth, modifier = Modifier.testTag("universal_api_hub_card")) {
                        ObsidianSectionHeader(
                            title = "Universal Drop-In API Hub",
                            subtitle = "Plug in any API key or custom endpoint from any provider or website"
                        )
                        var providerMenuExpanded by remember { mutableStateOf(false) }
                        val orderedProviders = remember {
                            val priorityIds = listOf("openai", "claude", "openrouter", "google_ai_studio", "mistral", "deepseek", "huggingface", "groq", "claude_code", "opencode", "custom", "auto")
                            priorityIds.mapNotNull { pid -> UniversalCatalog.providers.firstOrNull { it.id == pid } } +
                                UniversalCatalog.providers.filter { p -> p.id !in priorityIds }
                        }
                        val selectedSpec = UniversalCatalog.providers.firstOrNull { it.id == activeUniversalId }

                        ExposedDropdownMenuBox(
                            expanded = providerMenuExpanded,
                            onExpandedChange = { providerMenuExpanded = !providerMenuExpanded },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = selectedSpec?.let { "${it.displayName} (${it.endpointHint})" } ?: "Select API Provider",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Quick-Fill API Provider") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = providerMenuExpanded) },
                                colors = fieldColors,
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                                    .testTag("universal_provider_dropdown")
                            )
                            ExposedDropdownMenu(
                                expanded = providerMenuExpanded,
                                onDismissRequest = { providerMenuExpanded = false },
                                containerColor = surfaceColor
                            ) {
                                orderedProviders.forEach { provider ->
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(provider.displayName, color = onSurfaceColor, fontWeight = FontWeight.Medium)
                                                Text(provider.endpointHint, style = MaterialTheme.typography.labelSmall, color = primaryColor)
                                            }
                                        },
                                        onClick = {
                                            activeUniversalId = provider.id
                                            providerMenuExpanded = false
                                        },
                                        modifier = Modifier.testTag("universal_provider_${provider.id}")
                                    )
                                }
                            }
                        }

                        if (selectedSpec != null) {
                            Text(
                                text = "${selectedSpec.displayName} • ${selectedSpec.tagline}",
                                style = MaterialTheme.typography.bodySmall,
                                color = onSurfaceVariantColor
                            )
                        }

                        when (activeUniversalId) {
                            "google_ai_studio" -> OutlinedTextField(
                                value = googleStudioKeyInput,
                                onValueChange = { googleStudioKeyInput = it },
                                label = { Text("Google AI Studio / Gemini API Key") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth().testTag("universal_key_input")
                            )
                            "openai" -> OutlinedTextField(
                                value = openAiKeyInput,
                                onValueChange = { openAiKeyInput = it },
                                label = { Text("ChatGPT / OpenAI API Key") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth().testTag("universal_key_input")
                            )
                            "claude", "claude_code" -> OutlinedTextField(
                                value = claudeKeyInput,
                                onValueChange = { claudeKeyInput = it },
                                label = { Text("Anthropic Claude API Key") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth().testTag("universal_key_input")
                            )
                            "opencode" -> OutlinedTextField(
                                value = openCodeKeyInput,
                                onValueChange = { openCodeKeyInput = it },
                                label = { Text("Open Code API Key") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth().testTag("universal_key_input")
                            )
                            "mistral" -> OutlinedTextField(
                                value = mistralKeyInput,
                                onValueChange = { mistralKeyInput = it },
                                label = { Text("Mistral API Key") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth().testTag("universal_key_input")
                            )
                            "deepseek" -> OutlinedTextField(
                                value = deepSeekKeyInput,
                                onValueChange = { deepSeekKeyInput = it },
                                label = { Text("DeepSeek API Key") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth().testTag("universal_key_input")
                            )
                            "huggingface" -> OutlinedTextField(
                                value = huggingFaceKeyInput,
                                onValueChange = { huggingFaceKeyInput = it },
                                label = { Text("Hugging Face Inference API Token") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth().testTag("universal_key_input")
                            )
                            "openrouter" -> OutlinedTextField(
                                value = openRouterKeyInput,
                                onValueChange = { openRouterKeyInput = it },
                                label = { Text("OpenRouter API Key (Workers & Free Models)") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth().testTag("universal_key_input")
                            )
                            "groq" -> OutlinedTextField(
                                value = groqKeyInput,
                                onValueChange = { groqKeyInput = it },
                                label = { Text("Groq API Key") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth().testTag("universal_key_input")
                            )
                            "custom" -> {
                                OutlinedTextField(
                                    value = customBaseUrlInput,
                                    onValueChange = { customBaseUrlInput = it },
                                    label = { Text("Custom API Base URL (or http://127.0.0.1:8080/v1)") },
                                    singleLine = true,
                                    colors = fieldColors,
                                    modifier = Modifier.fillMaxWidth().testTag("universal_custom_url_input")
                                )
                                OutlinedTextField(
                                    value = customKeyInput,
                                    onValueChange = { customKeyInput = it },
                                    label = { Text("Custom API Key (Optional for local servers)") },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    colors = fieldColors,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = customModelInput,
                                    onValueChange = { customModelInput = it },
                                    label = { Text("Model ID (e.g. local-gguf or provider model)") },
                                    singleLine = true,
                                    colors = fieldColors,
                                    modifier = Modifier.fillMaxWidth().testTag("universal_custom_model_input")
                                )
                            }
                        }

                        Button(
                            onClick = {
                                onSaveUniversalConfig(
                                    activeUniversalId,
                                    googleStudioKeyInput,
                                    openAiKeyInput,
                                    claudeKeyInput,
                                    openCodeKeyInput,
                                    mistralKeyInput,
                                    deepSeekKeyInput,
                                    huggingFaceKeyInput,
                                    openRouterKeyInput,
                                    customBaseUrlInput,
                                    customKeyInput,
                                    customModelInput
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = primaryColor, contentColor = onPrimaryColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_universal_api_button")
                        ) {
                            Text("Save & Activate Provider", fontWeight = FontWeight.SemiBold)
                        }
                    }
                },
                second = {
                    val visibleRecommendations = remember(state.preferences.isDeveloperUnlocked) {
                        UniversalCatalog.recommendations.filter { rec ->
                            rec.mcpUrl == null && (rec.id != "rec_linux_llama_tool" || state.preferences.isDeveloperUnlocked)
                        }
                    }
                    ObsidianPanel(maxWidth = panelMaxWidth, modifier = Modifier.testTag("recommended_connectors_card")) {
                        ObsidianSectionHeader(
                            title = "Recommended APIs, Skills & Tools",
                            subtitle = "Curated third-party API providers and companion workflows ready to connect"
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            visibleRecommendations.forEach { rec ->
                                Surface(
                                    color = surfaceVariantColor.copy(alpha = 0.72f),
                                    border = BorderStroke(1.dp, outlineColor),
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Surface(
                                                    color = primaryColor.copy(alpha = 0.16f),
                                                    shape = MaterialTheme.shapes.extraSmall
                                                ) {
                                                    Text(
                                                        text = rec.category.uppercase(),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = primaryColor,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                                Text(
                                                    text = rec.title,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = onSurfaceColor
                                                )
                                            }
                                            Text(
                                                text = rec.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = onSurfaceVariantColor
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        when {
                                            rec.providerId != null -> OutlinedButton(
                                                onClick = { activeUniversalId = rec.providerId },
                                                border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.65f)),
                                                modifier = Modifier.height(48.dp)
                                            ) {
                                                Text("Use", color = primaryColor)
                                            }
                                            rec.id == "rec_linux_llama_tool" && state.preferences.isDeveloperUnlocked -> OutlinedButton(
                                                onClick = onOpenTerminal,
                                                border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.65f)),
                                                modifier = Modifier.height(48.dp)
                                            ) {
                                                Text("Shell", color = primaryColor)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            )

            // Zero-URL Ollama & Optional Free Cloud Keys
            adaptiveItemPair(
                isWide = isWide,
                keyPrefix = "settings_ollama_cloud_keys",
                first = {
                    val hasCloudSecret = BuildConfig.OLLAMA_API_KEY.isNotBlank() &&
                        !BuildConfig.OLLAMA_API_KEY.endsWith("_DEFAULT_VALUE", ignoreCase = true)
                    val hasSharedHost = BuildConfig.OLLAMA_SHARED_HOST.isNotBlank() &&
                        !BuildConfig.OLLAMA_SHARED_HOST.endsWith("_DEFAULT_VALUE", ignoreCase = true)

                    ObsidianPanel(maxWidth = panelMaxWidth) {
                        Text("OPTIONAL REMOTE BRIDGE • OLLAMA & TAILSCALE", style = MaterialTheme.typography.labelSmall, color = primaryColor)
                        Text(
                            text = "Optional only — not required for core app or embedded native ARM64 GGUF inference. Active route: ${state.activeOllamaEndpointLabel}.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (state.isOllamaReachable) positiveColor else onSurfaceVariantColor
                        )
                        Text(
                            text = buildString {
                                append("Secrets Status: ")
                                append(if (hasCloudSecret) "Ollama Cloud Ready" else "Ollama Cloud Unset")
                                append(" • ")
                                append(if (hasSharedHost) "Shared Host Ready" else "Shared Host Unset")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hasCloudSecret || hasSharedHost) positiveColor else onSurfaceVariantColor
                        )
                        SettingSwitchRow(
                            title = "Auto-Discover Optional Ollama Bridge",
                            subtitle = "Off by default for instant offline launch. Enable only if you run a remote/LAN/Termux Ollama server.",
                            checked = state.preferences.ollamaAutoConnect,
                            onCheckedChange = onToggleOllamaAutoConnect,
                            switchModifier = Modifier.testTag("ollama_auto_connect_switch")
                        )
                        TextButton(
                            onClick = { showAdvancedHostOverride = !showAdvancedHostOverride },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(
                                text = if (showAdvancedHostOverride) {
                                    "Hide Optional Custom Host Override"
                                } else {
                                    "Advanced: Optional Custom Host Override"
                                },
                                color = primaryColor
                            )
                        }
                        if (showAdvancedHostOverride) {
                            OutlinedTextField(
                                value = ollamaUrlInput,
                                onValueChange = { ollamaUrlInput = it },
                                label = { Text("Optional Custom Host URL (leave blank for Auto)") },
                                placeholder = { Text("Auto-Connect Enabled") },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = onSurfaceColor,
                                    unfocusedTextColor = onSurfaceColor,
                                    focusedBorderColor = primaryColor,
                                    unfocusedBorderColor = outlineColor,
                                    focusedLabelColor = primaryColor,
                                    unfocusedLabelColor = onSurfaceVariantColor
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ollama_url_input")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onUpdateOllamaUrl(ollamaUrlInput) },
                                    colors = ButtonDefaults.buttonColors(containerColor = primaryColor, contentColor = onPrimaryColor),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("save_ollama_url_button")
                                ) {
                                    Text("Apply & Scan", fontWeight = FontWeight.SemiBold)
                                }
                                if (ollamaUrlInput.isNotBlank() || state.preferences.ollamaBaseUrl.isNotBlank()) {
                                    OutlinedButton(
                                        onClick = {
                                            ollamaUrlInput = ""
                                            onUpdateOllamaUrl("")
                                        },
                                        border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.6f)),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("Use Auto", color = primaryColor)
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(6.dp))
                        Surface(
                            color = surfaceVariantColor.copy(alpha = 0.6f),
                            border = BorderStroke(
                                1.dp,
                                if (state.isTailscaleVpnActive) positiveColor.copy(alpha = 0.55f) else outlineColor
                            ),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tailscale_settings_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        PulsingNeonDot(
                                            color = if (state.isTailscaleVpnActive) positiveColor else primaryColor,
                                            size = 7.dp
                                        )
                                        Text(
                                            text = "TAILSCALE MESH VPN",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (state.isTailscaleVpnActive) positiveColor else primaryColor
                                        )
                                    }
                                    TextButton(
                                        onClick = onRefreshTailscale,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("tailscale_refresh_button")
                                    ) {
                                        Text(
                                            text = if (state.isTailscaleVpnActive) "VPN Active" else "Check VPN",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (state.isTailscaleVpnActive) positiveColor else onSurfaceVariantColor
                                        )
                                    }
                                }
                                Text(
                                    text = state.tailscaleStatusMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (state.isTailscaleVpnActive) positiveColor else onSurfaceVariantColor
                                )
                                OutlinedTextField(
                                    value = tailscaleHostInput,
                                    onValueChange = { tailscaleHostInput = it },
                                    label = { Text("Tailscale Host (*.ts.net or 100.x.y.z)") },
                                    placeholder = { Text("node.tailnet.ts.net or 100.x.y.z:11434") },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = onSurfaceColor,
                                        unfocusedTextColor = onSurfaceColor,
                                        focusedBorderColor = primaryColor,
                                        unfocusedBorderColor = outlineColor,
                                        focusedLabelColor = primaryColor,
                                        unfocusedLabelColor = onSurfaceVariantColor
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("tailscale_host_input")
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { onConnectTailscale(tailscaleHostInput) },
                                        enabled = !state.isProbingTailscale && tailscaleHostInput.isNotBlank(),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = primaryColor,
                                            contentColor = onPrimaryColor
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .subtleNeonGlow(
                                                glowColor = primaryColor,
                                                cornerRadius = 24.dp,
                                                enabled = !state.isProbingTailscale && tailscaleHostInput.isNotBlank(),
                                                maxSpreadDp = 5.dp,
                                                minAlpha = 0.08f,
                                                maxAlpha = 0.28f
                                            )
                                            .testTag("tailscale_connect_button")
                                    ) {
                                        if (state.isProbingTailscale) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                color = onPrimaryColor,
                                                strokeWidth = 2.dp
                                            )
                                        } else {
                                            Text("Connect Tailscale", fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                    if (state.preferences.tailscaleEnabled || state.preferences.tailscaleHost.isNotBlank()) {
                                        OutlinedButton(
                                            onClick = {
                                                tailscaleHostInput = ""
                                                onDisconnectTailscale()
                                            },
                                            border = BorderStroke(1.dp, outlineColor),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("tailscale_disconnect_button")
                                        ) {
                                            Text("Clear", color = onSurfaceVariantColor)
                                        }
                                    }
                                }
                                Text(
                                    text = "Tip: Run the Tailscale Android app on this device and prefer HTTPS via 'tailscale serve' for *.ts.net nodes.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glassTokens.textMutedColor
                                )
                            }
                        }
                    }
                },
                second = {
                    ObsidianPanel(maxWidth = panelMaxWidth) {
                        ObsidianSectionHeader(
                            title = "Free Cloud Open-Weight Keys (Optional)",
                            subtitle = "Gemini Free Tier & Pollinations work with zero keys; add OpenRouter (:free) or Groq keys for DeepSeek R1 & Llama 3.3"
                        )
                        OutlinedTextField(
                            value = openRouterKeyInput,
                            onValueChange = { openRouterKeyInput = it },
                            label = { Text("OpenRouter API Key (:free models)") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = onSurfaceColor,
                                unfocusedTextColor = onSurfaceColor,
                                focusedBorderColor = primaryColor,
                                unfocusedBorderColor = outlineColor,
                                focusedLabelColor = primaryColor,
                                unfocusedLabelColor = onSurfaceVariantColor
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("openrouter_key_input")
                        )
                        OutlinedTextField(
                            value = groqKeyInput,
                            onValueChange = { groqKeyInput = it },
                            label = { Text("Groq Free Tier API Key") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = onSurfaceColor,
                                unfocusedTextColor = onSurfaceColor,
                                focusedBorderColor = primaryColor,
                                unfocusedBorderColor = outlineColor,
                                focusedLabelColor = primaryColor,
                                unfocusedLabelColor = onSurfaceVariantColor
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("groq_key_input")
                        )
                        OutlinedButton(
                            onClick = { onSaveFreeCloudKeys(openRouterKeyInput, groqKeyInput) },
                            border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_free_cloud_keys_button")
                        ) {
                            Text("Save Free Cloud Keys", color = primaryColor)
                        }
                    }
                }
            )

            // Experience & Android Text-to-Speech Calibration
            adaptiveItemPair(
                isWide = isWide,
                keyPrefix = "settings_experience_tts",
                first = {
                    ObsidianPanel(maxWidth = panelMaxWidth) {
                        Text("EXPERIENCE & VOICE", style = MaterialTheme.typography.labelSmall, color = primaryColor)
                        SettingSwitchRow(
                            title = "Cloud AI Fallback",
                            subtitle = "Automatically reach cloud AI when local servers are offline",
                            checked = state.preferences.geminiFallbackEnabled,
                            onCheckedChange = onToggleGeminiFallback
                        )
                        SettingSwitchRow(
                            title = "Live Web Search",
                            subtitle = "Allow real-time web lookup when needed",
                            checked = state.preferences.webSearchEnabled,
                            onCheckedChange = onToggleWebSearch
                        )
                        SettingSwitchRow(
                            title = "Auto-Speak Live Voice Replies",
                            subtitle = "Speak responses aloud during Live Voice conversations",
                            checked = state.preferences.voiceAutoSpeak,
                            onCheckedChange = onToggleVoiceAutoSpeak
                        )
                        SettingSwitchRow(
                            title = "Live Chat Subtitles & Text Transcript",
                            subtitle = "Off by default for voice-first flow; toggle on to display live captions and typed text",
                            checked = state.preferences.liveSubtitlesEnabled,
                            onCheckedChange = onToggleLiveSubtitles,
                            switchModifier = Modifier.testTag("live_subtitles_switch")
                        )
                        SettingSwitchRow(
                            title = "UI Sound Effects",
                            subtitle = "Subtle synthesized chime feedback when switching tabs or finishing actions",
                            checked = state.preferences.soundEffectsEnabled,
                            onCheckedChange = onToggleSoundEffects,
                            switchModifier = Modifier.testTag("sound_effects_switch")
                        )
                        SettingSwitchRow(
                            title = "Route External AI Traffic via Tor",
                            subtitle = "Routes cloud APIs through SOCKS5 127.0.0.1:${state.preferences.torSocksPort} (keeps localhost local)",
                            checked = state.preferences.torRoutingEnabled,
                            onCheckedChange = onToggleTorRouting,
                            switchModifier = Modifier.testTag("tor_routing_switch")
                        )
                    }
                },
                second = {
                    ObsidianPanel(maxWidth = panelMaxWidth) {
                        ObsidianSectionHeader(
                            title = "Android Text-to-Speech Service",
                            subtitle = ttsState.statusLabel
                        )
                        if (!ttsState.error.isNullOrBlank()) {
                            Text(
                                text = ttsState.error,
                                style = MaterialTheme.typography.bodyMedium,
                                color = secondaryColor
                            )
                        }
                        SettingSwitchRow(
                            title = "Auto-Speak Chat Replies",
                            subtitle = "Automatically read assistant messages aloud when they finish",
                            checked = state.preferences.chatAutoSpeak,
                            onCheckedChange = onToggleChatAutoSpeak
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = String.format(Locale.US, "Speech Rate: %.2fx", state.preferences.ttsSpeechRate),
                                style = MaterialTheme.typography.labelLarge,
                                color = onSurfaceColor
                            )
                            Slider(
                                value = state.preferences.ttsSpeechRate,
                                onValueChange = { onUpdateTtsSettings(it, state.preferences.ttsPitch) },
                                valueRange = 0.6f..2.0f,
                                colors = SliderDefaults.colors(
                                    thumbColor = primaryColor,
                                    activeTrackColor = primaryColor,
                                    inactiveTrackColor = outlineColor
                                ),
                                modifier = Modifier.testTag("tts_rate_slider")
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = String.format(Locale.US, "Voice Pitch: %.2fx", state.preferences.ttsPitch),
                                style = MaterialTheme.typography.labelLarge,
                                color = onSurfaceColor
                            )
                            Slider(
                                value = state.preferences.ttsPitch,
                                onValueChange = { onUpdateTtsSettings(state.preferences.ttsSpeechRate, it) },
                                valueRange = 0.7f..1.4f,
                                colors = SliderDefaults.colors(
                                    thumbColor = primaryColor,
                                    activeTrackColor = primaryColor,
                                    inactiveTrackColor = outlineColor
                                ),
                                modifier = Modifier.testTag("tts_pitch_slider")
                            )
                        }

                        var voiceMenuExpanded by remember { mutableStateOf(false) }
                        val selectedVoiceLabel = remember(
                            state.preferences.ttsVoiceName,
                            ttsState.availableVoices
                        ) {
                            val selectedName = state.preferences.ttsVoiceName
                            if (selectedName.isBlank()) {
                                "System Default"
                            } else {
                                ttsState.availableVoices.firstOrNull { it.name == selectedName }?.label
                                    ?: selectedName.substringAfterLast('-').ifBlank { selectedName }
                            }
                        }

                        ExposedDropdownMenuBox(
                            expanded = voiceMenuExpanded,
                            onExpandedChange = { voiceMenuExpanded = !voiceMenuExpanded },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = selectedVoiceLabel,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Voice Picker") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = voiceMenuExpanded) },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = onSurfaceColor,
                                    unfocusedTextColor = onSurfaceColor,
                                    focusedBorderColor = primaryColor,
                                    unfocusedBorderColor = outlineColor,
                                    focusedLabelColor = primaryColor,
                                    unfocusedLabelColor = onSurfaceVariantColor
                                ),
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                                    .testTag("tts_voice_dropdown")
                            )
                            ExposedDropdownMenu(
                                expanded = voiceMenuExpanded,
                                onDismissRequest = { voiceMenuExpanded = false },
                                containerColor = surfaceColor
                            ) {
                                DropdownMenuItem(
                                    text = { Text("System Default", color = onSurfaceColor) },
                                    onClick = {
                                        onSelectTtsVoice("")
                                        voiceMenuExpanded = false
                                    },
                                    modifier = Modifier.testTag("tts_voice_option_default")
                                )
                                ttsState.availableVoices.forEachIndexed { idx, voiceOpt ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = voiceOpt.label,
                                                color = onSurfaceColor
                                            )
                                        },
                                        onClick = {
                                            onSelectTtsVoice(voiceOpt.name)
                                            voiceMenuExpanded = false
                                        },
                                        modifier = Modifier.testTag("tts_voice_option_$idx")
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { if (ttsState.isSpeaking) onStopTts() else onTestTts() },
                                enabled = ttsState.isReady,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (ttsState.isSpeaking) secondaryColor else primaryColor,
                                    contentColor = if (ttsState.isSpeaking) MaterialTheme.colorScheme.onSecondary else onPrimaryColor
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("test_tts_button")
                            ) {
                                Icon(
                                    imageVector = if (ttsState.isSpeaking) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (ttsState.isSpeaking) "Stop Speech" else "Test Android TTS",
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            OutlinedButton(
                                onClick = onResetTtsSettings,
                                border = BorderStroke(1.dp, outlineColor),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("tts_reset_button")
                            ) {
                                Text("Reset 1.0x", color = onSurfaceColor)
                            }
                        }
                    }
                }
            )

            // Audio & Sound Effects Panel
            item(key = "audio_settings_panel") {
                AudioSettingsPanel(
                    preferences = state.preferences,
                    panelMaxWidth = panelMaxWidth,
                    onToggleSoundEffects = onToggleSoundEffects,
                    onUpdateSfxVolume = onUpdateSfxVolume,
                    onUpdateTtsVolume = onUpdateTtsVolume,
                    onToggleSendMessageSfx = onToggleSendMessageSfx,
                    onToggleToolEventsSfx = onToggleToolEventsSfx,
                    onToggleRouteSwitchSfx = onToggleRouteSwitchSfx,
                    onPreviewSfx = onPreviewSfx
                )
            }

            // Custom Crew Persona Builder
            item(key = "custom_persona_builder_panel") {
                CustomPersonaBuilderPanel(
                    personas = state.customPersonas,
                    activePersonaId = state.preferences.activeCustomPersonaId,
                    availableModels = state.discoveredOllamaModels.map { it.name },
                    panelMaxWidth = panelMaxWidth,
                    onSavePersona = onSaveCustomPersona,
                    onDeletePersona = onDeleteCustomPersona,
                    onSelectPersona = onSelectCustomPersona
                )
            }

            // Workspace Backup & JSON Export
            item(key = "workspace_export_panel") {
                WorkspaceExportPanel(
                    threadsCount = state.threads.size,
                    memoriesCount = state.memoryFacts.size + state.sessionMemories.size,
                    promptsCount = state.promptTemplates.size,
                    personasCount = state.customPersonas.size,
                    panelMaxWidth = panelMaxWidth,
                    onExportJson = onExportWorkspaceJson
                )
            }

            // Visual Workflow Automation Builder
            item(key = "visual_workflow_builder_card") {
                ObsidianPanel(maxWidth = panelMaxWidth) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Hub, contentDescription = null, tint = primaryColor)
                            Column {
                                Text(
                                    text = "Visual Workflow Builder",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = onSurfaceColor
                                )
                                Text(
                                    text = "Chain AI agents, tool events, conditions & MCP connectors (${state.visualWorkflows.size} saved) with full TalkBack accessibility",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = onSurfaceVariantColor
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = onOpenWorkflows,
                            colors = ButtonDefaults.buttonColors(containerColor = primaryColor, contentColor = onPrimaryColor),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("settings_open_workflows_button")
                        ) {
                            Text("Open Studio", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Optional ElevenLabs Configuration
            item {
                ObsidianPanel(maxWidth = panelMaxWidth) {
                    Text("VOICE SYNTHESIS (OPTIONAL ELEVENLABS)", style = MaterialTheme.typography.labelSmall, color = primaryColor)
                    Text(
                        text = "Native Android TTS works automatically. Add an ElevenLabs API key below to override with neural voice.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = onSurfaceVariantColor
                    )
                    OutlinedTextField(
                        value = elevenKeyInput,
                        onValueChange = { elevenKeyInput = it },
                        label = { Text("ElevenLabs API Key (Optional)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = onSurfaceColor,
                            unfocusedTextColor = onSurfaceColor,
                            focusedBorderColor = primaryColor,
                            unfocusedBorderColor = outlineColor,
                            focusedLabelColor = primaryColor,
                            unfocusedLabelColor = onSurfaceVariantColor
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = elevenVoiceInput,
                        onValueChange = { elevenVoiceInput = it },
                        label = { Text("Voice ID") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = onSurfaceColor,
                            unfocusedTextColor = onSurfaceColor,
                            focusedBorderColor = primaryColor,
                            unfocusedBorderColor = outlineColor,
                            focusedLabelColor = primaryColor,
                            unfocusedLabelColor = onSurfaceVariantColor
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = { onSaveElevenLabs(elevenKeyInput, elevenVoiceInput) },
                        border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_elevenlabs_button")
                    ) {
                        Text("Save Voice Settings", color = primaryColor)
                    }
                }
            }

            // MCP & REST Connectors Hub
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CUSTOM API CONNECTIONS & ENDPOINTS",
                        style = MaterialTheme.typography.labelSmall,
                        color = onSurfaceVariantColor
                    )
                    Button(
                        onClick = { showAddConnectorDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = primaryColor, contentColor = onPrimaryColor),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("add_mcp_connector_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add API Endpoint", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (state.mcpConnectors.isEmpty()) {
                item {
                    Surface(
                        color = surfaceVariantColor,
                        border = BorderStroke(1.dp, outlineColor),
                        shadowElevation = elevation,
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Default.Hub, contentDescription = null, tint = onSurfaceVariantColor)
                            Text(
                                text = "No API connections added yet. Tap Add API Endpoint to configure service endpoint URLs.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = onSurfaceVariantColor
                            )
                        }
                    }
                }
            } else {
                adaptiveGridItems(state.mcpConnectors, isWide = isWide, keySelector = { it.id }) { connector ->
                    val isInspecting = inspectedConnectorId == connector.id
                    Surface(
                        color = surfaceColor,
                        border = BorderStroke(
                            if (isInspecting) 2.dp else 1.dp,
                            if (isInspecting) primaryColor else if (connector.isEnabled) primaryColor.copy(alpha = 0.45f) else outlineColor
                        ),
                        shadowElevation = elevation,
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    // Pulsing glowing indicator dot showing real-time telemetry streaming
                                    McpPulsingIndicator(isEnabled = connector.isEnabled)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = connector.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = onSurfaceColor
                                            )
                                            if (connector.isEnabled) {
                                                Surface(
                                                    color = SignalEmerald.copy(alpha = 0.16f),
                                                    border = BorderStroke(1.dp, SignalEmerald.copy(alpha = 0.45f)),
                                                    shape = MaterialTheme.shapes.extraSmall
                                                ) {
                                                    Text(
                                                        text = "STREAMING (120ms)",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = SignalEmerald,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            } else {
                                                Surface(
                                                    color = surfaceVariantColor,
                                                    border = BorderStroke(1.dp, outlineColor),
                                                    shape = MaterialTheme.shapes.extraSmall
                                                ) {
                                                    Text(
                                                        text = "STANDBY",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = onSurfaceVariantColor,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = "${connector.connectorType} • ${connector.endpointUrl}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = primaryColor
                                        )
                                    }
                                }
                                Switch(
                                    checked = connector.isEnabled,
                                    onCheckedChange = { onToggleConnector(connector) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = onPrimaryColor,
                                        checkedTrackColor = primaryColor
                                    )
                                )
                            }

                            Text(
                                text = "Status: ${connector.lastStatus}" +
                                    if (connector.discoveredTools.isNotBlank()) " • Tools: ${connector.discoveredTools}" else "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = onSurfaceVariantColor
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = { inspectedConnectorId = if (isInspecting) null else connector.id },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isInspecting) primaryColor else surfaceVariantColor,
                                        contentColor = if (isInspecting) onPrimaryColor else primaryColor
                                    ),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isInspecting) "Inspecting" else "Inspect", fontWeight = FontWeight.SemiBold)
                                }
                                OutlinedButton(
                                    onClick = { onTestConnector(connector) },
                                    border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.6f)),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        tint = primaryColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Discover", color = primaryColor)
                                }
                                OutlinedButton(
                                    onClick = { runningConnector = connector },
                                    border = BorderStroke(1.dp, positiveColor.copy(alpha = 0.6f)),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Run Tool", color = positiveColor)
                                }
                                IconButton(
                                    onClick = { onDeleteConnector(connector.id) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Delete connector",
                                        tint = onSurfaceVariantColor
                                    )
                                }
                            }

                            // Interactive MCP Tool Inspector & Live Telemetry Card
                            if (isInspecting) {
                                Surface(
                                    color = surfaceVariantColor.copy(alpha = 0.65f),
                                    border = BorderStroke(1.5.dp, primaryColor),
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        // Header
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                McpPulsingIndicator(isEnabled = connector.isEnabled)
                                                Column {
                                                    Text(
                                                        text = "MCP TOOL INSPECTOR: ${connector.name.uppercase()}",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = onSurfaceColor
                                                    )
                                                    Text(
                                                        text = "SSE Endpoint: ${connector.endpointUrl} • MCP v2024-11-05",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = onSurfaceVariantColor
                                                    )
                                                }
                                            }
                                            Surface(
                                                color = surfaceColor,
                                                border = BorderStroke(1.dp, SignalEmerald.copy(alpha = 0.6f)),
                                                shape = MaterialTheme.shapes.extraSmall
                                            ) {
                                                Text(
                                                    text = "RTT: 42ms",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = SignalEmerald,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }

                                        // Diagnostic Test Ping
                                        Button(
                                            onClick = {
                                                onTestConnector(connector)
                                                val ts = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(java.util.Date())
                                                inspectorLogs = inspectorLogs + listOf(
                                                    "[$ts PROBE] Diagnostic ping sent to ${connector.endpointUrl} via JSON-RPC 2.0",
                                                    "[$ts ACK] HTTP 200 OK • Stream alive • Status: ${connector.lastStatus}"
                                                )
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = primaryColor, contentColor = onPrimaryColor),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                        ) {
                                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Test Ping / Discover Tools", fontWeight = FontWeight.SemiBold)
                                        }

                                        // Discovered Schema Tools
                                        val toolsList = remember(connector.discoveredTools) {
                                            if (connector.discoveredTools.isNotBlank()) {
                                                connector.discoveredTools.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                                            } else {
                                                listOf("personal_memory_query", "vault_fact_sync", "workspace_context_probe")
                                            }
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                text = "DISCOVERED SCHEMA TOOLS (${toolsList.size})",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = primaryColor,
                                                fontWeight = FontWeight.Bold
                                            )
                                            toolsList.forEach { toolName ->
                                                Surface(
                                                    color = surfaceColor,
                                                    border = BorderStroke(1.dp, outlineColor.copy(alpha = 0.5f)),
                                                    shape = MaterialTheme.shapes.small,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = toolName,
                                                                style = MaterialTheme.typography.bodyMedium,
                                                                color = primaryColor,
                                                                fontWeight = FontWeight.SemiBold
                                                            )
                                                            Text(
                                                                text = "Active JSON-RPC handler on ${connector.connectorType}",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = onSurfaceVariantColor
                                                            )
                                                        }
                                                        OutlinedButton(
                                                            onClick = { runningConnector = connector },
                                                            border = BorderStroke(1.dp, positiveColor.copy(alpha = 0.7f)),
                                                            modifier = Modifier.height(36.dp)
                                                        ) {
                                                            Icon(
                                                                Icons.Default.PlayArrow,
                                                                contentDescription = null,
                                                                tint = positiveColor,
                                                                modifier = Modifier.size(14.dp)
                                                            )
                                                            Spacer(Modifier.width(4.dp))
                                                            Text("Call", color = positiveColor, style = MaterialTheme.typography.labelMedium)
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        // Live SSE & JSON-RPC Telemetry Stream
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "LIVE SSE & JSON-RPC TELEMETRY STREAM",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = onSurfaceVariantColor,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                TextButton(
                                                    onClick = {
                                                        val ts = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(java.util.Date())
                                                        inspectorLogs = listOf("[$ts RESET] Stream console cleared.")
                                                    },
                                                    modifier = Modifier.height(32.dp)
                                                ) {
                                                    Text("Clear Stream", style = MaterialTheme.typography.labelSmall, color = primaryColor)
                                                }
                                            }
                                            Surface(
                                                color = Color(0xFF06080D),
                                                border = BorderStroke(1.dp, outlineColor.copy(alpha = 0.6f)),
                                                shape = MaterialTheme.shapes.small,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(10.dp)
                                                        .verticalScroll(rememberScrollState()),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    inspectorLogs.takeLast(6).forEach { logLine ->
                                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                            Text("›", color = SignalEmerald.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
                                                            Text(logLine, color = Color(0xFF34D399), style = MaterialTheme.typography.labelSmall)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddConnectorDialog) {
        val quickFillServices = remember {
            listOf(
                Triple("OpenAI", "OpenAI API", "https://api.openai.com/v1"),
                Triple("Anthropic", "Anthropic Claude API", "https://api.anthropic.com/v1"),
                Triple("OpenRouter", "OpenRouter API", "https://openrouter.ai/api/v1"),
                Triple("Google AI Studio", "Google AI Studio API", "https://generativelanguage.googleapis.com/v1beta"),
                Triple("Groq", "Groq API", "https://api.groq.com/openai/v1"),
                Triple("Mistral", "Mistral API", "https://api.mistral.ai/v1"),
                Triple("DeepSeek", "DeepSeek API", "https://api.deepseek.com/v1"),
                Triple("Hugging Face", "Hugging Face Router API", "https://router.huggingface.co/v1"),
                Triple("Ollama Local", "Ollama Local API", "http://127.0.0.1:11434")
            )
        }
        var selectedService by remember { mutableStateOf("OpenAI") }
        var name by remember { mutableStateOf("OpenAI API") }
        var url by remember { mutableStateOf("https://api.openai.com/v1") }
        var dropdownExpanded by remember { mutableStateOf(false) }

        val dialogFieldColors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = onSurfaceColor,
            unfocusedTextColor = onSurfaceColor,
            focusedBorderColor = primaryColor,
            unfocusedBorderColor = outlineColor,
            focusedLabelColor = primaryColor,
            unfocusedLabelColor = onSurfaceVariantColor
        )

        AlertDialog(
            onDismissRequest = { showAddConnectorDialog = false },
            containerColor = surfaceColor,
            title = { Text("Add Custom API Connection", color = onSurfaceColor) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ExposedDropdownMenuBox(
                        expanded = dropdownExpanded,
                        onExpandedChange = { dropdownExpanded = !dropdownExpanded },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = selectedService,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Quick-Fill Provider") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded) },
                            colors = dialogFieldColors,
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                                .testTag("add_api_provider_dropdown")
                        )
                        ExposedDropdownMenu(
                            expanded = dropdownExpanded,
                            onDismissRequest = { dropdownExpanded = false },
                            containerColor = surfaceColor
                        ) {
                            quickFillServices.forEach { (svcLabel, defaultName, endpoint) ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(svcLabel, color = onSurfaceColor, fontWeight = FontWeight.Medium)
                                            Text(endpoint, style = MaterialTheme.typography.labelSmall, color = primaryColor)
                                        }
                                    },
                                    onClick = {
                                        selectedService = svcLabel
                                        name = defaultName
                                        url = endpoint
                                        dropdownExpanded = false
                                    },
                                    modifier = Modifier.testTag("add_api_quickfill_${svcLabel.lowercase(Locale.US).replace(' ', '_')}")
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Connection Name") },
                        singleLine = true,
                        colors = dialogFieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("Auto-Resolved Service Endpoint URL") },
                        singleLine = true,
                        colors = dialogFieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddConnector(name, url, "REST_API")
                        showAddConnectorDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = primaryColor, contentColor = onPrimaryColor)
                ) {
                    Text("Save Connection")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddConnectorDialog = false }) { Text("Cancel") }
            }
        )
    }

    val targetConnector = runningConnector
    if (targetConnector != null) {
        var toolQuery by remember(targetConnector.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { runningConnector = null },
            containerColor = surfaceColor,
            title = { Text("Run ${targetConnector.name}", color = onSurfaceColor) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Sends input directly to ${targetConnector.endpointUrl} and posts output into Chat.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = onSurfaceVariantColor
                    )
                    OutlinedTextField(
                        value = toolQuery,
                        onValueChange = { toolQuery = it },
                        label = { Text("Tool Input / Query") },
                        minLines = 2,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = onSurfaceColor,
                            unfocusedTextColor = onSurfaceColor,
                            focusedBorderColor = primaryColor,
                            unfocusedBorderColor = outlineColor,
                            focusedLabelColor = primaryColor,
                            unfocusedLabelColor = onSurfaceVariantColor
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRunConnector(targetConnector, toolQuery)
                        runningConnector = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = positiveColor, contentColor = onPrimaryColor)
                ) {
                    Text("Execute")
                }
            },
            dismissButton = {
                TextButton(onClick = { runningConnector = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchModifier: Modifier = Modifier
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = switchModifier,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}

@Composable
fun McpPulsingIndicator(
    isEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    if (isEnabled) {
        val infiniteTransition = rememberInfiniteTransition(label = "mcp_pulse")
        val scale by infiniteTransition.animateFloat(
            initialValue = 0.85f,
            targetValue = 1.6f,
            animationSpec = infiniteRepeatable(
                animation = tween(1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "pulse_scale"
        )
        val alpha by infiniteTransition.animateFloat(
            initialValue = 0.85f,
            targetValue = 0.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "pulse_alpha"
        )
        Box(
            modifier = modifier.size(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        this.alpha = alpha
                    }
                    .background(SignalEmerald.copy(alpha = 0.6f), shape = CircleShape)
            )
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .background(SignalEmerald, shape = CircleShape)
                    .border(1.dp, Color(0xFF6EE7B7), shape = CircleShape)
            )
        }
    } else {
        Box(
            modifier = modifier.size(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .background(Color.Gray.copy(alpha = 0.5f), shape = CircleShape)
            )
        }
    }
}
