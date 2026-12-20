package com.insightsforgelabs.kharchai.domain

import android.app.DownloadManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import androidx.core.app.NotificationCompat

object UpdateDownloader {
    private const val CHANNEL_ID = "kharchai_updates"
    private const val INSTALL_NOTIFICATION_ID = 4202
    private const val PREFS_NAME = "kharchai_update_download"
    private const val KEY_DOWNLOAD_ID = "download_id"
    private const val KEY_VERSION_NAME = "version_name"

    fun start(context: Context, url: String, versionName: String) {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle("KharchAI $versionName")
            .setDescription("Downloading update in background…")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(
                Environment.DIRECTORY_DOWNLOADS,
                "KharchAI-$versionName.apk"
            )
            .setMimeType("application/vnd.android.package-archive")
        val downloadId = dm.enqueue(request)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putLong(KEY_DOWNLOAD_ID, downloadId)
            .putString(KEY_VERSION_NAME, versionName)
            .apply()
    }

    fun onDownloadComplete(context: Context, downloadId: Long) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (downloadId != prefs.getLong(KEY_DOWNLOAD_ID, -1L)) return
        val versionName = prefs.getString(KEY_VERSION_NAME, null) ?: "update"
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val apkUri = dm.getUriForDownloadedFile(downloadId)
        if (apkUri == null) {
            LogReporter.log("error", "update_download_failed", "uri null")
            return
        }
        notifyReadyToInstall(context, apkUri, versionName)
        LogReporter.log("info", "update_downloaded", versionName)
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
            context, INSTALL_NOTIFICATION_ID, installIntent,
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
