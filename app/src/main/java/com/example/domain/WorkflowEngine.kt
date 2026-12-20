package com.example.domain

import com.example.data.local.McpConnectorEntity
import kotlinx.coroutines.CancellationException

/**
 * Pure DAG validation, topological sorting (Kahn's algorithm), template interpolation,
 * condition evaluation, and live step-by-step workflow runner.
 */
object WorkflowGraph {
    private val variableRegex = Regex("""\{\{\s*([a-zA-Z0-9_.-]+)\s*\}\}""")

    fun validate(
        workflow: WorkflowDefinition,
        availableConnectors: List<McpConnectorEntity> = emptyList()
    ): WorkflowValidationResult {
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        if (workflow.nodes.isEmpty()) {
            return WorkflowValidationResult(
                isValid = false,
                errors = listOf("Add at least one node before running this workflow.")
            )
        }

        val nodeById = workflow.nodes.associateBy { it.id }
        val inDegree = workflow.nodes.associate { it.id to 0 }.toMutableMap()
        val adj = workflow.nodes.associate { it.id to mutableListOf<String>() }.toMutableMap()
        val seenEdges = mutableSetOf<String>()

        workflow.edges.forEach { edge ->
            if (edge.sourceNodeId == edge.targetNodeId) {
                errors.add("Self-loop detected on node '${nodeById[edge.sourceNodeId]?.title ?: edge.sourceNodeId}'.")
                return@forEach
            }
            if (edge.sourceNodeId !in nodeById || edge.targetNodeId !in nodeById) {
                warnings.add("Ignored wire pointing to a removed node.")
                return@forEach
            }
            val key = "${edge.sourceNodeId}:${edge.sourcePort}->${edge.targetNodeId}:${edge.targetPort}"
            if (!seenEdges.add(key)) {
                warnings.add("Duplicate wire between '${nodeById[edge.sourceNodeId]?.title}' and '${nodeById[edge.targetNodeId]?.title}'.")
                return@forEach
            }
            adj[edge.sourceNodeId]?.add(edge.targetNodeId)
            inDegree[edge.targetNodeId] = (inDegree[edge.targetNodeId] ?: 0) + 1
        }

        // Kahn's topological sort with stable spatial tie-break (left-to-right, top-to-bottom)
        val queue = workflow.nodes
            .filter { (inDegree[it.id] ?: 0) == 0 }
            .sortedWith(compareBy<WorkflowNode> { it.x }.thenBy { it.y })
            .toMutableList()
        val ordered = mutableListOf<String>()

        while (queue.isNotEmpty()) {
            val current = queue.removeAt(0)
            ordered.add(current.id)
            adj[current.id].orEmpty().forEach { nextId ->
                val nextDeg = (inDegree[nextId] ?: 1) - 1
                inDegree[nextId] = nextDeg
                if (nextDeg == 0) {
                    nodeById[nextId]?.let { nextNode ->
                        queue.add(nextNode)
                        queue.sortWith(compareBy<WorkflowNode> { it.x }.thenBy { it.y })
                    }
                }
            }
        }

        if (ordered.size < workflow.nodes.size) {
            errors.add("Workflow contains a cycle. Remove the loop before running.")
        }

        val connectorIds = availableConnectors.map { it.id }.toSet()
        workflow.nodes.forEach { node ->
            when (node.type) {
                WorkflowNodeType.MCP_CONNECTOR -> {
                    val cId = node.config.connectorId
                    if (cId == null || (availableConnectors.isNotEmpty() && cId !in connectorIds)) {
                        warnings.add("MCP node '${node.title}' needs a connector assigned in the inspector.")
                    }
                }
                WorkflowNodeType.CONDITION -> {
                    if (node.config.conditionOperator == ConditionOperator.REGEX) {
                        runCatching { Regex(node.config.conditionValue) }.onFailure {
                            errors.add("Invalid regex in Condition '${node.title}': ${it.message}")
                        }
                    }
                }
                else -> Unit
            }
        }

        return WorkflowValidationResult(
            isValid = errors.isEmpty(),
            errors = errors,
            warnings = warnings,
            orderedNodeIds = ordered
        )
    }

    fun wouldCreateCycle(
        workflow: WorkflowDefinition,
        sourceNodeId: String,
        targetNodeId: String
    ): Boolean {
        if (sourceNodeId == targetNodeId) return true
        val testEdge = WorkflowEdge(
            id = "__cycle_check__",
            sourceNodeId = sourceNodeId,
            sourcePort = "out",
            targetNodeId = targetNodeId,
            targetPort = "in"
        )
        return !validate(workflow.copy(edges = workflow.edges + testEdge)).isValid
    }

    fun interpolate(
        template: String,
        inputText: String,
        lastOutput: String,
        outputsByNodeId: Map<String, String>
    ): String {
        if (!template.contains("{{")) return template
        return variableRegex.replace(template) { match ->
            val key = match.groupValues[1].trim()
            when {
                key.equals("input", ignoreCase = true) -> inputText
                key.equals("last.output", ignoreCase = true) || key.equals("last", ignoreCase = true) ->
                    lastOutput.ifBlank { inputText }
                key.endsWith(".output", ignoreCase = true) -> {
                    val nodeId = key.substringBeforeLast('.')
                    outputsByNodeId[nodeId].orEmpty()
                }
                outputsByNodeId.containsKey(key) -> outputsByNodeId[key].orEmpty()
                else -> match.value
            }
        }
    }

    fun evaluateCondition(
        operator: ConditionOperator,
        matchValue: String,
        sourceText: String
    ): Boolean {
        return when (operator) {
            ConditionOperator.NOT_EMPTY -> sourceText.isNotBlank()
            ConditionOperator.EQUALS -> sourceText.trim().equals(matchValue.trim(), ignoreCase = true)
            ConditionOperator.CONTAINS -> sourceText.contains(matchValue, ignoreCase = true)
            ConditionOperator.REGEX -> runCatching {
                Regex(matchValue, setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                    .containsMatchIn(sourceText)
            }.getOrDefault(false)
        }
    }
}

interface WorkflowExecutionCallbacks {
    suspend fun runAiAgent(node: WorkflowNode, resolvedPrompt: String): Result<String>
    suspend fun runWebSearch(query: String): Result<String>
    suspend fun readWebpage(url: String): Result<String>
    suspend fun saveToMemory(title: String, category: String, content: String): Result<String>
    suspend fun invokeMcpConnector(node: WorkflowNode, queryInput: String): Result<String>
    fun playSfxAlert(message: String): String
    fun speakTts(text: String): String
    fun postToChat(label: String, text: String)
    fun onStateUpdate(state: WorkflowRunState)
}

object WorkflowRunner {
    suspend fun execute(
        workflow: WorkflowDefinition,
        inputOverride: String,
        availableConnectors: List<McpConnectorEntity>,
        callbacks: WorkflowExecutionCallbacks
    ): WorkflowRunState {
        val validation = WorkflowGraph.validate(workflow, availableConnectors)
        if (!validation.isValid) {
            val err = validation.errors.joinToString(" ")
            val failed = WorkflowRunState(
                workflowId = workflow.id,
                isRunning = false,
                inputText = inputOverride,
                summaryError = err,
                announcementText = "Workflow cannot run. $err"
            )
            callbacks.onStateUpdate(failed)
            return failed
        }

        val nodeById = workflow.nodes.associateBy { it.id }
        val incomingEdgesByTarget = workflow.edges.groupBy { it.targetNodeId }
        val conditionDecisionByNode = mutableMapOf<String, Boolean>()
        val outputsByNodeId = mutableMapOf<String, String>()
        val results = workflow.nodes.associate { it.id to WorkflowNodeResult(it.id) }.toMutableMap()

        var effectiveInput = inputOverride.trim()
        var lastOutput = effectiveInput
        var finalOutput = ""
        var summaryError: String? = null

        var currentState = WorkflowRunState(
            workflowId = workflow.id,
            isRunning = true,
            inputText = effectiveInput,
            nodeResults = results.toMap(),
            announcementText = "Starting workflow ${workflow.name} with ${validation.orderedNodeIds.size} nodes."
        )
        callbacks.onStateUpdate(currentState)

        for (nodeId in validation.orderedNodeIds) {
            val node = nodeById[nodeId] ?: continue
            val incoming = incomingEdgesByTarget[nodeId].orEmpty()

            // Skip only if node has incoming edges and ALL incoming edges are inactive (dead branch or failed upstream)
            if (incoming.isNotEmpty()) {
                val hasActiveIncoming = incoming.any { edge ->
                    val srcRes = results[edge.sourceNodeId]
                    if (srcRes?.status != WorkflowNodeRunStatus.SUCCESS) return@any false
                    val condDecision = conditionDecisionByNode[edge.sourceNodeId]
                    if (condDecision != null) {
                        when (edge.sourcePort) {
                            "true" -> condDecision
                            "false" -> !condDecision
                            else -> true
                        }
                    } else {
                        true
                    }
                }
                if (!hasActiveIncoming) {
                    val skipped = WorkflowNodeResult(
                        nodeId = node.id,
                        status = WorkflowNodeRunStatus.SKIPPED,
                        outputText = "Skipped (inactive branch or failed upstream)",
                        timestampMs = System.currentTimeMillis()
                    )
                    results[node.id] = skipped
                    currentState = currentState.copy(
                        activeNodeId = null,
                        nodeResults = results.toMap(),
                        announcementText = "${node.title} skipped."
                    )
                    callbacks.onStateUpdate(currentState)
                    continue
                }
            }

            // Mark running
            val startMs = System.currentTimeMillis()
            results[node.id] = WorkflowNodeResult(
                nodeId = node.id,
                status = WorkflowNodeRunStatus.RUNNING,
                timestampMs = startMs
            )
            currentState = currentState.copy(
                activeNodeId = node.id,
                nodeResults = results.toMap(),
                announcementText = "Running ${node.type.label}: ${node.title}."
            )
            callbacks.onStateUpdate(currentState)

            val resolvedPrompt = WorkflowGraph.interpolate(
                template = node.config.promptTemplate,
                inputText = effectiveInput,
                lastOutput = lastOutput,
                outputsByNodeId = outputsByNodeId
            )

            try {
                val outcome: Result<String> = when (node.type) {
                    WorkflowNodeType.TRIGGER -> {
                        val valText = effectiveInput.ifBlank { node.config.promptTemplate.trim() }
                        effectiveInput = valText
                        Result.success(valText)
                    }
                    WorkflowNodeType.AI_AGENT -> callbacks.runAiAgent(node, resolvedPrompt)
                    WorkflowNodeType.TOOL_EVENT -> when (node.config.toolAction) {
                        WorkflowToolAction.WEB_SEARCH -> callbacks.runWebSearch(resolvedPrompt.ifBlank { effectiveInput })
                        WorkflowToolAction.READ_WEBPAGE -> callbacks.readWebpage(resolvedPrompt.ifBlank { effectiveInput })
                        WorkflowToolAction.SAVE_MEMORY -> {
                            val title = WorkflowGraph.interpolate(
                                node.config.memoryTitle, effectiveInput, lastOutput, outputsByNodeId
                            ).take(100)
                            callbacks.saveToMemory(title, node.config.memoryCategory, resolvedPrompt.ifBlank { lastOutput })
                        }
                        WorkflowToolAction.PLAY_SFX -> Result.success(callbacks.playSfxAlert(resolvedPrompt))
                        WorkflowToolAction.SPEAK_TTS -> Result.success(callbacks.speakTts(resolvedPrompt.ifBlank { lastOutput }))
                    }
                    WorkflowNodeType.MCP_CONNECTOR -> callbacks.invokeMcpConnector(node, resolvedPrompt.ifBlank { effectiveInput })
                    WorkflowNodeType.CONDITION -> {
                        val sourceText = resolvedPrompt.ifBlank { lastOutput }
                        val passed = WorkflowGraph.evaluateCondition(
                            operator = node.config.conditionOperator,
                            matchValue = node.config.conditionValue,
                            sourceText = sourceText
                        )
                        conditionDecisionByNode[node.id] = passed
                        Result.success(if (passed) "TRUE • $sourceText" else "FALSE • $sourceText")
                    }
                    WorkflowNodeType.OUTPUT -> {
                        val outText = resolvedPrompt.ifBlank { lastOutput }
                        finalOutput = outText
                        if (node.config.speakOutput) callbacks.speakTts(outText)
                        if (node.config.sendToChat) callbacks.postToChat(node.title, outText)
                        Result.success(outText)
                    }
                }

                val duration = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                outcome.onSuccess { text ->
                    outputsByNodeId[node.id] = text
                    if (node.type != WorkflowNodeType.CONDITION) {
                        lastOutput = text
                    }
                    if (node.type == WorkflowNodeType.OUTPUT) {
                        finalOutput = text
                    }
                    results[node.id] = WorkflowNodeResult(
                        nodeId = node.id,
                        status = WorkflowNodeRunStatus.SUCCESS,
                        outputText = text,
                        durationMs = duration,
                        timestampMs = System.currentTimeMillis()
                    )
                    currentState = currentState.copy(
                        nodeResults = results.toMap(),
                        finalOutput = finalOutput.ifBlank { lastOutput },
                        announcementText = "${node.title} succeeded in ${duration} milliseconds."
                    )
                    callbacks.onStateUpdate(currentState)
                }.onFailure { err ->
                    val msg = err.message ?: "Step failed"
                    summaryError = "${node.title}: $msg"
                    results[node.id] = WorkflowNodeResult(
                        nodeId = node.id,
                        status = WorkflowNodeRunStatus.ERROR,
                        errorMessage = msg,
                        durationMs = duration,
                        timestampMs = System.currentTimeMillis()
                    )
                    currentState = currentState.copy(
                        nodeResults = results.toMap(),
                        summaryError = summaryError,
                        announcementText = "Error in ${node.title}: $msg."
                    )
                    callbacks.onStateUpdate(currentState)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                val duration = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                val msg = e.message ?: "Unexpected execution error"
                summaryError = "${node.title}: $msg"
                results[node.id] = WorkflowNodeResult(
                    nodeId = node.id,
                    status = WorkflowNodeRunStatus.ERROR,
                    errorMessage = msg,
                    durationMs = duration,
                    timestampMs = System.currentTimeMillis()
                )
                currentState = currentState.copy(
                    nodeResults = results.toMap(),
                    summaryError = summaryError,
                    announcementText = "Error in ${node.title}: $msg."
                )
                callbacks.onStateUpdate(currentState)
            }
        }

        val finished = currentState.copy(
            isRunning = false,
            activeNodeId = null,
            finalOutput = finalOutput.ifBlank { lastOutput },
            lastCompletedAtMs = System.currentTimeMillis(),
            announcementText = if (summaryError == null) {
                "Workflow ${workflow.name} finished."
            } else {
                "Workflow ${workflow.name} finished with errors."
            }
        )
        callbacks.onStateUpdate(finished)
        return finished
    }
}
