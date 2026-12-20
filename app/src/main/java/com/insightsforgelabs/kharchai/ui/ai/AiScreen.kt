package com.insightsforgelabs.kharchai.ui.ai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.insightsforgelabs.kharchai.data.ai.ModelManager
import com.insightsforgelabs.kharchai.data.i18n.AppStrings
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiScreen(
    strings: AppStrings,
    modelManager: ModelManager,
    onBack: () -> Unit,
    onAsk: (suspend (String) -> String)? = null,
    onlineEnabled: Boolean = false,
    modelDownloadAvailable: Boolean = false,
    modifier: Modifier = Modifier
) {
    val status by modelManager.status.collectAsState()
    val scope = rememberCoroutineScope()
    val cloudTitle = if (onlineEnabled) strings.aiCloudTitle else "Ask AI (offline rules)"
    val cloudDescription = when {
        onlineEnabled -> "Kimi answers online using your question and complete transaction rows, including notes. Offline rules answer if the service is unavailable."
        modelDownloadAvailable -> "Online AI is off. Built-in rules answer on this phone. You can enable online features in Settings."
        else -> "Built-in rules answer on this phone. This build has no Internet permission."
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.aiTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.cancel)
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1) Ask card — always available. Backend Kimi AI answers online;
            //    deterministic local rules answer when offline. No download needed.
            if (onAsk != null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = cloudTitle,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = cloudDescription,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        var question by remember { mutableStateOf("") }
                        var answer by remember { mutableStateOf<String?>(null) }
                        var asking by remember { mutableStateOf(false) }
                        androidx.compose.material3.OutlinedTextField(
                            value = question,
                            onValueChange = { question = it },
                            label = { Text(strings.aiAskHint) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                scope.launch {
                                    asking = true
                                    answer = try { onAsk(question) } catch (t: Throwable) {
                                        "Sorry, couldn't answer that."
                                    }
                                    asking = false
                                }
                            },
                            enabled = question.isNotBlank() && !asking,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (asking) "…" else strings.aiAskButton)
                        }
                        answer?.let {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = it,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // 2) Optional offline pack — download starts only after an explicit tap.
            if (modelDownloadAvailable) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = strings.aiOfflinePackTitle,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = strings.aiDownloadSize,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    when (val s = status) {
                        is ModelManager.ModelStatus.NotDownloaded -> {
                            OutlinedButton(
                                onClick = { scope.launch { modelManager.download() } },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(strings.aiDownloadButton)
                            }
                        }
                        is ModelManager.ModelStatus.Downloading -> {
                            LinearProgressIndicator(
                                progress = { s.progress },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "%.0f%% — %.1f / %.1f MB".format(
                                    s.progress * 100,
                                    s.downloadedBytes / 1048576.0,
                                    s.totalBytes / 1048576.0
                                ),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { scope.launch { modelManager.cancel() } },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(strings.cancel)
                            }
                        }
                        is ModelManager.ModelStatus.Downloaded -> {
                            Text(
                                text = strings.aiReady,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = { scope.launch { modelManager.delete() } },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(strings.aiDeleteModel)
                            }
                        }
                        is ModelManager.ModelStatus.Error -> {
                            Text(
                                text = "${strings.aiDownloadFailed}: ${s.message}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = { scope.launch { modelManager.download() } },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(strings.aiRetry)
                            }
                        }
                    }
                }
            }
            }
        }
    }
}
