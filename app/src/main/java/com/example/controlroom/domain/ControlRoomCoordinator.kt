package com.example.controlroom.domain

import android.content.Context
import com.example.controlroom.data.ControlRoomGraphDatabase
import com.example.controlroom.data.GraphifyRepository
import com.example.controlroom.service.ControlRoomSimulator
import com.example.data.local.AppPreferences
import com.example.data.local.IcynigmaDatabase
import com.example.data.remote.GeminiFallbackClient
import com.example.data.remote.OllamaClient
import com.example.sync.DataSyncWorker
import com.example.sync.GraphifyDataSynchronizer
import com.example.sync.GraphifySyncSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Shared coordinator bridging Icynigma.ai (Chat/Live /control commands) and the ControlRoom side module
 * over the same Room Graphify database and Accessibility / Fallback Simulator instance.
 */
class ControlRoomCoordinator private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val graphDb = ControlRoomGraphDatabase.getInstance(appContext)
    val graphRepository = GraphifyRepository(graphDb.graphifyDao())
    val simulator = ControlRoomSimulator()
    private val actionEngine = AgentActionEngine(
        context = appContext,
        graphRepo = graphRepository,
        ollamaClient = OllamaClient(),
        geminiClient = GeminiFallbackClient(),
        simulator = simulator
    )

    private val _executionLogs = MutableStateFlow(
        listOf(
            "ControlRoom (open-jarvis) initialized with Room Graphify DB.",
            "Guided Accessibility ready — Fallback Simulator active until permission granted."
        )
    )
    val executionLogs: StateFlow<List<String>> = _executionLogs.asStateFlow()

    private val _activeBackendLabel = MutableStateFlow("Hybrid Ollama + Firebase AI + Loci Offline")
    val activeBackendLabel: StateFlow<String> = _activeBackendLabel.asStateFlow()

    private val _lastSyncStatus = MutableStateFlow("Periodic WorkManager sync active (15m)")
    val lastSyncStatus: StateFlow<String> = _lastSyncStatus.asStateFlow()

    suspend fun executeCommand(
        prompt: String,
        sourceApp: String,
        prefs: AppPreferences,
        forceSimulator: Boolean = false
    ): AgentExecutionReport {
        appendLog(">>> [$sourceApp] Command: \"$prompt\"")
        val report = actionEngine.planAndExecute(
            prompt = prompt,
            sourceApp = sourceApp,
            prefs = prefs,
            forceSimulator = forceSimulator
        )
        _activeBackendLabel.value = report.engineUsed
        report.stepLogs.forEach { appendLog(it) }
        appendLog("<<< [${report.status}] ${report.summary}")
        DataSyncWorker.triggerImmediateSync(appContext, DataSyncWorker.REASON_TASK_COMPLETE)
        return report
    }

    suspend fun syncGraphifyNow(reason: String = DataSyncWorker.REASON_MANUAL): GraphifySyncSummary {
        val summary = GraphifyDataSynchronizer(
            icynigmaDb = IcynigmaDatabase.getInstance(appContext),
            controlRoomDb = graphDb
        ).synchronize(reason = reason)
        recordSyncSummary(summary)
        return summary
    }

    fun recordSyncSummary(summary: GraphifySyncSummary) {
        val line = summary.toLogLine()
        _lastSyncStatus.value = line
        appendLog(line)
    }

    fun appendLog(line: String) {
        _executionLogs.update { (it + line).takeLast(40) }
    }

    companion object {
        @Volatile
        private var INSTANCE: ControlRoomCoordinator? = null

        fun getInstance(context: Context): ControlRoomCoordinator {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: ControlRoomCoordinator(context).also { INSTANCE = it }
            }
        }
    }
}
