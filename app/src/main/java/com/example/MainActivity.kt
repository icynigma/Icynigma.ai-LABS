package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.domain.NavRoutes
import com.example.domain.WorkspaceExportSerializer
import com.example.firebase.GoogleAuthManager
import com.example.firebase.configureAppCheck
import com.example.ui.AppViewModel
import com.example.ui.base.ObsidianNavDestination
import com.example.ui.base.ObsidianShellScaffold
import com.example.ui.components.FaceEvolutionSheet
import com.example.ui.components.ImeAuthSheet
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.LiveScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.MemoryScreen
import com.example.ui.screens.ModelsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TerminalScreen
import com.example.ui.theme.IcynigmaTheme
import com.example.ui.workflows.WorkflowScreen
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure Firebase App Check with launch intent before Compose UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            val viewModel: AppViewModel = viewModel()
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val hackerUiActive = state.preferences.isDeveloperUnlocked && state.preferences.hackerThemeEnabled
            val isLightTheme = !hackerUiActive && (
                state.preferences.themePresetId == "cryo_frost_glass" ||
                    state.preferences.themePresetId == "alabaster_jade_prism"
                )
            LaunchedEffect(isLightTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (isLightTheme) {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    },
                    navigationBarStyle = if (isLightTheme) {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    }
                )
            }
            IcynigmaTheme(
                themePresetId = state.preferences.themePresetId,
                hackerThemeEnabled = hackerUiActive
            ) {
                IcynigmaAppShell(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun IcynigmaAppShell(
    viewModel: AppViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val workflowRunState by viewModel.workflowRunState.collectAsStateWithLifecycle()
    val terminalState by viewModel.terminalState.collectAsStateWithLifecycle()
    val liveState by viewModel.voiceEngine.liveState.collectAsStateWithLifecycle()
    val rmsLevel by viewModel.voiceEngine.rmsLevel.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.voiceEngine.partialTranscript.collectAsStateWithLifecycle()
    val ttsBackendLabel by viewModel.voiceEngine.ttsBackendLabel.collectAsStateWithLifecycle()
    val voiceError by viewModel.voiceEngine.voiceError.collectAsStateWithLifecycle()
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()
    val duplexTelemetry by viewModel.duplexTelemetry.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val exportWorkspaceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = viewModel.buildWorkspaceExportJson()
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Could not open destination file")
                }.onSuccess {
                    viewModel.notifyWorkspaceExported(true, "Workspace JSON backup saved successfully")
                }.onFailure { err ->
                    viewModel.notifyWorkspaceExported(false, "Export failed: ${err.message ?: "unknown error"}")
                }
            }
        }
    }
    LaunchedEffect(Unit) {
        GoogleAuthManager.attemptAutoSignIn(
            context = context,
            scope = scope,
            onAuthSuccess = viewModel::onGoogleAuthSuccess
        )
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: NavRoutes.CHAT

    val destinations = listOf(
        ObsidianNavDestination(
            route = NavRoutes.CHAT,
            label = stringResource(R.string.nav_chat),
            selectedIcon = Icons.Filled.ChatBubble,
            unselectedIcon = Icons.Outlined.ChatBubbleOutline,
            testTag = "nav_tab_chat"
        ),
        ObsidianNavDestination(
            route = NavRoutes.LIVE,
            label = stringResource(R.string.nav_live),
            selectedIcon = Icons.Filled.GraphicEq,
            unselectedIcon = Icons.Outlined.GraphicEq,
            testTag = "nav_tab_live"
        ),
        ObsidianNavDestination(
            route = NavRoutes.MODELS,
            label = stringResource(R.string.nav_models),
            selectedIcon = Icons.Filled.Memory,
            unselectedIcon = Icons.Outlined.Memory,
            testTag = "nav_tab_models"
        ),
        ObsidianNavDestination(
            route = NavRoutes.MEMORY,
            label = stringResource(R.string.nav_memory),
            selectedIcon = Icons.Filled.Psychology,
            unselectedIcon = Icons.Outlined.Psychology,
            testTag = "nav_tab_memory"
        ),
        ObsidianNavDestination(
            route = NavRoutes.SETTINGS,
            label = stringResource(R.string.nav_settings),
            selectedIcon = Icons.Filled.Settings,
            unselectedIcon = Icons.Outlined.Settings,
            testTag = "nav_tab_settings"
        )
    )

    fun navigateTo(route: String) {
        viewModel.notifyRouteSelected()
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(state.pendingSideRoute) {
        val target = state.pendingSideRoute
        if (!target.isNullOrBlank()) {
            viewModel.consumePendingSideRoute()
            if (target in listOf(NavRoutes.CHAT, NavRoutes.LIVE, NavRoutes.MODELS, NavRoutes.MEMORY, NavRoutes.SETTINGS)) {
                navigateTo(target)
            } else {
                navController.navigate(target) {
                    launchSingleTop = true
                }
            }
        }
    }

    ObsidianShellScaffold(
        destinations = destinations,
        currentRoute = currentRoute,
        onNavigate = ::navigateTo,
        showNavigation = currentRoute != NavRoutes.LOGIN
    ) {
        NavHost(
            navController = navController,
            startDestination = NavRoutes.CHAT
        ) {
            composable(NavRoutes.CHAT) {
                ChatScreen(
                    state = state,
                    ttsState = ttsState,
                    onComposerChange = viewModel::updateComposerText,
                    onSendPrompt = { viewModel.sendPrompt() },
                    onStopGeneration = viewModel::stopGeneration,
                    onToggleWebSearch = viewModel::toggleWebSearchForNextPrompt,
                    onToggleCouncil = viewModel::toggleCouncilNextPrompt,
                    onSelectCrewLock = viewModel::setCrewLock,
                    onSelectCustomPersona = viewModel::selectCustomPersona,
                    onOpenTapTempo = viewModel::openTapTempoDialog,
                    onRecordTap = viewModel::recordStudioTap,
                    onResetTaps = viewModel::resetStudioTaps,
                    onInsertTapBpm = viewModel::insertTapTempoIntoChat,
                    onDismissTapTempo = viewModel::dismissTapTempoDialog,
                    onToggleChatAutoSpeak = viewModel::setChatAutoSpeak,
                    onToggleSpeakMessage = viewModel::toggleSpeakMessage,
                    onAttachImage = viewModel::attachImageUri,
                    onAttachCameraXFrame = viewModel::attachCameraXFrame,
                    onAnalyzeCameraXWithGemini = viewModel::analyzeCameraXFrameWithGemini,
                    onAttachDocument = viewModel::attachDocumentUri,
                    onClearAttachment = viewModel::clearPendingAttachment,
                    onSelectThread = viewModel::selectThread,
                    onNewThread = viewModel::createNewThread,
                    onDeleteThread = viewModel::deleteThread,
                    onOpenImeAuth = viewModel::openImeAuthSheet,
                    onNavigateToLive = { navigateTo(NavRoutes.LIVE) },
                    onOpenTerminal = { viewModel.openTerminal() },
                    onOpenWorkflows = { viewModel.openWorkflows() },
                    onSelectStarterModel = viewModel::selectStarterModel,
                    onApplyTemplate = viewModel::applyPromptTemplate,
                    onSaveTemplate = viewModel::savePromptTemplate,
                    onUpdateTemplate = viewModel::updatePromptTemplate,
                    onDeleteTemplate = viewModel::deletePromptTemplate,
                    onRestoreTemplatePresets = viewModel::restoreStarterPromptTemplates,
                    onDismissBanner = viewModel::clearBanners
                )
            }

            composable(NavRoutes.LIVE) {
                LiveScreen(
                    state = state,
                    liveState = liveState,
                    duplexTelemetry = duplexTelemetry,
                    rmsLevel = rmsLevel,
                    partialTranscript = partialTranscript,
                    ttsBackendLabel = ttsBackendLabel,
                    voiceError = voiceError,
                    snapshotBridge = viewModel.cameraSnapshotBridge,
                    onSelectAvatar = viewModel::updateAccountAvatar,
                    onSelectLivePersonaMode = viewModel::setLivePersonaMode,
                    onStartListening = viewModel::startLiveListening,
                    onStopLive = viewModel::stopLiveInteraction,
                    onStartDuplexCall = viewModel::startFullDuplexCall,
                    onBargeIn = viewModel::triggerDuplexBargeIn,
                    onToggleDuplexCamera = viewModel::setDuplexCameraEnabled,
                    onToggleHandsFreeBargeIn = viewModel::setHandsFreeBargeIn,
                    onUpdateCameraLuma = viewModel::updateDuplexCameraLuma,
                    onToggleAutoSpeak = viewModel::setVoiceAutoSpeak,
                    onToggleLiveSubtitles = viewModel::setLiveSubtitlesEnabled,
                    onOpenFaceEvolution = viewModel::openFaceEvolutionSheet,
                    onOpenImeAuth = viewModel::openImeAuthSheet,
                    onVoicePermissionDenied = viewModel.voiceEngine::reportVoiceError
                )
            }

            composable(NavRoutes.MODELS) {
                ModelsScreen(
                    state = state,
                    onScanOllama = viewModel::scanOllamaModels,
                    onSelectModel = viewModel::selectModel,
                    onPullOllamaModel = viewModel::pullOllamaModel,
                    onSelectPreferredCloudModel = viewModel::selectPreferredCloudModel,
                    onSelectCrewLock = { crew ->
                        viewModel.setCrewLock(crew)
                        navigateTo(NavRoutes.CHAT)
                    },
                    onOpenTerminal = { viewModel.openTerminal() },
                    onToggleGeminiFallback = viewModel::setGeminiFallbackEnabled,
                    onImportGguf = viewModel::registerLocalGguf,
                    onSetDefaultGguf = viewModel::setDefaultGguf,
                    onDeleteGguf = viewModel::deleteGguf,
                    onLoadLociModel = viewModel::loadLociModel,
                    onDownloadLociModel = { modelId -> viewModel.downloadLociModel(modelId) },
                    onCancelLociDownload = viewModel::cancelLociDownload,
                    onDeleteLociModel = viewModel::deleteLociModel,
                    onToggleForceOfflineMode = viewModel::setForceOfflineMode,
                    onRefreshReadiness = viewModel::refreshSystemReadiness,
                    onUnloadNativeModel = viewModel::unloadNativeModel,
                    onLoadRegisteredGguf = viewModel::loadRegisteredGguf,
                    onVerifyRegisteredGguf = viewModel::verifyRegisteredGguf,
                    onUpdateGgufIdentityRole = viewModel::updateGgufIdentityRole
                )
            }

            composable(NavRoutes.MEMORY) {
                MemoryScreen(
                    state = state,
                    onAddMemoryFact = viewModel::addMemoryFact,
                    onTogglePinFact = viewModel::togglePinMemoryFact,
                    onDeleteFact = viewModel::deleteMemoryFact,
                    onAddSessionMemory = viewModel::addSessionMemory,
                    onTogglePinSessionMemory = viewModel::togglePinSessionMemory,
                    onDeleteSessionMemory = viewModel::deleteSessionMemory
                )
            }

            composable(NavRoutes.SETTINGS) {
                SettingsScreen(
                    state = state,
                    ttsState = ttsState,
                    onOpenImeAuth = viewModel::openImeAuthSheet,
                    onOpenFaceEvolution = viewModel::openFaceEvolutionSheet,
                    onSelectAvatar = viewModel::updateAccountAvatar,
                    onToggleOllamaAutoConnect = viewModel::setOllamaAutoConnect,
                    onUpdateOllamaUrl = viewModel::updateOllamaBaseUrl,
                    onToggleWebSearch = viewModel::setWebSearchEnabled,
                    onToggleGeminiFallback = viewModel::setGeminiFallbackEnabled,
                    onToggleVoiceAutoSpeak = viewModel::setVoiceAutoSpeak,
                    onToggleChatAutoSpeak = viewModel::setChatAutoSpeak,
                    onUpdateTtsSettings = viewModel::updateTtsSettings,
                    onSelectTtsVoice = viewModel::setTtsVoice,
                    onResetTtsSettings = viewModel::resetTtsSettings,
                    onTestTts = viewModel::testTtsVoice,
                    onStopTts = viewModel::stopTts,
                    onSaveElevenLabs = viewModel::saveElevenLabsConfig,
                    onSaveFreeCloudKeys = viewModel::saveFreeCloudKeys,
                    onAddConnector = viewModel::addMcpConnector,
                    onToggleConnector = viewModel::toggleConnector,
                    onTestConnector = viewModel::testAndDiscoverConnector,
                    onRunConnector = { connector, query ->
                        viewModel.invokeConnectorTest(connector, query)
                        navigateTo(NavRoutes.CHAT)
                    },
                    onDeleteConnector = viewModel::deleteConnector,
                    onUpdateThemePreset = viewModel::updateThemePreset,
                    onToggleSoundEffects = viewModel::setSoundEffectsEnabled,
                    onUpdateSfxVolume = viewModel::setSfxMasterVolume,
                    onUpdateTtsVolume = viewModel::setTtsVolume,
                    onToggleSendMessageSfx = viewModel::setSfxSendMessageEnabled,
                    onToggleToolEventsSfx = viewModel::setSfxToolEventsEnabled,
                    onToggleRouteSwitchSfx = viewModel::setSfxRouteSwitchEnabled,
                    onPreviewSfx = viewModel::previewSoundEffect,
                    onSaveCustomPersona = viewModel::saveCustomPersona,
                    onDeleteCustomPersona = viewModel::deleteCustomPersona,
                    onSelectCustomPersona = viewModel::selectCustomPersona,
                    onExportWorkspaceJson = {
                        exportWorkspaceLauncher.launch(WorkspaceExportSerializer.suggestedFileName())
                    },
                    onToggleLiveSubtitles = viewModel::setLiveSubtitlesEnabled,
                    onToggleTorRouting = { enabled -> viewModel.setTorRouting(enabled, state.preferences.torSocksPort) },
                    onConnectTailscale = viewModel::connectTailscaleHost,
                    onDisconnectTailscale = viewModel::disconnectTailscale,
                    onRefreshTailscale = viewModel::refreshTailscaleStatus,
                    onSaveUniversalConfig = viewModel::saveUniversalProviderConfig,
                    onAddRecommendedMcp = viewModel::addRecommendedMcpConnector,
                    onOpenTerminal = { viewModel.openTerminal() },
                    onOpenWorkflows = { viewModel.openWorkflows() },
                    onSetDeveloperUnlocked = viewModel::setDeveloperUnlocked,
                    onToggleHackerTheme = viewModel::setHackerThemeEnabled,
                    onGoogleSignedOut = viewModel::onGoogleSignedOut,
                    onOpenLogin = { navigateTo(NavRoutes.LOGIN) },
                    onSyncFirebaseCloud = viewModel::syncAllToFirebaseCloud,
                    onRestoreFirebaseCloud = viewModel::restoreFromFirebaseCloud
                )
            }

            composable(NavRoutes.LOGIN) {
                LoginScreen(
                    state = state,
                    onGoogleAuthSuccess = viewModel::onGoogleAuthSuccess,
                    onGoogleAuthError = viewModel::onGoogleAuthError,
                    onGoogleSignedOut = viewModel::onGoogleSignedOut,
                    onOpenLocalProfile = viewModel::openImeAuthSheet,
                    onContinue = { navigateTo(NavRoutes.CHAT) }
                )
            }

            composable(NavRoutes.TERMINAL) {
                TerminalScreen(
                    terminalState = terminalState,
                    torRoutingEnabled = state.preferences.torRoutingEnabled,
                    torSocksPort = state.preferences.torSocksPort,
                    onBack = { navController.popBackStack() },
                    onRunCommand = viewModel::executeTerminalCommand,
                    onClearOutput = viewModel::clearTerminalOutput,
                    onStartDaemon = viewModel::startTerminalDaemon,
                    onStopDaemon = viewModel::stopTerminalDaemon,
                    onRefreshPorts = viewModel::refreshTerminalPorts,
                    onBindOllama = viewModel::bindTerminalOllama,
                    onBindLlamaServer = viewModel::bindTerminalLlamaServer,
                    onToggleTorRouting = viewModel::setTorRouting,
                    onSendOutputToAi = viewModel::askAiAboutTerminalOutput
                )
            }

            composable(NavRoutes.WORKFLOWS) {
                WorkflowScreen(
                    workflows = state.visualWorkflows,
                    runState = workflowRunState,
                    connectors = state.mcpConnectors,
                    customPersonas = state.customPersonas,
                    onBack = { navController.popBackStack() },
                    onSaveWorkflow = viewModel::saveWorkflow,
                    onDeleteWorkflow = viewModel::deleteWorkflow,
                    onImportWorkflowJson = viewModel::importWorkflowJson,
                    onRunWorkflow = viewModel::runWorkflow,
                    onCancelRun = viewModel::cancelWorkflowRun,
                    onNotify = viewModel::notifyWorkflowStatus
                )
            }
        }
    }

    if (state.showImeAuthSheet) {
        ImeAuthSheet(
            gateReason = state.gateReasonText,
            activeAccount = state.activeAccount,
            savedAccounts = state.savedAccounts,
            onSignIn = viewModel::signInImeAccount,
            onSwitchAccount = viewModel::switchImeAccount,
            onSignOutToGuest = viewModel::signOutToGuest,
            onDismiss = viewModel::dismissImeAuthSheet
        )
    }

    if (state.showFaceEvolutionSheet) {
        FaceEvolutionSheet(
            activeCustomFacePath = state.preferences.customFacePath,
            activeFaceTitle = state.preferences.customFaceTitle,
            savedSelfPrompt = state.preferences.customFaceSelfPrompt,
            savedReflection = state.preferences.customFaceReflection,
            digest = viewModel.currentInteractionDigest(),
            faceGenState = state.faceGenState,
            savedGeneratedFacePaths = state.savedGeneratedFacePaths,
            onGenerateFromUsage = viewModel::evolveAiFaceFromUsage,
            onSelectSavedFace = viewModel::applySavedCustomFace,
            onResetToDefault = viewModel::resetToDefault3DFace,
            onDismiss = viewModel::dismissFaceEvolutionSheet
        )
    }
}
