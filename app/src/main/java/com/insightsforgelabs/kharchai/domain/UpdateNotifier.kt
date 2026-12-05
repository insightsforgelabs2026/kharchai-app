package com.insightsforgelabs.kharchai.domain

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat

/**
 * Local "update available" notification — the app's push channel until FCM ships.
 * Fires once per app start when the backend manifest advertises a newer build.
 */
object UpdateNotifier {
    private const val CHANNEL_ID = "kharchai_updates"
    private const val NOTIFICATION_ID = 4201
    const val EXTRA_DOWNLOAD_URL = "kharchai.download_url"
    const val EXTRA_DOWNLOAD_VERSION = "kharchai.download_version"

    fun notifyIfNewer(context: Context, latest: LatestInfo, currentVersionName: String) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "App updates", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val tapIntent = Intent(context, Class.forName("com.insightsforgelabs.kharchai.MainActivity"))
            .putExtra(EXTRA_DOWNLOAD_URL, latest.apkUrl)
            .putExtra(EXTRA_DOWNLOAD_VERSION, latest.versionName)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val openIntent = PendingIntent.getActivity(
            context, 0, tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("KharchAI ${latest.versionName} available")
            .setContentText("You're on $currentVersionName. Tap to update in background.")
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }
}
