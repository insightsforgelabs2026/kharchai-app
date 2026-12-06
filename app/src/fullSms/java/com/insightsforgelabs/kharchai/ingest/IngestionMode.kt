package com.insightsforgelabs.kharchai.ingest

import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.insightsforgelabs.kharchai.BuildConfig
import com.insightsforgelabs.kharchai.ingest.permissions.PermissionFlows

enum class IngestionMode {
    DIRECT_SMS,
    NOTIFICATION_LISTENER,
    MANUAL_ONLY
}

object IngestionModeResolver {
    fun resolve(context: Context): IngestionMode {
        if (!BuildConfig.SMS_INGEST_ENABLED) return IngestionMode.MANUAL_ONLY

        val hasSms = ContextCompat.checkSelfPermission(
            context, android.Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED

        val hasNotification = PermissionFlows.hasNotificationListenerPermission(context)

        return when {
            hasSms -> IngestionMode.DIRECT_SMS
            hasNotification -> IngestionMode.NOTIFICATION_LISTENER
            else -> IngestionMode.MANUAL_ONLY
        }
    }
}
