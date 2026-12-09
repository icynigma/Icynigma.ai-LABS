package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.codereddit.CodeRedditScreen
import com.example.codereddit.CodeRedditViewModel
import com.example.controlroom.ControlRoomScreen
import com.example.controlroom.ControlRoomViewModel
import com.example.domain.NavRoutes
import com.example.firebase.configureAppCheck
import com.example.sync.DataSyncWorker
import com.example.ui.AppViewModel
import com.example.ui.base.ObsidianNavDestination
import com.example.ui.base.ObsidianShellScaffold
import com.example.ui.components.FaceEvolutionSheet
import com.example.ui.components.ImeAuthSheet
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.LiveScreen
import com.example.ui.screens.MemoryScreen
import com.example.ui.screens.ModelsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.IcynigmaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure Firebase App Check with launch intent before Compose UI or ViewModels
        configureAppCheck(this, intent)
        DataSyncWorker.schedulePeriodic(applicationContext)

        enableEdgeToEdge()
        setContent {
            val viewModel: AppViewModel = viewModel()
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val isLightTheme = state.preferences.themePresetId == "cryo_frost_glass" ||
                state.preferences.themePresetId == "alabaster_jade_prism"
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
            IcynigmaTheme(themePresetId = state.preferences.themePresetId) {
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
    val liveState by viewModel.voiceEngine.liveState.collectAsStateWithLifecycle()
    val rmsLevel by viewModel.voiceEngine.rmsLevel.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.voiceEngine.partialTranscript.collectAsStateWithLifecycle()
    val ttsBackendLabel by viewModel.voiceEngine.ttsBackendLabel.collectAsStateWithLifecycle()
    val voiceError by viewModel.voiceEngine.voiceError.collectAsStateWithLifecycle()
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()
    val duplexTelemetry by viewModel.duplexTelemetry.collectAsStateWithLifecycle()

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
            navController.navigate(target) {
                launchSingleTop = true
            }
        }
    }

    ObsidianShellScaffold(
        destinations = destinations,
        currentRoute = currentRoute,
        onNavigate = ::navigateTo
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
                    onOpenFaceEvolution = viewModel::openFaceEvolutionSheet,
                    onOpenImeAuth = viewModel::openImeAuthSheet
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
                    onRunDoctor = {
                        viewModel.runCrewDoctorToChat()
                        navigateTo(NavRoutes.CHAT)
                    },
                    onToggleGeminiFallback = viewModel::setGeminiFallbackEnabled,
                    onImportGguf = viewModel::registerLocalGguf,
                    onSetDefaultGguf = viewModel::setDefaultGguf,
                    onDeleteGguf = viewModel::deleteGguf,
                    onLoadLociModel = viewModel::loadLociModel,
                    onDownloadLociModel = { modelId -> viewModel.downloadLociModel(modelId) },
                    onCancelLociDownload = viewModel::cancelLociDownload,
                    onDeleteLociModel = viewModel::deleteLociModel,
                    onToggleForceOfflineMode = viewModel::setForceOfflineMode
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
                    onDeleteSessionMemory = viewModel::deleteSessionMemory,
                    onSaveRogueFile = viewModel::saveRogueFile,
                    onReadRogueFile = viewModel::readRogueFile,
                    onDeleteRogueFile = viewModel::deleteRogueFile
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
                    onOpenControlRoom = {
                        navController.navigate(NavRoutes.CONTROLROOM) {
                            launchSingleTop = true
                        }
                    },
                    onOpenCodeReddit = {
                        navController.navigate(NavRoutes.CODEREDDIT) {
                            launchSingleTop = true
                        }
                    }
                )
            }

            composable(NavRoutes.CONTROLROOM) {
                val controlRoomVm: ControlRoomViewModel = viewModel()
                val controlState by controlRoomVm.uiState.collectAsStateWithLifecycle()
                ControlRoomScreen(
                    state = controlState,
                    onBack = { navController.popBackStack() },
                    onPromptChange = controlRoomVm::updateTaskPrompt,
                    onExecuteTask = { cmd -> controlRoomVm.executeAutomationTask(cmd) },
                    onToggleSimulator = controlRoomVm::toggleForceSimulator,
                    onSimulateNodeClick = controlRoomVm::triggerSimulatedNodeClick,
                    onSimulatorHome = controlRoomVm::simulatorHome,
                    onSimulatorBack = controlRoomVm::simulatorBack,
                    onAddMemory = { label, category -> controlRoomVm.addMemoryNode(label, category) },
                    onDeleteMemory = controlRoomVm::deleteGraphNode,
                    onSaveCheckpoint = controlRoomVm::saveControlRoomCheckpoint,
                    onSyncGraph = controlRoomVm::syncGraphifyNow,
                    onDismissBanner = controlRoomVm::clearBanner
                )
            }

            composable(NavRoutes.CODEREDDIT) {
                val codeRedditVm: CodeRedditViewModel = viewModel()
                val redditState by codeRedditVm.uiState.collectAsStateWithLifecycle()
                CodeRedditScreen(
                    state = redditState,
                    onBack = { navController.popBackStack() },
                    onSelectSubreddit = codeRedditVm::loadSubreddit,
                    onSelectPost = codeRedditVm::selectPost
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
