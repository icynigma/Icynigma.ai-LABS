package com.example.controlroom.data

import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

class GraphifyRepository(private val dao: GraphifyDao) {

    val allNodes: Flow<List<GraphNodeEntity>> = dao.observeAllNodes()
    val allEdges: Flow<List<GraphEdgeEntity>> = dao.observeAllEdges()
    val recentTasks: Flow<List<AutomationTaskEntity>> = dao.observeTasks()
    val snapshots: Flow<List<ScreenSnapshotEntity>> = dao.observeSnapshots()

    suspend fun addMemoryNode(
        label: String,
        category: String,
        propertiesJson: String = "{}",
        checkpointTag: String = "controlroom"
    ): Long {
        return dao.insertNode(
            GraphNodeEntity(
                label = label.trim(),
                category = category.trim().uppercase(),
                propertiesJson = propertiesJson,
                checkpointTag = checkpointTag
            )
        )
    }

    suspend fun connectNodes(
        fromNodeId: Long,
        toNodeId: Long,
        relation: String,
        weight: Float = 1.0f
    ): Long {
        return dao.insertEdge(
            GraphEdgeEntity(
                fromNodeId = fromNodeId,
                toNodeId = toNodeId,
                relation = relation.trim().uppercase(),
                weight = weight
            )
        )
    }

    suspend fun removeNodeAndEdges(nodeId: Long) {
        dao.deleteEdgesForNode(nodeId)
        dao.deleteNodeById(nodeId)
    }

    suspend fun createTask(
        prompt: String,
        sourceApp: String,
        executionMode: String
    ): Long {
        return dao.insertTask(
            AutomationTaskEntity(
                prompt = prompt,
                sourceApp = sourceApp,
                executionMode = executionMode,
                status = "RUNNING"
            )
        )
    }

    suspend fun completeTask(
        taskId: Long,
        prompt: String,
        sourceApp: String,
        routingEngine: String,
        executionMode: String,
        status: String,
        steps: List<String>,
        summary: String,
        targetScreenLabel: String
    ): Long {
        val stepsJson = JSONArray(steps).toString()
        dao.updateTask(
            AutomationTaskEntity(
                id = taskId,
                prompt = prompt,
                sourceApp = sourceApp,
                routingEngine = routingEngine,
                executionMode = executionMode,
                status = status,
                stepsJson = stepsJson,
                summary = summary,
                completedAt = System.currentTimeMillis()
            )
        )

        val taskNodeId = addMemoryNode(
            label = prompt.take(48),
            category = "TASK",
            propertiesJson = JSONObject()
                .put("source", sourceApp)
                .put("engine", routingEngine)
                .put("mode", executionMode)
                .put("status", status)
                .toString()
        )
        val screenNodeId = addMemoryNode(
            label = targetScreenLabel,
            category = "SCREEN",
            propertiesJson = JSONObject()
                .put("summary", summary.take(160))
                .toString()
        )
        connectNodes(
            fromNodeId = taskNodeId,
            toNodeId = screenNodeId,
            relation = if (status == "SUCCEEDED" || status == "SIMULATED") "TARGETS" else "LEARNED",
            weight = if (status == "SUCCEEDED") 1.0f else 0.75f
        )
        return taskNodeId
    }

    suspend fun recordScreenSnapshot(
        screenTitle: String,
        packageName: String,
        nodesSummaryJson: String,
        nodeCount: Int,
        captureSource: String
    ): Long {
        return dao.insertSnapshot(
            ScreenSnapshotEntity(
                screenTitle = screenTitle,
                packageName = packageName,
                nodeCount = nodeCount,
                nodesJson = nodesSummaryJson,
                captureSource = captureSource
            )
        )
    }

    suspend fun connectNodesIfAbsent(
        fromNodeId: Long,
        toNodeId: Long,
        relation: String,
        weight: Float = 1.0f
    ): Long {
        val cleanRelation = relation.trim().uppercase()
        val existing = dao.findEdge(fromNodeId, toNodeId, cleanRelation)
        if (existing != null) return existing.id
        return dao.insertEdge(
            GraphEdgeEntity(
                fromNodeId = fromNodeId,
                toNodeId = toNodeId,
                relation = cleanRelation,
                weight = weight
            )
        )
    }

    suspend fun buildGraphContextSummary(query: String): String {
        val words = query.split(Regex("\\s+")).filter { it.length >= 3 }.take(4)
        val matched = linkedMapOf<Long, GraphNodeEntity>()
        words.forEach { w ->
            dao.searchNodes(w).forEach { node -> matched[node.id] = node }
        }
        val fallbackNodes = if (matched.isEmpty()) {
            (dao.getNodesByCheckpoint("controlroom").take(4) +
                dao.getNodesByCheckpoint("icynigma_sync").take(4))
                .distinctBy { it.id }
                .take(8)
        } else {
            matched.values.take(8)
        }
        if (fallbackNodes.isEmpty()) return "Graphify memory empty."
        return fallbackNodes.joinToString("\n") { n ->
            "- [#${n.id} ${n.category}] ${n.label}: ${n.propertiesJson.take(120)}"
        }
    }

    suspend fun tagCheckpointSnapshot(label: String): Long {
        val nodes = dao.getNodesByCheckpoint("controlroom")
        val tasks = dao.getRecentTasks(10)
        val checkpointProps = JSONObject()
            .put("tag", "controlroom")
            .put("nodeCount", nodes.size)
            .put("recentTaskCount", tasks.size)
            .toString()
        return addMemoryNode(
            label = label.ifBlank { "Checkpoint: controlroom" },
            category = "CHECKPOINT",
            propertiesJson = checkpointProps,
            checkpointTag = "controlroom"
        )
    }
}
