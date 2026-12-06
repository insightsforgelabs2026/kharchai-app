package com.insightsforgelabs.kharchai.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.insightsforgelabs.kharchai.BuildConfig
import com.insightsforgelabs.kharchai.data.i18n.AppStrings
import com.insightsforgelabs.kharchai.data.repo.Summary
import java.text.NumberFormat
import java.util.Locale

/**
 * Home = plain briefing. The deterministic engine + Kimi condense spending into a few
 * points ("where money is going, what to do"). Details live on the back screens
 * (History, Insights) — Home stays a briefing, not a dashboard.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    strings: AppStrings,
    summary: Summary?,
    briefingPoints: List<String>,
    monthLabel: String,
    processedLabel: String,
    onAddExpense: () -> Unit,
    onNavigateToDrafts: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToInsights: () -> Unit,
    onNavigateToAi: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onSyncSmsHistory: () -> Unit,
    onImportStatement: () -> Unit,
    onPasteSms: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.homeTitle) },
                actions = {
                    IconButton(onClick = onNavigateToSettings) {
                        Icon(Icons.Default.Settings, contentDescription = strings.settingsTitle)
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddExpense) {
                Icon(Icons.Default.Add, contentDescription = strings.addExpense)
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Compact total — context for the briefing, not the star of the screen
            item {
                MonthTotalCard(
                    strings = strings,
                    label = monthLabel,
                    totalPaise = summary?.totalThisMonthPaise ?: 0L,
                    incomePaise = summary?.incomeThisMonthPaise ?: 0L,
                    runwayPaise = summary?.runwayThisMonthPaise ?: 0L
                )
            }

            // The briefing — plain points, one insight + one action each
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = strings.briefingTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        briefingPoints.forEach { point ->
                            Text(
                                text = "• $point",
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = processedLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Navigation to details — back screens for users who want more
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(onClick = onNavigateToDrafts, modifier = Modifier.weight(1f)) {
                        Text(strings.drafts)
                    }
                    OutlinedButton(onClick = onNavigateToHistory, modifier = Modifier.weight(1f)) {
                        Text(strings.historyTitle)
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(onClick = onNavigateToInsights, modifier = Modifier.weight(1f)) {
                        Text(strings.insights)
                    }
                    OutlinedButton(onClick = onNavigateToAi, modifier = Modifier.weight(1f)) {
                        Text(strings.askAi)
                    }
                }
            }

            // Zero-permission ingestion actions
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onPasteSms,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.ContentPaste, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Paste SMS")
                    }
                    OutlinedButton(
                        onClick = onImportStatement,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Import CSV")
                    }
                }
            }

            if (summary == null || summary.totalThisMonthPaise == 0L) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (BuildConfig.SMS_INGEST_ENABLED) {
                            OutlinedButton(onClick = onSyncSmsHistory) {
                                Text(strings.syncHistoryTitle)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthTotalCard(strings: AppStrings, label: String, totalPaise: Long, incomePaise: Long, runwayPaise: Long) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = formatRupees(totalPaise),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            if (incomePaise > 0) {
                Text(
                    text = "${strings.incomeThisMonth}: ${formatRupees(incomePaise)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = "${strings.runwayLeft}: ${formatRupees(runwayPaise)}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

private fun formatRupees(paise: Long): String {
    val rupees = paise / 100.0
    val formatter = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
    return formatter.format(rupees)
}
