package com.insightsforgelabs.kharchai.ui.insights

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import com.insightsforgelabs.kharchai.data.i18n.AppStrings
import com.insightsforgelabs.kharchai.data.repo.RecurringItem
import com.insightsforgelabs.kharchai.data.repo.Suggestion
import com.insightsforgelabs.kharchai.data.repo.Summary
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InsightsScreen(
    strings: AppStrings,
    summary: Summary?,
    onBack: () -> Unit,
    onAskAi: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.insightsTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.cancel)
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (summary?.suggestions?.isNotEmpty() == true) {
                item { Text(text = strings.suggestionsTitle, style = MaterialTheme.typography.titleLarge) }
                items(summary.suggestions) { suggestion -> SuggestionCard(suggestion = suggestion) }
            }

            if (summary?.subscriptions?.isNotEmpty() == true) {
                item { Text(text = strings.subscriptions, style = MaterialTheme.typography.titleLarge) }
                items(summary.subscriptions) { item -> RecurringCard(item = item) }
            }

            if (summary != null && summary.byCategory.isNotEmpty()) {
                item { LeakCard(strings = strings, summary = summary) }
            }

            // Month comparison
            if (summary != null) {
                item { MonthComparisonCard(summary = summary) }
            }

            // Cash flow
            if (summary != null) {
                item { CashFlowCard(summary = summary) }
            }

            if (summary?.forecastNextMonthPaise != null && summary.forecastNextMonthPaise > 0) {
                item { ForecastCard(strings = strings, forecastPaise = summary.forecastNextMonthPaise) }
            }

            item {
                OutlinedButton(onClick = onAskAi, modifier = Modifier.fillMaxWidth()) { Text(strings.askAi) }
            }

            if (summary == null || summary.subscriptions.isNullOrEmpty() && summary.suggestions.isNullOrEmpty()) {
                item {
                    Column(modifier = Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = strings.noExpenses, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun SuggestionCard(suggestion: Suggestion) {
    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = suggestion.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onTertiaryContainer, fontWeight = FontWeight.Medium)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = suggestion.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
        }
    }
}

@Composable
private fun RecurringCard(item: RecurringItem) {
    val formatter = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text(text = item.merchant.ifBlank { item.category }, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text(text = "~${formatter.format(item.amountPaise / 100.0)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(text = "${item.frequencyMonths}mo", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun LeakCard(strings: AppStrings, summary: Summary) {
    val formatter = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
    val total = summary.byCategory.values.sum().takeIf { it > 0 } ?: 1L
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = strings.leakTitle, style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(8.dp))
            summary.byCategory.entries.sortedByDescending { it.value }.forEach { (category, paise) ->
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(text = category, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Text(text = "${formatter.format(paise / 100.0)} (${(paise * 100 / total)}%)", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun MonthComparisonCard(summary: Summary) {
    val formatter = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = "This month", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("Income", style = MaterialTheme.typography.bodySmall)
                    Text(formatter.format(summary.incomeThisMonthPaise / 100.0), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                }
                Column {
                    Text("Spend", style = MaterialTheme.typography.bodySmall)
                    Text(formatter.format(summary.totalThisMonthPaise / 100.0), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                }
                Column {
                    Text("Runway", style = MaterialTheme.typography.bodySmall)
                    Text(formatter.format(summary.runwayThisMonthPaise / 100.0), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun CashFlowCard(summary: Summary) {
    val formatter = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = "Cash flow", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Inflows", style = MaterialTheme.typography.bodySmall)
                Text(formatter.format((summary.incomeThisMonthPaise + summary.refundThisMonthPaise + summary.transferInThisMonthPaise) / 100.0), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Outflows", style = MaterialTheme.typography.bodySmall)
                Text(formatter.format((summary.grossSpendThisMonthPaise + summary.transferThisMonthPaise) / 100.0), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Net", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                Text(formatter.format(summary.runwayThisMonthPaise / 100.0), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ForecastCard(strings: AppStrings, forecastPaise: Long) {
    val formatter = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = strings.forecast, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = formatter.format(forecastPaise / 100.0), style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
        }
    }
}
