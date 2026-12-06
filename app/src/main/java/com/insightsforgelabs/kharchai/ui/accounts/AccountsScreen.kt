package com.insightsforgelabs.kharchai.ui.accounts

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
import androidx.compose.material3.Badge
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.insightsforgelabs.kharchai.data.i18n.AppStrings
import com.insightsforgelabs.kharchai.data.model.AccountEntity
import com.insightsforgelabs.kharchai.data.model.AccountType
import com.insightsforgelabs.kharchai.data.model.BalanceSnapshotEntity
import com.insightsforgelabs.kharchai.data.repo.ExpenseRepository
import com.insightsforgelabs.kharchai.data.repo.Summary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountsScreen(
    strings: AppStrings,
    accounts: List<AccountEntity>,
    repository: ExpenseRepository,
    onBack: () -> Unit,
    onNavigateToPlanned: () -> Unit,
    onTypeChange: (Long, AccountType) -> Unit,
    modifier: Modifier = Modifier
) {
    val fmt = NumberFormat.getCurrencyInstance(Locale("en", "IN"))

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Accounts") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.cancel)
                    }
                }
            )
        }
    ) { innerPadding ->
        if (accounts.isEmpty()) {
            Column(
                modifier = modifier.fillMaxSize().padding(innerPadding),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("No accounts yet. Sync SMS or add expenses to see accounts.", style = MaterialTheme.typography.bodyLarge)
            }
        } else {
            LazyColumn(
                modifier = modifier.fillMaxSize().padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(accounts, key = { it.id }) { account ->
                    AccountCard(
                        account = account,
                        repository = repository,
                        fmt = fmt,
                        onTypeChange = { id, type -> onTypeChange(id, type) },
                        onNavigateToPlanned = onNavigateToPlanned
                    )
                }
            }
        }
    }
}

@Composable
private fun AccountCard(
    account: AccountEntity,
    repository: ExpenseRepository,
    fmt: NumberFormat,
    onTypeChange: (Long, AccountType) -> Unit,
    onNavigateToPlanned: () -> Unit
) {
    val expenses by repository.observeSummaryForAccount(account.id).collectAsState(initial = null)
    var upcomingCount by remember { mutableIntStateOf(0) }
    var failedCount by remember { mutableIntStateOf(0) }
    var balance by remember { mutableStateOf<BalanceSnapshotEntity?>(null) }

    LaunchedEffect(account.id) {
        withContext(Dispatchers.IO) {
            upcomingCount = repository.getUpcomingCount(account.id)
            failedCount = repository.getFailedCount(account.id)
            balance = repository.getLatestBalance(account.id)
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(account.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SuggestionChip(
                            onClick = {
                                val next = when (account.accountType) {
                                    AccountType.SAVINGS.name -> AccountType.CURRENT
                                    AccountType.CURRENT.name -> AccountType.UNKNOWN
                                    else -> AccountType.SAVINGS
                                }
                                onTypeChange(account.id, next)
                            },
                            label = { Text(account.accountType.replace("_", " ")) }
                        )
                        if (account.isSalaryAccount) {
                            SuggestionChip(onClick = {}, label = { Text("SALARY") })
                        }
                    }
                }
                if (failedCount > 0) {
                    Badge(containerColor = MaterialTheme.colorScheme.error) {
                        Text("$failedCount", color = MaterialTheme.colorScheme.onError)
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            balance?.let {
                Text("Balance: ${fmt.format(it.balancePaise / 100.0)}", style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("In: ${fmt.format((expenses?.incomeThisMonthPaise ?: 0L) / 100.0)}", style = MaterialTheme.typography.bodySmall)
                Text("Out: ${fmt.format((expenses?.totalThisMonthPaise ?: 0L) / 100.0)}", style = MaterialTheme.typography.bodySmall)
                Text("Net: ${fmt.format((expenses?.runwayThisMonthPaise ?: 0L) / 100.0)}", style = MaterialTheme.typography.bodySmall)
            }
            if (upcomingCount > 0) {
                Spacer(modifier = Modifier.height(4.dp))
                Text("$upcomingCount upcoming", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
