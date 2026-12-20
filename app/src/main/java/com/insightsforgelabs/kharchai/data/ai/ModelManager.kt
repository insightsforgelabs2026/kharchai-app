package com.insightsforgelabs.kharchai.data.ai

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Call
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Manages the optional on-device AI model.
 * Downloads once over Wi-Fi, streams to a .part file, atomically renames on success.
 * Nothing about the user's data ever leaves the phone — the model file is the only network transfer.
 */
class ModelManager(private val context: Context) {

    sealed interface ModelStatus {
        data object NotDownloaded : ModelStatus
        data class Downloading(val progress: Float, val downloadedBytes: Long, val totalBytes: Long) : ModelStatus
        data class Downloaded(val bytes: Long) : ModelStatus
        data class Error(val message: String) : ModelStatus
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    private val modelDir: File get() = File(context.filesDir, "models")
    private val modelFile: File get() = File(modelDir, MODEL_FILE_NAME)
    private val partFile: File get() = File(modelDir, "$MODEL_FILE_NAME.part")

    @Volatile private var activeCall: Call? = null
    @Volatile private var cancelRequested = false

    private val _status = MutableStateFlow<ModelStatus>(
        if (modelFile.exists() && modelFile.length() > 0) ModelStatus.Downloaded(modelFile.length())
        else ModelStatus.NotDownloaded
    )
    val status: StateFlow<ModelStatus> = _status

    fun isDownloaded(): Boolean = modelFile.exists() && modelFile.length() > 0

    suspend fun download() = withContext(Dispatchers.IO) {
        if (isDownloaded()) {
            _status.value = ModelStatus.Downloaded(modelFile.length())
            return@withContext
        }
        cancelRequested = false
        try {
            modelDir.mkdirs()
            val request = Request.Builder().url(MODEL_URL).build()
            val call = client.newCall(request)
            activeCall = call
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    _status.value = ModelStatus.Error("Server returned ${response.code}")
                    return@withContext
                }
                val body = response.body ?: run {
                    _status.value = ModelStatus.Error("Empty response")
                    return@withContext
                }
                val total = body.contentLength().coerceAtLeast(1L)
                var downloaded = 0L
                body.byteStream().use { input ->
                    partFile.outputStream().buffered().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            _status.value = ModelStatus.Downloading(
                                progress = downloaded.toFloat() / total,
                                downloadedBytes = downloaded,
                                totalBytes = total
                            )
                        }
                        output.flush()
                    }
                }
                if (partFile.renameTo(modelFile)) {
                    _status.value = ModelStatus.Downloaded(modelFile.length())
                } else {
                    partFile.delete()
                    _status.value = ModelStatus.Error("Could not save model file")
                }
            }
        } catch (ce: CancellationException) {
            partFile.delete()
            _status.value = ModelStatus.NotDownloaded
            throw ce
        } catch (t: Throwable) {
            partFile.delete()
            _status.value = if (cancelRequested) ModelStatus.NotDownloaded else ModelStatus.Error(t.message ?: "Download failed")
        } finally {
            activeCall = null
        }
    }

    suspend fun cancel() = withContext(Dispatchers.IO) {
        cancelRequested = true
        activeCall?.cancel()
        partFile.delete()
        _status.value = ModelStatus.NotDownloaded
    }

    suspend fun delete() = withContext(Dispatchers.IO) {
        modelFile.delete()
        partFile.delete()
        _status.value = ModelStatus.NotDownloaded
    }

    companion object {
        const val MODEL_URL = "https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/qwen2.5-0.5b-instruct-q4_k_m.gguf"
        const val MODEL_FILE_NAME = "qwen.gguf"
        const val MODEL_SIZE_LABEL = "~400 MB"
    }
}
