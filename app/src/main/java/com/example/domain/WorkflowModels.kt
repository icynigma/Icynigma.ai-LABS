package com.example.domain

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class WorkflowNodeType(val label: String, val shortCode: String) {
    TRIGGER("Trigger / Input", "TRG"),
    AI_AGENT("AI Agent", "AI"),
    TOOL_EVENT("Tool Event", "TOOL"),
    MCP_CONNECTOR("MCP Connector", "MCP"),
    CONDITION("Condition", "IF"),
    OUTPUT("Output / Notify", "OUT");

    companion object {
        fun fromNameOrDefault(raw: String): WorkflowNodeType =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: AI_AGENT
    }
}

enum class WorkflowToolAction(val label: String) {
    WEB_SEARCH("Web Search"),
    READ_WEBPAGE("Read Webpage"),
    SAVE_MEMORY("Save to Memory Vault"),
    PLAY_SFX("Play Sound Alert"),
    SPEAK_TTS("Speak via Voice (TTS)");

    companion object {
        fun fromNameOrDefault(raw: String): WorkflowToolAction =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: WEB_SEARCH
    }
}

enum class ConditionOperator(val label: String) {
    CONTAINS("Contains"),
    EQUALS("Equals"),
    REGEX("Matches Regex"),
    NOT_EMPTY("Is Not Empty");

    companion object {
        fun fromNameOrDefault(raw: String): ConditionOperator =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: CONTAINS
    }
}

enum class WorkflowNodeRunStatus(val label: String) {
    IDLE("Idle"),
    RUNNING("Running"),
    SUCCESS("Success"),
    SKIPPED("Skipped"),
    ERROR("Error")
}

data class WorkflowNodeConfig(
    val promptTemplate: String = "{{input}}",
    val personaId: String = "auto",
    val modelOverride: String = "",
    val toolAction: WorkflowToolAction = WorkflowToolAction.WEB_SEARCH,
    val connectorId: Long? = null,
    val connectorNameHint: String = "",
    val mcpToolName: String = "query",
    val conditionOperator: ConditionOperator = ConditionOperator.CONTAINS,
    val conditionValue: String = "",
    val memoryTitle: String = "Workflow Output",
    val memoryCategory: String = "Workflow",
    val sendToChat: Boolean = false,
    val speakOutput: Boolean = false
)

data class WorkflowNode(
    val id: String = "n_${UUID.randomUUID().toString().take(8)}",
    val type: WorkflowNodeType,
    val title: String,
    val x: Float = 80f,
    val y: Float = 80f,
    val config: WorkflowNodeConfig = WorkflowNodeConfig()
) {
    val outputPorts: List<String>
        get() = when (type) {
            WorkflowNodeType.CONDITION -> listOf("true", "false")
            WorkflowNodeType.OUTPUT -> emptyList()
            else -> listOf("out")
        }

    val acceptsInput: Boolean
        get() = type != WorkflowNodeType.TRIGGER
}

data class WorkflowEdge(
    val id: String = "e_${UUID.randomUUID().toString().take(8)}",
    val sourceNodeId: String,
    val sourcePort: String = "out",
    val targetNodeId: String,
    val targetPort: String = "in"
)

data class WorkflowViewport(
    val panX: Float = 0f,
    val panY: Float = 0f,
    val zoom: Float = 1.0f
)

data class WorkflowDefinition(
    val id: String = "wf_${UUID.randomUUID().toString().take(8)}",
    val name: String,
    val description: String = "",
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val nodes: List<WorkflowNode> = emptyList(),
    val edges: List<WorkflowEdge> = emptyList(),
    val viewport: WorkflowViewport = WorkflowViewport(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

data class WorkflowNodeResult(
    val nodeId: String,
    val status: WorkflowNodeRunStatus = WorkflowNodeRunStatus.IDLE,
    val outputText: String = "",
    val errorMessage: String? = null,
    val durationMs: Long = 0L,
    val timestampMs: Long = 0L
)

data class WorkflowRunState(
    val workflowId: String? = null,
    val isRunning: Boolean = false,
    val activeNodeId: String? = null,
    val inputText: String = "",
    val nodeResults: Map<String, WorkflowNodeResult> = emptyMap(),
    val finalOutput: String = "",
    val summaryError: String? = null,
    val announcementText: String = "",
    val lastCompletedAtMs: Long? = null
)

data class WorkflowValidationResult(
    val isValid: Boolean,
    val errors: List<String> = emptyList(),
    val warnings: List<String> = emptyList(),
    val orderedNodeIds: List<String> = emptyList()
)

data class WorkflowImportResult(
    val workflow: WorkflowDefinition?,
    val missingConnectorHints: List<String> = emptyList(),
    val error: String? = null
)

object WorkflowTemplates {
    fun all(): List<WorkflowDefinition> = listOf(
        researchAndSaveTemplate(),
        docsToCodeTemplate(),
        keywordTriageTemplate()
    )

    fun researchAndSaveTemplate(): WorkflowDefinition {
        val now = System.currentTimeMillis()
        val nTrigger = WorkflowNode(
            id = "trigger_1",
            type = WorkflowNodeType.TRIGGER,
            title = "Topic Input",
            x = 40f,
            y = 140f,
            config = WorkflowNodeConfig(promptTemplate = "Latest breakthroughs in local mobile AI inference")
        )
        val nSearch = WorkflowNode(
            id = "tool_search",
            type = WorkflowNodeType.TOOL_EVENT,
            title = "Web Search",
            x = 300f,
            y = 60f,
            config = WorkflowNodeConfig(
                toolAction = WorkflowToolAction.WEB_SEARCH,
                promptTemplate = "{{input}}"
            )
        )
        val nAgent = WorkflowNode(
            id = "agent_synth",
            type = WorkflowNodeType.AI_AGENT,
            title = "Strategist Summary",
            x = 560f,
            y = 140f,
            config = WorkflowNodeConfig(
                personaId = "oracle",
                promptTemplate = "Synthesize 3 concise takeaways from these findings about {{input}}:\n\n{{tool_search.output}}"
            )
        )
        val nSave = WorkflowNode(
            id = "tool_save",
            type = WorkflowNodeType.TOOL_EVENT,
            title = "Save to Vault",
            x = 820f,
            y = 60f,
            config = WorkflowNodeConfig(
                toolAction = WorkflowToolAction.SAVE_MEMORY,
                memoryTitle = "Research: {{input}}",
                memoryCategory = "Research",
                promptTemplate = "{{agent_synth.output}}"
            )
        )
        val nOut = WorkflowNode(
            id = "out_final",
            type = WorkflowNodeType.OUTPUT,
            title = "Final Brief",
            x = 820f,
            y = 240f,
            config = WorkflowNodeConfig(promptTemplate = "{{agent_synth.output}}", sendToChat = false)
        )
        return WorkflowDefinition(
            id = "tpl_research_vault",
            name = "Research → Synthesize → Vault",
            description = "Searches the web, asks Strategist to summarize, saves findings to Memory Vault, and outputs the brief.",
            nodes = listOf(nTrigger, nSearch, nAgent, nSave, nOut),
            edges = listOf(
                WorkflowEdge("e1", nTrigger.id, "out", nSearch.id, "in"),
                WorkflowEdge("e2", nSearch.id, "out", nAgent.id, "in"),
                WorkflowEdge("e3", nAgent.id, "out", nSave.id, "in"),
                WorkflowEdge("e4", nAgent.id, "out", nOut.id, "in")
            ),
            updatedAt = now
        )
    }

    fun docsToCodeTemplate(): WorkflowDefinition {
        val now = System.currentTimeMillis()
        val nTrigger = WorkflowNode(
            id = "trigger_docs",
            type = WorkflowNodeType.TRIGGER,
            title = "Task Request",
            x = 40f,
            y = 140f,
            config = WorkflowNodeConfig(promptTemplate = "Jetpack Compose accessible custom Canvas node semantics")
        )
        val nMcp = WorkflowNode(
            id = "mcp_docs",
            type = WorkflowNodeType.MCP_CONNECTOR,
            title = "MCP Docs Lookup",
            x = 300f,
            y = 140f,
            config = WorkflowNodeConfig(
                connectorNameHint = "Context7 Docs MCP",
                mcpToolName = "query",
                promptTemplate = "{{input}}"
            )
        )
        val nAgent = WorkflowNode(
            id = "agent_builder",
            type = WorkflowNodeType.AI_AGENT,
            title = "Builder Draft",
            x = 560f,
            y = 140f,
            config = WorkflowNodeConfig(
                personaId = "forge",
                promptTemplate = "Draft a concise, accessible Kotlin solution for:\n{{input}}\n\nContext:\n{{mcp_docs.output}}"
            )
        )
        val nOut = WorkflowNode(
            id = "out_code",
            type = WorkflowNodeType.OUTPUT,
            title = "Code Result",
            x = 820f,
            y = 140f,
            config = WorkflowNodeConfig(promptTemplate = "{{agent_builder.output}}")
        )
        return WorkflowDefinition(
            id = "tpl_docs_code",
            name = "MCP Docs → Code Draft",
            description = "Queries an MCP connector (rebind in inspector if needed) and chains Builder to draft code.",
            nodes = listOf(nTrigger, nMcp, nAgent, nOut),
            edges = listOf(
                WorkflowEdge("e1", nTrigger.id, "out", nMcp.id, "in"),
                WorkflowEdge("e2", nMcp.id, "out", nAgent.id, "in"),
                WorkflowEdge("e3", nAgent.id, "out", nOut.id, "in")
            ),
            updatedAt = now
        )
    }

    fun keywordTriageTemplate(): WorkflowDefinition {
        val now = System.currentTimeMillis()
        val nTrigger = WorkflowNode(
            id = "trigger_triage",
            type = WorkflowNodeType.TRIGGER,
            title = "Message Input",
            x = 40f,
            y = 160f,
            config = WorkflowNodeConfig(promptTemplate = "URGENT: Release checklist check for v1.2")
        )
        val nCond = WorkflowNode(
            id = "cond_urgent",
            type = WorkflowNodeType.CONDITION,
            title = "Contains Urgent?",
            x = 300f,
            y = 160f,
            config = WorkflowNodeConfig(
                conditionOperator = ConditionOperator.CONTAINS,
                conditionValue = "urgent",
                promptTemplate = "{{input}}"
            )
        )
        val nTrue = WorkflowNode(
            id = "tool_alert",
            type = WorkflowNodeType.TOOL_EVENT,
            title = "Priority Chime",
            x = 560f,
            y = 60f,
            config = WorkflowNodeConfig(
                toolAction = WorkflowToolAction.PLAY_SFX,
                promptTemplate = "Priority alert triggered for: {{input}}"
            )
        )
        val nFalse = WorkflowNode(
            id = "agent_calm",
            type = WorkflowNodeType.AI_AGENT,
            title = "Calm Summary",
            x = 560f,
            y = 260f,
            config = WorkflowNodeConfig(
                personaId = "rogue",
                promptTemplate = "Write a brief, friendly summary of: {{input}}"
            )
        )
        val nOut = WorkflowNode(
            id = "out_triage",
            type = WorkflowNodeType.OUTPUT,
            title = "Triage Result",
            x = 820f,
            y = 160f,
            config = WorkflowNodeConfig(promptTemplate = "{{last.output}}")
        )
        return WorkflowDefinition(
            id = "tpl_keyword_triage",
            name = "Conditional Triage Branch",
            description = "Routes urgent inputs down the True branch (sound chime) and routine inputs down the False branch (AI summary).",
            nodes = listOf(nTrigger, nCond, nTrue, nFalse, nOut),
            edges = listOf(
                WorkflowEdge("e1", nTrigger.id, "out", nCond.id, "in"),
                WorkflowEdge("e2", nCond.id, "true", nTrue.id, "in"),
                WorkflowEdge("e3", nCond.id, "false", nFalse.id, "in"),
                WorkflowEdge("e4", nTrue.id, "out", nOut.id, "in"),
                WorkflowEdge("e5", nFalse.id, "out", nOut.id, "in")
            ),
            updatedAt = now
        )
    }
}

object WorkflowCodec {
    private const val SECRET_KEY_PATTERN = "(?i)(api[_-]?key|token|secret|password|authorization)"

    fun suggestedFileName(workflow: WorkflowDefinition): String {
        val slug = workflow.name.lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .ifBlank { "workflow" }
            .take(40)
        return "$slug.icynigma-workflow.json"
    }

    fun encodeList(workflows: List<WorkflowDefinition>): String {
        val arr = JSONArray()
        workflows.forEach { arr.put(encodeWorkflowObject(it)) }
        return arr.toString()
    }

    fun decodeList(rawJson: String): List<WorkflowDefinition> {
        if (rawJson.isBlank() || rawJson == "[]") return emptyList()
        return runCatching {
            val arr = JSONArray(rawJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    parseWorkflowObject(obj)?.let { add(it) }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun exportSingleJson(workflow: WorkflowDefinition): String {
        return encodeWorkflowObject(workflow).toString(2)
    }

    fun importSingleJson(
        rawJson: String,
        existingWorkflowIds: Set<String> = emptySet(),
        knownConnectorIds: Map<Long, String> = emptyMap()
    ): WorkflowImportResult {
        return runCatching {
            val trimmed = rawJson.trim()
            if (!trimmed.startsWith("{")) {
                return WorkflowImportResult(null, error = "File must contain a JSON workflow object.")
            }
            val obj = JSONObject(trimmed)
            val parsed = parseWorkflowObject(obj)
                ?: return WorkflowImportResult(null, error = "Invalid workflow schema or missing name/nodes.")

            val safeId = if (parsed.id in existingWorkflowIds) {
                "wf_${UUID.randomUUID().toString().take(8)}"
            } else {
                parsed.id
            }

            val missingHints = mutableListOf<String>()
            val normalizedNodes = parsed.nodes.map { node ->
                if (node.type == WorkflowNodeType.MCP_CONNECTOR) {
                    val cId = node.config.connectorId
                    val exists = cId != null && knownConnectorIds.containsKey(cId)
                    if (!exists) {
                        val matchByName = knownConnectorIds.entries.firstOrNull {
                            node.config.connectorNameHint.isNotBlank() &&
                                it.value.equals(node.config.connectorNameHint, ignoreCase = true)
                        }
                        if (matchByName != null) {
                            node.copy(config = node.config.copy(connectorId = matchByName.key))
                        } else {
                            val hint = node.config.connectorNameHint.ifBlank { node.title }
                            missingHints.add(hint)
                            node.copy(config = node.config.copy(connectorId = null, connectorNameHint = hint))
                        }
                    } else {
                        node
                    }
                } else {
                    node
                }
            }

            WorkflowImportResult(
                workflow = parsed.copy(
                    id = safeId,
                    schemaVersion = WorkflowDefinition.CURRENT_SCHEMA_VERSION,
                    nodes = normalizedNodes,
                    updatedAt = System.currentTimeMillis()
                ),
                missingConnectorHints = missingHints.distinct()
            )
        }.getOrElse { err ->
            WorkflowImportResult(null, error = "Could not parse workflow JSON: ${err.message ?: "unknown error"}")
        }
    }

    private fun encodeWorkflowObject(wf: WorkflowDefinition): JSONObject {
        val nodesArr = JSONArray()
        wf.nodes.forEach { n ->
            val cfg = JSONObject()
                .put("promptTemplate", redactInlineSecrets(n.config.promptTemplate))
                .put("personaId", n.config.personaId)
                .put("modelOverride", n.config.modelOverride)
                .put("toolAction", n.config.toolAction.name)
                .put("connectorId", n.config.connectorId ?: JSONObject.NULL)
                .put("connectorNameHint", n.config.connectorNameHint)
                .put("mcpToolName", n.config.mcpToolName)
                .put("conditionOperator", n.config.conditionOperator.name)
                .put("conditionValue", n.config.conditionValue)
                .put("memoryTitle", n.config.memoryTitle)
                .put("memoryCategory", n.config.memoryCategory)
                .put("sendToChat", n.config.sendToChat)
                .put("speakOutput", n.config.speakOutput)
            nodesArr.put(
                JSONObject()
                    .put("id", n.id)
                    .put("type", n.type.name)
                    .put("title", n.title.take(60))
                    .put("x", n.x.toDouble())
                    .put("y", n.y.toDouble())
                    .put("config", cfg)
            )
        }
        val edgesArr = JSONArray()
        wf.edges.forEach { e ->
            edgesArr.put(
                JSONObject()
                    .put("id", e.id)
                    .put("sourceNodeId", e.sourceNodeId)
                    .put("sourcePort", e.sourcePort)
                    .put("targetNodeId", e.targetNodeId)
                    .put("targetPort", e.targetPort)
            )
        }
        return JSONObject()
            .put("id", wf.id)
            .put("name", wf.name.take(80))
            .put("description", wf.description.take(240))
            .put("schemaVersion", WorkflowDefinition.CURRENT_SCHEMA_VERSION)
            .put("nodes", nodesArr)
            .put("edges", edgesArr)
            .put(
                "viewport",
                JSONObject()
                    .put("panX", wf.viewport.panX.toDouble())
                    .put("panY", wf.viewport.panY.toDouble())
                    .put("zoom", wf.viewport.zoom.coerceIn(0.5f, 2.0f).toDouble())
            )
            .put("updatedAt", wf.updatedAt)
    }

    private fun parseWorkflowObject(obj: JSONObject): WorkflowDefinition? {
        val name = obj.optString("name").trim()
        val id = obj.optString("id").trim().ifBlank { "wf_${UUID.randomUUID().toString().take(8)}" }
        if (name.isEmpty()) return null

        val nodesArr = obj.optJSONArray("nodes") ?: JSONArray()
        val nodes = buildList {
            for (i in 0 until nodesArr.length()) {
                val nObj = nodesArr.optJSONObject(i) ?: continue
                val nId = nObj.optString("id").trim().ifBlank { "n_${UUID.randomUUID().toString().take(8)}" }
                val type = WorkflowNodeType.fromNameOrDefault(nObj.optString("type"))
                val cfgObj = nObj.optJSONObject("config") ?: JSONObject()
                val rawConnectorId = if (cfgObj.isNull("connectorId")) null else cfgObj.optLong("connectorId")
                val cfg = WorkflowNodeConfig(
                    promptTemplate = cfgObj.optString("promptTemplate", "{{input}}").take(4000),
                    personaId = cfgObj.optString("personaId", "auto").take(64),
                    modelOverride = cfgObj.optString("modelOverride", "").take(128),
                    toolAction = WorkflowToolAction.fromNameOrDefault(cfgObj.optString("toolAction")),
                    connectorId = rawConnectorId?.takeIf { it > 0L },
                    connectorNameHint = cfgObj.optString("connectorNameHint", "").take(80),
                    mcpToolName = cfgObj.optString("mcpToolName", "query").take(64),
                    conditionOperator = ConditionOperator.fromNameOrDefault(cfgObj.optString("conditionOperator")),
                    conditionValue = cfgObj.optString("conditionValue", "").take(500),
                    memoryTitle = cfgObj.optString("memoryTitle", "Workflow Output").take(120),
                    memoryCategory = cfgObj.optString("memoryCategory", "Workflow").take(40),
                    sendToChat = cfgObj.optBoolean("sendToChat", false),
                    speakOutput = cfgObj.optBoolean("speakOutput", false)
                )
                add(
                    WorkflowNode(
                        id = nId,
                        type = type,
                        title = nObj.optString("title", type.label).trim().take(60).ifBlank { type.label },
                        x = nObj.optDouble("x", 40.0).toFloat(),
                        y = nObj.optDouble("y", 40.0).toFloat(),
                        config = cfg
                    )
                )
            }
        }
        val validNodeIds = nodes.map { it.id }.toSet()
        val edgesArr = obj.optJSONArray("edges") ?: JSONArray()
        val edges = buildList {
            for (i in 0 until edgesArr.length()) {
                val eObj = edgesArr.optJSONObject(i) ?: continue
                val src = eObj.optString("sourceNodeId").trim()
                val dst = eObj.optString("targetNodeId").trim()
                if (src !in validNodeIds || dst !in validNodeIds || src == dst) continue
                add(
                    WorkflowEdge(
                        id = eObj.optString("id").trim().ifBlank { "e_${UUID.randomUUID().toString().take(8)}" },
                        sourceNodeId = src,
                        sourcePort = eObj.optString("sourcePort", "out").trim().ifBlank { "out" },
                        targetNodeId = dst,
                        targetPort = eObj.optString("targetPort", "in").trim().ifBlank { "in" }
                    )
                )
            }
        }
        val vpObj = obj.optJSONObject("viewport")
        val viewport = WorkflowViewport(
            panX = vpObj?.optDouble("panX", 0.0)?.toFloat() ?: 0f,
            panY = vpObj?.optDouble("panY", 0.0)?.toFloat() ?: 0f,
            zoom = (vpObj?.optDouble("zoom", 1.0)?.toFloat() ?: 1.0f).coerceIn(0.5f, 2.0f)
        )
        return WorkflowDefinition(
            id = id,
            name = name.take(80),
            description = obj.optString("description", "").take(240),
            schemaVersion = WorkflowDefinition.CURRENT_SCHEMA_VERSION,
            nodes = nodes,
            edges = edges,
            viewport = viewport,
            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
        )
    }

    private fun redactInlineSecrets(text: String): String {
        val secretLineRegex = Regex("""$SECRET_KEY_PATTERN\s*[:=]\s*[^\s,;"']+""")
        return secretLineRegex.replace(text) { match ->
            val key = match.value.substringBefore(':').substringBefore('=').trim()
            "$key=[REDACTED]"
        }
    }
}
