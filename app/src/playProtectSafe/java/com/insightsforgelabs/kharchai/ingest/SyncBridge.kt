package com.insightsforgelabs.kharchai.ingest

import android.content.Context
import com.insightsforgelabs.kharchai.data.repo.ExpenseRepository

object SyncBridge {
    fun hasPermission(context: Context): Boolean = false
    fun requiredPermissions(): Array<String> = emptyArray()
    suspend fun syncHistory(context: Context, repository: ExpenseRepository, onProgress: (String) -> Unit): Int = 0
}
