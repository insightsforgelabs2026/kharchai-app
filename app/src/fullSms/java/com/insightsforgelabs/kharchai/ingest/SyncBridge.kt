package com.insightsforgelabs.kharchai.ingest

import android.Manifest
import android.content.Context
import com.insightsforgelabs.kharchai.data.db.KharchaiDatabase
import com.insightsforgelabs.kharchai.data.repo.ExpenseRepository
import com.insightsforgelabs.kharchai.domain.LogReporter
import com.insightsforgelabs.kharchai.ingest.permissions.PermissionFlows
import com.insightsforgelabs.kharchai.ingest.sms.SmsHistorySync

object SyncBridge {
    fun hasPermission(context: Context): Boolean = PermissionFlows.hasSmsPermission(context)

    fun requiredPermissions(): Array<String> =
        arrayOf(Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS)

    /**
     * Runs SMS history sync. Returns the number of new transactions inserted,
     * or -1 if the sync failed (exception is caught, logged, and -1 returned).
     */
    suspend fun syncHistory(
        context: Context,
        repository: ExpenseRepository,
        onProgress: (String) -> Unit
    ): Int {
        LogReporter.log("info", "sync_started", "")
        return try {
            val db = KharchaiDatabase.getInstance(context)
            val sync = SmsHistorySync(context, db.expenseDao(), repository)
            val report = sync.syncLastMonths(onProgress = onProgress)
            val count = report.imported
            repository.recordSync(count = count)
            LogReporter.log("info", "sync_completed", "new=$count")
            count
        } catch (e: Exception) {
            LogReporter.log("error", "sync_failed", e.message ?: "unknown")
            -1
        }
    }
}
