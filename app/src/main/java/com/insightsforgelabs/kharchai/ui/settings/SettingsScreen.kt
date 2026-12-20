package com.insightsforgelabs.kharchai.ui.settings

import android.content.Intent
import android.provider.Settings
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.insightsforgelabs.kharchai.BuildConfig
import com.insightsforgelabs.kharchai.data.i18n.AppStrings
import com.insightsforgelabs.kharchai.domain.ThemeManager

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    strings: AppStrings,
    currentLanguageCode: String,
    versionName: String,
    currentThemeMode: ThemeManager.ThemeMode,
    onThemeChange: (ThemeManager.ThemeMode) -> Unit,
    onBack: () -> Unit,
    onLanguageChange: (code: String) -> Unit,
    onExportCsv: () -> Unit,
    onExportJson: () -> Unit,
    onBackupEncrypted: (String) -> Unit,
    onRestoreBackup: (String) -> Unit,
    onCheckUpdates: () -> Unit,
    onRecategorize: () -> Unit,
    onSyncSmsHistory: () -> Unit,
    onImportStatement: () -> Unit,
    onlineEnabled: Boolean,
    onOnlineEnabledChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showBackupPassphrase by remember { mutableStateOf(false) }
    var showRestorePassphrase by remember { mutableStateOf(false) }
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.settingsTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.cancel)
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SettingsCard(title = strings.language) {
                    OutlinedButton(
                        onClick = { showLanguageDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(languageDisplayName(currentLanguageCode, strings))
                    }
                }
            }
            item {
                SettingsCard(title = strings.appearance) {
                    OutlinedButton(
                        onClick = { showThemeDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(themeDisplayName(currentThemeMode, strings))
                    }
                }
            }
            item {
                SettingsCard(title = "Import bank statement") {
                    Text(
                        text = "Import transactions from a CSV or text file.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    OutlinedButton(
                        onClick = onImportStatement,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Import CSV / TXT")
                    }
                }
            }
            if (BuildConfig.SMS_INGEST_ENABLED) {
                item {
                    SettingsCard(title = strings.syncHistoryTitle) {
                        Text(
                            text = strings.syncHistoryDesc,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                        OutlinedButton(
                            onClick = onSyncSmsHistory,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(strings.syncHistoryTitle)
                        }
                    }
                }
            }
            item {
                SettingsCard(title = strings.exportCsv) {
                    OutlinedButton(
                        onClick = onExportCsv,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(strings.exportCsv)
                    }
                }
            }
            item {
                SettingsCard(title = strings.exportJson) {
                    OutlinedButton(
                        onClick = onExportJson,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(strings.exportJson)
                    }
                }
            }
            item {
                SettingsCard(title = strings.backupEncrypted) {
                    OutlinedButton(
                        onClick = { showBackupPassphrase = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(strings.backupEncrypted)
                    }
                }
            }
            item {
                SettingsCard(title = strings.restoreBackup) {
                    OutlinedButton(
                        onClick = { showRestorePassphrase = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(strings.restoreBackup)
                    }
                }
            }
            item {
                SettingsCard(title = strings.keepSyncRunning) {
                    Text(
                        text = "Allow the app to run periodic background sync even when the device is dozing.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                            context.startActivity(intent)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(strings.keepSyncRunning)
                    }
                }
            }
            item {
                SettingsCard(title = strings.recategorizeTitle) {
                    OutlinedButton(
                        onClick = onRecategorize,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(strings.recategorizeTitle)
                    }
                }
            }
            if (BuildConfig.SMS_INGEST_ENABLED) {
                item {
                    SettingsCard(title = "Online features") {
                        Text(
                            text = "Allow Kimi AI, telemetry, rule downloads, and automatic update checks. Your question, complete transaction rows including notes, and a device identifier may be sent when these features are used. Off by default.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(if (onlineEnabled) "Online features enabled" else "Offline only")
                            Switch(checked = onlineEnabled, onCheckedChange = onOnlineEnabledChange)
                        }
                    }
                }
            }
            item {
                SettingsCard(title = strings.privacyInfo) {
                    Text(
                        text = strings.privacyInfo,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item {
                SettingsCard(title = strings.version) {
                    Text(
                        text = "$versionName (build ${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
            item {
                SettingsCard(title = strings.checkUpdates) {
                    OutlinedButton(
                        onClick = onCheckUpdates,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(strings.checkUpdates)
                    }
                }
            }
        }
    }

    if (showBackupPassphrase) {
        PassphraseDialog(
            title = "Create portable backup",
            onDismiss = { showBackupPassphrase = false },
            onConfirm = { passphrase ->
                onBackupEncrypted(passphrase)
                showBackupPassphrase = false
            }
        )
    }
    if (showRestorePassphrase) {
        PassphraseDialog(
            title = "Restore portable backup",
            onDismiss = { showRestorePassphrase = false },
            onConfirm = { passphrase ->
                onRestoreBackup(passphrase)
                showRestorePassphrase = false
            }
        )
    }

    if (showLanguageDialog) {
        LanguagePickerDialog(
            strings = strings,
            currentCode = currentLanguageCode,
            onSelect = { code ->
                onLanguageChange(code)
                showLanguageDialog = false
            },
            onDismiss = { showLanguageDialog = false }
        )
    }

    if (showThemeDialog) {
        ThemePickerDialog(
            strings = strings,
            currentMode = currentThemeMode,
            onSelect = { mode ->
                onThemeChange(mode)
                showThemeDialog = false
            },
            onDismiss = { showThemeDialog = false }
        )
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun PassphraseDialog(title: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var passphrase by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Text("Use at least 8 characters. You will need this exact passphrase on any device where you restore the backup.")
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text("Backup passphrase") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )
            }
        },
        confirmButton = {
            TextButton(enabled = passphrase.length >= 8, onClick = { onConfirm(passphrase) }) {
                Text("Continue")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun LanguagePickerDialog(
    strings: AppStrings,
    currentCode: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val languages = listOf("en" to strings.english, "hi" to strings.hindi, "ta" to strings.tamil, "te" to strings.telugu)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.language) },
        text = {
            Column {
                languages.forEach { (code, label) ->
                    TextButton(
                        onClick = { onSelect(code) }
                    ) {
                        Text(
                            text = if (code == currentCode) "\u2713 $label" else label,
                            color = if (code == currentCode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        }
    )
}

@Composable
private fun ThemePickerDialog(
    strings: AppStrings,
    currentMode: ThemeManager.ThemeMode,
    onSelect: (ThemeManager.ThemeMode) -> Unit,
    onDismiss: () -> Unit
) {
    val modes = listOf(
        ThemeManager.ThemeMode.SYSTEM to strings.themeSystem,
        ThemeManager.ThemeMode.LIGHT to strings.themeLight,
        ThemeManager.ThemeMode.DARK to strings.themeDark
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.appearance) },
        text = {
            Column {
                modes.forEach { (mode, label) ->
                    TextButton(
                        onClick = { onSelect(mode) }
                    ) {
                        Text(
                            text = if (mode == currentMode) "\u2713 $label" else label,
                            color = if (mode == currentMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        }
    )
}

private fun languageDisplayName(code: String, strings: AppStrings): String = when (code) {
    "hi" -> strings.hindi
    "ta" -> strings.tamil
    "te" -> strings.telugu
    else -> strings.english
}

private fun themeDisplayName(mode: ThemeManager.ThemeMode, strings: AppStrings): String = when (mode) {
    ThemeManager.ThemeMode.SYSTEM -> strings.themeSystem
    ThemeManager.ThemeMode.LIGHT -> strings.themeLight
    ThemeManager.ThemeMode.DARK -> strings.themeDark
}
