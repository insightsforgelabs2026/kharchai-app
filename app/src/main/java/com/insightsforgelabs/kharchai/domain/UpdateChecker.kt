package com.insightsforgelabs.kharchai.domain

import com.insightsforgelabs.kharchai.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request

class UpdateChecker {
    private val client = OkHttpClient()
    private val json = Json { ignoreUnknownKeys = true }
    private val url = "https://raw.githubusercontent.com/insightsforgelabs2026/kharchai-app/main/updates/latest.json"

    suspend fun check(): LatestInfo? = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder().url(url).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val body = response.body?.string() ?: return@withContext null
                val manifest = json.decodeFromString<UpdateManifest>(body)
                val info = manifest.select(BuildConfig.SMS_INGEST_ENABLED)
                if (info != null && info.versionCode > BuildConfig.VERSION_CODE) info else null
            }
        } catch (e: Exception) {
            null
        }
    }
}

@Serializable
data class UpdateManifest(
    val versionName: String,
    val versionCode: Int,
    val apkUrl: String,
    val fullSmsVersionName: String? = null,
    val fullSmsVersionCode: Int? = null,
    val fullSmsApkUrl: String? = null
) {
    /**
     * Selects only the artifact built for the installed flavor. In particular,
     * fullSms must never fall back to the safe package or its applicationId.
     */
    fun select(fullSms: Boolean): LatestInfo? {
        if (!fullSms) return LatestInfo(versionName, versionCode, apkUrl)
        val name = fullSmsVersionName ?: return null
        val code = fullSmsVersionCode ?: return null
        val url = fullSmsApkUrl ?: return null
        if (name.isBlank() || url.isBlank()) return null
        return LatestInfo(name, code, url)
    }
}

data class LatestInfo(
    val versionName: String,
    val versionCode: Int,
    val apkUrl: String
)
