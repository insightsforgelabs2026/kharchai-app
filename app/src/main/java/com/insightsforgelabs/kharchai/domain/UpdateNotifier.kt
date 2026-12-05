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

    fun notifyIfNewer(context: Context, latest: LatestInfo, currentVersionName: String) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "App updates", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val openIntent = PendingIntent.getActivity(
            context, 0,
            Intent(Intent.ACTION_VIEW, Uri.parse(latest.apkUrl)),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("KharchAI ${latest.versionName} available")
            .setContentText("You're on $currentVersionName. Tap to download the update.")
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }
}
