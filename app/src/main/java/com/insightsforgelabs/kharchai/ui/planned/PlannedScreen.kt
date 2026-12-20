package com.insightsforgelabs.kharchai.ui.planned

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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.insightsforgelabs.kharchai.data.i18n.AppStrings
import com.insightsforgelabs.kharchai.data.model.FailedPaymentEventEntity
import com.insightsforgelabs.kharchai.data.model.UpcomingPaymentEntity
import com.insightsforgelabs.kharchai.data.model.UpcomingState
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlannedScreen(
    strings: AppStrings,
    upcoming: List<UpcomingPaymentEntity>,
    failed: List<FailedPaymentEventEntity>,
    onBack: () -> Unit,
    onConfirmInactive: (Long, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val fmt = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
    val dateFmt = SimpleDateFormat("dd MMM", Locale.getDefault())
    val now = System.currentTimeMillis()
    val sevenDays = now + 7L * 24 * 60 * 60 * 1000
    val thirtyDays = now + 30L * 24 * 60 * 60 * 1000

    val upcoming7d = upcoming.filter { it.expectedDate <= sevenDays }.sumOf { it.amountPaise }
    val upcoming30d = upcoming.filter { it.expectedDate <= thirtyDays }.sumOf { it.amountPaise }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Planned") },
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
            // Committed outflow summary
            item {
                Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Committed outflow", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Next 7 days: ${fmt.format(upcoming7d / 100.0)}", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                        Text("Next 30 days: ${fmt.format(upcoming30d / 100.0)}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            // Upcoming list
            if (upcoming.isNotEmpty()) {
                item { Text("Upcoming", style = MaterialTheme.typography.titleLarge) }
                items(upcoming, key = { "upcoming_${it.id}" }) { item ->
                    UpcomingCard(item = item, fmt = fmt, dateFmt = dateFmt, onConfirmInactive = onConfirmInactive)
                }
            }

            // Failed payments
            if (failed.isNotEmpty()) {
                item { Text("Failed payments", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.error) }
                items(failed, key = { "failed_${it.id}" }) { event ->
                    FailedCard(event = event, fmt = fmt, dateFmt = dateFmt)
                }
            }

            if (upcoming.isEmpty() && failed.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("No upcoming or failed payments.", style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun UpcomingCard(
    item: UpcomingPaymentEntity,
    fmt: NumberFormat,
    dateFmt: SimpleDateFormat,
    onConfirmInactive: (Long, Boolean) -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(item.merchant, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                Text(fmt.format(item.amountPaise / 100.0), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SuggestionChip(onClick = {}, label = { Text(item.source) })
                SuggestionChip(onClick = {}, label = { Text(item.state) })
            }
            Text("Expected: ${dateFmt.format(Date(item.expectedDate))}", style = MaterialTheme.typography.bodySmall)
            if (item.state == UpcomingState.INACTIVE.name) {
                Spacer(modifier = Modifier.height(8.dp))
                Text("This payment hasn't appeared for 2 cycles. Still active?", style = MaterialTheme.typography.bodySmall)
                Row {
                    TextButton(onClick = { onConfirmInactive(item.id, true) }) { Text("Keep") }
                    TextButton(onClick = { onConfirmInactive(item.id, false) }) { Text("Remove") }
                }
            }
        }
    }
}

@Composable
private fun FailedCard(
    event: FailedPaymentEventEntity,
    fmt: NumberFormat,
    dateFmt: SimpleDateFormat
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(event.merchant, style = MaterialTheme.typography.titleMedium)
                Text(fmt.format(event.amountPaise / 100.0), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Text("Failed on ${dateFmt.format(Date(event.ts))}", style = MaterialTheme.typography.bodySmall)
        }
    }
}
