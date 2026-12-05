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
    private val url = "https://kharchai-api-production.up.railway.app/api/update/latest"

    suspend fun check(): LatestInfo? = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder().url(url).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val body = response.body?.string() ?: return@withContext null
                val info = json.decodeFromString<LatestInfo>(body)
                if (info.versionCode > BuildConfig.VERSION_CODE) info else null
            }
        } catch (e: Exception) {
            null
        }
    }
}

@Serializable
data class LatestInfo(
    val versionName: String,
    val versionCode: Int,
    val apkUrl: String
)
