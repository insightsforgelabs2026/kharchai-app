package com.insightsforgelabs.kharchai.domain

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.insightsforgelabs.kharchai.data.db.KharchaiDatabase
import com.insightsforgelabs.kharchai.data.repo.ExpenseRepository
import com.insightsforgelabs.kharchai.ingest.IngestBus
import com.insightsforgelabs.kharchai.ingest.SyncBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.util.concurrent.TimeUnit

class ReconcileWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        return try {
            val db = KharchaiDatabase.getInstance(applicationContext)
            val repository = (IngestBus.sink as? ExpenseRepository) ?: ExpenseRepository(
                db.expenseDao(), db.profileDao(), db.categoryRuleDao(),
                db.accountDao(), db.upcomingPaymentDao(), db.failedPaymentEventDao(),
                db.balanceSnapshotDao(), applicationContext,
                CoroutineScope(SupervisorJob() + Dispatchers.IO)
            )
            SyncBridge.syncHistory(applicationContext, repository) { }
            repository.runReconciliation()
            LogReporter.log("info", "reconcile_tick", "completed")
            Result.success()
        } catch (t: Throwable) {
            LogReporter.log("warn", "reconcile_failed", t.javaClass.simpleName)
            Result.retry()
        }
    }

    companion object {
        private const val WORK_NAME = "kharchai_reconcile"
        private const val INITIAL_WORK_NAME = "kharchai_reconcile_now"

        fun enqueuePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<ReconcileWorker>(15, TimeUnit.MINUTES, 5, TimeUnit.MINUTES).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
            enqueueNow(context)
        }

        fun enqueueNow(context: Context) {
            WorkManager.getInstance(context).enqueueUniqueWork(
                INITIAL_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<ReconcileWorker>().build()
            )
        }
    }
}
