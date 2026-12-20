package com.insightsforgelabs.kharchai.domain

import android.app.DownloadManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Environment
import androidx.core.app.NotificationCompat

/**
 * Background APK updater: taps on the update notification enqueue a DownloadManager
 * download; when it finishes, a "tap to install" notification opens the package installer.
 */
object UpdateDownloader {
    private const val CHANNEL_ID = "kharchai_updates"
    private const val INSTALL_NOTIFICATION_ID = 4202
    private const val APK_NAME = "kharchai-update.apk"

    fun start(context: Context, url: String, versionName: String) {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle("KharchAI $versionName")
            .setDescription("Downloading update in background…")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
            .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, APK_NAME)
            .setMimeType("application/vnd.android.package-archive")
        val downloadId = dm.enqueue(request)

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1)
                if (id != downloadId) return
                try { ctx.unregisterReceiver(this) } catch (_: Exception) {}
                val apkUri = dm.getUriForDownloadedFile(downloadId)
                if (apkUri == null) {
                    LogReporter.log("error", "update_download_failed", "uri null")
                    return
                }
                notifyReadyToInstall(ctx, apkUri, versionName)
                LogReporter.log("info", "update_downloaded", versionName)
            }
        }
        context.registerReceiver(
            receiver,
            IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
            Context.RECEIVER_NOT_EXPORTED
        )
    }

    private fun notifyReadyToInstall(context: Context, apkUri: Uri, versionName: String) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "App updates", NotificationManager.IMPORTANCE_HIGH)
        )
        val installIntent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(apkUri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        val pending = PendingIntent.getActivity(
            context, 0, installIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("KharchAI $versionName downloaded")
            .setContentText("Tap to install the update.")
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        manager.notify(INSTALL_NOTIFICATION_ID, notification)
    }
}
