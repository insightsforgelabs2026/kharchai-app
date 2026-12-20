package com.insightsforgelabs.kharchai.domain

import android.content.Context
import android.provider.Settings
import com.insightsforgelabs.kharchai.BuildConfig
import com.insightsforgelabs.kharchai.data.remote.ApiClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Reports crashes and key events to the KharchAI backend so the team can see and
 * fix bugs without waiting for user reports. All calls are fire-and-forget and
 * never block the UI. No SMS bodies, notes, or amounts are ever sent.
 */
object LogReporter {

    private val api = ApiClient()
    private val scope = CoroutineScope(Dispatchers.IO)
    private var deviceId: String = "unknown"

    private var enabled = false

    fun setEnabled(value: Boolean) {
        enabled = BuildConfig.SMS_INGEST_ENABLED && value
    }

    fun install(context: Context) {
        if (!BuildConfig.SMS_INGEST_ENABLED) return
        deviceId = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) ?: "unknown"
        enabled = true
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            log("error", "crash", "${throwable.javaClass.simpleName}: ${throwable.message}")
            previous?.uncaughtException(thread, throwable)
        }
        log("info", "app_start", "version=${BuildConfig.VERSION_NAME} versionCode=${BuildConfig.VERSION_CODE} flavor=${if (BuildConfig.SMS_INGEST_ENABLED) "fullSms" else "playProtectSafe"}")
    }

    fun log(level: String, event: String, detail: String) {
        if (!enabled) return
        scope.launch {
            api.postLog(deviceId, BuildConfig.VERSION_NAME, level, event, detail.take(1500))
        }
    }

    fun deviceId(): String = deviceId
}
