package com.example.sync

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.Operation
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.controlroom.data.ControlRoomGraphDatabase
import com.example.controlroom.domain.ControlRoomCoordinator
import com.example.data.local.IcynigmaDatabase
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Periodic WorkManager worker synchronizing local SQLite Graphify memory states between
 * the Icynigma.ai core Room database and the ControlRoom automation module.
 */
class DataSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val reason = inputData.getString(KEY_SYNC_REASON).orEmpty().ifBlank { REASON_PERIODIC }
        try {
            val icynigmaDb = IcynigmaDatabase.getInstance(applicationContext)
            val controlRoomDb = ControlRoomGraphDatabase.getInstance(applicationContext)
            val summary = GraphifyDataSynchronizer(
                icynigmaDb = icynigmaDb,
                controlRoomDb = controlRoomDb
            ).synchronize(reason = reason)

            runCatching {
                ControlRoomCoordinator.getInstance(applicationContext).recordSyncSummary(summary)
            }

            Result.success(
                workDataOf(
                    KEY_SYNC_REASON to summary.reason,
                    KEY_CORE_TO_GRAPH_COUNT to summary.coreToGraphUpserts,
                    KEY_GRAPH_TO_CORE_COUNT to summary.graphToCoreUpserts,
                    KEY_EDGES_LINKED_COUNT to summary.edgesLinked,
                    KEY_TOTAL_GRAPH_NODES to summary.totalGraphNodes,
                    KEY_TOTAL_CORE_FACTS to summary.totalCoreFacts,
                    KEY_SYNCED_AT_MS to summary.syncedAtMs
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Log.e(TAG, "Graphify data sync failed (attempt=$runAttemptCount, reason=$reason)", t)
            if (runAttemptCount < MAX_RETRY_ATTEMPTS) {
                Result.retry()
            } else {
                Result.failure(
                    workDataOf(
                        KEY_SYNC_REASON to reason,
                        KEY_ERROR_MESSAGE to (t.message ?: t::class.java.simpleName)
                    )
                )
            }
        }
    }

    companion object {
        private const val TAG = "DataSyncWorker"
        private const val MAX_RETRY_ATTEMPTS = 3

        const val UNIQUE_PERIODIC_WORK_NAME = "icynigma_controlroom_graphify_periodic_sync"
        const val UNIQUE_ONE_TIME_WORK_NAME = "icynigma_controlroom_graphify_immediate_sync"
        const val WORK_TAG = "graphify_sync"

        const val KEY_SYNC_REASON = "sync_reason"
        const val KEY_CORE_TO_GRAPH_COUNT = "core_to_graph_count"
        const val KEY_GRAPH_TO_CORE_COUNT = "graph_to_core_count"
        const val KEY_EDGES_LINKED_COUNT = "edges_linked_count"
        const val KEY_TOTAL_GRAPH_NODES = "total_graph_nodes"
        const val KEY_TOTAL_CORE_FACTS = "total_core_facts"
        const val KEY_SYNCED_AT_MS = "synced_at_ms"
        const val KEY_ERROR_MESSAGE = "error_message"

        const val REASON_PERIODIC = "periodic"
        const val REASON_MANUAL = "manual"
        const val REASON_TASK_COMPLETE = "task_complete"
        const val REASON_CORE_MEMORY_UPDATED = "core_memory_updated"

        fun buildLocalSyncConstraints(): Constraints = Constraints.Builder()
            .setRequiresBatteryNotLow(false)
            .setRequiresStorageNotLow(true)
            .build()

        fun buildPeriodicRequest(
            repeatIntervalMinutes: Long = 15L,
            flexIntervalMinutes: Long = 5L
        ): PeriodicWorkRequest {
            val safeRepeatMinutes = repeatIntervalMinutes.coerceAtLeast(
                TimeUnit.MILLISECONDS.toMinutes(PeriodicWorkRequest.MIN_PERIODIC_INTERVAL_MILLIS)
            )
            val safeFlexMinutes = flexIntervalMinutes
                .coerceAtLeast(TimeUnit.MILLISECONDS.toMinutes(PeriodicWorkRequest.MIN_PERIODIC_FLEX_MILLIS))
                .coerceAtMost(safeRepeatMinutes)

            return PeriodicWorkRequestBuilder<DataSyncWorker>(
                safeRepeatMinutes,
                TimeUnit.MINUTES,
                safeFlexMinutes,
                TimeUnit.MINUTES
            )
                .setConstraints(buildLocalSyncConstraints())
                .setInputData(workDataOf(KEY_SYNC_REASON to REASON_PERIODIC))
                .addTag(WORK_TAG)
                .build()
        }

        fun schedulePeriodic(
            context: Context,
            repeatIntervalMinutes: Long = 15L,
            flexIntervalMinutes: Long = 5L
        ): Operation? {
            return runCatching {
                WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                    UNIQUE_PERIODIC_WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    buildPeriodicRequest(
                        repeatIntervalMinutes = repeatIntervalMinutes,
                        flexIntervalMinutes = flexIntervalMinutes
                    )
                )
            }.onFailure { err ->
                Log.w(TAG, "Unable to schedule periodic Graphify sync: ${err.message}")
            }.getOrNull()
        }

        fun triggerImmediateSync(
            context: Context,
            reason: String = REASON_MANUAL
        ): Operation? {
            return runCatching {
                val request = OneTimeWorkRequestBuilder<DataSyncWorker>()
                    .setConstraints(buildLocalSyncConstraints())
                    .setInputData(workDataOf(KEY_SYNC_REASON to reason))
                    .addTag(WORK_TAG)
                    .build()

                WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                    UNIQUE_ONE_TIME_WORK_NAME,
                    ExistingWorkPolicy.REPLACE,
                    request
                )
            }.onFailure { err ->
                Log.w(TAG, "Unable to enqueue immediate Graphify sync: ${err.message}")
            }.getOrNull()
        }
    }
}
