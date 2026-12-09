package com.example.controlroom.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface GraphifyDao {

    @Query("SELECT * FROM graph_nodes ORDER BY updatedAt DESC")
    fun observeAllNodes(): Flow<List<GraphNodeEntity>>

    @Query("SELECT * FROM graph_edges ORDER BY createdAt DESC")
    fun observeAllEdges(): Flow<List<GraphEdgeEntity>>

    @Query("SELECT * FROM automation_tasks ORDER BY createdAt DESC LIMIT 50")
    fun observeTasks(): Flow<List<AutomationTaskEntity>>

    @Query("SELECT * FROM screen_snapshots ORDER BY capturedAt DESC LIMIT 20")
    fun observeSnapshots(): Flow<List<ScreenSnapshotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNode(node: GraphNodeEntity): Long

    @Update
    suspend fun updateNode(node: GraphNodeEntity)

    @Query("SELECT * FROM graph_nodes WHERE label LIKE '%' || :query || '%' OR propertiesJson LIKE '%' || :query || '%' ORDER BY updatedAt DESC LIMIT 15")
    suspend fun searchNodes(query: String): List<GraphNodeEntity>

    @Query("SELECT * FROM graph_nodes WHERE category = :category ORDER BY updatedAt DESC")
    suspend fun getNodesByCategory(category: String): List<GraphNodeEntity>

    @Query("SELECT * FROM graph_nodes WHERE checkpointTag = :checkpointTag ORDER BY updatedAt DESC")
    suspend fun getNodesByCheckpoint(checkpointTag: String): List<GraphNodeEntity>

    @Query("SELECT * FROM graph_nodes ORDER BY updatedAt DESC")
    suspend fun getAllNodesSnapshot(): List<GraphNodeEntity>

    @Query("SELECT * FROM graph_nodes WHERE label = :label AND category = :category LIMIT 1")
    suspend fun findNodeByLabelAndCategory(label: String, category: String): GraphNodeEntity?

    @Query("DELETE FROM graph_nodes WHERE id = :nodeId")
    suspend fun deleteNodeById(nodeId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEdge(edge: GraphEdgeEntity): Long

    @Query("SELECT * FROM graph_edges WHERE fromNodeId = :nodeId")
    suspend fun getOutgoingEdges(nodeId: Long): List<GraphEdgeEntity>

    @Query("SELECT * FROM graph_edges WHERE toNodeId = :nodeId")
    suspend fun getIncomingEdges(nodeId: Long): List<GraphEdgeEntity>

    @Query("SELECT * FROM graph_edges ORDER BY createdAt DESC")
    suspend fun getAllEdgesSnapshot(): List<GraphEdgeEntity>

    @Query("SELECT * FROM graph_edges WHERE fromNodeId = :fromNodeId AND toNodeId = :toNodeId AND relation = :relation LIMIT 1")
    suspend fun findEdge(fromNodeId: Long, toNodeId: Long, relation: String): GraphEdgeEntity?

    @Query("DELETE FROM graph_edges WHERE fromNodeId = :nodeId OR toNodeId = :nodeId")
    suspend fun deleteEdgesForNode(nodeId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: AutomationTaskEntity): Long

    @Update
    suspend fun updateTask(task: AutomationTaskEntity)

    @Query("SELECT * FROM automation_tasks ORDER BY createdAt DESC LIMIT :limit")
    suspend fun getRecentTasks(limit: Int = 10): List<AutomationTaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshot(snapshot: ScreenSnapshotEntity): Long

    @Query("SELECT * FROM screen_snapshots ORDER BY capturedAt DESC LIMIT 1")
    suspend fun getLatestSnapshot(): ScreenSnapshotEntity?

    @Query("DELETE FROM automation_tasks")
    suspend fun clearTasks()

    @Query("DELETE FROM screen_snapshots")
    suspend fun clearSnapshots()
}
