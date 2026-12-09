package com.example

import android.content.Context
import android.os.Looper
import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import androidx.work.workDataOf
import com.example.controlroom.data.AutomationTaskEntity
import com.example.controlroom.data.ControlRoomGraphDatabase
import com.example.controlroom.data.GraphNodeEntity
import com.example.controlroom.data.ScreenSnapshotEntity
import com.example.data.local.AiSessionMemoryEntity
import com.example.data.local.ChatThreadEntity
import com.example.data.local.IcynigmaDatabase
import com.example.data.local.IcynigmaRepository
import com.example.data.local.MemoryFactEntity
import com.example.sync.DataSyncWorker
import com.example.sync.GraphifyDataSynchronizer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DataSyncWorkerTest {

    @Test
    fun synchronizer_syncsBidirectionallyBetweenCoreAndControlRoom() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val coreDb = IcynigmaDatabase.createInMemory(context)
        val graphDb = ControlRoomGraphDatabase.createInMemory(context)
        try {
            val threadId = coreDb.chatDao().insertThread(
                ChatThreadEntity(title = "Studio Automation Thread")
            )
            coreDb.memoryDao().insertFact(
                MemoryFactEntity(
                    category = "Studio",
                    title = "Preferred Mastering Key",
                    content = "Default project key is F minor at 113 BPM.",
                    isPinned = true
                )
            )
            coreDb.aiSessionMemoryDao().insertOrUpdateMemory(
                AiSessionMemoryEntity(
                    threadId = threadId,
                    sessionTitle = "Studio Automation Thread",
                    memoryKey = "active_daw_goal",
                    summary = "User wants ControlRoom to open Bluetooth speaker settings before playback.",
                    contextTags = "audio,bluetooth,studio",
                    importanceScore = 5,
                    isPinned = true
                )
            )

            graphDb.graphifyDao().insertNode(
                GraphNodeEntity(
                    label = "ControlRoom Core (open-jarvis)",
                    category = "SYSTEM",
                    propertiesJson = """{"version":"2.1"}""",
                    checkpointTag = "controlroom"
                )
            )
            graphDb.graphifyDao().insertNode(
                GraphNodeEntity(
                    label = "Bluetooth Audio Toggle Preference",
                    category = "FACT",
                    propertiesJson = """{"device":"Studio Monitor BT"}""",
                    checkpointTag = "controlroom"
                )
            )
            graphDb.graphifyDao().insertTask(
                AutomationTaskEntity(
                    prompt = "Toggle Bluetooth",
                    sourceApp = "ControlRoom",
                    routingEngine = "Ollama (inomokgoko/icynigma.ai)",
                    executionMode = "SIMULATOR",
                    status = "SIMULATED",
                    summary = "Opened Connected Devices and toggled Bluetooth.",
                    completedAt = System.currentTimeMillis()
                )
            )
            graphDb.graphifyDao().insertSnapshot(
                ScreenSnapshotEntity(
                    screenTitle = "Connected Devices",
                    packageName = "com.android.settings",
                    nodeCount = 7,
                    nodesJson = "[]",
                    captureSource = "SIMULATOR"
                )
            )

            val summary = GraphifyDataSynchronizer(coreDb, graphDb).synchronize(reason = "unit_test")

            assertTrue(summary.coreToGraphUpserts >= 4) // hub + fact + session + thread
            assertTrue(summary.graphToCoreUpserts >= 3) // FACT node + digest + latest activity
            assertTrue(summary.edgesLinked >= 3)

            val syncedGraphNodes = graphDb.graphifyDao().getAllNodesSnapshot()
            assertTrue(syncedGraphNodes.any { it.label == "Preferred Mastering Key" && it.category == GraphifyDataSynchronizer.CATEGORY_ICYNIGMA_VAULT })
            assertTrue(syncedGraphNodes.any { it.category == GraphifyDataSynchronizer.CATEGORY_ICYNIGMA_SESSION && it.label.contains("active_daw_goal") })
            assertTrue(syncedGraphNodes.any { it.category == GraphifyDataSynchronizer.CATEGORY_ICYNIGMA_THREAD && it.label.contains("Studio Automation Thread") })

            val syncedCoreFacts = coreDb.memoryDao().getAllFactsSnapshot()
            assertTrue(
                syncedCoreFacts.any {
                    it.category == GraphifyDataSynchronizer.CATEGORY_CONTROLROOM_SYNC &&
                        it.title.contains("Bluetooth Audio Toggle Preference")
                }
            )

            val digestMemory = coreDb.aiSessionMemoryDao().findSessionMemoryByKey(GraphifyDataSynchronizer.KEY_GRAPH_DIGEST)
            val activityMemory = coreDb.aiSessionMemoryDao().findSessionMemoryByKey(GraphifyDataSynchronizer.KEY_LATEST_ACTIVITY)
            assertNotNull(digestMemory)
            assertNotNull(activityMemory)
            assertTrue(activityMemory!!.summary.contains("Toggle Bluetooth"))
            assertTrue(activityMemory.summary.contains("Connected Devices"))

            // Verify Icynigma Vault prompt injection automatically recalls synced ControlRoom context
            val vaultLines = IcynigmaRepository(coreDb).getTopRelevantVaultMemories(
                query = "Bluetooth Connected Devices",
                threadId = threadId,
                limit = 6
            )
            assertTrue(vaultLines.any { it.contains("Bluetooth") })
        } finally {
            coreDb.close()
            graphDb.close()
        }
    }

    @Test
    fun synchronizer_isStrictlyIdempotentAndPreventsEchoLoops() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val coreDb = IcynigmaDatabase.createInMemory(context)
        val graphDb = ControlRoomGraphDatabase.createInMemory(context)
        try {
            val factId = coreDb.memoryDao().insertFact(
                MemoryFactEntity(
                    category = "Profile",
                    title = "Unique Operative Fact",
                    content = "Initial fact payload",
                    isPinned = true,
                    updatedAt = 1_000L
                )
            )
            graphDb.graphifyDao().insertNode(
                GraphNodeEntity(
                    label = "Wi-Fi Quick Intent",
                    category = "INTENT",
                    propertiesJson = """{"action":"open_wifi"}""",
                    checkpointTag = "controlroom",
                    updatedAt = 1_000L
                )
            )

            val synchronizer = GraphifyDataSynchronizer(coreDb, graphDb)
            val first = synchronizer.synchronize(reason = "pass_1", nowMs = 2_000L)
            assertTrue(first.coreToGraphUpserts > 0)
            assertTrue(first.graphToCoreUpserts > 0)

            val nodeCountAfterPass1 = graphDb.graphifyDao().getAllNodesSnapshot().size
            val edgeCountAfterPass1 = graphDb.graphifyDao().getAllEdgesSnapshot().size
            val factCountAfterPass1 = coreDb.memoryDao().getAllFactsSnapshot().size

            // Pass 2 & Pass 3 with no underlying mutations must perform 0 redundant writes
            val second = synchronizer.synchronize(reason = "pass_2", nowMs = 3_000L)
            val third = synchronizer.synchronize(reason = "pass_3", nowMs = 4_000L)

            assertEquals(0, second.coreToGraphUpserts)
            assertEquals(0, second.graphToCoreUpserts)
            assertEquals(0, second.edgesLinked)
            assertEquals(0, third.coreToGraphUpserts)
            assertEquals(0, third.graphToCoreUpserts)
            assertEquals(0, third.edgesLinked)

            assertEquals(nodeCountAfterPass1, graphDb.graphifyDao().getAllNodesSnapshot().size)
            assertEquals(edgeCountAfterPass1, graphDb.graphifyDao().getAllEdgesSnapshot().size)
            assertEquals(factCountAfterPass1, coreDb.memoryDao().getAllFactsSnapshot().size)

            // Confirm no echo loop created a duplicate ControlRoom Sync -> ICYNIGMA_VAULT node
            assertFalse(
                graphDb.graphifyDao().getAllNodesSnapshot()
                    .any { it.label.contains("Graphify [INTENT]") }
            )

            // Mutate core fact and verify in-place update without adding a duplicate graph node
            coreDb.memoryDao().updateFact(
                MemoryFactEntity(
                    id = factId,
                    category = "Profile",
                    title = "Unique Operative Fact",
                    content = "Updated fact payload v2",
                    isPinned = true,
                    updatedAt = 5_000L
                )
            )
            val fourth = synchronizer.synchronize(reason = "pass_4", nowMs = 6_000L)
            assertTrue(fourth.coreToGraphUpserts >= 1)
            assertEquals(nodeCountAfterPass1, graphDb.graphifyDao().getAllNodesSnapshot().size)
            val updatedNode = graphDb.graphifyDao().findNodeByLabelAndCategory(
                label = "Unique Operative Fact",
                category = GraphifyDataSynchronizer.CATEGORY_ICYNIGMA_VAULT
            )
            assertNotNull(updatedNode)
            assertTrue(updatedNode!!.propertiesJson.contains("Updated fact payload v2"))
        } finally {
            coreDb.close()
            graphDb.close()
        }
    }

    @Test
    fun dataSyncWorker_executesViaTestListenableWorkerBuilderAndReturnsMetrics() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val worker = TestListenableWorkerBuilder<DataSyncWorker>(context)
            .setInputData(workDataOf(DataSyncWorker.KEY_SYNC_REASON to DataSyncWorker.REASON_MANUAL))
            .build()

        val result = worker.doWork()
        assertTrue(result is ListenableWorker.Result.Success)
        val output = (result as ListenableWorker.Result.Success).outputData
        assertEquals(DataSyncWorker.REASON_MANUAL, output.getString(DataSyncWorker.KEY_SYNC_REASON))
        assertTrue(output.getLong(DataSyncWorker.KEY_SYNCED_AT_MS, 0L) > 0L)
        assertTrue(output.getInt(DataSyncWorker.KEY_TOTAL_GRAPH_NODES, 0) >= 1)
    }

    @Test
    fun workManager_schedulesPeriodicAndImmediateSyncRequests() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val config = Configuration.Builder()
            .setMinimumLoggingLevel(Log.DEBUG)
            .setExecutor(SynchronousExecutor())
            .build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, config)
        val workManager = WorkManager.getInstance(context)
        val testDriver = WorkManagerTestInitHelper.getTestDriver(context)!!

        // 1. Periodic sync scheduling (15 min)
        DataSyncWorker.schedulePeriodic(context)
        val periodicInfos = workManager.getWorkInfosForUniqueWork(DataSyncWorker.UNIQUE_PERIODIC_WORK_NAME).get()
        assertEquals(1, periodicInfos.size)
        val periodicInfo = periodicInfos.first()
        assertEquals(WorkInfo.State.ENQUEUED, periodicInfo.state)
        assertTrue(periodicInfo.tags.contains(DataSyncWorker.WORK_TAG))

        testDriver.setPeriodDelayMet(periodicInfo.id)
        testDriver.setAllConstraintsMet(periodicInfo.id)
        val periodicAfterTrigger = workManager.getWorkInfoById(periodicInfo.id).get()
        assertNotNull(periodicAfterTrigger)
        assertTrue(
            periodicAfterTrigger!!.state == WorkInfo.State.ENQUEUED ||
                periodicAfterTrigger.state == WorkInfo.State.RUNNING ||
                periodicAfterTrigger.state == WorkInfo.State.SUCCEEDED
        )

        // 2. Immediate one-time sync trigger
        DataSyncWorker.triggerImmediateSync(context, DataSyncWorker.REASON_TASK_COMPLETE)
        val oneTimeInfos = workManager.getWorkInfosForUniqueWork(DataSyncWorker.UNIQUE_ONE_TIME_WORK_NAME).get()
        assertEquals(1, oneTimeInfos.size)
        val oneTimeInfo = oneTimeInfos.first()
        testDriver.setAllConstraintsMet(oneTimeInfo.id)

        var completedOneTime: WorkInfo? = null
        val deadlineMs = System.currentTimeMillis() + 5_000L
        while (System.currentTimeMillis() < deadlineMs) {
            shadowOf(Looper.getMainLooper()).idle()
            val current = workManager.getWorkInfoById(oneTimeInfo.id).get()
            if (current != null && current.state.isFinished) {
                completedOneTime = current
                break
            }
            Thread.sleep(25L)
        }
        assertNotNull(completedOneTime)
        assertEquals(WorkInfo.State.SUCCEEDED, completedOneTime!!.state)
        assertEquals(
            DataSyncWorker.REASON_TASK_COMPLETE,
            completedOneTime.outputData.getString(DataSyncWorker.KEY_SYNC_REASON)
        )
    }
}
