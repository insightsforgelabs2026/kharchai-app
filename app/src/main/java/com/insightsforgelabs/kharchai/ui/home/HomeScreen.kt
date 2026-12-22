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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.insightsforgelabs.kharchai.BuildConfig
import com.insightsforgelabs.kharchai.data.i18n.AppStrings
import com.insightsforgelabs.kharchai.data.repo.Summary
import com.insightsforgelabs.kharchai.domain.BriefingPoint
import com.insightsforgelabs.kharchai.domain.BriefingTarget
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    strings: AppStrings,
    summary: Summary?,
    briefingPoints: List<BriefingPoint>,
    monthLabel: String,
    processedLabel: String,
    syncLabel: String,
    isSyncing: Boolean,
    onAddExpense: () -> Unit,
    onNavigateToDrafts: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToInsights: () -> Unit,
    onNavigateToAi: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToAccounts: () -> Unit,
    onNavigateToPlanned: () -> Unit,
    onOpenBriefing: (BriefingPoint) -> Unit,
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
            modifier = modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                MonthTotalCard(
                    strings = strings,
                    label = monthLabel,
                    creditPaise = summary?.creditThisMonthPaise ?: 0L,
                    debitPaise = summary?.debitThisMonthPaise ?: 0L
                )
            }

            // Account chips + quick nav
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = false, onClick = onNavigateToAccounts, label = { Text("Accounts") })
                    FilterChip(selected = false, onClick = onNavigateToPlanned, label = { Text("Planned") })
                }
            }

            if (briefingPoints.isNotEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Text(
                                text = strings.briefingTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            briefingPoints.forEach { point ->
                                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                    Text(text = "• ${point.text}", style = MaterialTheme.typography.bodyLarge)
                                    TextButton(onClick = { onOpenBriefing(point) }) {
                                        Text(
                                            if (point.target == BriefingTarget.PLANNED) strings.viewPlanned
                                            else strings.viewTransactions
                                        )
                                    }
                                }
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
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = onNavigateToDrafts, modifier = Modifier.weight(1f)) { Text(strings.drafts) }
                    OutlinedButton(onClick = onNavigateToHistory, modifier = Modifier.weight(1f)) { Text(strings.historyTitle) }
                }
            }
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = onNavigateToInsights, modifier = Modifier.weight(1f)) { Text(strings.insights) }
                    OutlinedButton(onClick = onNavigateToAi, modifier = Modifier.weight(1f)) { Text(strings.askAi) }
                }
            }

            // Sync action (SMS build only — safe build gets Paste/Import instead)
            if (BuildConfig.SMS_INGEST_ENABLED) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        onClick = onSyncSmsHistory,
                        enabled = !isSyncing,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(modifier = Modifier.width(16.dp).height(16.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Syncing…")
                        } else {
                            Icon(Icons.Default.Sync, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Sync")
                        }
                    }
                    OutlinedButton(onClick = onPasteSms, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.ContentPaste, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Paste")
                    }
                }
            }
            } else {
            item {
                OutlinedButton(onClick = onPasteSms, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.ContentPaste, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Paste bank SMS")
                }
            }
            item {
                Text(
                    text = "Offline build — no SMS access. Add transactions with Paste or Import CSV.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            }
            item {
                OutlinedButton(onClick = onImportStatement, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.UploadFile, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Import CSV")
                }
            }

            // Sync footer
            if (syncLabel.isNotBlank()) {
                item {
                    Text(
                        text = syncLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }

            if (summary == null || summary.totalThisMonthPaise == 0L) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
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
private fun MonthTotalCard(strings: AppStrings, label: String, creditPaise: Long, debitPaise: Long) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = strings.balanceLabel, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text(
                text = formatRupees(creditPaise - debitPaise),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = "${strings.creditsLabel}: ${formatRupees(creditPaise)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = "${strings.debitsLabel}: ${formatRupees(debitPaise)}",
                    style = MaterialTheme.typography.bodyMedium,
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
