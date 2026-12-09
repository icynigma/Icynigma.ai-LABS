package com.example.sync

import com.example.controlroom.data.AutomationTaskEntity
import com.example.controlroom.data.ControlRoomGraphDatabase
import com.example.controlroom.data.GraphEdgeEntity
import com.example.controlroom.data.GraphNodeEntity
import com.example.controlroom.data.ScreenSnapshotEntity
import com.example.data.local.AiSessionMemoryEntity
import com.example.data.local.IcynigmaDatabase
import com.example.data.local.MemoryFactEntity
import org.json.JSONObject

data class GraphifySyncSummary(
    val reason: String,
    val coreToGraphUpserts: Int,
    val graphToCoreUpserts: Int,
    val edgesLinked: Int,
    val totalGraphNodes: Int,
    val totalCoreFacts: Int,
    val syncedAtMs: Long
) {
    fun toLogLine(): String {
        return "Graphify Sync ($reason): +$coreToGraphUpserts Core->Graph, +$graphToCoreUpserts Graph->Core, +$edgesLinked edges [nodes=$totalGraphNodes, facts=$totalCoreFacts]"
    }
}

/**
 * Bidirectional, idempotent SQLite Graphify synchronizer between:
 *  - Icynigma.ai core DB (`IcynigmaDatabase`: `memory_facts`, `ai_session_memories`, `chat_threads`)
 *  - ControlRoom automation module (`ControlRoomGraphDatabase`: `graph_nodes`, `graph_edges`, `automation_tasks`, `screen_snapshots`)
 *
 * Uses deterministic lookup keys + provenance tags (`icynigma_sync` vs `ControlRoom Sync` / `controlroom_*`)
 * so repeated periodic runs never create duplicate records or echo loops.
 */
class GraphifyDataSynchronizer(
    private val icynigmaDb: IcynigmaDatabase,
    private val controlRoomDb: ControlRoomGraphDatabase
) {
    suspend fun synchronize(
        reason: String = "periodic",
        nowMs: Long = System.currentTimeMillis()
    ): GraphifySyncSummary {
        val memoryDao = icynigmaDb.memoryDao()
        val sessionMemoryDao = icynigmaDb.aiSessionMemoryDao()
        val chatDao = icynigmaDb.chatDao()
        val graphDao = controlRoomDb.graphifyDao()

        var coreToGraphUpserts = 0
        var graphToCoreUpserts = 0
        var edgesLinked = 0

        // 1. Ensure Core <-> ControlRoom Graphify bridge hub node exists
        val bridgeNodeId = upsertGraphNode(
            label = CORE_BRIDGE_LABEL,
            category = CATEGORY_SYSTEM,
            propertiesJson = JSONObject()
                .put("bridge", "icynigma_core_to_controlroom")
                .put("schema", "graphify_v1")
                .toString(),
            checkpointTag = TAG_CORE_TO_GRAPH,
            nowMs = nowMs
        ).also { (_, changed) ->
            if (changed) coreToGraphUpserts++
        }.first

        val controlRoomCoreNode = graphDao.findNodeByLabelAndCategory(
            label = "ControlRoom Core (open-jarvis)",
            category = CATEGORY_SYSTEM
        )
        if (controlRoomCoreNode != null &&
            linkEdgeIfAbsent(
                fromNodeId = bridgeNodeId,
                toNodeId = controlRoomCoreNode.id,
                relation = RELATION_BRIDGES_TO,
                weight = 1.0f,
                nowMs = nowMs
            )
        ) {
            edgesLinked++
        }

        // 2. Core -> ControlRoom Graphify: Vault MemoryFacts (excluding facts mirrored FROM ControlRoom)
        val coreFacts = memoryDao.getAllFactsSnapshot()
            .filter { !it.category.equals(CATEGORY_CONTROLROOM_SYNC, ignoreCase = true) }
            .take(MAX_SYNC_ITEMS)

        coreFacts.forEach { fact ->
            val props = JSONObject()
                .put("originDb", "icynigma_core")
                .put("factId", fact.id)
                .put("category", fact.category)
                .put("content", fact.content.take(280))
                .put("pinned", fact.isPinned)
                .put("sourceUpdatedAt", fact.updatedAt)
                .toString()

            val (nodeId, changed) = upsertGraphNode(
                label = fact.title.trim().take(80),
                category = CATEGORY_ICYNIGMA_VAULT,
                propertiesJson = props,
                checkpointTag = TAG_CORE_TO_GRAPH,
                nowMs = fact.updatedAt.coerceAtLeast(1L)
            )
            if (changed) coreToGraphUpserts++

            if (linkEdgeIfAbsent(
                    fromNodeId = nodeId,
                    toNodeId = bridgeNodeId,
                    relation = RELATION_SHARES_CONTEXT,
                    weight = if (fact.isPinned) 1.0f else 0.7f,
                    nowMs = nowMs
                )
            ) {
                edgesLinked++
            }
        }

        // 3. Core -> ControlRoom Graphify: AI Session Memories (excluding ControlRoom digest keys)
        val coreSessions = sessionMemoryDao.getAllSessionMemoriesSnapshot()
            .filter { !it.memoryKey.startsWith(PREFIX_CONTROLROOM_KEY) }
            .take(MAX_SYNC_ITEMS)

        coreSessions.forEach { mem ->
            val props = JSONObject()
                .put("originDb", "icynigma_core")
                .put("threadId", mem.threadId)
                .put("memoryKey", mem.memoryKey)
                .put("sessionTitle", mem.sessionTitle)
                .put("summary", mem.summary.take(280))
                .put("tags", mem.contextTags)
                .put("importance", mem.importanceScore)
                .put("pinned", mem.isPinned)
                .put("sourceUpdatedAt", mem.updatedAt)
                .toString()

            val label = "${mem.sessionTitle.take(36)} · ${mem.memoryKey.take(32)}"
            val (nodeId, changed) = upsertGraphNode(
                label = label,
                category = CATEGORY_ICYNIGMA_SESSION,
                propertiesJson = props,
                checkpointTag = TAG_CORE_TO_GRAPH,
                nowMs = mem.updatedAt.coerceAtLeast(1L)
            )
            if (changed) coreToGraphUpserts++

            if (linkEdgeIfAbsent(
                    fromNodeId = nodeId,
                    toNodeId = bridgeNodeId,
                    relation = RELATION_CONTEXT_FOR,
                    weight = (mem.importanceScore.coerceIn(1, 5) / 5.0f),
                    nowMs = nowMs
                )
            ) {
                edgesLinked++
            }
        }

        // 4. Core -> ControlRoom Graphify: Recent active chat threads
        val recentThreads = chatDao.getRecentThreadsSnapshot(limit = 5)
        recentThreads.forEach { thread ->
            val props = JSONObject()
                .put("originDb", "icynigma_core")
                .put("threadId", thread.id)
                .put("title", thread.title)
                .put("sourceUpdatedAt", thread.updatedAt)
                .toString()

            val (nodeId, changed) = upsertGraphNode(
                label = "Thread: ${thread.title.take(64)}",
                category = CATEGORY_ICYNIGMA_THREAD,
                propertiesJson = props,
                checkpointTag = TAG_CORE_TO_GRAPH,
                nowMs = thread.updatedAt.coerceAtLeast(1L)
            )
            if (changed) coreToGraphUpserts++

            if (linkEdgeIfAbsent(
                    fromNodeId = nodeId,
                    toNodeId = bridgeNodeId,
                    relation = RELATION_ACTIVE_IN,
                    weight = 0.85f,
                    nowMs = nowMs
                )
            ) {
                edgesLinked++
            }
        }

        // 5. ControlRoom Graphify -> Core: Sync native ControlRoom graph nodes into Icynigma Vault
        val allGraphNodes = graphDao.getAllNodesSnapshot()
        val nativeGraphNodes = allGraphNodes
            .filter { it.checkpointTag != TAG_CORE_TO_GRAPH }
            .take(MAX_SYNC_ITEMS)

        nativeGraphNodes
            .filter { it.category in SYNCABLE_GRAPH_FACT_CATEGORIES }
            .forEach { node ->
                val title = "Graphify [${node.category}]: ${node.label}".take(120)
                val content = buildString {
                    append("ControlRoom node #${node.id} (${node.checkpointTag}) — ")
                    append(node.propertiesJson.take(260))
                }
                val isPinned = node.category == "FACT" || node.category == "INTENT" || node.category == "CHECKPOINT"
                if (upsertCoreFact(
                        category = CATEGORY_CONTROLROOM_SYNC,
                        title = title,
                        content = content,
                        isPinned = isPinned,
                        updatedAt = node.updatedAt.coerceAtLeast(1L)
                    )
                ) {
                    graphToCoreUpserts++
                }
            }

        // 6. ControlRoom Graphify -> Core: Digest + Recent Automation Tasks & Latest Screen Snapshot
        val allEdges = graphDao.getAllEdgesSnapshot()
        val recentTasks = graphDao.getRecentTasks(limit = 5)
        val latestSnapshot = graphDao.getLatestSnapshot()
        val primaryThreadId = recentThreads.firstOrNull()?.id ?: 0L

        val digestSummary = buildGraphDigestSummary(
            nativeNodes = nativeGraphNodes,
            edgeCount = allEdges.size
        )
        if (upsertSessionMemory(
                threadId = primaryThreadId,
                sessionTitle = "ControlRoom Graphify Bridge",
                memoryKey = KEY_GRAPH_DIGEST,
                summary = digestSummary,
                contextTags = "controlroom,graphify,sync,memory",
                importanceScore = 5,
                isPinned = true,
                nowMs = nowMs
            )
        ) {
            graphToCoreUpserts++
        }

        val activitySummary = buildActivitySummary(
            recentTasks = recentTasks,
            latestSnapshot = latestSnapshot
        )
        if (activitySummary != null) {
            if (upsertSessionMemory(
                    threadId = primaryThreadId,
                    sessionTitle = "ControlRoom Device Activity",
                    memoryKey = KEY_LATEST_ACTIVITY,
                    summary = activitySummary,
                    contextTags = "controlroom,automation,screen,snapshot",
                    importanceScore = 4,
                    isPinned = true,
                    nowMs = nowMs
                )
            ) {
                graphToCoreUpserts++
            }
        }

        val finalGraphNodes = graphDao.getAllNodesSnapshot().size
        val finalCoreFacts = memoryDao.getAllFactsSnapshot().size

        return GraphifySyncSummary(
            reason = reason,
            coreToGraphUpserts = coreToGraphUpserts,
            graphToCoreUpserts = graphToCoreUpserts,
            edgesLinked = edgesLinked,
            totalGraphNodes = finalGraphNodes,
            totalCoreFacts = finalCoreFacts,
            syncedAtMs = nowMs
        )
    }

    private suspend fun upsertGraphNode(
        label: String,
        category: String,
        propertiesJson: String,
        checkpointTag: String,
        nowMs: Long
    ): Pair<Long, Boolean> {
        val graphDao = controlRoomDb.graphifyDao()
        val cleanLabel = label.trim().ifBlank { "Untitled Node" }
        val cleanCategory = category.trim().uppercase()
        val existing = graphDao.findNodeByLabelAndCategory(cleanLabel, cleanCategory)
        return if (existing == null) {
            val newId = graphDao.insertNode(
                GraphNodeEntity(
                    label = cleanLabel,
                    category = cleanCategory,
                    propertiesJson = propertiesJson,
                    checkpointTag = checkpointTag,
                    updatedAt = nowMs
                )
            )
            newId to true
        } else if (existing.propertiesJson != propertiesJson || existing.checkpointTag != checkpointTag) {
            graphDao.updateNode(
                existing.copy(
                    propertiesJson = propertiesJson,
                    checkpointTag = checkpointTag,
                    updatedAt = nowMs
                )
            )
            existing.id to true
        } else {
            existing.id to false
        }
    }

    private suspend fun linkEdgeIfAbsent(
        fromNodeId: Long,
        toNodeId: Long,
        relation: String,
        weight: Float,
        nowMs: Long
    ): Boolean {
        if (fromNodeId <= 0L || toNodeId <= 0L || fromNodeId == toNodeId) return false
        val graphDao = controlRoomDb.graphifyDao()
        val cleanRelation = relation.trim().uppercase()
        val existing = graphDao.findEdge(fromNodeId, toNodeId, cleanRelation)
        if (existing != null) return false
        graphDao.insertEdge(
            GraphEdgeEntity(
                fromNodeId = fromNodeId,
                toNodeId = toNodeId,
                relation = cleanRelation,
                weight = weight,
                createdAt = nowMs
            )
        )
        return true
    }

    private suspend fun upsertCoreFact(
        category: String,
        title: String,
        content: String,
        isPinned: Boolean,
        updatedAt: Long
    ): Boolean {
        val memoryDao = icynigmaDb.memoryDao()
        val existing = memoryDao.findFactByCategoryAndTitle(category, title)
        return if (existing == null) {
            memoryDao.insertFact(
                MemoryFactEntity(
                    category = category,
                    title = title,
                    content = content,
                    isPinned = isPinned,
                    updatedAt = updatedAt
                )
            )
            true
        } else if (existing.content != content || existing.isPinned != isPinned) {
            memoryDao.updateFact(
                existing.copy(
                    content = content,
                    isPinned = isPinned,
                    updatedAt = updatedAt
                )
            )
            true
        } else {
            false
        }
    }

    private suspend fun upsertSessionMemory(
        threadId: Long,
        sessionTitle: String,
        memoryKey: String,
        summary: String,
        contextTags: String,
        importanceScore: Int,
        isPinned: Boolean,
        nowMs: Long
    ): Boolean {
        val sessionMemoryDao = icynigmaDb.aiSessionMemoryDao()
        val existing = sessionMemoryDao.findSessionMemoryByKey(memoryKey)
        return if (existing == null) {
            sessionMemoryDao.insertOrUpdateMemory(
                AiSessionMemoryEntity(
                    threadId = threadId,
                    sessionTitle = sessionTitle,
                    memoryKey = memoryKey,
                    summary = summary,
                    contextTags = contextTags,
                    importanceScore = importanceScore,
                    isPinned = isPinned,
                    createdAt = nowMs,
                    updatedAt = nowMs
                )
            )
            true
        } else if (
            existing.summary != summary ||
            existing.contextTags != contextTags ||
            existing.importanceScore != importanceScore
        ) {
            sessionMemoryDao.updateMemory(
                existing.copy(
                    threadId = if (threadId > 0L) threadId else existing.threadId,
                    sessionTitle = sessionTitle,
                    summary = summary,
                    contextTags = contextTags,
                    importanceScore = importanceScore,
                    isPinned = isPinned,
                    updatedAt = nowMs
                )
            )
            true
        } else {
            false
        }
    }

    private fun buildGraphDigestSummary(
        nativeNodes: List<GraphNodeEntity>,
        edgeCount: Int
    ): String {
        if (nativeNodes.isEmpty()) {
            return "ControlRoom Graphify initialized ($edgeCount edges); awaiting device automation nodes."
        }
        val topLabels = nativeNodes.take(6).joinToString("; ") { "[${it.category}] ${it.label}" }
        return "ControlRoom Graphify (${nativeNodes.size} native nodes, $edgeCount edges): $topLabels"
    }

    private fun buildActivitySummary(
        recentTasks: List<AutomationTaskEntity>,
        latestSnapshot: ScreenSnapshotEntity?
    ): String? {
        if (recentTasks.isEmpty() && latestSnapshot == null) return null
        return buildString {
            recentTasks.firstOrNull()?.let { latest ->
                append("Latest task [${latest.status}/${latest.executionMode}] \"${latest.prompt.take(80)}\" via ${latest.routingEngine}: ${latest.summary.take(140)}")
            }
            if (latestSnapshot != null) {
                if (isNotEmpty()) append(" | ")
                append("Latest screen: ${latestSnapshot.screenTitle} (${latestSnapshot.packageName}, ${latestSnapshot.nodeCount} UI nodes, ${latestSnapshot.captureSource})")
            }
        }
    }

    companion object {
        const val TAG_CORE_TO_GRAPH = "icynigma_sync"
        const val CATEGORY_CONTROLROOM_SYNC = "ControlRoom Sync"
        const val PREFIX_CONTROLROOM_KEY = "controlroom_"
        const val KEY_GRAPH_DIGEST = "controlroom_graph_digest"
        const val KEY_LATEST_ACTIVITY = "controlroom_latest_activity"

        const val CORE_BRIDGE_LABEL = "Icynigma.ai Core Bridge"
        const val CATEGORY_SYSTEM = "SYSTEM"
        const val CATEGORY_ICYNIGMA_VAULT = "ICYNIGMA_VAULT"
        const val CATEGORY_ICYNIGMA_SESSION = "ICYNIGMA_SESSION"
        const val CATEGORY_ICYNIGMA_THREAD = "ICYNIGMA_THREAD"

        const val RELATION_BRIDGES_TO = "BRIDGES_TO"
        const val RELATION_SHARES_CONTEXT = "SHARES_CONTEXT"
        const val RELATION_CONTEXT_FOR = "CONTEXT_FOR"
        const val RELATION_ACTIVE_IN = "ACTIVE_IN"

        private val SYNCABLE_GRAPH_FACT_CATEGORIES = setOf("FACT", "INTENT", "APP", "CHECKPOINT", "TASK", "SCREEN")
        private const val MAX_SYNC_ITEMS = 24
    }
}
