package com.insightsforgelabs.kharchai.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Thin client for the KharchAI backend (kharchai-api).
 * Used for (a) bug/event logging so the team can see issues without user reports,
 * and (b) Kimi AI answers via the server proxy (no on-device model needed).
 * Privacy floor: callers must never send SMS bodies, expense notes, or amounts.
 */
class ApiClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val json = "application/json; charset=utf-8".toMediaType()

    /** Fire-and-forget event log. Never throws — logging must never break the app. */
    suspend fun postLog(deviceId: String, appVersion: String, level: String, event: String, detail: String) {
        withContext(Dispatchers.IO) {
            try {
                val body = JSONObject()
                    .put("deviceId", deviceId)
                    .put("appVersion", appVersion)
                    .put("level", level)
                    .put("event", event)
                    .put("detail", detail)
                    .toString().toRequestBody(json)
                val request = Request.Builder().url("$BASE_URL/api/logs").post(body).build()
                client.newCall(request).execute().use { /* ignore response */ }
            } catch (_: Exception) { /* offline or backend down — drop silently */ }
        }
    }

    /** Ask Kimi via backend. Returns answer text or null when unavailable (caller falls back to local rules). */
    suspend fun chat(deviceId: String, appVersion: String, question: String, contextJson: JSONObject): String? =
        withContext(Dispatchers.IO) {
            try {
                val body = JSONObject()
                    .put("deviceId", deviceId)
                    .put("appVersion", appVersion)
                    .put("question", question)
                    .put("context", contextJson)
                    .toString().toRequestBody(json)
                val request = Request.Builder().url("$BASE_URL/api/ai/chat").post(body).build()
                client.newCall(request).execute().use { resp ->
                    val text = resp.body?.string() ?: return@use null
                    val obj = JSONObject(text)
                    if (obj.optBoolean("ok")) obj.optString("answer").ifBlank { null } else null
                }
            } catch (_: Exception) { null }
        }

    /** Plain briefing bullets from backend. Returns null when unavailable — caller uses local fallback. */
    suspend fun briefing(deviceId: String, appVersion: String, contextJson: JSONObject): List<String>? =
        withContext(Dispatchers.IO) {
            try {
                val body = JSONObject()
                    .put("deviceId", deviceId)
                    .put("appVersion", appVersion)
                    .put("context", contextJson)
                    .toString().toRequestBody(json)
                val request = Request.Builder().url("$BASE_URL/api/ai/briefing").post(body).build()
                client.newCall(request).execute().use { resp ->
                    val text = resp.body?.string() ?: return@use null
                    val obj = JSONObject(text)
                    if (!obj.optBoolean("ok")) return@use null
                    val arr = obj.optJSONArray("points") ?: return@use null
                    (0 until arr.length()).map { arr.getString(it) }.filter { it.isNotBlank() }
                }
            } catch (_: Exception) { null }
        }

    /** Fetch server-driven category rules (team can tune without shipping an APK). */
    suspend fun fetchRules(): JSONObject? = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder().url("$BASE_URL/api/rules").get().build()
            client.newCall(request).execute().use { resp ->
                val text = resp.body?.string() ?: return@use null
                JSONObject(text)
            }
        } catch (_: Exception) { null }
    }

    companion object {
        const val BASE_URL = "https://kharchai-api-production.up.railway.app"
    }
}
