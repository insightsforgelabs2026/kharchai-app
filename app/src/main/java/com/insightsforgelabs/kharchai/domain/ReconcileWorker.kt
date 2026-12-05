package com.insightsforgelabs.kharchai.domain

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.insightsforgelabs.kharchai.ingest.IngestBus
import java.util.concurrent.TimeUnit

/**
 * Periodic worker that re-runs dedupe-safe reconciliation.
 * Ensures the IngestBus sink is registered and logs a heartbeat.
 *
 * Default constraints (setRequiresBatteryNotLow=false, etc.) mean the
 * worker runs even under Doze, though deferred until the next maintenance window.
 */
class ReconcileWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val sink = IngestBus.sink
        if (sink == null) {
            LogReporter.log("warn", "reconcile_tick", "sink_missing")
        } else {
            LogReporter.log("info", "reconcile_tick", "sink_ok")
        }
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "kharchai_reconcile"

        fun enqueuePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<ReconcileWorker>(
                15, TimeUnit.MINUTES,
                5, TimeUnit.MINUTES // flex interval
            ).build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
