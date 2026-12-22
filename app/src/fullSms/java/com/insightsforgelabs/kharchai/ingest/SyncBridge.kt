package com.insightsforgelabs.kharchai.ingest

import android.content.Context
import com.insightsforgelabs.kharchai.BuildConfig
import com.insightsforgelabs.kharchai.data.db.KharchaiDatabase
import com.insightsforgelabs.kharchai.data.repo.ExpenseRepository
import com.insightsforgelabs.kharchai.domain.LogReporter
import com.insightsforgelabs.kharchai.ingest.permissions.PermissionFlows
import com.insightsforgelabs.kharchai.ingest.sms.SmsHistorySync
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

object SyncBridge {
    private val syncMutex = Mutex()

    fun hasPermission(context: Context): Boolean = PermissionFlows.hasSmsPermission(context)

    fun requiredPermissions(): Array<String> = PermissionFlows.smsPermissionsArray()

    /**
     * Runs SMS history sync. Returns the number of new transactions inserted,
     * or -1 if the sync failed (exception is caught, logged, and -1 returned).
     */
    suspend fun syncHistory(
        context: Context,
        repository: ExpenseRepository,
        onProgress: (String) -> Unit
    ): Int {
        LogReporter.log("info", "sync_started", "versionCode=${BuildConfig.VERSION_CODE}")
        return try {
            if (!hasPermission(context)) {
                LogReporter.log("error", "sync_failed", "SMS permission missing at execution")
                return -1
            }
            val db = KharchaiDatabase.getInstance(context)
            val sync = SmsHistorySync(context, db.expenseDao(), repository)
            val report = syncMutex.withLock {
                sync.syncLastMonths(onProgress = onProgress)
            }
            LogReporter.log(
                "info", "sync_completed",
                "new=${report.imported} scanned=${report.scanned} skipped=${report.skipped} failed=${report.failed}"
            )
            report.imported
        } catch (e: Throwable) {
            LogReporter.log(
                "error", "sync_failed",
                "${e.javaClass.simpleName}: ${e.message ?: "unknown"}"
            )
            -1
        }
    }
}
