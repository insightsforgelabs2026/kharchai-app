package com.insightsforgelabs.kharchai.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.insightsforgelabs.kharchai.data.i18n.AppStrings
import com.insightsforgelabs.kharchai.data.model.ExpenseEntity
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
    strings: AppStrings,
    expenses: List<ExpenseEntity>,
    onBack: () -> Unit,
    onEditCategory: (Long, String) -> Unit,
    initialCategory: String? = null,
    modifier: Modifier = Modifier
) {
    var selectedMode by remember { mutableStateOf<String?>(null) }
    var selectedCategory by remember(initialCategory) { mutableStateOf(initialCategory) }
    val paymentModes = listOf("UPI", "CREDIT_CARD", "DEBIT_CARD", "NEFT", "IMPS", "ATM", "NETBANKING", "UNKNOWN")
    val categories = remember(expenses, initialCategory) {
        (expenses.map { it.category } + listOfNotNull(initialCategory)).distinct().sorted()
    }

    val filtered = remember(selectedMode, selectedCategory, expenses) {
        expenses.filter {
            (selectedMode == null || it.paymentMode == selectedMode) &&
                (selectedCategory == null || it.category == selectedCategory)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.historyTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.cancel)
                    }
                }
            )
        }
    ) { innerPadding ->
        if (expenses.isEmpty()) {
            Column(
                modifier = modifier.fillMaxSize().padding(innerPadding),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(text = strings.historyEmpty, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                modifier = modifier.fillMaxSize().padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = selectedMode == null,
                            onClick = { selectedMode = null },
                            label = { Text("All") }
                        )
                        paymentModes.forEach { mode ->
                            FilterChip(
                                selected = selectedMode == mode,
                                onClick = { selectedMode = mode },
                                label = { Text(mode.replace("_", " ")) }
                            )
                        }
                    }
                }
                if (initialCategory != null) {
                    item {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = selectedCategory == null,
                                onClick = { selectedCategory = null },
                                label = { Text("All categories") }
                            )
                            categories.forEach { category ->
                                FilterChip(
                                    selected = selectedCategory == category,
                                    onClick = { selectedCategory = category },
                                    label = { Text(category) }
                                )
                            }
                        }
                    }
                }
                items(filtered, key = { it.id }) { expense ->
                    HistoryCard(
                        strings = strings,
                        expense = expense,
                        onEditCategory = { category -> onEditCategory(expense.id, category) }
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryCard(strings: AppStrings, expense: ExpenseEntity, onEditCategory: (String) -> Unit) {
    var showCategoryEditor by remember(expense.id) { mutableStateOf(false) }
    val formatter = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
    val dateFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
    val color = when (expense.txnType) {
        "INCOME" -> MaterialTheme.colorScheme.primary
        "REFUND" -> MaterialTheme.colorScheme.primary
        "TRANSFER" -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.error
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = formatter.format(expense.amountPaise / 100.0),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = color
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = expense.category, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = { showCategoryEditor = true }) { Text(strings.editCategory) }
            }
            if (expense.note.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = expense.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (expense.paymentMode != "UNKNOWN") {
                    SuggestionChip(onClick = {}, label = { Text(expense.paymentMode.replace("_", " ")) })
                }
                if (expense.accountId != null) {
                    SuggestionChip(onClick = {}, label = { Text("A/c ${expense.accountId}") })
                }
            }
            Text(text = dateFormat.format(Date(expense.occurredAt)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    if (showCategoryEditor) {
        var category by remember(expense.id) { mutableStateOf(expense.category) }
        AlertDialog(
            onDismissRequest = { showCategoryEditor = false },
            title = { Text(strings.editCategory) },
            text = {
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text(strings.category) },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    enabled = category.isNotBlank(),
                    onClick = {
                        onEditCategory(category.trim())
                        showCategoryEditor = false
                    }
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showCategoryEditor = false }) { Text(strings.cancel) }
            }
        )
    }
}
