package com.example.controlroom.domain

import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.example.controlroom.data.GraphifyRepository
import com.example.controlroom.service.AccessibilityNodeSummary
import com.example.controlroom.service.ControlRoomAccessibilityService
import com.example.controlroom.service.ControlRoomSimulator
import com.example.data.local.AppPreferences
import com.example.data.remote.GeminiFallbackClient
import com.example.data.remote.OllamaChatTurn
import com.example.data.remote.OllamaClient
import com.example.domain.HybridAiRouter
import com.example.domain.IcynigmaDefaults
import kotlinx.coroutines.flow.toList
import org.json.JSONArray
import org.json.JSONObject

enum class PlannedActionType {
    OPEN_APP,
    OPEN_SETTINGS,
    CLICK_TEXT,
    TAP_COORDS,
    TYPE_TEXT,
    SCROLL_DOWN,
    SCROLL_UP,
    PRESS_BACK,
    PRESS_HOME,
    GRAPH_REMEMBER,
    READ_SCREEN
}

data class AgentPlannedAction(
    val type: PlannedActionType,
    val target: String = "",
    val value: String = "",
    val x: Float = 540f,
    val y: Float = 960f,
    val rationale: String = ""
)

data class AgentPlanBundle(
    val engineUsed: String,
    val actions: List<AgentPlannedAction>
)

data class AgentExecutionReport(
    val taskId: Long,
    val prompt: String,
    val engineUsed: String,
    val executionMode: String,
    val status: String,
    val stepLogs: List<String>,
    val summary: String
)

class AgentActionEngine(
    private val context: Context,
    private val graphRepo: GraphifyRepository,
    private val ollamaClient: OllamaClient,
    private val geminiClient: GeminiFallbackClient,
    private val simulator: ControlRoomSimulator
) {
    suspend fun planAndExecute(
        prompt: String,
        sourceApp: String,
        prefs: AppPreferences,
        forceSimulator: Boolean = false
    ): AgentExecutionReport {
        val service = ControlRoomAccessibilityService.getInstance()
        val useLiveAccessibility = service != null && !forceSimulator
        val executionMode = if (useLiveAccessibility) "ACCESSIBILITY" else "SIMULATOR"

        val taskId = graphRepo.createTask(
            prompt = prompt,
            sourceApp = sourceApp,
            executionMode = executionMode
        )

        val currentNodes = if (useLiveAccessibility) {
            ControlRoomAccessibilityService.activeNodeTree.value
        } else {
            simulator.state.value.nodes
        }
        val graphContext = graphRepo.buildGraphContextSummary(prompt)

        val plan = generateActionPlan(
            prompt = prompt,
            visibleNodes = currentNodes,
            graphContext = graphContext,
            prefs = prefs
        )

        val logs = mutableListOf<String>()
        var anySuccess = false

        for ((idx, action) in plan.actions.withIndex()) {
            val stepNum = idx + 1
            val ok = executeSingleAction(
                action = action,
                service = if (useLiveAccessibility) service else null,
                launchSystemIntents = useLiveAccessibility
            )
            if (ok) anySuccess = true
            val outcomeLabel = if (ok) "OK" else "NO_MATCH"
            logs.add(
                "Step $stepNum [${action.type.name}] target='${action.target}' value='${action.value}' -> $outcomeLabel (${action.rationale})"
            )
        }

        val finalNodes = if (useLiveAccessibility) {
            ControlRoomAccessibilityService.activeNodeTree.value
        } else {
            simulator.state.value.nodes
        }
        val finalScreenLabel = if (useLiveAccessibility) {
            ControlRoomAccessibilityService.activePackageName.value.ifBlank { "Live Android Screen" }
        } else {
            simulator.state.value.activeScreenTitle
        }
        val nodesSummaryJson = JSONArray(
            finalNodes.take(20).map { node ->
                JSONObject()
                    .put("cls", node.className)
                    .put("text", node.text)
                    .put("clickable", node.isClickable)
            }
        ).toString()

        graphRepo.recordScreenSnapshot(
            screenTitle = finalScreenLabel,
            packageName = if (useLiveAccessibility) ControlRoomAccessibilityService.activePackageName.value else simulator.state.value.activePackage,
            nodesSummaryJson = nodesSummaryJson,
            nodeCount = finalNodes.size,
            captureSource = if (useLiveAccessibility) "LIVE_SERVICE" else "SIMULATOR"
        )

        val status = when {
            anySuccess && useLiveAccessibility -> "SUCCEEDED"
            anySuccess -> "SIMULATED"
            else -> "FAILED"
        }
        val summary = buildString {
            append("Mode: $executionMode • Planner: ${plan.engineUsed} • Screen: $finalScreenLabel. ")
            append(
                if (useLiveAccessibility) {
                    "Dispatched ${plan.actions.size} step(s) to live Android Accessibility Service."
                } else {
                    "Executed ${plan.actions.size} step(s) in ControlRoom Fallback Simulator (${simulator.state.value.lastGestureNote})."
                }
            )
        }

        graphRepo.completeTask(
            taskId = taskId,
            prompt = prompt,
            sourceApp = sourceApp,
            routingEngine = plan.engineUsed,
            executionMode = executionMode,
            status = status,
            steps = logs,
            summary = summary,
            targetScreenLabel = finalScreenLabel
        )

        return AgentExecutionReport(
            taskId = taskId,
            prompt = prompt,
            engineUsed = plan.engineUsed,
            executionMode = executionMode,
            status = status,
            stepLogs = logs,
            summary = summary
        )
    }

    suspend fun generateActionPlan(
        prompt: String,
        visibleNodes: List<AccessibilityNodeSummary>,
        graphContext: String,
        prefs: AppPreferences
    ): AgentPlanBundle {
        val isOnline = HybridAiRouter.isInternetAvailable(context)
        val systemInstruction = buildPlannerSystemPrompt(visibleNodes, graphContext)

        // 1. Try local/LAN/Cloud Ollama (inomokgoko/* first, zero-URL discovery)
        val discovery = runCatching {
            ollamaClient.resolveEndpointAndFetchTags(
                context = context,
                customOverrideUrl = prefs.ollamaBaseUrl,
                autoConnectEnabled = prefs.ollamaAutoConnect,
                allowCloudEndpoints = isOnline
            )
        }.getOrNull()

        val endpoint = discovery?.endpoint
        if (endpoint != null) {
            val preferredModel = discovery.models.firstOrNull {
                it.name.equals(IcynigmaDefaults.DEFAULT_PRIMARY_MODEL, true)
            }?.name ?: discovery.models.firstOrNull()?.name ?: IcynigmaDefaults.DEFAULT_FALLBACK_OLLAMA_MODEL

            val ollamaJson = runCatching {
                ollamaClient.streamChat(
                    baseUrl = endpoint.baseUrl,
                    model = preferredModel,
                    turns = listOf(
                        OllamaChatTurn("system", systemInstruction),
                        OllamaChatTurn("user", prompt)
                    ),
                    temperature = 0.2f,
                    numCtx = 4096,
                    repeatPenalty = 1.1f,
                    bearerToken = endpoint.bearerToken
                ).toList().joinToString("")
            }.getOrNull()

            if (!ollamaJson.isNullOrBlank()) {
                val parsed = parseActionsJson(ollamaJson)
                if (parsed.isNotEmpty()) {
                    return AgentPlanBundle(
                        engineUsed = "Ollama ($preferredModel)",
                        actions = parsed
                    )
                }
            }
        }

        // 2. Try Firebase AI Logic Gemini fallback if enabled and online
        if (isOnline && prefs.geminiFallbackEnabled) {
            var activeModel = IcynigmaDefaults.DEFAULT_FAST_GEMINI_MODEL
            val geminiJson = runCatching {
                geminiClient.streamGenerate(
                    systemPrompt = systemInstruction,
                    historyTurns = emptyList(),
                    userPrompt = prompt,
                    preferredModelName = activeModel,
                    onModelSwitched = { switched -> activeModel = switched }
                ).toList().joinToString("")
            }.getOrNull()

            if (!geminiJson.isNullOrBlank()) {
                val parsed = parseActionsJson(geminiJson)
                if (parsed.isNotEmpty()) {
                    return AgentPlanBundle(
                        engineUsed = "Firebase AI ($activeModel)",
                        actions = parsed
                    )
                }
            }
        }

        // 3. Deterministic Loci Offline Planner (always succeeds locally)
        return AgentPlanBundle(
            engineUsed = "Loci Offline Planner (${IcynigmaDefaults.DEFAULT_PRIMARY_MODEL})",
            actions = buildDeterministicOfflinePlan(prompt)
        )
    }

    private suspend fun executeSingleAction(
        action: AgentPlannedAction,
        service: ControlRoomAccessibilityService?,
        launchSystemIntents: Boolean
    ): Boolean {
        return when (action.type) {
            PlannedActionType.OPEN_SETTINGS -> {
                if (launchSystemIntents) {
                    val intentAction = when {
                        action.target.contains("wifi", true) || action.target.contains("wi-fi", true) ->
                            Settings.ACTION_WIFI_SETTINGS
                        action.target.contains("bluetooth", true) ->
                            Settings.ACTION_BLUETOOTH_SETTINGS
                        action.target.contains("accessibility", true) ->
                            Settings.ACTION_ACCESSIBILITY_SETTINGS
                        else -> Settings.ACTION_SETTINGS
                    }
                    runCatching {
                        val intent = Intent(intentAction).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(intent)
                        true
                    }.getOrDefault(false)
                } else {
                    simulator.openApp(action.target.ifBlank { "Settings" })
                }
            }
            PlannedActionType.OPEN_APP -> {
                if (launchSystemIntents) {
                    val launched = launchAppByName(action.target)
                    launched || service?.clickNodeByText(action.target) == true
                } else {
                    simulator.openApp(action.target)
                }
            }
            PlannedActionType.CLICK_TEXT -> {
                service?.clickNodeByText(action.target) ?: simulator.clickByText(action.target)
            }
            PlannedActionType.TAP_COORDS -> {
                service?.simulateTap(action.x, action.y) ?: simulator.tapCoordinates(action.x, action.y)
            }
            PlannedActionType.TYPE_TEXT -> {
                service?.setTextOnFocusedOrMatching(action.target, action.value)
                    ?: simulator.typeText(action.value.ifBlank { action.target })
            }
            PlannedActionType.SCROLL_DOWN -> {
                service?.scrollScreen(forward = true) ?: simulator.scroll(forward = true)
            }
            PlannedActionType.SCROLL_UP -> {
                service?.scrollScreen(forward = false) ?: simulator.scroll(forward = false)
            }
            PlannedActionType.PRESS_BACK -> {
                service?.navigateBack() ?: run {
                    simulator.navigateBack()
                    true
                }
            }
            PlannedActionType.PRESS_HOME -> {
                service?.navigateHome() ?: run {
                    simulator.resetToHome()
                    true
                }
            }
            PlannedActionType.GRAPH_REMEMBER -> {
                graphRepo.addMemoryNode(
                    label = action.target.ifBlank { "Agent Observation" },
                    category = "FACT",
                    propertiesJson = JSONObject().put("note", action.value).toString()
                )
                true
            }
            PlannedActionType.READ_SCREEN -> true
        }
    }

    private fun launchAppByName(query: String): Boolean {
        val clean = query.trim().lowercase()
        if (clean.isBlank()) return false
        val pm = context.packageManager
        val launchIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val candidates = pm.queryIntentActivities(launchIntent, 0)
        val match = candidates.firstOrNull { info ->
            val label = info.loadLabel(pm).toString().lowercase()
            val pkg = info.activityInfo.packageName.lowercase()
            label.contains(clean) || pkg.contains(clean)
        } ?: return false
        val intent = pm.getLaunchIntentForPackage(match.activityInfo.packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return true
    }

    private fun buildPlannerSystemPrompt(
        nodes: List<AccessibilityNodeSummary>,
        graphContext: String
    ): String = buildString {
        appendLine("You are ControlRoom (Open-Jarvis Android Automation Agent).")
        appendLine("Return ONLY a JSON array of action objects with keys: type, target, value, x, y, rationale.")
        appendLine("Allowed types: OPEN_SETTINGS, OPEN_APP, CLICK_TEXT, TAP_COORDS, TYPE_TEXT, SCROLL_DOWN, SCROLL_UP, PRESS_BACK, PRESS_HOME, GRAPH_REMEMBER, READ_SCREEN.")
        appendLine("Graphify Memory Context:")
        appendLine(graphContext)
        appendLine("Current Screen Nodes (${nodes.size}):")
        nodes.take(16).forEach { n ->
            appendLine("- [${n.className}] text='${n.text}' clickable=${n.isClickable} bounds=${n.bounds}")
        }
    }

    companion object {
        fun parseActionsJson(rawResponse: String): List<AgentPlannedAction> {
            val cleaned = rawResponse.trim()
            val start = cleaned.indexOf('[')
            val end = cleaned.lastIndexOf(']')
            if (start < 0 || end <= start) return emptyList()
            val slice = cleaned.substring(start, end + 1)
            return runCatching {
                val array = JSONArray(slice)
                val out = mutableListOf<AgentPlannedAction>()
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val rawType = obj.optString("type").trim().uppercase()
                    val parsedType = PlannedActionType.entries.firstOrNull { it.name == rawType } ?: continue
                    out.add(
                        AgentPlannedAction(
                            type = parsedType,
                            target = obj.optString("target"),
                            value = obj.optString("value"),
                            x = obj.optDouble("x", 540.0).toFloat(),
                            y = obj.optDouble("y", 960.0).toFloat(),
                            rationale = obj.optString("rationale", "Planned by LLM")
                        )
                    )
                }
                out
            }.getOrDefault(emptyList())
        }

        fun buildDeterministicOfflinePlan(prompt: String): List<AgentPlannedAction> {
            val p = prompt.trim()
            val lower = p.lowercase()
            return when {
                lower.contains("wi-fi") || lower.contains("wifi") -> listOf(
                    AgentPlannedAction(PlannedActionType.OPEN_SETTINGS, target = "wifi", rationale = "Open Wi-Fi / Network panel"),
                    AgentPlannedAction(PlannedActionType.CLICK_TEXT, target = "Wi-Fi", rationale = "Interact with Wi-Fi control")
                )
                lower.contains("bluetooth") -> listOf(
                    AgentPlannedAction(PlannedActionType.OPEN_SETTINGS, target = "bluetooth", rationale = "Open Connected Devices"),
                    AgentPlannedAction(PlannedActionType.CLICK_TEXT, target = "Bluetooth", rationale = "Toggle or inspect Bluetooth")
                )
                lower.contains("setting") && !lower.contains("click") -> listOf(
                    AgentPlannedAction(PlannedActionType.OPEN_SETTINGS, target = "settings", rationale = "Open Android System Settings")
                )
                lower.startsWith("click ") || lower.startsWith("tap ") -> {
                    val target = p.substringAfter(' ', "").trim()
                    listOf(AgentPlannedAction(PlannedActionType.CLICK_TEXT, target = target, rationale = "Click matching UI element"))
                }
                lower.startsWith("open ") -> {
                    val target = p.substringAfter(' ', "").trim()
                    listOf(AgentPlannedAction(PlannedActionType.OPEN_APP, target = target, rationale = "Launch requested app or panel"))
                }
                lower.startsWith("type ") || lower.startsWith("search ") -> {
                    val text = p.substringAfter(' ', "").trim()
                    listOf(AgentPlannedAction(PlannedActionType.TYPE_TEXT, target = "search", value = text, rationale = "Enter text into editable field"))
                }
                lower.contains("scroll down") || lower == "scroll" -> listOf(
                    AgentPlannedAction(PlannedActionType.SCROLL_DOWN, rationale = "Scroll viewport forward")
                )
                lower.contains("scroll up") -> listOf(
                    AgentPlannedAction(PlannedActionType.SCROLL_UP, rationale = "Scroll viewport backward")
                )
                lower == "back" || lower.contains("go back") -> listOf(
                    AgentPlannedAction(PlannedActionType.PRESS_BACK, rationale = "Trigger global Back action")
                )
                lower == "home" || lower.contains("go home") -> listOf(
                    AgentPlannedAction(PlannedActionType.PRESS_HOME, rationale = "Return to Home launcher")
                )
                lower.startsWith("remember ") -> {
                    val fact = p.substringAfter(' ', "").trim()
                    listOf(AgentPlannedAction(PlannedActionType.GRAPH_REMEMBER, target = fact.take(40), value = fact, rationale = "Store fact into Graphify Room DB"))
                }
                else -> listOf(
                    AgentPlannedAction(PlannedActionType.READ_SCREEN, rationale = "Inspect active UI node tree"),
                    AgentPlannedAction(PlannedActionType.GRAPH_REMEMBER, target = p.take(40), value = p, rationale = "Persist automation intent to Graphify")
                )
            }
        }
    }
}
