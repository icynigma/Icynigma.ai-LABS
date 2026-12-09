package com.example.controlroom

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.controlroom.data.AutomationTaskEntity
import com.example.controlroom.data.GraphEdgeEntity
import com.example.controlroom.data.GraphNodeEntity
import com.example.controlroom.data.ScreenSnapshotEntity
import com.example.controlroom.domain.ControlRoomCoordinator
import com.example.controlroom.service.AccessibilityNodeSummary
import com.example.controlroom.service.ControlRoomAccessibilityService
import com.example.controlroom.service.SimulatedDeviceState
import com.example.data.local.AppPreferences
import com.example.data.local.SettingsStore
import com.example.sync.DataSyncWorker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ControlRoomUiState(
    val isAccessibilityEnabled: Boolean = false,
    val useFallbackSimulator: Boolean = true,
    val activeScreenTitle: String = "Android Home",
    val nodeTree: List<AccessibilityNodeSummary> = emptyList(),
    val simulatorState: SimulatedDeviceState = SimulatedDeviceState(),
    val graphNodes: List<GraphNodeEntity> = emptyList(),
    val graphEdges: List<GraphEdgeEntity> = emptyList(),
    val recentTasks: List<AutomationTaskEntity> = emptyList(),
    val snapshots: List<ScreenSnapshotEntity> = emptyList(),
    val activeTaskPrompt: String = "",
    val activeBackendLabel: String = "Hybrid Ollama + Firebase AI + Loci Offline",
    val lastSyncStatus: String = "Periodic WorkManager sync active (15m)",
    val executionLogs: List<String> = emptyList(),
    val isExecutingTask: Boolean = false,
    val statusBanner: String? = null
)

class ControlRoomViewModel(application: Application) : AndroidViewModel(application) {
    private val coordinator = ControlRoomCoordinator.getInstance(application)
    val graphRepository = coordinator.graphRepository
    val simulator = coordinator.simulator
    private val settingsStore = SettingsStore(application)

    private data class EphemeralControlState(
        val forceSimulator: Boolean = false,
        val activeTaskPrompt: String = "",
        val isExecutingTask: Boolean = false,
        val statusBanner: String? = null
    )

    private val ephemeralState = MutableStateFlow(EphemeralControlState())
    private val latestPrefs = MutableStateFlow(AppPreferences())

    init {
        viewModelScope.launch {
            settingsStore.preferences.collect { prefs -> latestPrefs.value = prefs }
        }
    }

    private data class GraphBundle(
        val nodes: List<GraphNodeEntity>,
        val edges: List<GraphEdgeEntity>,
        val tasks: List<AutomationTaskEntity>,
        val snapshots: List<ScreenSnapshotEntity>
    )

    private val graphBundleFlow = combine(
        graphRepository.allNodes,
        graphRepository.allEdges,
        graphRepository.recentTasks,
        graphRepository.snapshots
    ) { nodes, edges, tasks, snapshots ->
        GraphBundle(nodes, edges, tasks, snapshots)
    }

    private data class CoordinatorRuntime(
        val logs: List<String>,
        val backendLabel: String,
        val lastSyncStatus: String
    )

    private val coordinatorRuntimeFlow = combine(
        coordinator.executionLogs,
        coordinator.activeBackendLabel,
        coordinator.lastSyncStatus
    ) { logs, backend, syncStatus ->
        CoordinatorRuntime(logs, backend, syncStatus)
    }

    val uiState: StateFlow<ControlRoomUiState> = combine(
        ControlRoomAccessibilityService.isServiceActive,
        ControlRoomAccessibilityService.activeNodeTree,
        simulator.state,
        graphBundleFlow,
        coordinatorRuntimeFlow,
        ephemeralState
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val isActive = values[0] as Boolean
        @Suppress("UNCHECKED_CAST")
        val liveNodes = values[1] as List<AccessibilityNodeSummary>
        val simState = values[2] as SimulatedDeviceState
        val graph = values[3] as GraphBundle
        val runtime = values[4] as CoordinatorRuntime
        val eph = values[5] as EphemeralControlState

        val effectiveSimulator = !isActive || eph.forceSimulator
        ControlRoomUiState(
            isAccessibilityEnabled = isActive,
            useFallbackSimulator = effectiveSimulator,
            activeScreenTitle = if (effectiveSimulator) simState.activeScreenTitle else {
                ControlRoomAccessibilityService.activePackageName.value.ifBlank { "Live Android Screen" }
            },
            nodeTree = if (effectiveSimulator) simState.nodes else liveNodes,
            simulatorState = simState,
            graphNodes = graph.nodes,
            graphEdges = graph.edges,
            recentTasks = graph.tasks,
            snapshots = graph.snapshots,
            activeTaskPrompt = eph.activeTaskPrompt,
            activeBackendLabel = runtime.backendLabel,
            lastSyncStatus = runtime.lastSyncStatus,
            executionLogs = runtime.logs,
            isExecutingTask = eph.isExecutingTask,
            statusBanner = eph.statusBanner
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ControlRoomUiState()
    )

    fun updateTaskPrompt(prompt: String) {
        ephemeralState.update { it.copy(activeTaskPrompt = prompt) }
    }

    fun toggleForceSimulator(enabled: Boolean) {
        ephemeralState.update { it.copy(forceSimulator = enabled) }
        coordinator.appendLog(
            "Switched driver mode to ${if (enabled) "Fallback Simulator" else "Live Accessibility (when granted)"}"
        )
    }

    fun executeAutomationTask(prompt: String, sourceApp: String = "ControlRoom") {
        val clean = prompt.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            ephemeralState.update { it.copy(isExecutingTask = true, activeTaskPrompt = "") }
            coordinator.executeCommand(
                prompt = clean,
                sourceApp = sourceApp,
                prefs = latestPrefs.value,
                forceSimulator = ephemeralState.value.forceSimulator
            )
            ephemeralState.update { it.copy(isExecutingTask = false) }
        }
    }

    fun triggerSimulatedNodeClick(nodeText: String) {
        simulator.clickByText(nodeText)
        coordinator.appendLog("Simulator tap: \"$nodeText\" -> ${simulator.state.value.lastGestureNote}")
    }

    fun simulatorHome() {
        simulator.resetToHome()
    }

    fun simulatorBack() {
        simulator.navigateBack()
    }

    fun addMemoryNode(label: String, category: String, properties: String = "{\"source\":\"user\"}") {
        if (label.isBlank()) return
        viewModelScope.launch {
            graphRepository.addMemoryNode(
                label = label,
                category = category,
                propertiesJson = properties
            )
            ephemeralState.update {
                it.copy(statusBanner = "Added Graphify node \"$label\" ($category)")
            }
        }
    }

    fun deleteGraphNode(nodeId: Long) {
        viewModelScope.launch {
            graphRepository.removeNodeAndEdges(nodeId)
        }
    }

    fun saveControlRoomCheckpoint() {
        viewModelScope.launch {
            graphRepository.tagCheckpointSnapshot("Checkpoint: controlroom")
            coordinator.appendLog("<<< Checkpoint \"controlroom\" persisted to Room DB.")
            DataSyncWorker.triggerImmediateSync(getApplication(), DataSyncWorker.REASON_MANUAL)
            ephemeralState.update {
                it.copy(statusBanner = "Saved Room Graphify checkpoint tagged \"controlroom\"")
            }
        }
    }

    fun syncGraphifyNow() {
        viewModelScope.launch {
            val summary = coordinator.syncGraphifyNow(DataSyncWorker.REASON_MANUAL)
            DataSyncWorker.triggerImmediateSync(getApplication(), DataSyncWorker.REASON_MANUAL)
            ephemeralState.update {
                it.copy(statusBanner = summary.toLogLine())
            }
        }
    }

    fun clearBanner() {
        ephemeralState.update { it.copy(statusBanner = null) }
    }
}
