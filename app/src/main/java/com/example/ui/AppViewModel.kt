package com.example.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.SoundEffectsEngine
import com.example.camera.CapturedCameraFrame
import com.example.data.local.AiSessionMemoryEntity
import com.example.data.local.AppPreferences
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatThreadEntity
import com.example.data.local.GgufModelEntity
import com.example.data.local.IcynigmaDatabase
import com.example.data.local.IcynigmaRepository
import com.example.data.local.ImeAccountEntity
import com.example.data.local.LlamaCppNativeEngine
import com.example.data.local.LociLocalModelManager
import com.example.data.local.LociRuntimeState
import com.example.data.local.NativeEngineStatus
import com.example.data.local.McpConnectorEntity
import com.example.data.local.MemoryFactEntity
import com.example.data.local.PromptTemplateEntity
import com.example.data.local.SettingsStore
import com.example.data.local.UserPreferencesEntity
import com.example.data.remote.AppNetworkProxy
import com.example.data.remote.FreeCloudLlmClient
import com.example.data.remote.GeminiFallbackClient
import com.example.data.remote.OllamaClient
import com.example.data.remote.TailscaleHelper
import com.example.data.remote.UniversalLlmClient
import com.example.data.remote.WebSearchAndMcpClient
import com.example.domain.CrewMember
import com.example.domain.CustomCrewPersona
import com.example.domain.CustomCrewPersonaCodec
import com.example.domain.DuplexTelemetry
import com.example.domain.FaceEvolutionEngine
import com.example.domain.FaceGenUiState
import com.example.domain.FrostbiteStudio
import com.example.domain.HybridAiRouter
import com.example.domain.IcynigmaDefaults
import com.example.domain.InteractionPersonaDigest
import com.example.domain.LayerReadiness
import com.example.domain.LivePersonaMode
import com.example.domain.ModelIdentityRole
import com.example.domain.NavRoutes
import com.example.domain.NigmaLiveState
import com.example.domain.SystemReadinessState
import com.example.domain.OllamaEndpointTarget
import com.example.domain.OllamaModelInfo
import com.example.domain.PendingAttachment
import com.example.domain.RouteOrigin
import com.example.domain.StreamRoutingEvent
import com.example.domain.WorkflowCodec
import com.example.domain.WorkflowDefinition
import com.example.domain.WorkflowExecutionCallbacks
import com.example.domain.WorkflowNode
import com.example.domain.WorkflowRunState
import com.example.domain.WorkflowRunner
import com.example.domain.WorkflowTemplates
import com.example.domain.WorkspaceExportBundle
import com.example.domain.WorkspaceExportSerializer
import com.example.terminal.DaemonKind
import com.example.terminal.LinuxTerminalEngine
import com.example.terminal.TerminalUiState
import com.example.ui.components.IcynigmaCameraSnapshotBridge
import com.example.firebase.FirestoreCloudRepository
import com.example.firebase.FirestoreCloudSchema
import com.example.firebase.GoogleAuthManager
import com.example.voice.TtsPlaybackState
import com.example.voice.VoiceAndTtsEngine
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

data class AppUiState(
    val activeAccount: ImeAccountEntity? = null,
    val savedAccounts: List<ImeAccountEntity> = emptyList(),
    val preferences: AppPreferences = AppPreferences(),
    val threads: List<ChatThreadEntity> = emptyList(),
    val activeThreadId: Long? = null,
    val messages: List<ChatMessageEntity> = emptyList(),
    val memoryFacts: List<MemoryFactEntity> = emptyList(),
    val sessionMemories: List<AiSessionMemoryEntity> = emptyList(),
    val roomUserPreferences: UserPreferencesEntity? = null,
    val ggufModels: List<GgufModelEntity> = emptyList(),
    val mcpConnectors: List<McpConnectorEntity> = emptyList(),
    val promptTemplates: List<PromptTemplateEntity> = emptyList(),
    val discoveredOllamaModels: List<OllamaModelInfo> = emptyList(),
    val isOllamaReachable: Boolean = false,
    val isScanningOllama: Boolean = false,
    val ollamaStatusMessage: String = "Auto-Connect Standby — scanning Cloud / LAN / Localhost",
    val activeOllamaEndpointLabel: String = "Auto-Connect (Zero-URL)",
    val activeOllamaIsCloud: Boolean = false,
    val isPullingOllamaModel: String? = null,
    val activeCrew: CrewMember = CrewMember.ROGUE,
    val lockedCrew: CrewMember? = null,
    val councilModeNextPrompt: Boolean = false,
    val showTapTempoDialog: Boolean = false,
    val tapTimestampsMs: List<Long> = emptyList(),
    val tapBpmResult: Double? = null,
    val activeRouteOrigin: RouteOrigin = RouteOrigin.GEMINI_CLOUD_FALLBACK,
    val activeRouteModel: String = IcynigmaDefaults.DEFAULT_IENIGMA_MODEL_ID,
    val composerText: String = "",
    val pendingAttachment: PendingAttachment? = null,
    val webSearchToggleForNextPrompt: Boolean = false,
    val isGenerating: Boolean = false,
    val errorMessage: String? = null,
    val statusBanner: String? = null,
    val showImeAuthSheet: Boolean = false,
    val gateReasonText: String? = null,
    val livePersonaMode: LivePersonaMode = LivePersonaMode.NIGMA_TURN,
    val lociRuntime: LociRuntimeState = LociRuntimeState(),
    val forceOfflineMode: Boolean = false,
    // Live device connectivity state driving the adaptive idle prompt animation mood
    val isInternetOnline: Boolean = true,
    val showFaceEvolutionSheet: Boolean = false,
    val faceGenState: FaceGenUiState = FaceGenUiState.Idle,
    val savedGeneratedFacePaths: List<String> = emptyList(),
    val pendingSideRoute: String? = null,
    val cloudUserUid: String? = null,
    val cloudUserEmail: String? = null,
    val cloudUserDisplayName: String? = null,
    val isCloudSyncing: Boolean = false,
    val cloudSyncStatus: String = "Local-only • Sign in with Google to sync",
    val isTailscaleVpnActive: Boolean = false,
    val isProbingTailscale: Boolean = false,
    val tailscaleStatusMessage: String = "Tailscale mesh standby • Enter *.ts.net or 100.x.y.z host",
    val nativeEngineStatus: NativeEngineStatus = NativeEngineStatus(),
    val systemReadiness: SystemReadinessState = SystemReadinessState()
) {
    val isCloudSignedIn: Boolean get() = !cloudUserUid.isNullOrBlank()
    val isImeSignedIn: Boolean get() = activeAccount != null
    val guestCharsRemaining: Int get() = (IcynigmaDefaults.MAX_GUEST_CHARS - composerText.length).coerceAtLeast(0)
    val isGuestOverLimit: Boolean get() = !isImeSignedIn && composerText.length > IcynigmaDefaults.MAX_GUEST_CHARS
    val customPersonas: List<CustomCrewPersona> get() = CustomCrewPersonaCodec.decodeList(preferences.customCrewPersonasJson)
    val activeCustomPersona: CustomCrewPersona? get() = customPersonas.firstOrNull { it.id == preferences.activeCustomPersonaId }
    val visualWorkflows: List<WorkflowDefinition> get() = WorkflowCodec.decodeList(preferences.visualWorkflowsJson)
}

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val db = IcynigmaDatabase.getInstance(application)
    private val repository = IcynigmaRepository(db)
    private val firestoreCloudRepository by lazy { FirestoreCloudRepository(application) }
    private val settingsStore = SettingsStore(application)
    private val ollamaClient = OllamaClient()
    private val geminiClient = GeminiFallbackClient()
    private val freeCloudLlmClient = FreeCloudLlmClient()
    private val webAndMcpClient = WebSearchAndMcpClient()
    private val universalLlmClient = UniversalLlmClient()
    val lociModelManager = LociLocalModelManager(application)
    val nativeEngine = LlamaCppNativeEngine(application)
    val linuxTerminalEngine = LinuxTerminalEngine(application)
    val terminalState: StateFlow<TerminalUiState> = linuxTerminalEngine.state
    private val router = HybridAiRouter(
        context = application,
        repository = repository,
        ollamaClient = ollamaClient,
        geminiClient = geminiClient,
        freeCloudLlmClient = freeCloudLlmClient,
        webAndMcpClient = webAndMcpClient,
        lociModelManager = lociModelManager,
        universalLlmClient = universalLlmClient,
        nativeEngine = nativeEngine
    )
    val voiceEngine = VoiceAndTtsEngine(application)
    private val faceEvolutionEngine = FaceEvolutionEngine(application)
    val ttsState: StateFlow<TtsPlaybackState> = voiceEngine.androidTtsService.state
    val duplexTelemetry: StateFlow<DuplexTelemetry> = voiceEngine.duplexTelemetry
    val cameraSnapshotBridge = IcynigmaCameraSnapshotBridge()

    private val activeThreadId = MutableStateFlow<Long?>(null)
    private val ephemeralState = MutableStateFlow(EphemeralUiState())
    private var generationJob: Job? = null
    private var workflowJob: Job? = null
    private var faceGenerationJob: Job? = null
    private var resolvedOllamaEndpoint: OllamaEndpointTarget? = null
    private val _workflowRunState = MutableStateFlow(WorkflowRunState())
    val workflowRunState: StateFlow<WorkflowRunState> = _workflowRunState.asStateFlow()

    private data class EphemeralUiState(
        val discoveredOllamaModels: List<OllamaModelInfo> = emptyList(),
        val isOllamaReachable: Boolean = false,
        val isScanningOllama: Boolean = false,
        val ollamaStatusMessage: String = "Optional • Not required (native on-device engine default)",
        val activeOllamaEndpointLabel: String = "Native On-Device Ready",
        val activeOllamaIsCloud: Boolean = false,
        val isPullingOllamaModel: String? = null,
        val activeCrew: CrewMember = CrewMember.ROGUE,
        val lockedCrew: CrewMember? = null,
        val councilModeNextPrompt: Boolean = false,
        val showTapTempoDialog: Boolean = false,
        val tapTimestampsMs: List<Long> = emptyList(),
        val tapBpmResult: Double? = null,
        val activeRouteOrigin: RouteOrigin = RouteOrigin.GEMINI_CLOUD_FALLBACK,
        val activeRouteModel: String = IcynigmaDefaults.IENIGMA_DISPLAY_NAME,
        val composerText: String = "",
        val pendingAttachment: PendingAttachment? = null,
        val webSearchToggleForNextPrompt: Boolean = false,
        val isGenerating: Boolean = false,
        val errorMessage: String? = null,
        val statusBanner: String? = null,
        val showImeAuthSheet: Boolean = false,
        val gateReasonText: String? = null,
        val livePersonaMode: LivePersonaMode = LivePersonaMode.NIGMA_TURN,
        val forceOfflineMode: Boolean = false,
        val isInternetOnline: Boolean = true,
        val showFaceEvolutionSheet: Boolean = false,
        val faceGenState: FaceGenUiState = FaceGenUiState.Idle,
        val savedGeneratedFacePaths: List<String> = emptyList(),
        val pendingSideRoute: String? = null,
        val cloudUserUid: String? = null,
        val cloudUserEmail: String? = null,
        val cloudUserDisplayName: String? = null,
        val isCloudSyncing: Boolean = false,
        val cloudSyncStatus: String = "Local-only • Sign in with Google to sync",
        val isTailscaleVpnActive: Boolean = false,
        val isProbingTailscale: Boolean = false,
        val tailscaleStatusMessage: String = "Tailscale mesh standby • Enter *.ts.net or 100.x.y.z host",
        val nativeEngineStatus: NativeEngineStatus = NativeEngineStatus(),
        val readinessRefreshTick: Long = 0L
    )

    private data class AccountChatBundle(
        val threads: List<ChatThreadEntity>,
        val activeThreadId: Long?,
        val messages: List<ChatMessageEntity>,
        val accountHandle: String
    )

    private val accountChatBundleFlow = repository.activeAccount.flatMapLatest { account ->
        val accountHandle = IcynigmaRepository.normalizeAccountHandle(account?.handle ?: "guest")
        combine(repository.observeThreads(accountHandle), activeThreadId) { threads, selectedThreadId ->
            val visibleThreadId = selectedThreadId?.takeIf { id -> threads.any { it.id == id } }
                ?: threads.firstOrNull()?.id
            Triple(threads, visibleThreadId, accountHandle)
        }
            .distinctUntilChanged()
            .flatMapLatest { (threads, threadId, handle) ->
                val messages = threadId?.let { repository.observeMessages(it, handle) }
                    ?: flowOf(emptyList())
                messages.map { AccountChatBundle(threads, threadId, it, handle) }
            }
    }

    private data class RoomMemoryBundle(
        val facts: List<MemoryFactEntity> = emptyList(),
        val sessionMemories: List<AiSessionMemoryEntity> = emptyList(),
        val roomPrefs: UserPreferencesEntity? = null,
        val promptTemplates: List<PromptTemplateEntity> = emptyList(),
        val accountHandle: String = "guest"
    )

    private val roomMemoryBundleFlow = repository.activeAccount.flatMapLatest { account ->
        val accountHandle = IcynigmaRepository.normalizeAccountHandle(account?.handle ?: "guest")
        combine(
            repository.observeMemoryFactsForAccount(accountHandle),
            repository.observeSessionMemoriesForAccount(accountHandle),
            repository.roomUserPreferences,
            repository.promptTemplates
        ) { facts, sessions, roomPrefs, templates ->
            RoomMemoryBundle(
                facts = facts,
                sessionMemories = sessions,
                roomPrefs = roomPrefs,
                promptTemplates = templates,
                accountHandle = accountHandle
            )
        }
    }

    val uiState: StateFlow<AppUiState> = combine(
        repository.activeAccount,
        repository.allAccounts,
        settingsStore.preferences,
        accountChatBundleFlow,
        roomMemoryBundleFlow,
        repository.ggufModels,
        repository.mcpConnectors,
        ephemeralState,
        lociModelManager.runtimeState
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val account = values[0] as ImeAccountEntity?
        @Suppress("UNCHECKED_CAST")
        val accounts = values[1] as List<ImeAccountEntity>
        val prefs = values[2] as AppPreferences
        @Suppress("UNCHECKED_CAST")
        val chatBundle = values[3] as AccountChatBundle
        val memoryBundle = values[4] as RoomMemoryBundle
        @Suppress("UNCHECKED_CAST")
        val ggufs = values[5] as List<GgufModelEntity>
        @Suppress("UNCHECKED_CAST")
        val mcps = values[6] as List<McpConnectorEntity>
        val eph = values[7] as EphemeralUiState
        val loci = values[8] as LociRuntimeState
        val accountHandle = IcynigmaRepository.normalizeAccountHandle(account?.handle ?: "guest")
        val scopedChatBundle = chatBundle.takeIf { it.accountHandle == accountHandle }
            ?: AccountChatBundle(emptyList(), null, emptyList(), accountHandle)
        val scopedMemoryBundle = memoryBundle.takeIf { it.accountHandle == accountHandle }
            ?: RoomMemoryBundle(accountHandle = accountHandle)

        AppUiState(
            activeAccount = account,
            savedAccounts = accounts,
            preferences = prefs,
            threads = scopedChatBundle.threads,
            activeThreadId = scopedChatBundle.activeThreadId,
            messages = scopedChatBundle.messages,
            memoryFacts = scopedMemoryBundle.facts,
            sessionMemories = scopedMemoryBundle.sessionMemories,
            roomUserPreferences = scopedMemoryBundle.roomPrefs,
            ggufModels = ggufs,
            mcpConnectors = mcps,
            promptTemplates = scopedMemoryBundle.promptTemplates,
            discoveredOllamaModels = eph.discoveredOllamaModels,
            isOllamaReachable = eph.isOllamaReachable,
            isScanningOllama = eph.isScanningOllama,
            ollamaStatusMessage = eph.ollamaStatusMessage,
            activeOllamaEndpointLabel = eph.activeOllamaEndpointLabel,
            activeOllamaIsCloud = eph.activeOllamaIsCloud,
            isPullingOllamaModel = eph.isPullingOllamaModel,
            activeCrew = eph.activeCrew,
            lockedCrew = eph.lockedCrew,
            councilModeNextPrompt = eph.councilModeNextPrompt,
            showTapTempoDialog = eph.showTapTempoDialog,
            tapTimestampsMs = eph.tapTimestampsMs,
            tapBpmResult = eph.tapBpmResult,
            activeRouteOrigin = eph.activeRouteOrigin,
            activeRouteModel = eph.activeRouteModel,
            composerText = eph.composerText,
            pendingAttachment = eph.pendingAttachment,
            webSearchToggleForNextPrompt = eph.webSearchToggleForNextPrompt,
            isGenerating = eph.isGenerating,
            errorMessage = eph.errorMessage,
            statusBanner = eph.statusBanner,
            showImeAuthSheet = eph.showImeAuthSheet,
            gateReasonText = eph.gateReasonText,
            livePersonaMode = eph.livePersonaMode,
            lociRuntime = loci,
            forceOfflineMode = eph.forceOfflineMode,
            isInternetOnline = eph.isInternetOnline,
            showFaceEvolutionSheet = eph.showFaceEvolutionSheet,
            faceGenState = eph.faceGenState,
            savedGeneratedFacePaths = eph.savedGeneratedFacePaths,
            pendingSideRoute = eph.pendingSideRoute,
            cloudUserUid = eph.cloudUserUid,
            cloudUserEmail = eph.cloudUserEmail,
            cloudUserDisplayName = eph.cloudUserDisplayName,
            isCloudSyncing = eph.isCloudSyncing,
            cloudSyncStatus = eph.cloudSyncStatus,
            isTailscaleVpnActive = eph.isTailscaleVpnActive,
            isProbingTailscale = eph.isProbingTailscale,
            tailscaleStatusMessage = eph.tailscaleStatusMessage,
            nativeEngineStatus = eph.nativeEngineStatus,
            systemReadiness = buildSystemReadiness(eph, loci, eph.nativeEngineStatus, ggufs)
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppUiState()
    )

    private var connectivityManager: ConnectivityManager? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    init {
        registerConnectivityObserver(application)
        viewModelScope.launch(Dispatchers.IO) {
            repository.ensureDefaultSeedData()
        }
        viewModelScope.launch {
            repository.activeAccount
                .flatMapLatest { account ->
                    repository.observeThreads(account?.handle ?: "guest")
                }
                .collect { list ->
                    if (list.none { it.id == activeThreadId.value }) {
                        activeThreadId.value = list.firstOrNull()?.id
                    }
                }
        }
        viewModelScope.launch {
            settingsStore.preferences.collect { prefs ->
                SoundEffectsEngine.isEnabled = prefs.soundEffectsEnabled
                SoundEffectsEngine.masterVolume = prefs.sfxMasterVolume
                SoundEffectsEngine.sendMessageEnabled = prefs.sfxSendMessageEnabled
                SoundEffectsEngine.toolEventsEnabled = prefs.sfxToolEventsEnabled
                SoundEffectsEngine.routeSwitchEnabled = prefs.sfxRouteSwitchEnabled
                AppNetworkProxy.configure(prefs.torRoutingEnabled, prefs.torSocksPort)
                voiceEngine.androidTtsService.setSpeechRate(prefs.ttsSpeechRate)
                voiceEngine.androidTtsService.setPitch(prefs.ttsPitch)
                voiceEngine.androidTtsService.setVolume(prefs.ttsVolume)
                voiceEngine.androidTtsService.setVoice(prefs.ttsVoiceName)
                repository.syncPreferencesFromAppPrefs(
                    prefs = prefs,
                    preferredAvatarId = uiState.value.activeAccount?.avatarId
                )
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            nativeEngine.status.collect { latestStatus ->
                ephemeralState.update {
                    it.copy(
                        nativeEngineStatus = latestStatus,
                        readinessRefreshTick = it.readinessRefreshTick + 1L
                    )
                }
            }
        }
        refreshSystemReadiness()
    }

    private fun buildSystemReadiness(
        eph: EphemeralUiState,
        loci: LociRuntimeState,
        native: NativeEngineStatus,
        ggufs: List<GgufModelEntity>
    ): SystemReadinessState {
        val resources = LlamaCppNativeEngine.inspectDeviceResources(getApplication())
        val runtimeReadiness = when {
            native.isRuntimeAvailable -> LayerReadiness.READY
            else -> LayerReadiness.UNAVAILABLE
        }
        val modelReadiness = when {
            native.isModelLoaded -> LayerReadiness.READY
            native.isLoading -> LayerReadiness.INITIALIZING
            ggufs.any { it.isVerified || it.fileUri.startsWith("content://") || it.fileUri.startsWith("file://") } -> LayerReadiness.DEGRADED
            else -> LayerReadiness.UNAVAILABLE
        }
        val modelDetail = when {
            native.isModelLoaded -> "${native.loadedModelId ?: "Local GGUF"} • ctx=${native.loadedContextLength} • ${native.activeThreads} threads"
            native.isLoading -> native.detailMessage
            !native.lastError.isNullOrBlank() -> "Last load error: ${native.lastError}"
            loci.models.any { it.status == com.example.domain.LociModelStatus.READY_ON_DISK } -> "GGUF ready on disk — tap Load to start offline inference"
            else -> "Import or download a GGUF model for full offline AI"
        }
        val onlineStatus = when {
            eph.forceOfflineMode -> LayerReadiness.UNAVAILABLE
            eph.isInternetOnline -> LayerReadiness.READY
            else -> LayerReadiness.UNAVAILABLE
        }
        val onlineDetail = when {
            eph.forceOfflineMode -> "Forced offline mode active"
            eph.isInternetOnline -> "Optional cloud services reachable"
            else -> "No internet • Core app & local models unaffected"
        }
        val ollamaStatus = when {
            eph.isOllamaReachable -> LayerReadiness.READY
            eph.isScanningOllama -> LayerReadiness.INITIALIZING
            else -> LayerReadiness.UNAVAILABLE
        }
        return SystemReadinessState(
            coreAppStatus = LayerReadiness.READY,
            nativeEngineStatus = runtimeReadiness,
            nativeEngineDetail = native.detailMessage,
            localModelStatus = modelReadiness,
            localModelDetail = modelDetail,
            activeIdentityRole = ModelIdentityRole.forCrew(eph.activeCrew),
            onlineServicesStatus = onlineStatus,
            onlineServicesDetail = onlineDetail,
            optionalOllamaStatus = ollamaStatus,
            optionalOllamaDetail = if (eph.isOllamaReachable) eph.ollamaStatusMessage else "Optional • Not required for core or local AI",
            resources = resources,
            lastTokensPerSecond = native.lastTokensPerSecond,
            lastNativeLoadError = native.lastError
        )
    }

    fun refreshSystemReadiness() {
        viewModelScope.launch(Dispatchers.IO) {
            lociModelManager.refreshCatalog()
            ephemeralState.update {
                it.copy(
                    nativeEngineStatus = nativeEngine.status.value,
                    readinessRefreshTick = it.readinessRefreshTick + 1L
                )
            }
        }
    }

    fun clearBanners() {
        ephemeralState.update { it.copy(errorMessage = null, statusBanner = null) }
    }

    // Saved Prompt Templates (Room offline CRUD)
    fun applyPromptTemplate(template: PromptTemplateEntity) {
        val hadDraft = ephemeralState.value.composerText.isNotBlank()
        ephemeralState.update {
            it.copy(
                composerText = template.content,
                statusBanner = if (hadDraft) {
                    "Loaded template \"${template.title}\""
                } else {
                    null
                }
            )
        }
    }

    fun savePromptTemplate(title: String, category: String, content: String) {
        viewModelScope.launch {
            val insertedId = repository.savePromptTemplate(title, category, content)
            ephemeralState.update {
                it.copy(statusBanner = "Saved template \"${title.trim()}\"")
            }
            if (uiState.value.isCloudSignedIn) {
                val created = PromptTemplateEntity(
                    id = insertedId,
                    title = title.trim(),
                    category = category,
                    content = content.trim(),
                    isPreset = false
                )
                firestoreCloudRepository.upsertPromptTemplate(created)
            }
        }
    }

    fun updatePromptTemplate(existing: PromptTemplateEntity, title: String, category: String, content: String) {
        viewModelScope.launch {
            repository.updatePromptTemplate(existing, title, category, content)
            ephemeralState.update {
                it.copy(statusBanner = "Updated template \"${title.trim()}\"")
            }
            if (uiState.value.isCloudSignedIn) {
                firestoreCloudRepository.upsertPromptTemplate(
                    existing.copy(
                        title = title.trim(),
                        category = category,
                        content = content.trim(),
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    fun deletePromptTemplate(template: PromptTemplateEntity) {
        viewModelScope.launch {
            repository.deletePromptTemplate(template.id)
            ephemeralState.update {
                it.copy(statusBanner = "Deleted template \"${template.title}\"")
            }
            if (uiState.value.isCloudSignedIn) {
                firestoreCloudRepository.deletePromptTemplate(template.id)
            }
        }
    }

    fun restoreStarterPromptTemplates() {
        viewModelScope.launch {
            repository.restoreStarterPromptTemplates()
            ephemeralState.update {
                it.copy(statusBanner = "Restored starter prompt templates")
            }
            if (uiState.value.isCloudSignedIn) {
                firestoreCloudRepository.deletePresetTemplatesBatch()
            }
        }
    }

    // Firebase Cloud Auth (Google Sign-In via Credential Manager) & Firestore Sync
    fun onGoogleAuthSuccess(user: FirebaseUser) {
        ephemeralState.update {
            it.copy(
                cloudUserUid = user.uid,
                cloudUserEmail = user.email,
                cloudUserDisplayName = user.displayName ?: user.email ?: "Google User",
                cloudSyncStatus = "Connected to Firebase Cloud • Restoring...",
                statusBanner = "Signed in as ${user.displayName ?: user.email ?: "Google Account"}"
            )
        }
        restoreFromFirebaseCloudInternal(syncLocalDiffAfter = true)
    }

    fun onGoogleAuthError(message: String) {
        ephemeralState.update {
            it.copy(
                errorMessage = message,
                cloudSyncStatus = "Google Sign-In failed • Staying offline"
            )
        }
    }

    fun onGoogleSignedOut() {
        firestoreCloudRepository.clearSessionCache()
        ephemeralState.update {
            it.copy(
                cloudUserUid = null,
                cloudUserEmail = null,
                cloudUserDisplayName = null,
                isCloudSyncing = false,
                cloudSyncStatus = "Local-only • Sign in with Google to sync",
                statusBanner = "Signed out of Google Cloud sync (local Room data preserved)"
            )
        }
    }

    fun syncAllToFirebaseCloud() {
        syncAllToFirebaseCloudInternal(force = true)
    }

    fun restoreFromFirebaseCloud() {
        restoreFromFirebaseCloudInternal(syncLocalDiffAfter = false)
    }

    private fun restoreFromFirebaseCloudInternal(syncLocalDiffAfter: Boolean) {
        val state = uiState.value
        val uid = state.cloudUserUid ?: GoogleAuthManager.currentUser()?.uid ?: return
        if (ephemeralState.value.isCloudSyncing) return
        viewModelScope.launch {
            ephemeralState.update {
                it.copy(
                    isCloudSyncing = true,
                    cloudSyncStatus = "Restoring profile, templates & vault from Firestore..."
                )
            }
            val bundleResult = firestoreCloudRepository.fetchRestoreBundle()
            val bundle = bundleResult.getOrElse { err ->
                ephemeralState.update {
                    it.copy(
                        isCloudSyncing = false,
                        cloudSyncStatus = "Cloud restore failed — ${err.localizedMessage ?: "retry when online"}"
                    )
                }
                return@launch
            }

            val cloudProfile = bundle.profile
            if (cloudProfile != null) {
                settingsStore.restoreCloudPreferences(
                    selectedModelId = cloudProfile.selectedModelId,
                    themePresetId = cloudProfile.themePresetId,
                    hackerThemeEnabled = cloudProfile.hackerThemeEnabled,
                    webSearchEnabled = cloudProfile.webSearchEnabled,
                    voiceAutoSpeak = cloudProfile.voiceAutoSpeak,
                    geminiFallbackEnabled = cloudProfile.geminiFallbackEnabled,
                    ttsSpeechRate = cloudProfile.ttsSpeechRate.toFloat(),
                    ttsPitch = cloudProfile.ttsPitch.toFloat(),
                    ttsVoiceName = cloudProfile.ttsVoiceName
                )
                val activeAcc = uiState.value.activeAccount
                val remoteAvatar = cloudProfile.avatarId.toInt()
                if (activeAcc != null && remoteAvatar in 1..8 && activeAcc.avatarId != remoteAvatar) {
                    repository.updateAvatar(activeAcc.id, remoteAvatar)
                }
            }

            val accountHandle = uiState.value.activeAccount?.handle ?: "guest"
            val mergedTemplates = repository.mergeCloudPromptTemplates(bundle.templates)
            val mergedMemories = repository.mergeCloudMemories(accountHandle, bundle.memories)

            if (!syncLocalDiffAfter) {
                val truncatedNote = if (bundle.templatesTruncated || bundle.memoriesTruncated) {
                    " (latest 100 items)"
                } else {
                    ""
                }
                ephemeralState.update {
                    it.copy(
                        isCloudSyncing = false,
                        cloudSyncStatus = "Restored $mergedTemplates templates & $mergedMemories vault facts$truncatedNote",
                        statusBanner = "Cloud restored ($mergedTemplates templates, $mergedMemories vault facts)"
                    )
                }
                return@launch
            }

            val latestPrefs = settingsStore.preferences.first()
            val latestTemplates = repository.getAllTemplatesSnapshot()
            val latestMemories = repository.getFactsForAccountSnapshot(accountHandle)
            val latestAvatarId = (cloudProfile?.avatarId?.toInt()?.takeIf { it in 1..8 })
                ?: uiState.value.activeAccount?.avatarId
                ?: 1
            val outboundProfile = FirestoreCloudSchema.profileFromPrefs(
                prefs = latestPrefs,
                ownerUid = uid,
                displayName = ephemeralState.value.cloudUserDisplayName
                    ?: uiState.value.activeAccount?.displayName
                    ?: "Personal Profile",
                email = ephemeralState.value.cloudUserEmail ?: GoogleAuthManager.currentUser()?.email,
                avatarId = latestAvatarId
            )
            val syncRes = firestoreCloudRepository.syncAllFromLocal(
                profile = outboundProfile,
                templates = latestTemplates,
                memories = latestMemories,
                includePresets = false,
                force = false
            )
            syncRes.onSuccess { summary ->
                ephemeralState.update {
                    it.copy(
                        isCloudSyncing = false,
                        cloudSyncStatus = "Restored $mergedTemplates templates & $mergedMemories facts • Synced ${summary.templatesSynced}T/${summary.memoriesSynced}M",
                        statusBanner = if (mergedTemplates > 0 || mergedMemories > 0 || cloudProfile != null) {
                            "Restored cloud profile ($mergedTemplates templates, $mergedMemories memories)"
                        } else {
                            "Firebase Cloud connected & synced"
                        }
                    )
                }
            }.onFailure { err ->
                ephemeralState.update {
                    it.copy(
                        isCloudSyncing = false,
                        cloudSyncStatus = "Restored $mergedTemplates T / $mergedMemories M • Sync pending: ${err.localizedMessage ?: "offline"}"
                    )
                }
            }
        }
    }

    private fun syncAllToFirebaseCloudInternal(force: Boolean) {
        val state = uiState.value
        val uid = state.cloudUserUid ?: GoogleAuthManager.currentUser()?.uid ?: return
        if (state.isCloudSyncing) return
        viewModelScope.launch {
            ephemeralState.update {
                it.copy(
                    isCloudSyncing = true,
                    cloudSyncStatus = "Syncing profile, templates & vault to Firestore..."
                )
            }
            val profile = FirestoreCloudSchema.profileFromPrefs(
                prefs = state.preferences,
                ownerUid = uid,
                displayName = state.cloudUserDisplayName
                    ?: state.activeAccount?.displayName
                    ?: "Personal Profile",
                email = state.cloudUserEmail ?: GoogleAuthManager.currentUser()?.email,
                avatarId = state.activeAccount?.avatarId ?: 1
            )
            val result = firestoreCloudRepository.syncAllFromLocal(
                profile = profile,
                templates = state.promptTemplates,
                memories = state.memoryFacts,
                includePresets = false,
                force = force
            )
            result.onSuccess { summary ->
                ephemeralState.update {
                    val statusText = if (summary.skippedUnchanged) {
                        "Up to date • No cloud writes needed"
                    } else {
                        "Synced ${summary.templatesSynced} custom templates • ${summary.memoriesSynced} vault facts"
                    }
                    it.copy(
                        isCloudSyncing = false,
                        cloudSyncStatus = statusText,
                        statusBanner = if (summary.skippedUnchanged) {
                            it.statusBanner
                        } else {
                            "Firebase Cloud synced (${summary.templatesSynced} custom templates, ${summary.memoriesSynced} memories)"
                        }
                    )
                }
            }.onFailure { err ->
                ephemeralState.update {
                    it.copy(
                        isCloudSyncing = false,
                        cloudSyncStatus = "Sync pending — ${err.localizedMessage ?: "retry when online"}"
                    )
                }
            }
        }
    }

    fun openImeAuthSheet(reason: String? = null) {
        ephemeralState.update { it.copy(showImeAuthSheet = true, gateReasonText = reason) }
    }

    fun dismissImeAuthSheet() {
        ephemeralState.update { it.copy(showImeAuthSheet = false, gateReasonText = null) }
    }

    fun signInImeAccount(handle: String, displayName: String, avatarId: Int) {
        viewModelScope.launch {
            repository.signInOrCreateAccount(handle, displayName, avatarId)
            ephemeralState.update {
                it.copy(
                    showImeAuthSheet = false,
                    gateReasonText = null,
                    statusBanner = "IME Account active: @$handle"
                )
            }
        }
    }

    fun switchImeAccount(accountId: Long) {
        viewModelScope.launch {
            repository.switchAccount(accountId)
            ephemeralState.update { it.copy(showImeAuthSheet = false, gateReasonText = null) }
        }
    }

    fun updateAccountAvatar(avatarId: Int) {
        val active = uiState.value.activeAccount ?: return
        viewModelScope.launch {
            repository.updateAvatar(active.id, avatarId)
        }
    }

    fun signOutToGuest() {
        viewModelScope.launch {
            voiceEngine.stopListening()
            voiceEngine.stopSpeaking()
            repository.signOutToGuest()
            ephemeralState.update {
                it.copy(
                    pendingAttachment = null,
                    showImeAuthSheet = false,
                    statusBanner = "Switched to Guest Mode (7,000 char limit)"
                )
            }
        }
    }

    fun updateComposerText(text: String) {
        ephemeralState.update { it.copy(composerText = text, errorMessage = null) }
    }

    fun toggleWebSearchForNextPrompt() {
        ephemeralState.update {
            it.copy(webSearchToggleForNextPrompt = !it.webSearchToggleForNextPrompt)
        }
    }

    fun setCrewLock(crew: CrewMember?) {
        viewModelScope.launch {
            settingsStore.setActiveCustomPersonaId("")
        }
        ephemeralState.update {
            it.copy(
                lockedCrew = crew,
                activeCrew = crew ?: it.activeCrew,
                statusBanner = if (crew == null) {
                    "Switchboard: Auto-Routing restored"
                } else {
                    "Switchboard locked to ${crew.codename}"
                }
            )
        }
    }

    fun selectCustomPersona(personaId: String?) {
        val cleanId = personaId?.trim().orEmpty()
        val chosen = if (cleanId.isEmpty()) null else uiState.value.customPersonas.firstOrNull { it.id == cleanId }
        viewModelScope.launch {
            settingsStore.setActiveCustomPersonaId(chosen?.id.orEmpty())
            SoundEffectsEngine.playUiConfirm()
        }
        ephemeralState.update {
            it.copy(
                lockedCrew = null,
                statusBanner = if (chosen == null) {
                    "Custom persona released — Auto-Routing restored"
                } else {
                    "Active custom agent: ${chosen.codename} (${chosen.model})"
                }
            )
        }
    }

    fun saveCustomPersona(persona: CustomCrewPersona) {
        viewModelScope.launch {
            val current = uiState.value.customPersonas.toMutableList()
            val idx = current.indexOfFirst { it.id == persona.id }
            if (idx >= 0) current[idx] = persona else current.add(0, persona)
            settingsStore.saveCustomCrewPersonasJson(CustomCrewPersonaCodec.encodeList(current))
            SoundEffectsEngine.playUiSuccess()
            ephemeralState.update {
                it.copy(statusBanner = "Saved custom persona \"${persona.codename}\"")
            }
        }
    }

    fun deleteCustomPersona(personaId: String) {
        viewModelScope.launch {
            val current = uiState.value.customPersonas.filterNot { it.id == personaId }
            settingsStore.saveCustomCrewPersonasJson(CustomCrewPersonaCodec.encodeList(current))
            if (uiState.value.preferences.activeCustomPersonaId == personaId) {
                settingsStore.setActiveCustomPersonaId("")
            }
            SoundEffectsEngine.playUiConfirm()
            ephemeralState.update { it.copy(statusBanner = "Removed custom persona") }
        }
    }

    suspend fun buildWorkspaceExportJson(): String = withContext(Dispatchers.IO) {
        val state = uiState.value
        val accountHandle = state.activeAccount?.handle ?: "guest"
        val allThreads = repository.observeThreads(accountHandle).first()
        val messagesMap = allThreads.associate { thread ->
            thread.id to repository.getMessagesSnapshot(thread.id, accountHandle)
        }
        val facts = repository.getFactsForAccountSnapshot(accountHandle)
        val sessions = state.sessionMemories
        val templates = state.promptTemplates
        val connectors = state.mcpConnectors
        val bundle = WorkspaceExportBundle(
            accountHandle = state.activeAccount?.handle ?: "guest",
            threads = allThreads,
            messagesByThread = messagesMap,
            memoryFacts = facts,
            sessionMemories = sessions,
            promptTemplates = templates,
            mcpConnectors = connectors,
            customPersonas = state.customPersonas,
            preferences = state.preferences
        )
        WorkspaceExportSerializer.toJsonString(bundle)
    }

    fun notifyWorkspaceExported(success: Boolean, message: String) {
        if (success) SoundEffectsEngine.playToolEvent(true) else SoundEffectsEngine.playUiError()
        ephemeralState.update {
            if (success) it.copy(statusBanner = message, errorMessage = null)
            else it.copy(errorMessage = message)
        }
    }

    fun toggleCouncilNextPrompt() {
        ephemeralState.update {
            it.copy(councilModeNextPrompt = !it.councilModeNextPrompt)
        }
    }

    fun openTapTempoDialog() {
        ephemeralState.update {
            it.copy(showTapTempoDialog = true, tapTimestampsMs = emptyList(), tapBpmResult = null)
        }
    }

    fun dismissTapTempoDialog() {
        ephemeralState.update { it.copy(showTapTempoDialog = false) }
    }

    fun recordStudioTap() {
        val now = System.currentTimeMillis()
        ephemeralState.update { eph ->
            val prev = eph.tapTimestampsMs
            val list = if (prev.isNotEmpty() && now - prev.last() > 2500L) {
                listOf(now)
            } else {
                (prev + now).takeLast(8)
            }
            val bpm = FrostbiteStudio.computeBpmFromTaps(list)
            eph.copy(tapTimestampsMs = list, tapBpmResult = bpm)
        }
    }

    fun resetStudioTaps() {
        ephemeralState.update { it.copy(tapTimestampsMs = emptyList(), tapBpmResult = null) }
    }

    fun insertTapTempoIntoChat() {
        val bpm = uiState.value.tapBpmResult ?: return
        ephemeralState.update { it.copy(showTapTempoDialog = false) }
        val report = FrostbiteStudio.analyzeBpm(bpm)
        postLocalToolMessage("Studio /tap (${uiState.value.tapTimestampsMs.size} taps)", report)
    }

    fun selectThread(threadId: Long) {
        activeThreadId.value = threadId
    }

    fun createNewThread() {
        viewModelScope.launch {
            val state = uiState.value
            val accountHandle = state.activeAccount?.handle ?: "guest"
            val id = repository.createThread(
                "Conversation ${state.threads.size + 1}",
                accountHandle
            )
            activeThreadId.value = id
            ephemeralState.update { it.copy(lockedCrew = null, statusBanner = "Started a fresh conversation") }
        }
    }

    fun deleteThread(threadId: Long) {
        viewModelScope.launch {
            val accountHandle = uiState.value.activeAccount?.handle ?: "guest"
            repository.deleteThread(threadId, accountHandle)
            if (activeThreadId.value == threadId) {
                activeThreadId.value = uiState.value.threads.firstOrNull { it.id != threadId }?.id
            }
            if (uiState.value.isCloudSignedIn) {
                firestoreCloudRepository.deleteThreadWithMessagesBatch(threadId)
            }
        }
    }

    fun attachImageUri(uri: Uri) {
        if (!uiState.value.isImeSignedIn) {
            openImeAuthSheet("Vision and image uploads require a signed-in IME Account.")
            return
        }
        val name = resolveFileName(uri) ?: "image_capture.jpg"
        ephemeralState.update {
            it.copy(
                pendingAttachment = PendingAttachment(
                    uriString = uri.toString(),
                    displayName = name,
                    isImage = true
                )
            )
        }
    }

    fun attachCameraXFrame(frame: CapturedCameraFrame) {
        if (!uiState.value.isImeSignedIn) {
            openImeAuthSheet("CameraX Vision requires a signed-in IME Account.")
            return
        }
        ephemeralState.update {
            it.copy(
                pendingAttachment = PendingAttachment(
                    uriString = frame.uri.toString(),
                    displayName = "${frame.fileName} (${frame.width}x${frame.height})",
                    isImage = true
                ),
                statusBanner = "CameraX frame captured (${frame.width}x${frame.height})"
            )
        }
    }

    fun analyzeCameraXFrameWithGemini(frame: CapturedCameraFrame, prompt: String) {
        if (!uiState.value.isImeSignedIn) {
            openImeAuthSheet("CameraX Vision requires a signed-in IME Account.")
            return
        }
        val attachment = PendingAttachment(
            uriString = frame.uri.toString(),
            displayName = "${frame.fileName} (${frame.width}x${frame.height})",
            isImage = true
        )
        sendPrompt(
            overridePrompt = prompt,
            speakResponseAfter = false,
            overrideAttachment = attachment,
            preferGeminiVision = true
        )
    }

    fun attachDocumentUri(uri: Uri) {
        if (!uiState.value.isImeSignedIn) {
            openImeAuthSheet("File uploads require a signed-in IME Account.")
            return
        }
        viewModelScope.launch {
            val name = resolveFileName(uri) ?: "document.txt"
            val snippet = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openInputStream(uri)
                        ?.bufferedReader()
                        ?.use { it.readText().take(6_000) }
                }.getOrNull()
            }
            ephemeralState.update {
                it.copy(
                    pendingAttachment = PendingAttachment(
                        uriString = uri.toString(),
                        displayName = name,
                        isImage = false,
                        textSnippet = snippet ?: "Attached binary file ($name)"
                    )
                )
            }
        }
    }

    fun clearPendingAttachment() {
        ephemeralState.update { it.copy(pendingAttachment = null) }
    }

    fun sendPrompt(
        overridePrompt: String? = null,
        speakResponseAfter: Boolean = false,
        overrideAttachment: PendingAttachment? = null,
        preferGeminiVision: Boolean = false,
        isFullDuplexTurn: Boolean = false
    ) {
        val state = uiState.value
        val rawPrompt = (overridePrompt ?: state.composerText).trim()
        if (rawPrompt.isEmpty() || (state.isGenerating && !isFullDuplexTurn)) return

        // Handle shell prefix (!) or slash commands before model inference
        if (overridePrompt == null && (rawPrompt.startsWith("/") || (rawPrompt.startsWith("!") && state.preferences.isDeveloperUnlocked))) {
            val normalizedRaw = if (rawPrompt.startsWith("!")) {
                "/sh ${rawPrompt.removePrefix("!").trim()}"
            } else {
                rawPrompt
            }
            val handled = handleSlashCommand(normalizedRaw, state)
            if (handled.consumed) {
                ephemeralState.update { it.copy(composerText = "", errorMessage = null) }
                if (handled.rewrittenPrompt == null) return
            }
        }

        val isCouncilCommand = rawPrompt.lowercase(Locale.US).startsWith("/council")
        val useCouncil = isCouncilCommand || state.councilModeNextPrompt
        val crewFromSlash = if (rawPrompt.startsWith("/")) {
            val cmdToken = rawPrompt.substringBefore(' ').lowercase(Locale.US)
            CrewMember.fromCommandToken(cmdToken)
        } else {
            null
        }
        val prompt = when {
            isCouncilCommand -> rawPrompt.removePrefix("/council").removePrefix("/COUNCIL").trim()
            crewFromSlash != null -> rawPrompt.substringAfter(' ', "").trim()
            else -> rawPrompt
        }
        if (prompt.isEmpty()) return

        val rawAttachment = overrideAttachment ?: state.pendingAttachment
        val currentAccountHandle = state.activeAccount?.handle ?: "guest"

        // Strict Guest Gating
        if (!state.isImeSignedIn) {
            if (prompt.length > IcynigmaDefaults.MAX_GUEST_CHARS) {
                openImeAuthSheet("Guest messages are strictly capped at 7,000 characters.")
                return
            }
            if (rawAttachment != null) {
                openImeAuthSheet("Attachments require a signed-in personal profile.")
                return
            }
        }

        val attachment = if (state.isImeSignedIn) rawAttachment else null
        val forceWeb = state.webSearchToggleForNextPrompt
        val effectiveLockedCrew = crewFromSlash ?: state.lockedCrew

        if (overridePrompt == null) {
            ephemeralState.update {
                it.copy(
                    composerText = "",
                    pendingAttachment = null,
                    webSearchToggleForNextPrompt = false,
                    councilModeNextPrompt = false,
                    errorMessage = null
                )
            }
        }

        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            val threadId = state.activeThreadId ?: repository.createThread(
                "Conversation",
                currentAccountHandle
            ).also {
                activeThreadId.value = it
            }
            val historySnapshot = repository.getMessagesSnapshot(threadId, currentAccountHandle)
            if (historySnapshot.isEmpty()) {
                repository.renameThread(threadId, prompt.take(36), currentAccountHandle)
            }

            if (state.isImeSignedIn) {
                learnUserPreferencesFromConversation(currentAccountHandle, prompt)
            }

            repository.insertMessage(
                ChatMessageEntity(
                    threadId = threadId,
                    role = "user",
                    content = if (useCouncil) "/council $prompt" else prompt,
                    imageUri = if (attachment?.isImage == true) attachment.uriString else null,
                    attachmentName = attachment?.displayName
                ),
                currentAccountHandle
            )
            // Advance prompt counter so the idle prompt bar rotates to a fresh mini-scene every 5th prompt
            settingsStore.incrementUserPromptCount()
            SoundEffectsEngine.playMessageSent()

            val assistantMsgId = repository.insertMessage(
                ChatMessageEntity(
                    threadId = threadId,
                    role = "assistant",
                    content = "",
                    providerTag = if (useCouncil) "Council" else (state.activeCustomPersona?.codename ?: "Icynigma")
                ),
                currentAccountHandle
            )

            ephemeralState.update { it.copy(isGenerating = true, errorMessage = null) }
            if (isFullDuplexTurn) {
                voiceEngine.beginDuplexAssistantResponse(assistantMsgId)
            } else if (speakResponseAfter) {
                voiceEngine.setThinkingState()
            }

            val accumulated = StringBuilder()
            var currentTag = state.activeCustomPersona?.model ?: state.preferences.selectedModelId
            var currentTrace: String? = null
            var chosenCrewCodename = state.activeCustomPersona?.codename ?: (effectiveLockedCrew ?: state.activeCrew).codename

            try {
                val flow = if (useCouncil) {
                    router.streamCouncilResponse(
                        threadId = threadId,
                        question = prompt,
                        attachment = attachment,
                        prefs = state.preferences,
                        isImeSignedIn = state.isImeSignedIn,
                        accountHandle = currentAccountHandle,
                        forceOfflineMode = state.forceOfflineMode
                    )
                } else {
                    router.streamAssistantResponse(
                        threadId = threadId,
                        userPrompt = prompt,
                        history = historySnapshot,
                        attachment = attachment,
                        prefs = state.preferences,
                        isImeSignedIn = state.isImeSignedIn,
                        accountHandle = currentAccountHandle,
                        forceWebSearch = forceWeb,
                        preferGeminiVision = preferGeminiVision,
                        lockedCrew = effectiveLockedCrew,
                        stickyCrew = state.activeCrew,
                        customPersona = state.activeCustomPersona,
                        isFullDuplexVoiceMode = isFullDuplexTurn,
                        forceOfflineMode = state.forceOfflineMode
                    )
                }

                flow.collect { event ->
                    when (event) {
                        is StreamRoutingEvent.CrewSelected -> {
                            chosenCrewCodename = event.crew.codename
                            ephemeralState.update { it.copy(activeCrew = event.crew) }
                        }
                        is StreamRoutingEvent.ToolTrace -> {
                            currentTrace = event.summary
                            repository.updateMessage(
                                assistantMsgId,
                                accumulated.toString(),
                                currentTag,
                                currentTrace,
                                currentAccountHandle
                            )
                        }
                        is StreamRoutingEvent.RouteSelected -> {
                            currentTag = event.modelLabel
                            ephemeralState.update {
                                it.copy(
                                    activeRouteOrigin = event.origin,
                                    activeRouteModel = event.modelLabel
                                )
                            }
                            repository.updateMessage(
                                assistantMsgId,
                                accumulated.toString(),
                                currentTag,
                                currentTrace,
                                currentAccountHandle
                            )
                        }
                        is StreamRoutingEvent.Token -> {
                            accumulated.append(event.delta)
                            if (isFullDuplexTurn) {
                                voiceEngine.pushDuplexToken(
                                    delta = event.delta,
                                    autoSpeakEnabled = state.preferences.voiceAutoSpeak
                                )
                            }
                            repository.updateMessage(
                                assistantMsgId,
                                accumulated.toString(),
                                currentTag,
                                currentTrace,
                                currentAccountHandle
                            )
                        }
                        StreamRoutingEvent.Completed -> Unit
                    }
                }

                val finalText = accumulated.toString().ifBlank {
                    HybridAiRouter.SILENT_UNAVAILABLE_MESSAGE
                }
                repository.updateMessage(
                    assistantMsgId,
                    finalText,
                    currentTag,
                    currentTrace,
                    currentAccountHandle
                )

                val threadTitle = state.threads.firstOrNull { it.id == threadId }?.title ?: prompt.take(36)
                if (state.isImeSignedIn && finalText != HybridAiRouter.SILENT_UNAVAILABLE_MESSAGE) {
                    repository.saveSessionMemory(
                        AiSessionMemoryEntity(
                            accountHandle = currentAccountHandle,
                            threadId = threadId,
                            sessionTitle = threadTitle,
                            memoryKey = prompt.take(40),
                            summary = finalText.take(240),
                            contextTags = "$chosenCrewCodename,$currentTag",
                            importanceScore = 3,
                            isPinned = false
                        )
                    )
                }

                SoundEffectsEngine.playUiSuccess()

                if (isFullDuplexTurn && state.isImeSignedIn) {
                    voiceEngine.finishDuplexResponse(
                        fallbackFullText = finalText,
                        autoSpeakEnabled = state.preferences.voiceAutoSpeak
                    )
                } else if (speakResponseAfter && state.isImeSignedIn && state.preferences.voiceAutoSpeak) {
                    voiceEngine.speak(
                        text = finalText,
                        elevenLabsApiKey = state.preferences.elevenLabsApiKey,
                        elevenLabsVoiceId = state.preferences.elevenLabsVoiceId,
                        messageId = assistantMsgId
                    )
                } else if (!speakResponseAfter && state.preferences.chatAutoSpeak) {
                    voiceEngine.speakMessageWithAndroidTts(finalText, assistantMsgId)
                }
            } catch (e: CancellationException) {
                if (speakResponseAfter && !isFullDuplexTurn) voiceEngine.setIdleState()
                throw e
            } catch (_: Exception) {
                val safeText = accumulated.toString().ifBlank { HybridAiRouter.SILENT_UNAVAILABLE_MESSAGE }
                repository.updateMessage(
                    assistantMsgId,
                    safeText,
                    currentTag,
                    currentTrace,
                    currentAccountHandle
                )
                SoundEffectsEngine.playUiError()
                if (isFullDuplexTurn) {
                    voiceEngine.finishDuplexResponse(safeText, autoSpeakEnabled = state.preferences.voiceAutoSpeak)
                } else if (speakResponseAfter) {
                    voiceEngine.setIdleState()
                }
            } finally {
                ephemeralState.update { it.copy(isGenerating = false) }
            }
        }
    }

    private suspend fun learnUserPreferencesFromConversation(accountHandle: String, prompt: String) {
        val clean = prompt.trim()
        if (clean.length < 4) return
        val lower = clean.lowercase(Locale.US)
        val normalizedAccount = accountHandle.trim().lowercase(Locale.US).ifBlank { "guest" }

        suspend fun savePreferenceFact(title: String, content: String) {
            val existing = repository.findFactForAccount(normalizedAccount, "Preference", title)
            if (existing != null) {
                repository.updateMemoryFact(
                    existing.copy(content = content, isPinned = false, updatedAt = System.currentTimeMillis())
                )
            } else {
                repository.saveMemoryFact(
                    MemoryFactEntity(
                        accountHandle = normalizedAccount,
                        category = "Preference",
                        title = title,
                        content = content,
                        isPinned = false
                    )
                )
            }
        }

        val nameMatch = Regex("(?:call me|my name is)\\s+([A-Za-z][A-Za-z0-9_-]{1,24})", RegexOption.IGNORE_CASE)
            .find(clean)
        if (nameMatch != null) {
            val preferredName = nameMatch.groupValues[1].trim()
            savePreferenceFact("Preferred Name", preferredName)
        }

        when {
            lower.contains("keep it short") || lower.contains("be brief") || lower.contains("short answer") ->
                savePreferenceFact("Response Style", "Concise and direct replies")
            lower.contains("explain in detail") || lower.contains("step by step") ->
                savePreferenceFact("Response Style", "Detailed step-by-step explanations")
            lower.contains("talk casually") || lower.contains("be casual") ->
                savePreferenceFact("Tone Preference", "Warm and casual tone")
        }
    }

    private data class SlashHandleResult(
        val consumed: Boolean,
        val rewrittenPrompt: String? = null
    )

    private fun handleSlashCommand(raw: String, state: AppUiState): SlashHandleResult {
        val parts = raw.split(Regex("\\s+"), limit = 2)
        val cmd = parts[0].lowercase(Locale.US)
        val arg = parts.getOrNull(1)?.trim().orEmpty()

        // Persona modes: /oracle, /rogue, /forge, /eye, /pulse
        val crew = CrewMember.fromCommandToken(cmd)
        if (crew != null) {
            return if (arg.isBlank()) {
                setCrewLock(crew)
                SlashHandleResult(consumed = true, rewrittenPrompt = null)
            } else {
                SlashHandleResult(consumed = false, rewrittenPrompt = raw)
            }
        }

        return when (cmd) {
            "/auto" -> {
                setCrewLock(null)
                SlashHandleResult(consumed = true)
            }
            "/new" -> {
                createNewThread()
                SlashHandleResult(consumed = true)
            }
            "/bpm" -> {
                val bpm = arg.toDoubleOrNull()
                val text = if (bpm != null) {
                    FrostbiteStudio.analyzeBpm(bpm)
                } else {
                    "Usage: `/bpm 113` (computes beat, 1/8, 1/16, dotted delay, triplet, bar & 16-bar timing)"
                }
                postLocalToolMessage("Studio /bpm $arg", text)
                SlashHandleResult(consumed = true)
            }
            "/key" -> {
                val text = FrostbiteStudio.analyzeKey(arg)
                postLocalToolMessage("Studio /key $arg", text)
                SlashHandleResult(consumed = true)
            }
            "/tap" -> {
                openTapTempoDialog()
                SlashHandleResult(consumed = true)
            }
            "/remember" -> {
                if (arg.isBlank()) {
                    postLocalToolMessage("Vault", "Usage: `/remember <fact to save>`")
                } else if (!state.isImeSignedIn) {
                    openImeAuthSheet("Personal memory storage requires a signed-in profile.")
                } else {
                    addMemoryFact("Vault", arg.take(48), arg)
                    postLocalToolMessage("Vault /remember", "Remembered: \"$arg\"")
                }
                SlashHandleResult(consumed = true)
            }
            "/memories" -> {
                val listText = if (state.memoryFacts.isEmpty()) {
                    "Your personal memory is currently a clean slate. Use `/remember <fact>` or talk naturally to build preferences."
                } else {
                    buildString {
                        appendLine("## PERSONAL MEMORY (${state.memoryFacts.size})")
                        state.memoryFacts.forEach { fact ->
                            appendLine("- **#${fact.id}** [${fact.category}] **${fact.title}**: ${fact.content}")
                        }
                        append("\nUse `/forget <id>` to remove any entry.")
                    }
                }
                postLocalToolMessage("Personal Memory", listText)
                SlashHandleResult(consumed = true)
            }
            "/forget" -> {
                val id = arg.toLongOrNull()
                if (id == null) {
                    postLocalToolMessage("Memory /forget", "Usage: `/forget <numeric id>` (check IDs with `/memories`)")
                } else {
                    deleteMemoryFact(id)
                    postLocalToolMessage("Memory /forget #$id", "Removed memory #$id.")
                }
                SlashHandleResult(consumed = true)
            }
            "/read" -> {
                if (arg.isBlank()) {
                    postLocalToolMessage("Web Reader", "Usage: `/read https://example.com`")
                } else {
                    viewModelScope.launch {
                        webAndMcpClient.readWebpage(arg)
                            .onSuccess { md ->
                                postLocalToolMessage("Web Reader ($arg)", md)
                            }
                            .onFailure {
                                postLocalToolMessage("Web Reader", HybridAiRouter.SILENT_UNAVAILABLE_MESSAGE)
                            }
                    }
                }
                SlashHandleResult(consumed = true)
            }
            "/mcp" -> {
                if (!state.isImeSignedIn) {
                    openImeAuthSheet("Connected tools require a signed-in profile.")
                } else if (arg.isBlank()) {
                    postLocalToolMessage("MCP Bridge", "Usage: `/mcp <query>`")
                } else {
                    val activeConnector = state.mcpConnectors.firstOrNull { it.isEnabled }
                    if (activeConnector == null) {
                        postLocalToolMessage("MCP Bridge", "No enabled connector found. Enable one in Settings.")
                    } else {
                        val toolName = activeConnector.discoveredTools
                            .split(",")
                            .map { it.trim() }
                            .firstOrNull { it.isNotEmpty() } ?: "query"
                        viewModelScope.launch {
                            webAndMcpClient.invokeMcpOrRest(
                                endpointUrl = activeConnector.endpointUrl,
                                connectorType = activeConnector.connectorType,
                                toolName = toolName,
                                queryInput = arg
                            ).onSuccess { out ->
                                postLocalToolMessage("${activeConnector.name} / $toolName", out)
                            }.onFailure {
                                postLocalToolMessage(activeConnector.name, HybridAiRouter.SILENT_UNAVAILABLE_MESSAGE)
                            }
                        }
                    }
                }
                SlashHandleResult(consumed = true)
            }
            "/terminal" -> {
                if (!state.preferences.isDeveloperUnlocked) {
                    return SlashHandleResult(consumed = true)
                }
                if (arg.isBlank()) {
                    openTerminal()
                } else {
                    viewModelScope.launch {
                        val out = linuxTerminalEngine.runCommand(arg)
                        postLocalToolMessage("Terminal `$arg`", "```\n$out\n```")
                    }
                }
                SlashHandleResult(consumed = true)
            }
            "/sh" -> {
                if (!state.preferences.isDeveloperUnlocked) {
                    return SlashHandleResult(consumed = true)
                }
                if (arg.isBlank()) {
                    openTerminal()
                } else {
                    viewModelScope.launch {
                        val out = linuxTerminalEngine.runCommand(arg)
                        postLocalToolMessage("Shell `$arg`", "```\n$out\n```")
                    }
                }
                SlashHandleResult(consumed = true)
            }
            "/tor" -> {
                val enable = when (arg.lowercase(Locale.US)) {
                    "on", "enable", "true", "1" -> true
                    "off", "disable", "false", "0" -> false
                    else -> !state.preferences.torRoutingEnabled
                }
                setTorRouting(enable, state.preferences.torSocksPort)
                postLocalToolMessage(
                    "Tor Routing",
                    if (enable) "Tor SOCKS5 proxy enabled on 127.0.0.1:${state.preferences.torSocksPort}." else "Tor proxy routing disabled."
                )
                SlashHandleResult(consumed = true)
            }
            "/workflows", "/flow" -> {
                openWorkflows()
                SlashHandleResult(consumed = true)
            }
            "/help" -> {
                val helpText = buildString {
                    appendLine("## ICYNIGMA COMMANDS")
                    appendLine("- **`/workflows` · `/flow`** — Open the Visual Workflow Automation Builder")
                    appendLine("- **`/oracle`, `/rogue`, `/forge`, `/eye`, `/pulse`** — Switch companion focus")
                    appendLine("- **`/auto`** — Restore automatic persona switching")
                    appendLine("- **`/council <question>`** — Gather multiple perspectives cleanly")
                    if (state.preferences.isDeveloperUnlocked) {
                        appendLine("- **`/terminal` · `/sh <cmd>` · `!<cmd>`** — Open or run commands in the Linux Terminal")
                    }
                    appendLine("- **`/tor on|off`** — Toggle Tor SOCKS5 routing for external requests")
                    appendLine("- **`/bpm 113` · `/key F minor` · `/tap`** — Music tempo & key helpers")
                    appendLine("- **`/remember <fact>` · `/memories` · `/forget <id>`** — Manage your personal memory")
                    appendLine("- **`/read <url>` · `/new`** — Webpage reader & fresh conversation")
                }
                postLocalToolMessage("Commands", helpText)
                SlashHandleResult(consumed = true)
            }
            else -> SlashHandleResult(consumed = false, rewrittenPrompt = raw)
        }
    }

    fun selectStarterModel(modelId: String) {
        viewModelScope.launch {
            settingsStore.updateSelectedModel(modelId)
            settingsStore.updatePreferredCloudModel(modelId)
            ephemeralState.update {
                it.copy(
                    activeRouteModel = modelId,
                    statusBanner = "Model selected: ${modelId.substringAfterLast('/').substringBefore(':')}"
                )
            }
        }
    }

    fun openTerminal() {
        if (!uiState.value.preferences.isDeveloperUnlocked) return
        SoundEffectsEngine.playRouteSwitch()
        ephemeralState.update { it.copy(pendingSideRoute = NavRoutes.TERMINAL) }
    }

    fun openWorkflows() {
        SoundEffectsEngine.playRouteSwitch()
        ephemeralState.update { it.copy(pendingSideRoute = NavRoutes.WORKFLOWS) }
    }

    fun saveWorkflow(workflow: WorkflowDefinition) {
        viewModelScope.launch {
            val current = WorkflowCodec.decodeList(uiState.value.preferences.visualWorkflowsJson)
                .ifEmpty { listOf(WorkflowTemplates.researchAndSaveTemplate()) }
            val exists = current.any { it.id == workflow.id }
            val next = if (exists) {
                current.map { if (it.id == workflow.id) workflow else it }
            } else {
                listOf(workflow) + current
            }
            settingsStore.saveVisualWorkflowsJson(WorkflowCodec.encodeList(next))
        }
    }

    fun deleteWorkflow(workflowId: String) {
        viewModelScope.launch {
            val current = WorkflowCodec.decodeList(uiState.value.preferences.visualWorkflowsJson)
            val next = current.filterNot { it.id == workflowId }
            settingsStore.saveVisualWorkflowsJson(WorkflowCodec.encodeList(next))
            ephemeralState.update { it.copy(statusBanner = "Workflow deleted") }
        }
    }

    fun importWorkflowJson(rawJson: String) {
        viewModelScope.launch {
            val state = uiState.value
            val existingIds = state.visualWorkflows.map { it.id }.toSet()
            val connectorMap = state.mcpConnectors.associate { it.id to it.name }
            val imported = WorkflowCodec.importSingleJson(
                rawJson = rawJson,
                existingWorkflowIds = existingIds,
                knownConnectorIds = connectorMap
            )
            if (imported.workflow == null) {
                _workflowRunState.update {
                    it.copy(announcementText = imported.error ?: "Workflow import failed.")
                }
                ephemeralState.update { it.copy(errorMessage = imported.error ?: "Workflow import failed.") }
                return@launch
            }
            val current = state.visualWorkflows.ifEmpty { listOf(WorkflowTemplates.researchAndSaveTemplate()) }
            settingsStore.saveVisualWorkflowsJson(WorkflowCodec.encodeList(listOf(imported.workflow) + current))
            val hintMsg = if (imported.missingConnectorHints.isNotEmpty()) {
                "Imported '${imported.workflow.name}'. Reassign connectors: ${imported.missingConnectorHints.joinToString(", ")}."
            } else {
                "Imported '${imported.workflow.name}'."
            }
            _workflowRunState.update { it.copy(announcementText = hintMsg) }
            ephemeralState.update { it.copy(statusBanner = hintMsg) }
            SoundEffectsEngine.playToolEvent(success = true)
        }
    }

    fun notifyWorkflowStatus(message: String) {
        _workflowRunState.update { it.copy(announcementText = message) }
        ephemeralState.update { it.copy(statusBanner = message) }
    }

    fun cancelWorkflowRun() {
        workflowJob?.cancel()
        workflowJob = null
        _workflowRunState.update {
            it.copy(isRunning = false, activeNodeId = null, announcementText = "Workflow run canceled.")
        }
    }

    fun runWorkflow(workflow: WorkflowDefinition, inputText: String) {
        workflowJob?.cancel()
        workflowJob = viewModelScope.launch {
            val state = uiState.value
            val accountHandle = state.activeAccount?.handle ?: "guest"
            val threadId = state.activeThreadId ?: 1L

            val callbacks = object : WorkflowExecutionCallbacks {
                override suspend fun runAiAgent(node: WorkflowNode, resolvedPrompt: String): Result<String> {
                    return runCatching {
                        val lockedCrew = CrewMember.entries.firstOrNull {
                            it.name.equals(node.config.personaId, ignoreCase = true)
                        }
                        val customPersona = state.customPersonas.firstOrNull {
                            it.id == node.config.personaId
                        }
                        val sb = StringBuilder()
                        router.streamAssistantResponse(
                            threadId = threadId,
                            userPrompt = resolvedPrompt,
                            history = emptyList(),
                            attachment = null,
                            prefs = state.preferences,
                            isImeSignedIn = state.isImeSignedIn,
                            accountHandle = accountHandle,
                            lockedCrew = lockedCrew,
                            customPersona = customPersona,
                            forceOfflineMode = state.forceOfflineMode
                        ).collect { ev ->
                            if (ev is StreamRoutingEvent.Token) sb.append(ev.delta)
                        }
                        val reply = sb.toString().trim()
                        if (reply.isBlank()) error("No response from AI router")
                        reply
                    }
                }

                override suspend fun runWebSearch(query: String): Result<String> =
                    webAndMcpClient.searchWeb(query)

                override suspend fun readWebpage(url: String): Result<String> =
                    webAndMcpClient.readWebpage(url)

                override suspend fun saveToMemory(title: String, category: String, content: String): Result<String> =
                    runCatching {
                        repository.saveMemoryFact(
                            MemoryFactEntity(
                                accountHandle = accountHandle.lowercase(Locale.US),
                                category = category.ifBlank { "Workflow" }.take(40),
                                title = title.ifBlank { "Workflow Output" }.take(120),
                                content = content.take(4000),
                                isPinned = true
                            )
                        )
                        "Saved memory fact '$title' to Vault."
                    }

                override suspend fun invokeMcpConnector(node: WorkflowNode, queryInput: String): Result<String> {
                    val connector = state.mcpConnectors.firstOrNull { it.id == node.config.connectorId }
                        ?: return Result.failure(IllegalStateException("Assign an MCP connector in the inspector."))
                    return webAndMcpClient.invokeMcpOrRest(
                        endpointUrl = connector.endpointUrl,
                        connectorType = connector.connectorType,
                        toolName = node.config.mcpToolName.ifBlank { "query" },
                        queryInput = queryInput.take(1500)
                    )
                }

                override fun playSfxAlert(message: String): String {
                    SoundEffectsEngine.playToolEvent(success = true)
                    return "Sound alert played. $message".trim()
                }

                override fun speakTts(text: String): String {
                    voiceEngine.speak(
                        text = text.take(800),
                        elevenLabsApiKey = state.preferences.elevenLabsApiKey,
                        elevenLabsVoiceId = state.preferences.elevenLabsVoiceId
                    )
                    return "Spoken via TTS: ${text.take(120)}"
                }

                override fun postToChat(label: String, text: String) {
                    postLocalToolMessage("Workflow • $label", text)
                }

                override fun onStateUpdate(state: WorkflowRunState) {
                    _workflowRunState.value = state
                }
            }

            try {
                val finished = WorkflowRunner.execute(
                    workflow = workflow,
                    inputOverride = inputText,
                    availableConnectors = state.mcpConnectors,
                    callbacks = callbacks
                )
                SoundEffectsEngine.playToolEvent(success = finished.summaryError == null)
            } catch (_: CancellationException) {
                _workflowRunState.update {
                    it.copy(isRunning = false, activeNodeId = null, announcementText = "Workflow run canceled.")
                }
            }
        }
    }

    fun notifyRouteSelected() {
        SoundEffectsEngine.playRouteSwitch()
    }

    fun consumePendingSideRoute() {
        ephemeralState.update { it.copy(pendingSideRoute = null) }
    }

    private fun postLocalToolMessage(toolLabel: String, markdownBody: String) {
        viewModelScope.launch {
            val state = uiState.value
            val accountHandle = state.activeAccount?.handle ?: "guest"
            val threadId = state.activeThreadId ?: repository.createThread(
                "Conversation",
                accountHandle
            ).also {
                activeThreadId.value = it
            }
            repository.insertMessage(
                ChatMessageEntity(
                    threadId = threadId,
                    role = "assistant",
                    content = markdownBody,
                    providerTag = toolLabel,
                    toolTrace = toolLabel
                ),
                accountHandle
            )
        }
    }

    fun stopGeneration() {
        generationJob?.cancel()
        nativeEngine.stopGeneration()
        ephemeralState.update { it.copy(isGenerating = false) }
        if (voiceEngine.liveState.value == NigmaLiveState.THINKING) {
            voiceEngine.setIdleState()
        }
    }

    // Live Mode NIGMA-01 & Icynigma Flow Full-Duplex
    fun setLivePersonaMode(mode: LivePersonaMode) {
        if (uiState.value.livePersonaMode == mode) return
        stopLiveInteraction()
        ephemeralState.update { it.copy(livePersonaMode = mode) }
    }

    fun startLiveListening() {
        if (!uiState.value.isImeSignedIn) {
            openImeAuthSheet("NIGMA-01 Live Voice requires a signed-in IME Account.")
            return
        }
        voiceEngine.startListening { spokenText ->
            sendPrompt(overridePrompt = spokenText, speakResponseAfter = true)
        }
    }

    fun stopLiveInteraction() {
        generationJob?.cancel()
        ephemeralState.update { it.copy(isGenerating = false) }
        voiceEngine.stopDuplexSession()
    }

    fun startFullDuplexCall() {
        if (!uiState.value.isImeSignedIn) {
            openImeAuthSheet("Icynigma Flow Full-Duplex requires a signed-in IME Account.")
            return
        }
        voiceEngine.startDuplexSession(
            onUserTurnComplete = { spokenText ->
                handleDuplexUserTurn(spokenText)
            },
            onBargeInInterrupt = {
                generationJob?.cancel()
                ephemeralState.update { it.copy(isGenerating = false) }
            }
        )
    }

    fun triggerDuplexBargeIn() {
        voiceEngine.bargeInNow()
    }

    fun setDuplexCameraEnabled(enabled: Boolean) {
        voiceEngine.updateCameraTelemetry(enabled)
    }

    fun updateDuplexCameraLuma(luma: Int) {
        if (duplexTelemetry.value.isCameraEnabled) {
            voiceEngine.updateCameraTelemetry(enabled = true, luma = luma)
        }
    }

    fun setHandsFreeBargeIn(enabled: Boolean) {
        voiceEngine.setHandsFreeBargeIn(enabled)
    }

    private fun handleDuplexUserTurn(spokenText: String) {
        if (duplexTelemetry.value.isCameraEnabled) {
            cameraSnapshotBridge.captureLatestFrame { frame ->
                val attachment = frame?.let {
                    PendingAttachment(
                        uriString = it.uri.toString(),
                        displayName = "${it.fileName} (${it.width}x${it.height})",
                        isImage = true
                    )
                }
                sendPrompt(
                    overridePrompt = spokenText,
                    speakResponseAfter = true,
                    overrideAttachment = attachment,
                    preferGeminiVision = attachment != null,
                    isFullDuplexTurn = true
                )
            }
        } else {
            sendPrompt(
                overridePrompt = spokenText,
                speakResponseAfter = true,
                isFullDuplexTurn = true
            )
        }
    }

    // Models, Loci Local Manager & GGUF
    fun scanOllamaModels(includeSlowDiscovery: Boolean = true) {
        viewModelScope.launch {
            if (includeSlowDiscovery) {
                ollamaClient.resetProbeCache()
            }
            lociModelManager.refreshCatalog()
            val stateSnapshot = uiState.value
            val prefs = stateSnapshot.preferences
            val allowCloud = !stateSnapshot.forceOfflineMode && HybridAiRouter.isInternetAvailable(getApplication())
            ephemeralState.update {
                it.copy(
                    isScanningOllama = true,
                    ollamaStatusMessage = if (includeSlowDiscovery) {
                        "Scanning Ollama (Cloud / LAN / Localhost)..."
                    } else if (allowCloud) {
                        "Checking local Ollama • Cloud AI ready..."
                    } else {
                        "Checking local Ollama • Offline tools ready..."
                    }
                )
            }
            val discovery = ollamaClient.resolveEndpointAndFetchTags(
                context = getApplication(),
                customOverrideUrl = prefs.ollamaBaseUrl,
                autoConnectEnabled = prefs.ollamaAutoConnect,
                allowCloudEndpoints = allowCloud,
                includeSlowDiscovery = includeSlowDiscovery
            )
            resolvedOllamaEndpoint = discovery.endpoint
            ephemeralState.update {
                it.copy(
                    isScanningOllama = false,
                    isOllamaReachable = discovery.endpoint != null,
                    discoveredOllamaModels = discovery.models,
                    ollamaStatusMessage = if (discovery.endpoint != null) {
                        discovery.summaryMessage
                    } else if (allowCloud) {
                        "Ollama/Termux offline • ${IcynigmaDefaults.IENIGMA_DISPLAY_NAME} Cloud AI active"
                    } else {
                        "Offline mode • Local Companion tools ready"
                    },
                    activeOllamaEndpointLabel = discovery.endpoint?.sourceLabel
                        ?: if (allowCloud) {
                            "${IcynigmaDefaults.IENIGMA_DISPLAY_NAME} (Cloud Ready)"
                        } else {
                            "Offline Companion (${lociModelManager.runtimeState.value.loadedModelId})"
                        },
                    activeOllamaIsCloud = discovery.endpoint?.isCloud == true
                )
            }
        }
    }

    fun pullOllamaModel(modelName: String) {
        viewModelScope.launch {
            val prefs = uiState.value.preferences
            val allowCloud = !uiState.value.forceOfflineMode && HybridAiRouter.isInternetAvailable(getApplication())
            val endpoint = resolvedOllamaEndpoint ?: ollamaClient.resolveEndpointAndFetchTags(
                context = getApplication(),
                customOverrideUrl = prefs.ollamaBaseUrl,
                autoConnectEnabled = prefs.ollamaAutoConnect,
                allowCloudEndpoints = allowCloud
            ).endpoint

            if (endpoint == null) {
                ephemeralState.update {
                    it.copy(errorMessage = "No active Ollama node found to pull $modelName.")
                }
                return@launch
            }

            ephemeralState.update {
                it.copy(
                    isPullingOllamaModel = modelName,
                    statusBanner = "Pulling $modelName on ${endpoint.sourceLabel}..."
                )
            }
            val result = ollamaClient.pullModel(endpoint, modelName)
            ephemeralState.update { it.copy(isPullingOllamaModel = null) }
            result.onSuccess { msg ->
                ephemeralState.update { it.copy(statusBanner = msg) }
                scanOllamaModels()
            }.onFailure { err ->
                ephemeralState.update {
                    it.copy(errorMessage = "Pull $modelName failed: ${err.message ?: "error"}")
                }
            }
        }
    }

    fun selectModel(modelId: String) {
        viewModelScope.launch {
            settingsStore.updateSelectedModel(modelId)
            val cloudPreset = HybridAiRouter.findCloudPreset(modelId)
            if (cloudPreset != null) {
                settingsStore.updatePreferredCloudModel(modelId)
            } else {
                lociModelManager.loadModel(modelId)
            }
            ephemeralState.update {
                it.copy(
                    activeRouteModel = modelId,
                    statusBanner = if (cloudPreset != null) {
                        "Active Cloud Free LLM: ${cloudPreset.title}"
                    } else {
                        "Active local primary model: $modelId"
                    }
                )
            }
        }
    }

    fun loadLociModel(modelId: String) {
        viewModelScope.launch {
            val catalogItem = lociModelManager.runtimeState.value.models.firstOrNull {
                it.spec.id.equals(modelId, ignoreCase = true) || it.spec.filename.equals(modelId, ignoreCase = true)
            }
            val diskPath = catalogItem?.localFilePath
                ?: lociModelManager.resolveExistingGgufFile(modelId)?.absolutePath
            if (diskPath != null && nativeEngine.isRuntimeAvailable()) {
                val res = LlamaCppNativeEngine.inspectDeviceResources(getApplication())
                val minRam = catalogItem?.spec?.minRamMb ?: 2560L
                val warningPrefix = if (res.availableRamMb < minRam) {
                    "Low RAM warning (${res.availableRamMb} MB free vs ${minRam} MB recommended). "
                } else {
                    ""
                }
                val loaded = nativeEngine.loadModel(
                    modelId = catalogItem?.spec?.filename ?: modelId,
                    modelUriString = diskPath,
                    contextLength = (catalogItem?.spec?.contextLength ?: 4096).coerceAtMost(4096)
                )
                lociModelManager.loadModel(modelId)
                settingsStore.updateSelectedModel(modelId)
                loaded.onSuccess { msg ->
                    ephemeralState.update {
                        it.copy(
                            activeRouteOrigin = RouteOrigin.NATIVE_LOCAL_LLAMA,
                            activeRouteModel = catalogItem?.spec?.filename ?: modelId,
                            statusBanner = "$warningPrefix$msg"
                        )
                    }
                }.onFailure { err ->
                    ephemeralState.update {
                        it.copy(errorMessage = "Native load failed: ${err.message ?: "incompatible or corrupted GGUF"}")
                    }
                }
            } else {
                lociModelManager.loadModel(modelId)
                settingsStore.updateSelectedModel(modelId)
                ephemeralState.update {
                    it.copy(
                        activeRouteModel = modelId,
                        statusBanner = if (diskPath == null) {
                            "Selected $modelId — download or import the .gguf file to run on-device offline."
                        } else {
                            "Selected $modelId (native ARM64 engine activates on Android hardware)."
                        }
                    )
                }
            }
        }
    }

    fun unloadNativeModel() {
        nativeEngine.unloadModel()
        lociModelManager.unloadModel()
        ephemeralState.update {
            it.copy(
                activeRouteOrigin = if (it.isInternetOnline && !it.forceOfflineMode) {
                    RouteOrigin.GEMINI_CLOUD_FALLBACK
                } else {
                    RouteOrigin.LOCAL_OFFLINE_AGENT
                },
                activeRouteModel = if (it.isInternetOnline && !it.forceOfflineMode) {
                    IcynigmaDefaults.IENIGMA_DISPLAY_NAME
                } else {
                    "Companion Tools"
                },
                statusBanner = "Local model unloaded • Native RAM released"
            )
        }
    }

    fun loadRegisteredGguf(entity: GgufModelEntity) {
        viewModelScope.launch {
            if (entity.fileUri.startsWith("catalog://") || entity.fileUri.startsWith("loci://")) {
                loadLociModel(entity.name)
                return@launch
            }
            if (!nativeEngine.isRuntimeAvailable()) {
                ephemeralState.update {
                    it.copy(statusBanner = "Native ARM64 runtime unavailable on this ABI/JVM; registered ${entity.name} safely.")
                }
                return@launch
            }
            val result = nativeEngine.loadModel(
                modelId = entity.name,
                modelUriString = entity.fileUri,
                contextLength = entity.contextLength.coerceIn(1024, 8192)
            )
            result.onSuccess { msg ->
                repository.setDefaultGguf(entity.id)
                repository.recordGgufLoadAttempt(entity.id, System.currentTimeMillis(), "")
                ephemeralState.update {
                    it.copy(
                        activeRouteOrigin = RouteOrigin.NATIVE_LOCAL_LLAMA,
                        activeRouteModel = entity.name,
                        statusBanner = msg
                    )
                }
            }.onFailure { err ->
                val reason = err.message ?: "Failed to load GGUF"
                repository.recordGgufLoadAttempt(entity.id, System.currentTimeMillis(), reason)
                ephemeralState.update { it.copy(errorMessage = "Could not load ${entity.name}: $reason") }
            }
        }
    }

    fun verifyRegisteredGguf(entity: GgufModelEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val cr = getApplication<Application>().contentResolver
            val uri = runCatching { Uri.parse(entity.fileUri) }.getOrNull()
            if (uri == null || entity.fileUri.startsWith("catalog://") || entity.fileUri.startsWith("loci://") || entity.fileUri.startsWith("https://")) {
                ephemeralState.update {
                    it.copy(statusBanner = "${entity.name} is a remote catalog entry — download or import the local .gguf file to verify.")
                }
                return@launch
            }
            ephemeralState.update { it.copy(statusBanner = "Verifying GGUF header & SHA-256 for ${entity.name}...") }
            val result = runCatching {
                val header = cr.openInputStream(uri)?.use { LociLocalModelManager.parseGgufHeader(it) }
                    ?: error("File could not be opened")
                if (!header.isValidGguf) {
                    repository.updateGgufIntegrity(
                        id = entity.id,
                        sha256 = "",
                        ggufVersion = 0,
                        tensorCount = 0L,
                        fileSizeBytes = 0L,
                        isVerified = false,
                        lastError = "Invalid GGUF magic header"
                    )
                    error("Invalid or corrupted GGUF header")
                }
                val sha = cr.openInputStream(uri)?.use { LlamaCppNativeEngine.computeSha256(it) }.orEmpty()
                val sizeBytes = runCatching {
                    cr.openFileDescriptor(uri, "r")?.use { it.statSize.coerceAtLeast(0L) } ?: 0L
                }.getOrDefault(0L)
                repository.updateGgufIntegrity(
                    id = entity.id,
                    sha256 = sha,
                    ggufVersion = header.version,
                    tensorCount = header.tensorCount,
                    fileSizeBytes = sizeBytes,
                    isVerified = true,
                    lastError = ""
                )
                "Verified ${entity.name}: GGUF v${header.version}, ${header.tensorCount} tensors (SHA-256 ${sha.take(12)}…)"
            }
            result.onSuccess { msg ->
                ephemeralState.update { it.copy(statusBanner = msg) }
            }.onFailure { err ->
                ephemeralState.update { it.copy(errorMessage = "Integrity check failed: ${err.message}") }
            }
        }
    }

    fun updateGgufIdentityRole(id: Long, role: ModelIdentityRole) {
        viewModelScope.launch {
            repository.updateGgufIdentityRole(id, role.id)
            ephemeralState.update {
                it.copy(statusBanner = "Assigned model identity to ${role.displayTitle}")
            }
        }
    }

    fun downloadLociModel(modelId: String, customUrl: String? = null) {
        lociModelManager.downloadLocalModel(modelId, customUrl) { result ->
            result.onSuccess { summary ->
                viewModelScope.launch {
                    settingsStore.updateSelectedModel(modelId)
                    val spec = LociLocalModelManager.defaultInomokgokoCatalog.firstOrNull {
                        it.id.equals(modelId, ignoreCase = true)
                    }
                    val diskFile = spec?.let { lociModelManager.resolveExistingGgufFile(it.filename) }
                    val integrity = diskFile?.let { runCatching { lociModelManager.verifyModelFile(it) }.getOrNull() }
                    repository.addGgufModel(
                        GgufModelEntity(
                            name = spec?.filename ?: "$modelId.gguf",
                            fileUri = diskFile?.absolutePath ?: "loci://$modelId",
                            sizeLabel = spec?.estimatedSizeLabel ?: "Local Verified",
                            quantization = spec?.quantization ?: inferQuantization(modelId),
                            isConfiguredDefault = true,
                            identityRole = spec?.identityRole?.id ?: ModelIdentityRole.GENERAL.id,
                            sha256 = integrity?.second.orEmpty(),
                            ggufVersion = integrity?.first?.version ?: 0,
                            tensorCount = integrity?.first?.tensorCount ?: 0L,
                            fileSizeBytes = diskFile?.length() ?: 0L,
                            isVerified = integrity?.first?.isValidGguf == true
                        )
                    )
                }
                ephemeralState.update { it.copy(statusBanner = summary) }
            }.onFailure { err ->
                ephemeralState.update {
                    it.copy(errorMessage = err.message ?: "Local download failed (offline)")
                }
            }
        }
    }

    fun cancelLociDownload() {
        lociModelManager.cancelActiveDownload()
        ephemeralState.update { it.copy(statusBanner = "Download cancelled • Partial .part file removed") }
    }

    fun deleteLociModel(modelId: String) {
        val removed = lociModelManager.deleteDownloadedModel(modelId)
        if (nativeEngine.status.value.loadedModelId?.contains(modelId, ignoreCase = true) == true) {
            nativeEngine.unloadModel()
        }
        ephemeralState.update {
            it.copy(
                statusBanner = if (removed) "Removed downloaded weights for $modelId" else "Nothing to remove"
            )
        }
    }

    fun setForceOfflineMode(enabled: Boolean) {
        ephemeralState.update {
            it.copy(
                forceOfflineMode = enabled,
                statusBanner = if (enabled) {
                    val activeModel = nativeEngine.status.value.loadedModelId
                        ?: lociModelManager.runtimeState.value.loadedModelId.ifBlank { "Companion Tools" }
                    "Offline Mode Active (Layer A + B • $activeModel)"
                } else {
                    "Hybrid Online + Local Auto-Route Restored"
                }
            )
        }
    }

    fun selectPreferredCloudModel(modelId: String) {
        viewModelScope.launch {
            settingsStore.updatePreferredCloudModel(modelId)
            ephemeralState.update {
                it.copy(statusBanner = "Cloud fallback model set to $modelId")
            }
        }
    }

    fun registerLocalGguf(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                getApplication<Application>().contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val cr = getApplication<Application>().contentResolver
            val meta = resolveFileMeta(uri)
            val header = withContext(Dispatchers.IO) {
                runCatching {
                    cr.openInputStream(uri)?.use { stream ->
                        LociLocalModelManager.parseGgufHeader(stream)
                    }
                }.getOrNull()
            }
            if (header?.isValidGguf != true) {
                ephemeralState.update {
                    it.copy(errorMessage = "Rejected ${meta.first}: not a valid binary GGUF file (missing GGUF magic header).")
                }
                return@launch
            }
            val sha = withContext(Dispatchers.IO) {
                runCatching {
                    cr.openInputStream(uri)?.use { LlamaCppNativeEngine.computeSha256(it) }.orEmpty()
                }.getOrDefault("")
            }
            val inferredRole = when {
                meta.first.contains("coder", ignoreCase = true) || meta.first.contains("code", ignoreCase = true) -> ModelIdentityRole.CODER
                meta.first.contains("vision", ignoreCase = true) || meta.first.contains("llava", ignoreCase = true) -> ModelIdentityRole.VISION
                else -> ModelIdentityRole.GENERAL
            }
            val fileSizeBytes = withContext(Dispatchers.IO) {
                runCatching {
                    cr.openFileDescriptor(uri, "r")?.use { it.statSize.coerceAtLeast(0L) } ?: 0L
                }.getOrDefault(0L)
            }
            val verifiedNote = "GGUF v${header.version} (${header.tensorCount} tensors)"
            val entity = GgufModelEntity(
                name = meta.first,
                fileUri = uri.toString(),
                sizeLabel = "${meta.second} • $verifiedNote",
                quantization = inferQuantization(meta.first),
                isConfiguredDefault = true,
                identityRole = inferredRole.id,
                sha256 = sha,
                ggufVersion = header.version,
                tensorCount = header.tensorCount,
                fileSizeBytes = fileSizeBytes,
                isVerified = true
            )
            val insertedId = repository.addGgufModel(entity)
            repository.setDefaultGguf(insertedId)
            lociModelManager.refreshCatalog()
            lociModelManager.loadModel(meta.first)
            if (nativeEngine.isRuntimeAvailable()) {
                loadRegisteredGguf(entity.copy(id = insertedId))
            } else {
                ephemeralState.update {
                    it.copy(statusBanner = "Verified & registered ${meta.first} ($verifiedNote, SHA-256 ${sha.take(10)}…) • ${inferredRole.displayTitle}")
                }
            }
        }
    }

    fun setDefaultGguf(id: Long) {
        viewModelScope.launch { repository.setDefaultGguf(id) }
    }

    fun deleteGguf(id: Long) {
        viewModelScope.launch {
            val target = uiState.value.ggufModels.firstOrNull { it.id == id }
            if (target != null && nativeEngine.status.value.loadedModelId == target.name) {
                nativeEngine.unloadModel()
            }
            repository.deleteGguf(id)
        }
    }

    // Personal Per-User Memory CRUD
    fun addMemoryFact(category: String, title: String, content: String) {
        if (title.isBlank() || content.isBlank()) return
        val handle = uiState.value.activeAccount?.handle ?: "guest"
        viewModelScope.launch {
            val fact = MemoryFactEntity(
                accountHandle = handle,
                category = category,
                title = title.trim(),
                content = content.trim(),
                isPinned = false
            )
            val id = repository.saveMemoryFact(fact)
            SoundEffectsEngine.playUiConfirm()
            if (uiState.value.isCloudSignedIn) {
                firestoreCloudRepository.upsertMemoryFact(fact.copy(id = id))
            }
        }
    }

    fun togglePinMemoryFact(fact: MemoryFactEntity) {
        viewModelScope.launch {
            val updated = fact.copy(isPinned = !fact.isPinned, updatedAt = System.currentTimeMillis())
            repository.updateMemoryFact(updated)
            if (uiState.value.isCloudSignedIn) {
                firestoreCloudRepository.upsertMemoryFact(updated)
            }
        }
    }

    fun deleteMemoryFact(id: Long) {
        viewModelScope.launch {
            repository.deleteMemoryFact(id)
            if (uiState.value.isCloudSignedIn) {
                firestoreCloudRepository.deleteMemoryFact(id)
            }
        }
    }

    fun addSessionMemory(memoryKey: String, summary: String, tags: String) {
        if (memoryKey.isBlank() || summary.isBlank()) return
        val state = uiState.value
        val handle = state.activeAccount?.handle ?: "guest"
        val threadId = state.activeThreadId ?: state.threads.firstOrNull()?.id ?: 1L
        val sessionTitle = state.threads.firstOrNull { it.id == threadId }?.title ?: "Conversation"
        viewModelScope.launch {
            repository.saveSessionMemory(
                AiSessionMemoryEntity(
                    accountHandle = handle,
                    threadId = threadId,
                    sessionTitle = sessionTitle,
                    memoryKey = memoryKey.trim(),
                    summary = summary.trim(),
                    contextTags = tags.trim(),
                    importanceScore = 4,
                    isPinned = false
                )
            )
        }
    }

    fun togglePinSessionMemory(memory: AiSessionMemoryEntity) {
        viewModelScope.launch {
            repository.togglePinSessionMemory(memory.id, memory.isPinned)
        }
    }

    fun deleteSessionMemory(id: Long) {
        viewModelScope.launch {
            repository.deleteSessionMemory(id)
        }
    }

    // Linux Terminal & Direct App Line
    fun executeTerminalCommand(command: String) {
        viewModelScope.launch {
            SoundEffectsEngine.playToolEvent(true)
            linuxTerminalEngine.runCommand(command)
        }
    }

    fun clearTerminalOutput() {
        linuxTerminalEngine.clearOutput()
    }

    fun startTerminalDaemon(kind: DaemonKind) {
        if (kind == DaemonKind.OLLAMA) {
            ollamaClient.resetProbeCache()
        }
        linuxTerminalEngine.startDaemon(kind)
    }

    fun stopTerminalDaemon(kind: DaemonKind) {
        linuxTerminalEngine.stopDaemon(kind)
    }

    fun refreshTerminalPorts() {
        linuxTerminalEngine.refreshDaemonPortsAsync()
    }

    fun bindTerminalOllama() {
        viewModelScope.launch {
            ollamaClient.resetProbeCache()
            settingsStore.updateOllamaBaseUrl("http://127.0.0.1:11434")
            settingsStore.setOllamaAutoConnect(true)
            SoundEffectsEngine.playUiConfirm()
            ephemeralState.update { it.copy(statusBanner = "App connected directly to terminal Ollama (127.0.0.1:11434)") }
            scanOllamaModels(includeSlowDiscovery = true)
        }
    }

    fun bindTerminalLlamaServer(port: Int = 8080) {
        viewModelScope.launch {
            val prefs = uiState.value.preferences
            val llamaUrl = "http://127.0.0.1:$port/v1"
            settingsStore.updateUniversalProviderConfig(
                activeProvider = "custom",
                googleAiStudioApiKey = prefs.googleAiStudioApiKey,
                openAiApiKey = prefs.openAiApiKey,
                claudeApiKey = prefs.claudeApiKey,
                openCodeApiKey = prefs.openCodeApiKey,
                mistralApiKey = prefs.mistralApiKey,
                deepSeekApiKey = prefs.deepSeekApiKey,
                huggingFaceApiKey = prefs.huggingFaceApiKey,
                openRouterApiKey = prefs.openRouterApiKey,
                customApiBaseUrl = llamaUrl,
                customApiKey = prefs.customApiKey,
                customApiModel = prefs.customApiModel.ifBlank { IcynigmaDefaults.DEFAULT_HF_HERETIC_GGUF_FILENAME }
            )
            SoundEffectsEngine.playUiConfirm()
            ephemeralState.update { it.copy(statusBanner = "App routed to terminal llama-server ($llamaUrl)") }
        }
    }

    fun askAiAboutTerminalOutput() {
        val transcript = linuxTerminalEngine.latestTranscriptForAi()
        if (transcript.isBlank()) return
        ephemeralState.update {
            it.copy(
                composerText = "Analyze this Linux terminal session and tell me what to run next:\n```\n$transcript\n```",
                pendingSideRoute = NavRoutes.CHAT
            )
        }
    }

    // MCP & Settings
    fun addMcpConnector(name: String, url: String, type: String) {
        if (name.isBlank() || url.isBlank()) return
        viewModelScope.launch {
            repository.saveConnector(
                McpConnectorEntity(
                    name = name.trim(),
                    endpointUrl = url.trim(),
                    connectorType = type,
                    isEnabled = true
                )
            )
        }
    }

    fun toggleConnector(connector: McpConnectorEntity) {
        viewModelScope.launch {
            repository.updateConnector(connector.copy(isEnabled = !connector.isEnabled))
        }
    }

    fun testAndDiscoverConnector(connector: McpConnectorEntity) {
        viewModelScope.launch {
            val res = webAndMcpClient.discoverMcpTools(connector.endpointUrl, connector.connectorType)
            res.onSuccess { tools ->
                val joined = tools.joinToString(", ")
                repository.updateConnector(
                    connector.copy(
                        discoveredTools = joined,
                        lastStatus = "Connected (${tools.size} tool(s))",
                        lastCheckedAt = System.currentTimeMillis()
                    )
                )
            }.onFailure { err ->
                repository.updateConnector(
                    connector.copy(
                        lastStatus = "Failed: ${err.message ?: "Unreachable"}",
                        lastCheckedAt = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    fun invokeConnectorTest(connector: McpConnectorEntity, query: String) {
        val toolName = connector.discoveredTools
            .split(",")
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() } ?: "query"
        viewModelScope.launch {
            val res = webAndMcpClient.invokeMcpOrRest(
                endpointUrl = connector.endpointUrl,
                connectorType = connector.connectorType,
                toolName = toolName,
                queryInput = query.ifBlank { "ping" }
            )
            res.onSuccess { out ->
                repository.updateConnector(
                    connector.copy(
                        lastStatus = "Executed $toolName (${out.take(80)})",
                        lastCheckedAt = System.currentTimeMillis()
                    )
                )
                postLocalToolMessage("MCP [${connector.name} / $toolName]", out)
            }.onFailure { err ->
                repository.updateConnector(
                    connector.copy(
                        lastStatus = "Tool error: ${err.message ?: "Failed"}",
                        lastCheckedAt = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    fun deleteConnector(id: Long) {
        viewModelScope.launch { repository.deleteConnector(id) }
    }

    fun setSoundEffectsEnabled(enabled: Boolean) {
        SoundEffectsEngine.isEnabled = enabled
        if (enabled) SoundEffectsEngine.playUiConfirm(true)
        viewModelScope.launch { settingsStore.setSoundEffectsEnabled(enabled) }
    }

    fun setSfxMasterVolume(volume: Float) {
        val clamped = SoundEffectsEngine.clampVolume(volume)
        SoundEffectsEngine.masterVolume = clamped
        viewModelScope.launch { settingsStore.setSfxMasterVolume(clamped) }
    }

    fun setSfxSendMessageEnabled(enabled: Boolean) {
        SoundEffectsEngine.sendMessageEnabled = enabled
        if (enabled) SoundEffectsEngine.playMessageSent(true)
        viewModelScope.launch { settingsStore.setSfxSendMessageEnabled(enabled) }
    }

    fun setSfxToolEventsEnabled(enabled: Boolean) {
        SoundEffectsEngine.toolEventsEnabled = enabled
        if (enabled) SoundEffectsEngine.playToolEvent(true, true)
        viewModelScope.launch { settingsStore.setSfxToolEventsEnabled(enabled) }
    }

    fun setSfxRouteSwitchEnabled(enabled: Boolean) {
        SoundEffectsEngine.routeSwitchEnabled = enabled
        if (enabled) SoundEffectsEngine.playRouteSwitch(true)
        viewModelScope.launch { settingsStore.setSfxRouteSwitchEnabled(enabled) }
    }

    fun setTtsVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        voiceEngine.androidTtsService.setVolume(clamped)
        viewModelScope.launch { settingsStore.setTtsVolume(clamped) }
    }

    fun previewSoundEffect() {
        SoundEffectsEngine.playToolEvent(success = true, enabledOverride = true)
    }

    fun setLiveSubtitlesEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setLiveSubtitlesEnabled(enabled) }
    }

    fun setTorRouting(enabled: Boolean, port: Int = 9050) {
        AppNetworkProxy.configure(enabled, port)
        viewModelScope.launch {
            settingsStore.setTorRouting(enabled, port)
            SoundEffectsEngine.playUiConfirm()
            ephemeralState.update {
                it.copy(
                    statusBanner = if (enabled) {
                        "Tor SOCKS5 proxy active (127.0.0.1:$port)"
                    } else {
                        "Tor proxy disabled"
                    }
                )
            }
        }
    }

    fun saveUniversalProviderConfig(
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
    ) {
        viewModelScope.launch {
            settingsStore.updateUniversalProviderConfig(
                activeProvider = activeProvider,
                googleAiStudioApiKey = googleKey,
                openAiApiKey = openAiKey,
                claudeApiKey = claudeKey,
                openCodeApiKey = openCodeKey,
                mistralApiKey = mistralKey,
                deepSeekApiKey = deepSeekKey,
                huggingFaceApiKey = huggingFaceKey,
                openRouterApiKey = openRouterKey,
                customApiBaseUrl = customBaseUrl,
                customApiKey = customKey,
                customApiModel = customModel
            )
            SoundEffectsEngine.playUiSuccess()
            ephemeralState.update { it.copy(statusBanner = "API provider configuration saved") }
        }
    }

    fun addRecommendedMcpConnector(name: String, url: String, tools: String) {
        viewModelScope.launch {
            val exists = uiState.value.mcpConnectors.any {
                it.endpointUrl.equals(url.trim(), ignoreCase = true)
            }
            if (!exists) {
                repository.saveConnector(
                    McpConnectorEntity(
                        name = name.trim(),
                        endpointUrl = url.trim(),
                        connectorType = "MCP_HTTP",
                        discoveredTools = tools,
                        isEnabled = true,
                        lastStatus = "Added from Recommendations"
                    )
                )
            }
            SoundEffectsEngine.playUiConfirm()
            ephemeralState.update { it.copy(statusBanner = "Connected $name") }
        }
    }

    fun updateThemePreset(themeId: String) {
        viewModelScope.launch {
            settingsStore.updateThemePreset(themeId)
            val title = when (themeId) {
                "cryo_frost_glass" -> "Cryo Frost Glass"
                "solar_amber_forge" -> "Solar Amber Forge"
                "alabaster_jade_prism" -> "Alabaster Jade Prism"
                else -> "Void Obsidian Slate"
            }
            ephemeralState.update { it.copy(statusBanner = "Switched theme to $title") }
        }
    }

    fun setDeveloperUnlocked(unlocked: Boolean) {
        viewModelScope.launch {
            settingsStore.setDeveloperUnlocked(unlocked)
            if (unlocked) {
                ephemeralState.update {
                    it.copy(statusBanner = "Icynigma Hacker unlocked! Matrix UI & Termux CLI active.")
                }
            } else {
                ephemeralState.update {
                    it.copy(statusBanner = "Icynigma Hacker mode locked.")
                }
            }
        }
    }

    fun setHackerThemeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setHackerThemeEnabled(enabled)
            ephemeralState.update {
                it.copy(
                    statusBanner = if (enabled) {
                        "Hacker Mode UI enabled (monospace terminal theme)"
                    } else {
                        "Returned to Liquid Glass theme preset"
                    }
                )
            }
        }
    }

    fun updateOllamaBaseUrl(url: String) {
        viewModelScope.launch {
            ollamaClient.resetProbeCache()
            settingsStore.updateOllamaBaseUrl(url)
            scanOllamaModels(includeSlowDiscovery = true)
        }
    }

    fun setOllamaAutoConnect(enabled: Boolean) {
        viewModelScope.launch {
            ollamaClient.resetProbeCache()
            settingsStore.setOllamaAutoConnect(enabled)
            scanOllamaModels(includeSlowDiscovery = enabled)
        }
    }

    fun refreshTailscaleStatus() {
        val ctx = getApplication<Application>()
        val vpnActive = TailscaleHelper.isVpnTransportActive(ctx)
        val savedHost = uiState.value.preferences.tailscaleHost
        ephemeralState.update {
            it.copy(
                isTailscaleVpnActive = vpnActive,
                tailscaleStatusMessage = when {
                    savedHost.isNotBlank() && vpnActive -> "Tailscale VPN active • Ready to probe $savedHost"
                    savedHost.isNotBlank() -> "VPN tunnel inactive • Turn on Tailscale app to reach $savedHost"
                    vpnActive -> "VPN tunnel detected • Enter your Tailscale host (*.ts.net or 100.x.y.z)"
                    else -> "Tailscale VPN not detected • Start Tailscale on Android or use Cloud AI"
                }
            )
        }
    }

    fun connectTailscaleHost(rawHostOrUrl: String) {
        val cleaned = rawHostOrUrl.trim()
        if (cleaned.isEmpty()) {
            ephemeralState.update {
                it.copy(
                    errorMessage = "Enter a Tailscale IP (100.x.y.z) or MagicDNS hostname (*.ts.net)."
                )
            }
            return
        }
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val vpnActive = TailscaleHelper.isVpnTransportActive(ctx)
            val normalizedUrl = TailscaleHelper.normalizeTailscaleOllamaUrl(cleaned)
            ephemeralState.update {
                it.copy(
                    isProbingTailscale = true,
                    isTailscaleVpnActive = vpnActive,
                    tailscaleStatusMessage = "Probing $normalizedUrl over Tailscale mesh..."
                )
            }
            ollamaClient.resetProbeCache()
            val probe = TailscaleHelper.probeTailscaleEndpoint(cleaned)
            settingsStore.updateTailscaleConfig(enabled = true, host = cleaned)
            settingsStore.updateOllamaBaseUrl(probe.normalizedUrl)
            settingsStore.setOllamaAutoConnect(true)

            ephemeralState.update {
                it.copy(
                    isProbingTailscale = false,
                    isTailscaleVpnActive = TailscaleHelper.isVpnTransportActive(ctx),
                    tailscaleStatusMessage = probe.message,
                    statusBanner = if (probe.isReachable) {
                        "Connected to Tailscale node (${probe.latencyMs}ms)"
                    } else {
                        "Tailscale host saved • currently unreachable (Cloud AI fallback active)"
                    }
                )
            }
            scanOllamaModels(includeSlowDiscovery = true)
        }
    }

    fun disconnectTailscale() {
        viewModelScope.launch {
            ollamaClient.resetProbeCache()
            settingsStore.updateTailscaleConfig(enabled = false, host = "")
            settingsStore.updateOllamaBaseUrl("")
            ephemeralState.update {
                it.copy(
                    isProbingTailscale = false,
                    tailscaleStatusMessage = "Tailscale override cleared • Auto / Cloud AI routing active",
                    statusBanner = "Disconnected Tailscale mesh override"
                )
            }
            scanOllamaModels(includeSlowDiscovery = false)
        }
    }

    fun setGeminiFallbackEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setGeminiFallbackEnabled(enabled) }
    }

    fun setWebSearchEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setWebSearchEnabled(enabled) }
    }

    fun setVoiceAutoSpeak(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setVoiceAutoSpeak(enabled) }
    }

    fun toggleSpeakMessage(messageId: Long, text: String) {
        val current = ttsState.value
        if (current.isSpeaking && current.activeMessageId == messageId) {
            voiceEngine.stopSpeaking()
        } else {
            voiceEngine.speakMessageWithAndroidTts(text, messageId)
        }
    }

    fun stopTts() {
        voiceEngine.stopSpeaking()
    }

    fun setChatAutoSpeak(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setChatAutoSpeak(enabled) }
    }

    fun updateTtsSettings(rate: Float, pitch: Float) {
        voiceEngine.androidTtsService.setSpeechRate(rate)
        voiceEngine.androidTtsService.setPitch(pitch)
        viewModelScope.launch { settingsStore.updateTtsSettings(rate, pitch) }
    }

    fun setTtsVoice(voiceName: String) {
        voiceEngine.androidTtsService.setVoice(voiceName)
        viewModelScope.launch {
            settingsStore.updateTtsVoiceName(voiceName)
            ephemeralState.update {
                it.copy(
                    statusBanner = if (voiceName.isBlank()) {
                        "Voice switched to System Default"
                    } else {
                        "Voice selected: ${voiceName.substringAfterLast('-').take(24)}"
                    }
                )
            }
        }
    }

    fun resetTtsSettings() {
        voiceEngine.androidTtsService.setSpeechRate(1.0f)
        voiceEngine.androidTtsService.setPitch(1.0f)
        voiceEngine.androidTtsService.setVolume(1.0f)
        voiceEngine.androidTtsService.setVoice("")
        viewModelScope.launch {
            settingsStore.resetTtsSettings()
            SoundEffectsEngine.playUiConfirm()
            ephemeralState.update { it.copy(statusBanner = "Speech rate, pitch, volume & voice reset to default") }
        }
    }

    fun testTtsVoice() {
        voiceEngine.speakMessageWithAndroidTts(
            text = "Icynigma voice output is ready.",
            messageId = -1L
        )
    }

    fun saveElevenLabsConfig(apiKey: String, voiceId: String) {
        viewModelScope.launch {
            settingsStore.updateElevenLabsConfig(apiKey, voiceId)
            ephemeralState.update { it.copy(statusBanner = "Voice settings updated") }
        }
    }

    fun saveFreeCloudKeys(openRouterKey: String, groqKey: String) {
        viewModelScope.launch {
            settingsStore.updateFreeCloudKeys(openRouterKey, groqKey)
            ephemeralState.update { it.copy(statusBanner = "Cloud provider keys updated") }
        }
    }

    // AI Self-Prompting Face Evolution
    fun currentInteractionDigest(): InteractionPersonaDigest {
        val state = uiState.value
        return FaceEvolutionEngine.buildInteractionDigest(
            messages = state.messages,
            facts = state.memoryFacts,
            sessionMemories = state.sessionMemories,
            activeCrew = state.activeCrew,
            activeModelId = state.activeRouteModel,
            duplexTurns = duplexTelemetry.value.turnCount
        )
    }

    fun openFaceEvolutionSheet() {
        val saved = faceEvolutionEngine.listSavedFaces().map { it.absolutePath }
        ephemeralState.update {
            it.copy(
                showFaceEvolutionSheet = true,
                savedGeneratedFacePaths = saved
            )
        }
    }

    fun dismissFaceEvolutionSheet() {
        ephemeralState.update { it.copy(showFaceEvolutionSheet = false) }
    }

    fun evolveAiFaceFromUsage(anchorToDefaultLikeness: Boolean = true) {
        val stateSnapshot = uiState.value
        val digest = currentInteractionDigest()
        val allowCloud = !stateSnapshot.forceOfflineMode && HybridAiRouter.isInternetAvailable(getApplication())

        faceGenerationJob?.cancel()
        faceGenerationJob = viewModelScope.launch {
            var latestSpec: com.example.domain.SelfFacePromptSpec? = null
            try {
                ephemeralState.update { it.copy(faceGenState = FaceGenUiState.SelfPrompting(digest)) }
                val spec = faceEvolutionEngine.generateSelfPrompt(
                    digest = digest,
                    allowCloud = allowCloud
                )
                latestSpec = spec
                ephemeralState.update { it.copy(faceGenState = FaceGenUiState.GeneratingImage(spec)) }

                if (!allowCloud) {
                    // Save the AI's self-prompt & reflection even when offline, and report clearly that image synthesis requires cloud.
                    settingsStore.updateCustomFace(
                        path = stateSnapshot.preferences.customFacePath,
                        title = stateSnapshot.preferences.customFaceTitle,
                        selfPrompt = spec.visualImagePrompt,
                        reflection = spec.personalityReflection
                    )
                    ephemeralState.update {
                        it.copy(
                            faceGenState = FaceGenUiState.Error(
                                message = "Offline mode active: Icynigma wrote your interaction self-prompt above, and Nano Banana 3D portrait rendering will run once back online.",
                                spec = spec
                            )
                        )
                    }
                    return@launch
                }

                val savedPath = faceEvolutionEngine.generateEvolvedFaceImage(
                    spec = spec,
                    anchorToDefaultLikeness = anchorToDefaultLikeness
                )
                settingsStore.updateCustomFace(
                    path = savedPath,
                    title = spec.archetypeTitle,
                    selfPrompt = spec.visualImagePrompt,
                    reflection = spec.personalityReflection
                )
                val updatedList = faceEvolutionEngine.listSavedFaces().map { it.absolutePath }
                ephemeralState.update {
                    it.copy(
                        faceGenState = FaceGenUiState.Success(spec, savedPath),
                        savedGeneratedFacePaths = updatedList,
                        statusBanner = "Evolved 3D face applied: ${spec.archetypeTitle}"
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Failed to synthesize evolved 3D portrait."
                ephemeralState.update {
                    it.copy(
                        faceGenState = FaceGenUiState.Error(message = msg, spec = latestSpec)
                    )
                }
            }
        }
    }

    fun applySavedCustomFace(path: String, title: String) {
        viewModelScope.launch {
            val prefs = uiState.value.preferences
            settingsStore.updateCustomFace(
                path = path,
                title = title,
                selfPrompt = prefs.customFaceSelfPrompt,
                reflection = prefs.customFaceReflection
            )
            ephemeralState.update {
                it.copy(
                    faceGenState = FaceGenUiState.Idle,
                    statusBanner = "Switched 3D face to $title"
                )
            }
        }
    }

    fun resetToDefault3DFace() {
        viewModelScope.launch {
            settingsStore.resetToDefaultFace()
            ephemeralState.update {
                it.copy(
                    faceGenState = FaceGenUiState.Idle,
                    statusBanner = "Restored Icynigma.ai Default 3D Face"
                )
            }
        }
    }

    private fun resolveFileName(uri: Uri): String? {
        return getApplication<Application>().contentResolver
            .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }

    private fun resolveFileMeta(uri: Uri): Pair<String, String> {
        var name = "model.gguf"
        var sizeStr = "Unknown size"
        getApplication<Application>().contentResolver
            .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    name = cursor.getString(0) ?: name
                    val bytes = cursor.getLong(1)
                    if (bytes > 0) {
                        val mb = bytes / (1024.0 * 1024.0)
                        sizeStr = if (mb >= 1024) {
                            String.format(java.util.Locale.US, "%.2f GB", mb / 1024.0)
                        } else {
                            String.format(java.util.Locale.US, "%.1f MB", mb)
                        }
                    }
                }
            }
        return name to sizeStr
    }

    private fun inferQuantization(name: String): String {
        val upper = name.uppercase()
        return listOf("Q4_K_M", "Q4_K_S", "Q5_K_M", "Q8_0", "Q6_K", "F16")
            .firstOrNull { upper.contains(it) } ?: "GGUF"
    }

    private fun registerConnectivityObserver(context: Context) {
        runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            connectivityManager = cm
            // Seed initial state synchronously before callback events arrive
            val initialOnline = cm.activeNetwork?.let { net ->
                cm.getNetworkCapabilities(net)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            } ?: false
            val initialVpn = TailscaleHelper.isVpnTransportActive(context)
            ephemeralState.update {
                it.copy(
                    isInternetOnline = initialOnline,
                    isTailscaleVpnActive = initialVpn
                )
            }

            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    ephemeralState.update {
                        it.copy(
                            isInternetOnline = true,
                            isTailscaleVpnActive = TailscaleHelper.isVpnTransportActive(context)
                        )
                    }
                }

                override fun onLost(network: Network) {
                    val stillOnline = cm.activeNetwork?.let { net ->
                        cm.getNetworkCapabilities(net)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
                    } ?: false
                    ephemeralState.update {
                        it.copy(
                            isInternetOnline = stillOnline,
                            isTailscaleVpnActive = TailscaleHelper.isVpnTransportActive(context)
                        )
                    }
                }

                override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                    val hasInternet = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    ephemeralState.update {
                        it.copy(
                            isInternetOnline = hasInternet,
                            isTailscaleVpnActive = TailscaleHelper.isVpnTransportActive(context)
                        )
                    }
                }
            }
            networkCallback = callback
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(request, callback)
        }
    }

    override fun onCleared() {
        super.onCleared()
        networkCallback?.let { cb ->
            runCatching { connectivityManager?.unregisterNetworkCallback(cb) }
        }
        networkCallback = null
        nativeEngine.unloadModel()
        linuxTerminalEngine.close()
        voiceEngine.release()
    }
}
