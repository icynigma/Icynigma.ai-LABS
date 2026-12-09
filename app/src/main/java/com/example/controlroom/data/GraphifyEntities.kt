package com.example.controlroom.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "graph_nodes",
    indices = [
        Index(value = ["category"]),
        Index(value = ["checkpointTag"])
    ]
)
data class GraphNodeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val category: String,
    val propertiesJson: String = "{}",
    val checkpointTag: String = "controlroom",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "graph_edges",
    indices = [
        Index(value = ["fromNodeId"]),
        Index(value = ["toNodeId"])
    ]
)
data class GraphEdgeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fromNodeId: Long,
    val toNodeId: Long,
    val relation: String,
    val weight: Float = 1.0f,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "automation_tasks")
data class AutomationTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val prompt: String,
    val sourceApp: String = "ControlRoom",
    val routingEngine: String = "Pending",
    val executionMode: String = "SIMULATOR",
    val status: String = "PENDING",
    val stepsJson: String = "[]",
    val summary: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null
)

@Entity(tableName = "screen_snapshots")
data class ScreenSnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val screenTitle: String,
    val packageName: String,
    val nodeCount: Int,
    val nodesJson: String,
    val captureSource: String,
    val capturedAt: Long = System.currentTimeMillis()
)
