package com.insightsforgelabs.kharchai.ui.drafts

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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import com.insightsforgelabs.kharchai.domain.MoneyAmount
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DraftsScreen(
    strings: AppStrings,
    drafts: List<ExpenseEntity>,
    onBack: () -> Unit,
    onConfirm: (id: Long) -> Unit,
    onEdit: (expense: ExpenseEntity) -> Unit,
    onDiscard: (id: Long) -> Unit,
    onConfirmWithCategory: (expenseId: Long, category: String) -> Unit,
    onApplyRule: (expenseId: Long, newCategory: String, keyword: String, applyRetro: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var filter by remember { mutableStateOf<DraftFilter>(DraftFilter.ALL) }
    var editingDraft by remember { mutableStateOf<ExpenseEntity?>(null) }
    val filteredDrafts = remember(drafts, filter) {
        when (filter) {
            DraftFilter.NEEDS_REVIEW -> drafts.filter { it.category == "Uncategorized" }
            else -> drafts
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.draftsTitle) },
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
        ) {
            // Filter chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = filter == DraftFilter.ALL,
                    onClick = { filter = DraftFilter.ALL },
                    label = { Text("All") }
                )
                FilterChip(
                    selected = filter == DraftFilter.NEEDS_REVIEW,
                    onClick = { filter = DraftFilter.NEEDS_REVIEW },
                    label = { Text(strings.needsReviewFilter) }
                )
            }

            if (filteredDrafts.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = strings.noDrafts,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filteredDrafts, key = { it.id }) { draft ->
                        DraftCard(
                            strings = strings,
                            draft = draft,
                            onConfirm = { onConfirm(draft.id) },
                            onEdit = { editingDraft = draft },
                            onDiscard = { onDiscard(draft.id) },
                            onFixOnly = { category -> onConfirmWithCategory(draft.id, category) },
                            onApplyRule = { category, keyword, applyRetro ->
                                onApplyRule(draft.id, category, keyword, applyRetro)
                            }
                        )
                    }
                }
            }
        }
    }

    editingDraft?.let { draft ->
        DraftEditDialog(
            draft = draft,
            onDismiss = { editingDraft = null },
            onSave = { edited ->
                onEdit(edited)
                editingDraft = null
            }
        )
    }
}

private enum class DraftFilter { ALL, NEEDS_REVIEW }

@Composable
private fun DraftEditDialog(
    draft: ExpenseEntity,
    onDismiss: () -> Unit,
    onSave: (ExpenseEntity) -> Unit
) {
    var amount by remember(draft.id) { mutableStateOf(MoneyAmount.formatPaise(draft.amountPaise)) }
    var category by remember(draft.id) { mutableStateOf(draft.category) }
    var note by remember(draft.id) { mutableStateOf(draft.note) }
    val amountPaise = MoneyAmount.parseRupeesToPaise(amount)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit transaction") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = MoneyAmount.sanitizeRupeesInput(it) },
                    label = { Text("Amount") },
                    singleLine = true,
                    isError = amountPaise == null
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Category") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Merchant / note") }
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = amountPaise != null && amountPaise > 0 && category.isNotBlank(),
                onClick = {
                    onSave(draft.copy(
                        amountPaise = amountPaise!!,
                        category = category.trim(),
                        note = note.trim(),
                        isDraft = false
                    ))
                }
            ) { Text("Save & confirm") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun DraftCard(
    strings: AppStrings,
    draft: ExpenseEntity,
    onConfirm: () -> Unit,
    onEdit: () -> Unit,
    onDiscard: () -> Unit,
    onFixOnly: (category: String) -> Unit,
    onApplyRule: (category: String, keyword: String, applyRetro: Boolean) -> Unit
) {
    val formatter = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
    val dateFormat = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
    var showRuleDialog by remember { mutableStateOf(false) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatter.format(draft.amountPaise / 100.0),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = draft.source.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = draft.category,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (draft.note.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = draft.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = dateFormat.format(Date(draft.occurredAt)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = onEdit, modifier = Modifier.weight(1f)) {
                    Text(strings.edit)
                }
                OutlinedButton(onClick = onConfirm, modifier = Modifier.weight(1f)) {
                    Text(strings.confirm)
                }
                TextButton(onClick = onDiscard, modifier = Modifier.weight(1f)) {
                    Text(strings.discard)
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            OutlinedButton(
                onClick = { showRuleDialog = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Fix & create rule")
            }
        }
    }

    if (showRuleDialog) {
        RuleCreationDialog(
            strings = strings,
            draft = draft,
            onDismiss = { showRuleDialog = false },
            onFixOnly = { category ->
                onFixOnly(category)
                showRuleDialog = false
            },
            onApply = { category, keyword, applyRetro ->
                onApplyRule(category, keyword, applyRetro)
                showRuleDialog = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RuleCreationDialog(
    strings: AppStrings,
    draft: ExpenseEntity,
    onDismiss: () -> Unit,
    onFixOnly: (category: String) -> Unit,
    onApply: (category: String, keyword: String, applyRetro: Boolean) -> Unit
) {
    val categories = listOf(
        "Food & Dining", "Groceries", "Travel", "Fuel", "Shopping",
        "Entertainment", "Subscriptions", "Utilities", "Health",
        "Investment", "Insurance", "Education", "Transfer", "Other"
    )
    var selectedCategory by remember { mutableStateOf(if (draft.category == "Uncategorized") "Other" else draft.category) }
    var expanded by remember { mutableStateOf(false) }
    var saveAsRule by remember { mutableStateOf(true) }
    var applyRetro by remember { mutableStateOf(false) }

    // Extract normalized merchant from note: "Bank: Merchant · A/c ..."
    val keyword = remember(draft.note) {
        draft.note
            .replace(Regex("(?i)^[^:]+:\\s*"), "")
            .replace(Regex("(?i)\\s*·\\s*A/c.*$"), "")
            .trim()
            .lowercase()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Fix & create rule") },
        text = {
            Column {
                Text(
                    text = "Merchant: $keyword",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = !expanded }
                ) {
                    OutlinedTextField(
                        value = selectedCategory,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(strings.category) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor()
                    )
                    ExposedDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        categories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat) },
                                onClick = {
                                    selectedCategory = cat
                                    expanded = false
                                }
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(
                        checked = saveAsRule,
                        onCheckedChange = { saveAsRule = it }
                    )
                    Text(strings.saveAsRule, style = MaterialTheme.typography.bodyMedium)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(
                        checked = applyRetro,
                        onCheckedChange = { applyRetro = it }
                    )
                    Text(strings.applyToSimilar, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (saveAsRule) {
                        onApply(selectedCategory, keyword, applyRetro)
                    } else {
                        onFixOnly(selectedCategory)
                    }
                }
            ) {
                Text(strings.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        }
    )
}
