package com.insightsforgelabs.kharchai

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.insightsforgelabs.kharchai.data.db.KharchaiDatabase
import com.insightsforgelabs.kharchai.data.i18n.AppStrings
import com.insightsforgelabs.kharchai.data.i18n.EnStrings
import com.insightsforgelabs.kharchai.data.i18n.appStringsForLanguageCode
import com.insightsforgelabs.kharchai.data.model.ExpenseEntity
import com.insightsforgelabs.kharchai.data.model.ProfileEntity
import com.insightsforgelabs.kharchai.data.repo.ExpenseRepository
import com.insightsforgelabs.kharchai.data.repo.Summary
import com.insightsforgelabs.kharchai.domain.ActivationManager
import com.insightsforgelabs.kharchai.domain.BackupManager
import com.insightsforgelabs.kharchai.domain.BriefingPoint
import com.insightsforgelabs.kharchai.domain.BriefingTarget
import com.insightsforgelabs.kharchai.domain.LogReporter
import com.insightsforgelabs.kharchai.domain.LanguageManager
import com.insightsforgelabs.kharchai.domain.OnlineConsent
import com.insightsforgelabs.kharchai.domain.PinManager
import com.insightsforgelabs.kharchai.domain.ReconcileWorker
import com.insightsforgelabs.kharchai.domain.SyncStateStore
import com.insightsforgelabs.kharchai.domain.TaskRunner
import com.insightsforgelabs.kharchai.domain.ThemeManager
import com.insightsforgelabs.kharchai.domain.UpdateChecker
import com.insightsforgelabs.kharchai.domain.UpdateDownloader
import com.insightsforgelabs.kharchai.domain.UpdateNotifier
import com.insightsforgelabs.kharchai.ingest.IngestBus
import com.insightsforgelabs.kharchai.ingest.SyncBridge
import com.insightsforgelabs.kharchai.ingest.parser.BankParser
import com.insightsforgelabs.kharchai.ingest.zero.ZeroPermissionIngest
import com.insightsforgelabs.kharchai.ui.accounts.AccountsScreen
import com.insightsforgelabs.kharchai.ui.add.AddExpenseScreen
import com.insightsforgelabs.kharchai.ui.ai.AiScreen
import com.insightsforgelabs.kharchai.ui.drafts.DraftsScreen
import com.insightsforgelabs.kharchai.ui.home.HomeScreen
import com.insightsforgelabs.kharchai.ui.insights.InsightsScreen
import com.insightsforgelabs.kharchai.ui.nav.Screen
import com.insightsforgelabs.kharchai.ui.onboarding.ActivationScreen
import com.insightsforgelabs.kharchai.ui.onboarding.OnboardingScreen
import com.insightsforgelabs.kharchai.ui.onboarding.PinLockScreen
import com.insightsforgelabs.kharchai.ui.planned.PlannedScreen
import com.insightsforgelabs.kharchai.ui.history.HistoryScreen
import com.insightsforgelabs.kharchai.ui.settings.SettingsScreen
import com.insightsforgelabs.kharchai.ui.theme.KharchAITheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

val LocalAppStrings = compositionLocalOf<AppStrings> { EnStrings }

class MainActivity : ComponentActivity() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val db by lazy { KharchaiDatabase.getInstance(applicationContext) }
    private val repository by lazy {
        ExpenseRepository(
            db.expenseDao(), db.profileDao(), db.categoryRuleDao(),
            db.accountDao(), db.upcomingPaymentDao(), db.failedPaymentEventDao(),
            db.balanceSnapshotDao(), applicationContext, appScope
        )
    }
    private val activationManager by lazy { ActivationManager(applicationContext) }
    private val themeManager by lazy { ThemeManager(applicationContext) }
    private val onlineConsent by lazy { OnlineConsent(applicationContext) }
    private val languageManager by lazy { LanguageManager(applicationContext) }
    private val onlineEnabledState = MutableStateFlow(false)
    private val pinVerified = MutableStateFlow(false)

    private val _languageCode = MutableStateFlow("en")
    private val languageCode: StateFlow<String> = _languageCode

    private val _summary = MutableStateFlow<Summary?>(null)
    private val summary: StateFlow<Summary?> = _summary

    private val _drafts = MutableStateFlow<List<ExpenseEntity>>(emptyList())
    private val drafts: StateFlow<List<ExpenseEntity>> = _drafts

    private val _expenses = MutableStateFlow<List<ExpenseEntity>>(emptyList())
    private val expenses: StateFlow<List<ExpenseEntity>> = _expenses

    private val _startupError = MutableStateFlow<String?>(null)
    private val startupError: StateFlow<String?> = _startupError

    private val _prefilledNote = MutableStateFlow("")
    private val prefilledNote: StateFlow<String> = _prefilledNote

    private val _syncing = MutableStateFlow(false)
    private var restorePassphrase: String? = null
    private val syncing: StateFlow<Boolean> = _syncing

    override fun onCreate(savedInstanceState: Bundle?) {
        handleUpdateIntent(intent)
        super.onCreate(savedInstanceState)

        try {
            IngestBus.sink = repository
        } catch (t: Throwable) {
            _startupError.value = t.stackTraceToString()
        }

        try {
            ReconcileWorker.enqueuePeriodic(applicationContext)
        } catch (_: Throwable) { }

        lifecycleScope.launch {
            languageManager.languageCode.collect { _languageCode.value = it }
        }
        lifecycleScope.launch {
            try {
                repository.observeSummary(DEFAULT_PROFILE_ID).collect { _summary.value = it }
            } catch (t: Throwable) {
                _startupError.value = t.stackTraceToString()
            }
        }
        lifecycleScope.launch {
            try {
                repository.observeDrafts().collect { _drafts.value = it }
            } catch (t: Throwable) {
                _startupError.value = t.stackTraceToString()
            }
        }
        lifecycleScope.launch {
            try {
                repository.observeByProfile(DEFAULT_PROFILE_ID).collect { _expenses.value = it }
            } catch (t: Throwable) {
                _startupError.value = t.stackTraceToString()
            }
        }

        lifecycleScope.launch {
            var updateChecked = false
            onlineConsent.enabled.collect { enabled ->
                onlineEnabledState.value = enabled
                LogReporter.setEnabled(enabled)
                if (enabled) {
                    LogReporter.install(applicationContext)
                    repository.syncServerRules(java.io.File(applicationContext.filesDir, "rules_version.txt"))
                    if (!updateChecked) {
                        updateChecked = true
                        try {
                            val latest = UpdateChecker().check()
                            if (latest != null) {
                                LogReporter.log("info", "update_available", "latest=${latest.versionName}")
                                UpdateNotifier.notifyIfNewer(applicationContext, latest, BuildConfig.VERSION_NAME)
                            }
                        } catch (_: Exception) { }
                    }
                }
            }
        }
        if (BuildConfig.SMS_INGEST_ENABLED && android.os.Build.VERSION.SDK_INT >= 33) {
            androidx.core.app.ActivityCompat.requestPermissions(
                this@MainActivity,
                arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 42
            )
        }

        lifecycleScope.launch {
            try {
                repository.seedCategoryRulesIfNeeded()
                if (BuildConfig.SMS_INGEST_ENABLED && onlineEnabledState.value) {
                    val applied = repository.syncServerRules(
                        java.io.File(applicationContext.filesDir, "rules_version.txt"))
                    if (applied > 0) {
                        LogReporter.log("info", "rules_sync", "applied=$applied")
                    } else if (applied < 0) {
                        LogReporter.log("warn", "rules_sync_failed", "server unreachable")
                    }
                }
            } catch (t: Throwable) {
                _startupError.value = t.stackTraceToString()
            }
        }

        handleShareIntent(intent)

        setContent {
            val lang by languageCode.collectAsState()
            val strings = remember(lang) { appStringsForLanguageCode(lang) }
            val errorText by startupError.collectAsState()
            val themeMode by themeManager.themeMode.collectAsState(initial = ThemeManager.ThemeMode.SYSTEM)
            val onlineEnabled by onlineConsent.enabled.collectAsState(initial = false)
            val activated by activationManager.isActivated().collectAsState(initial = false)
            val profile by db.profileDao().observeById(DEFAULT_PROFILE_ID).collectAsState(initial = null)
            val isPinVerified by pinVerified.collectAsState()
            val darkTheme = when (themeMode) {
                ThemeManager.ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeManager.ThemeMode.LIGHT -> false
                ThemeManager.ThemeMode.DARK -> true
            }

            val importLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    lifecycleScope.launch {
                        try {
                            val displayName = statementDisplayName(uri)
                            val mimeType = contentResolver.getType(uri)
                            if (!ZeroPermissionIngest.isSupportedStatementFile(displayName, mimeType)) {
                                Toast.makeText(
                                    this@MainActivity,
                                    "Select a CSV or TXT file",
                                    Toast.LENGTH_SHORT
                                ).show()
                                return@launch
                            }
                            val content = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                            val results = ZeroPermissionIngest.importStatement(content)
                            var saved = 0
                            for (result in results) {
                                val txn = result.parsedTxn
                                repository.onParsedTxn(txn.copy(smsHash = result.rowHash, source = "import"))
                                saved++
                            }
                            repository.recordSync(count = saved)
                            Toast.makeText(this@MainActivity, "Imported $saved transactions", Toast.LENGTH_SHORT).show()
                        } catch (t: Throwable) {
                            Toast.makeText(this@MainActivity, "Import failed: ${t.message}", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }

            val restoreLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.GetContent()
            ) { uri ->
                if (uri != null) {
                    lifecycleScope.launch {
                        try {
                            val input = contentResolver.openInputStream(uri)
                            val tempFile = java.io.File(cacheDir, "restore_temp.enc")
                            input?.use { inp ->
                                tempFile.outputStream().use { out ->
                                    inp.copyTo(out)
                                }
                            }
                            val success = BackupManager.restoreFrom(
                                applicationContext, tempFile, db, restorePassphrase.orEmpty()
                            )
                            Toast.makeText(this@MainActivity, if (success) "Backup restored" else "Restore failed", Toast.LENGTH_SHORT).show()
                            tempFile.delete()
                        } catch (t: Throwable) {
                            Toast.makeText(this@MainActivity, "Restore failed: ${t.message}", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }

            KharchAITheme(darkTheme = darkTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val err = errorText
                    if (err != null) {
                        StartupErrorScreen(errorText = err)
                    } else if (activated && !profile?.pin.isNullOrBlank() && !isPinVerified) {
                        PinLockScreen(onUnlock = { input ->
                            val storedPin = profile?.pin.orEmpty()
                            val valid = PinManager.verify(input, storedPin)
                            if (valid) {
                                if (!storedPin.startsWith("v1:")) {
                                    db.profileDao().updatePin(DEFAULT_PROFILE_ID, PinManager.hash(input))
                                }
                                pinVerified.value = true
                            }
                            valid
                        })
                    } else {
                        CompositionLocalProvider(LocalAppStrings provides strings) {
                            val syncSmsAction: () -> Unit = { requestSmsSync() }
                            KharchAINavHost(
                                strings = strings,
                                activationManager = activationManager,
                                repository = repository,
                                summaryFlow = summary,
                                draftsFlow = drafts,
                                expensesFlow = expenses,
                                onLanguageChange = { code -> lifecycleScope.launch { languageManager.setLanguage(code) } },
                                currentLanguageCode = lang,
                                currentThemeMode = themeMode,
                                onThemeChange = { mode ->
                                    lifecycleScope.launch { themeManager.setThemeMode(mode) }
                                },
                                onShareCsv = { shareCsv() },
                                onShareJson = { shareJson() },
                                onBackupEncrypted = { passphrase -> backupEncrypted(passphrase) },
                                onRestoreBackup = { passphrase ->
                                    restorePassphrase = passphrase
                                    restoreLauncher.launch("*/*")
                                },
                                onOpenUrl = { openUrl(it) },
                                showToast = { Toast.makeText(this, it, Toast.LENGTH_SHORT).show() },
                                // Use a broad picker filter; providers disagree on CSV MIME types.
                                // The callback validates the display-name extension or known MIME.
                                onImportStatement = { importLauncher.launch(arrayOf("*/*")) },
                                onHandleShareText = { text ->
                                    lifecycleScope.launch {
                                        val parsed = ZeroPermissionIngest.parseSharedText(text)
                                        if (parsed != null) {
                                            repository.onParsedTxn(parsed.copy(source = "share", smsHash = BankParser.messageHash(null, text)))
                                            Toast.makeText(this@MainActivity, "Transaction added", Toast.LENGTH_SHORT).show()
                                        } else {
                                            _prefilledNote.value = text
                                        }
                                    }
                                },
                                prefilledNote = prefilledNote,
                                syncingFlow = syncing,
                                onSyncSmsHistory = syncSmsAction,
                                onlineEnabled = onlineEnabled,
                                onOnlineEnabledChange = { enabled ->
                                    lifecycleScope.launch { onlineConsent.setEnabled(enabled) }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (!BuildConfig.SMS_INGEST_ENABLED || !SyncBridge.hasPermission(this) || _syncing.value) return
        LogReporter.log(
            "info", "sync_auto_start",
            "versionCode=${BuildConfig.VERSION_CODE} reason=resume"
        )
        startSmsSync(showProgress = false)
    }

    private fun requestSmsSync() {
        val granted = SyncBridge.hasPermission(this)
        LogReporter.log(
            "info", "sync_tap",
            "versionCode=${BuildConfig.VERSION_CODE} flavor=fullSms permission=$granted syncing=${_syncing.value}"
        )
        if (granted) {
            startSmsSync()
            return
        }

        val prefs = getSharedPreferences("kharchai_sync", MODE_PRIVATE)
        val askedBefore = prefs.getBoolean("sms_perm_asked", false)
        val canShowDialog = androidx.core.app.ActivityCompat.shouldShowRequestPermissionRationale(
            this, android.Manifest.permission.READ_SMS
        )
        if (askedBefore && !canShowDialog) {
            try {
                startActivity(
                    Intent(
                        android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", packageName, null)
                    )
                )
            } catch (_: Exception) { }
            Toast.makeText(
                this,
                "Enable SMS permission. Sync will start automatically when you return.",
                Toast.LENGTH_LONG
            ).show()
        } else {
            prefs.edit().putBoolean("sms_perm_asked", true).apply()
            androidx.core.app.ActivityCompat.requestPermissions(
                this, SyncBridge.requiredPermissions(), 101
            )
            Toast.makeText(
                this,
                "Allow SMS access. History sync will start automatically.",
                Toast.LENGTH_SHORT
            ).show()
        }
        LogReporter.log(
            "info", "sync_permission_prompt",
            "versionCode=${BuildConfig.VERSION_CODE} askedBefore=$askedBefore canShowDialog=$canShowDialog"
        )
    }

    private fun startSmsSync(showProgress: Boolean = true) {
        if (!BuildConfig.SMS_INGEST_ENABLED || _syncing.value) return
        if (!SyncBridge.hasPermission(this)) {
            LogReporter.log("error", "sync_failed", "start requested without SMS permission")
            return
        }
        if (showProgress) Toast.makeText(this, "Reading SMS history…", Toast.LENGTH_SHORT).show()
        lifecycleScope.launch {
            _syncing.value = true
            try {
                val n = SyncBridge.syncHistory(this@MainActivity, repository) { }
                if (n >= 0) {
                    getSharedPreferences("kharchai_sync", MODE_PRIVATE)
                        .edit().putBoolean("sms_initial_sync_done", true).apply()
                    if (showProgress || n > 0) {
                        Toast.makeText(
                            this@MainActivity,
                            "Sync complete — $n new transactions.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                } else {
                    Toast.makeText(
                        this@MainActivity,
                        "Sync failed. Confirm both SMS permissions are allowed and try again.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            } catch (t: Throwable) {
                LogReporter.log(
                    "error", "sync_unhandled",
                    "${t.javaClass.simpleName}: ${t.message ?: "unknown"}"
                )
                Toast.makeText(this@MainActivity, "Sync failed. Please try again.", Toast.LENGTH_LONG).show()
            } finally {
                _syncing.value = false
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        handleUpdateIntent(intent)
        handleShareIntent(intent)
    }

    private fun handleShareIntent(intent: android.content.Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
            lifecycleScope.launch {
                val parsed = ZeroPermissionIngest.parseSharedText(sharedText)
                if (parsed != null) {
                    repository.onParsedTxn(parsed.copy(source = "share", smsHash = BankParser.messageHash(null, sharedText)))
                    Toast.makeText(this@MainActivity, "Transaction added from share", Toast.LENGTH_SHORT).show()
                } else {
                    _prefilledNote.value = sharedText
                }
            }
        }
    }

    private fun statementDisplayName(uri: Uri): String? {
        try {
            contentResolver.query(
                uri,
                arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (index >= 0 && cursor.moveToFirst()) return cursor.getString(index)
            }
        } catch (_: Exception) { }
        return uri.lastPathSegment?.substringAfterLast('/')
    }

    private fun handleUpdateIntent(intent: android.content.Intent?) {
        if (!BuildConfig.SMS_INGEST_ENABLED) return
        val url = intent?.getStringExtra(UpdateNotifier.EXTRA_DOWNLOAD_URL) ?: return
        val version = intent.getStringExtra(UpdateNotifier.EXTRA_DOWNLOAD_VERSION) ?: "update"
        intent.removeExtra(UpdateNotifier.EXTRA_DOWNLOAD_URL)
        LogReporter.log("info", "update_tap", version)
        UpdateDownloader.start(applicationContext, url, version)
        Toast.makeText(this, "Downloading update in background…", Toast.LENGTH_SHORT).show()
    }

    private fun shareCsv() {
        lifecycleScope.launch {
            val file = repository.exportCsv(DEFAULT_PROFILE_ID)
            val uri = FileProvider.getUriForFile(this@MainActivity, "${applicationContext.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, "Export KharchAI data"))
        }
    }

    private fun shareJson() {
        lifecycleScope.launch {
            val file = BackupManager.exportJson(applicationContext, db)
            val uri = FileProvider.getUriForFile(this@MainActivity, "${applicationContext.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, "Export KharchAI JSON"))
        }
    }

    private fun backupEncrypted(passphrase: String) {
        lifecycleScope.launch {
            try {
                val file = BackupManager.exportEncrypted(applicationContext, db, passphrase)
                val uri = FileProvider.getUriForFile(this@MainActivity, "${applicationContext.packageName}.fileprovider", file)
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/octet-stream"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                startActivity(Intent.createChooser(intent, "KharchAI encrypted backup"))
            } catch (t: Throwable) {
                Toast.makeText(this@MainActivity, "Backup failed: ${t.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun openUrl(url: String) {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    companion object {
        const val DEFAULT_PROFILE_ID = 1L
    }
}

@Composable
fun KharchAINavHost(
    strings: AppStrings,
    activationManager: ActivationManager,
    repository: ExpenseRepository,
    summaryFlow: StateFlow<Summary?>,
    draftsFlow: StateFlow<List<ExpenseEntity>>,
    expensesFlow: StateFlow<List<ExpenseEntity>>,
    onLanguageChange: (String) -> Unit,
    currentLanguageCode: String,
    currentThemeMode: ThemeManager.ThemeMode,
    onThemeChange: (ThemeManager.ThemeMode) -> Unit,
    onShareCsv: () -> Unit,
    onShareJson: () -> Unit,
    onBackupEncrypted: (String) -> Unit,
    onRestoreBackup: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    showToast: (String) -> Unit,
    onImportStatement: () -> Unit,
    onHandleShareText: (String) -> Unit,
    prefilledNote: StateFlow<String>,
    syncingFlow: StateFlow<Boolean> = MutableStateFlow(false),
    onSyncSmsHistory: () -> Unit = {},
    onlineEnabled: Boolean,
    onOnlineEnabledChange: (Boolean) -> Unit
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val isActivated by activationManager.isActivated().collectAsState(initial = false)
    val summary by summaryFlow.collectAsState()
    val drafts by draftsFlow.collectAsState()
    val expenses by expensesFlow.collectAsState()
    val upcomingPayments by repository.observeUpcomingActive().collectAsState(initial = emptyList())
    var activationInvalid by remember { mutableStateOf(false) }

    var briefing by remember { mutableStateOf<List<BriefingPoint>>(emptyList()) }
    var briefingProcessedLabel by remember { mutableStateOf("") }
    val syncAt by SyncStateStore.lastSyncAt(navController.context.applicationContext).collectAsState(initial = null)
    val syncCount by SyncStateStore.lastSyncCount(navController.context.applicationContext).collectAsState(initial = null)

    val syncLabel = remember(syncAt, syncCount) {
        val at = syncAt
        if (at != null) {
            val date = java.text.SimpleDateFormat("dd MMM, hh:mm a", java.util.Locale.getDefault()).format(java.util.Date(at))
            val countStr = if ((syncCount ?: 0) > 0) " · ${syncCount} new" else ""
            "Synced $date$countStr"
        } else ""
    }

    LaunchedEffect(summary, upcomingPayments) {
        scope.launch {
            val now = java.text.SimpleDateFormat("dd MMM yyyy, hh:mm a", java.util.Locale.getDefault())
                .format(java.util.Date())
            briefing = repository.buildLocalBriefing()
            briefingProcessedLabel = "Processed $now · offline rules"
        }
    }

    val startDestination = if (isActivated) Screen.Home.route else Screen.Onboarding.route
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val notePrefill by prefilledNote.collectAsState()
    val isSyncing by syncingFlow.collectAsState()

    LaunchedEffect(notePrefill) {
        if (notePrefill.isNotEmpty() && navController.currentDestination?.route != Screen.AddExpense.route) {
            navController.navigate(Screen.AddExpense.route)
        }
    }

    LaunchedEffect(navBackStackEntry) {
        navBackStackEntry?.destination?.route?.let { route ->
            if (BuildConfig.SMS_INGEST_ENABLED) {
                LogReporter.log("info", "screen_view", route)
            }
        }
    }

    NavHost(navController = navController, startDestination = startDestination) {
        composable(Screen.Onboarding.route) {
            OnboardingScreen(
                strings = strings,
                onContinue = { name, pin ->
                    scope.launch {
                        try {
                            kotlinx.coroutines.withContext(Dispatchers.IO) {
                                val dao = KharchaiDatabase.getInstance(navController.context.applicationContext).profileDao()
                                if (dao.getById(MainActivity.DEFAULT_PROFILE_ID) == null) {
                                    dao.insert(ProfileEntity(name = name.ifBlank { "Personal" }, pin = pin?.ifBlank { null }?.let { PinManager.hash(it) }))
                                }
                            }
                            navController.navigate(Screen.Activation.route) {
                                popUpTo(Screen.Onboarding.route) { inclusive = true }
                            }
                        } catch (t: Throwable) {
                            kotlinx.coroutines.withContext(Dispatchers.Main) {
                                android.widget.Toast.makeText(navController.context, "Setup error: ${t.message}", android.widget.Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                }
            )
        }
        composable(Screen.Activation.route) {
            ActivationScreen(
                strings = strings,
                onActivate = { code ->
                    scope.launch {
                        if (activationManager.activate(code)) {
                            activationInvalid = false
                            navController.navigate(Screen.Home.route) {
                                popUpTo(Screen.Activation.route) { inclusive = true }
                            }
                        } else {
                            activationInvalid = true
                        }
                    }
                },
                isInvalid = activationInvalid
            )
        }
        composable(Screen.Home.route) {
            HomeScreen(
                strings = strings,
                summary = summary,
                briefingPoints = briefing,
                monthLabel = java.text.SimpleDateFormat("MMMM yyyy", java.util.Locale.getDefault()).format(java.util.Date()),
                processedLabel = briefingProcessedLabel,
                syncLabel = syncLabel,
                isSyncing = isSyncing,
                onAddExpense = { navController.navigate(Screen.AddExpense.route) },
                onNavigateToDrafts = { navController.navigate(Screen.Drafts.route) },
                onNavigateToHistory = { navController.navigate(Screen.History.route) },
                onNavigateToInsights = { navController.navigate(Screen.Insights.route) },
                onNavigateToAi = { navController.navigate(Screen.Ai.route) },
                onNavigateToSettings = { navController.navigate(Screen.Settings.route) },
                onNavigateToAccounts = { navController.navigate(Screen.Accounts.route) },
                onNavigateToPlanned = { navController.navigate(Screen.Planned.route) },
                onOpenBriefing = { point ->
                    when (point.target) {
                        BriefingTarget.HISTORY -> {
                            val route = point.category?.let {
                                Screen.History.route + "?category=" + Uri.encode(it)
                            } ?: Screen.History.route
                            navController.navigate(route)
                        }
                        BriefingTarget.PLANNED -> navController.navigate(Screen.Planned.route)
                    }
                },
                onSyncSmsHistory = onSyncSmsHistory,
                onImportStatement = onImportStatement,
                onPasteSms = {
                    val clipboard = androidx.core.content.ContextCompat.getSystemService(navController.context, android.content.ClipboardManager::class.java)
                    val clip = clipboard?.primaryClip
                    if (clip != null && clip.itemCount > 0) {
                        val text = clip.getItemAt(0).text?.toString() ?: ""
                        if (text.isNotBlank()) {
                            scope.launch {
                                val parsedList = ZeroPermissionIngest.parseMultiLinePaste(text)
                                if (parsedList.isNotEmpty()) {
                                    for (parsed in parsedList) {
                                        repository.onParsedTxn(parsed)
                                    }
                                    repository.recordSync(count = parsedList.size)
                                    showToast("Added ${parsedList.size} transactions from clipboard")
                                } else {
                                    showToast("No valid transactions found in clipboard")
                                }
                            }
                        } else {
                            showToast("Clipboard is empty")
                        }
                    } else {
                        showToast("Clipboard is empty")
                    }
                }
            )
        }
        composable(Screen.AddExpense.route) {
            val notePrefill by prefilledNote.collectAsState()
            val accounts by repository.observeAccounts().collectAsState(initial = emptyList())
            AddExpenseScreen(
                strings = strings,
                accounts = accounts,
                onBack = { navController.popBackStack() },
                onSave = { amountPaise, category, note, paymentMode, accountId ->
                    scope.launch {
                        repository.addExpense(
                            ExpenseEntity(
                                amountPaise = amountPaise,
                                category = category,
                                note = note,
                                source = "manual",
                                occurredAt = System.currentTimeMillis(),
                                profileId = MainActivity.DEFAULT_PROFILE_ID,
                                isDraft = false,
                                paymentMode = paymentMode,
                                accountId = accountId
                            )
                        )
                        navController.popBackStack()
                    }
                },
                prefilledNote = notePrefill
            )
        }
        composable(Screen.Drafts.route) {
            DraftsScreen(
                strings = strings,
                drafts = drafts,
                onBack = { navController.popBackStack() },
                onConfirm = { id -> scope.launch { repository.confirmDraft(id) } },
                onEdit = { expense -> scope.launch { repository.addExpense(expense.copy(isDraft = false)) } },
                onConfirmWithCategory = { id, category -> scope.launch { repository.confirmDraftWithCategory(id, category) } },
                onDiscard = { id ->
                    scope.launch {
                        val dao = KharchaiDatabase.getInstance(navController.context.applicationContext).expenseDao()
                        dao.getById(id)?.let { repository.deleteExpense(it) }
                    }
                },
                onApplyRule = { expenseId, newCategory, keyword, applyRetro ->
                    scope.launch {
                        val n = repository.applyRuleFromTransaction(expenseId, newCategory, keyword, "KEYWORD", applyRetro)
                        showToast("Rule created${if (n > 0) ", $n past transactions updated" else ""}")
                    }
                }
            )
        }
        composable(
            route = Screen.History.route + "?category={category}",
            arguments = listOf(navArgument("category") {
                type = NavType.StringType
                nullable = true
                defaultValue = null
            })
        ) { backStackEntry ->
            HistoryScreen(
                strings = strings,
                expenses = expenses,
                onBack = { navController.popBackStack() },
                onEditCategory = { id, category -> scope.launch { repository.updateCategory(id, category) } },
                initialCategory = backStackEntry.arguments?.getString("category")
            )
        }
        composable(Screen.Insights.route) {
            InsightsScreen(
                strings = strings,
                summary = summary,
                onBack = { navController.popBackStack() },
                onAskAi = { navController.navigate(Screen.Ai.route) }
            )
        }
        composable(Screen.Accounts.route) {
            val accounts by repository.observeAccounts().collectAsState(initial = emptyList())
            AccountsScreen(
                strings = strings,
                accounts = accounts,
                repository = repository,
                onBack = { navController.popBackStack() },
                onNavigateToPlanned = { navController.navigate(Screen.Planned.route) },
                onTypeChange = { accountId, type ->
                    scope.launch { repository.updateAccountType(accountId, type) }
                }
            )
        }
        composable(Screen.Planned.route) {
            val upcoming by repository.observeUpcomingActive().collectAsState(initial = emptyList())
            val failed by repository.observeFailedOpen().collectAsState(initial = emptyList())
            PlannedScreen(
                strings = strings,
                upcoming = upcoming,
                failed = failed,
                onBack = { navController.popBackStack() },
                onConfirmInactive = { id, keep ->
                    scope.launch {
                        if (keep) {
                            repository.keepUpcomingActive(id)
                        } else {
                            repository.setUpcomingState(id, com.insightsforgelabs.kharchai.data.model.UpcomingState.CANCELLED.name)
                        }
                    }
                }
            )
        }
        composable(Screen.Ai.route) {
            AiScreen(
                strings = strings,
                modelManager = com.insightsforgelabs.kharchai.data.ai.ModelManager(navController.context.applicationContext),
                onlineEnabled = onlineEnabled,
                modelDownloadAvailable = BuildConfig.SMS_INGEST_ENABLED,
                onBack = { navController.popBackStack() },
                onAsk = { q ->
                    if (ExpenseRepository.isTransactionListQuery(q)) {
                        repository.answerQuestion(q)
                    } else if (BuildConfig.SMS_INGEST_ENABLED && onlineEnabled) {
                        val ctx = repository.buildAiContextJson()
                        val remote = com.insightsforgelabs.kharchai.data.remote.ApiClient()
                            .chat(LogReporter.deviceId(), BuildConfig.VERSION_NAME, q, ctx)
                        if (remote != null) {
                            LogReporter.log("info", "ai_answer_remote", "answer_received")
                            remote
                        } else {
                            LogReporter.log("warn", "ai_fallback_local", "offline_or_unavailable")
                            repository.answerQuestion(q)
                        }
                    } else {
                        repository.answerQuestion(q)
                    }
                }
            )
        }
        composable(Screen.Settings.route) {
            SettingsScreen(
                strings = strings,
                currentLanguageCode = currentLanguageCode,
                versionName = BuildConfig.VERSION_NAME,
                currentThemeMode = currentThemeMode,
                onThemeChange = onThemeChange,
                onBack = { navController.popBackStack() },
                onLanguageChange = onLanguageChange,
                onExportCsv = { onShareCsv() },
                onExportJson = { onShareJson() },
                onBackupEncrypted = { passphrase -> onBackupEncrypted(passphrase) },
                onRestoreBackup = { passphrase -> onRestoreBackup(passphrase) },
                onCheckUpdates = {
                    if (BuildConfig.SMS_INGEST_ENABLED) {
                        scope.launch {
                            val updateChecker = UpdateChecker()
                            val latest = updateChecker.check()
                            if (latest != null) {
                                LogReporter.log(
                                    "info", "update_selected",
                                    "versionCode=${BuildConfig.VERSION_CODE} flavor=fullSms latest=${latest.versionName} latestCode=${latest.versionCode}"
                                )
                                UpdateDownloader.start(navController.context.applicationContext, latest.apkUrl, latest.versionName)
                                showToast("Downloading the fullSms update in the background…")
                            } else {
                                showToast("You're on the latest fullSms version")
                            }
                        }
                    } else {
                        showToast("Updates unavailable in offline flavor")
                    }
                },
                onSyncSmsHistory = onSyncSmsHistory,
                onRecategorize = {
                    scope.launch {
                        val n = repository.recategorizeAll()
                        if (BuildConfig.SMS_INGEST_ENABLED) { LogReporter.log("info", "recategorize", "updated=$n") }
                        showToast(String.format(strings.recategorizeDone, n))
                    }
                },
                onImportStatement = onImportStatement,
                onlineEnabled = onlineEnabled,
                onOnlineEnabledChange = onOnlineEnabledChange
            )
        }
    }

    LaunchedEffect(isActivated) {
        if (!isActivated) {
            navController.navigate(Screen.Onboarding.route) {
                popUpTo(0) { inclusive = true }
            }
        }
    }
}

@Composable
fun StartupErrorScreen(errorText: String) {
    val clipboard = LocalClipboardManager.current
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState())
    ) {
        Text(text = "KharchAI hit a startup error", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.error)
        Text(text = "Please screenshot or copy this and send it to hello@insightsforgelabs.com", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
        Button(onClick = { clipboard.setText(AnnotatedString(errorText)) }, modifier = Modifier.padding(top = 16.dp)) { Text("Copy error details") }
        Text(text = errorText, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 16.dp))
    }
}
