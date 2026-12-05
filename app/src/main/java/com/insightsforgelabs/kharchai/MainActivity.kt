package com.insightsforgelabs.kharchai

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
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
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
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
import com.insightsforgelabs.kharchai.domain.LogReporter
import com.insightsforgelabs.kharchai.domain.ReconcileWorker
import com.insightsforgelabs.kharchai.domain.UpdateDownloader
import com.insightsforgelabs.kharchai.domain.UpdateNotifier
import com.insightsforgelabs.kharchai.domain.ThemeManager
import com.insightsforgelabs.kharchai.domain.UpdateChecker
import com.insightsforgelabs.kharchai.ingest.IngestBus
import com.insightsforgelabs.kharchai.ingest.sms.SmsHistorySync
import com.insightsforgelabs.kharchai.ui.add.AddExpenseScreen
import com.insightsforgelabs.kharchai.ui.ai.AiScreen
import com.insightsforgelabs.kharchai.ui.drafts.DraftsScreen
import com.insightsforgelabs.kharchai.ui.home.HomeScreen
import com.insightsforgelabs.kharchai.ui.insights.InsightsScreen
import com.insightsforgelabs.kharchai.ui.nav.Screen
import com.insightsforgelabs.kharchai.ui.onboarding.ActivationScreen
import com.insightsforgelabs.kharchai.ui.onboarding.OnboardingScreen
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
        ExpenseRepository(db.expenseDao(), db.profileDao(), db.categoryRuleDao(), applicationContext, appScope)
    }
    private val activationManager by lazy { ActivationManager(applicationContext) }
    private val themeManager by lazy { ThemeManager(applicationContext) }
    private val updateChecker = UpdateChecker()
    private val smsHistorySync by lazy { SmsHistorySync(applicationContext, db.expenseDao(), repository) }
    private val modelManager by lazy { com.insightsforgelabs.kharchai.data.ai.ModelManager(applicationContext) }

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

    override fun onCreate(savedInstanceState: Bundle?) {
        LogReporter.install(applicationContext)
        handleUpdateIntent(intent)
        super.onCreate(savedInstanceState)

        // Register the ingest sink so SMS / notification parsing lands in the DB.
        // Guarded: any DB/native failure surfaces as a visible error screen instead
        // of a silent crash, so beta testers can report the exact exception.
        try {
            IngestBus.sink = repository
        } catch (t: Throwable) {
            _startupError.value = t.stackTraceToString()
        }

        // Enqueue periodic reconcile worker
        try {
            ReconcileWorker.enqueuePeriodic(applicationContext)
        } catch (_: Throwable) { /* WorkManager may not be initialized on some paths */ }

        // Stream data to the UI.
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
        // Update notification: check manifest on every start, notify when newer
        lifecycleScope.launch {
            try {
                if (android.os.Build.VERSION.SDK_INT >= 33) {
                    androidx.core.app.ActivityCompat.requestPermissions(
                        this@MainActivity,
                        arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 42
                    )
                }
                val latest = updateChecker.check()
                if (latest != null) {
                    LogReporter.log("info", "update_available", "latest=${latest.versionName}")
                    UpdateNotifier.notifyIfNewer(applicationContext, latest, BuildConfig.VERSION_NAME)
                }
            } catch (_: Exception) { /* ignore */ }
        }

        // Seed category rules OUTSIDE Room callbacks — seeding inside onCreate
        // deadlock-hangs the first DB access on fresh installs.
        lifecycleScope.launch {
            try {
                repository.seedCategoryRulesIfNeeded()
                // Server-driven rules: team tunes categorization in the backend,
                // devices pick it up here on every start — no APK update needed.
                val applied = repository.syncServerRules(
                    java.io.File(applicationContext.filesDir, "rules_version.txt"))
                if (applied > 0) {
                    LogReporter.log("info", "rules_sync", "applied=$applied")
                } else if (applied < 0) {
                    LogReporter.log("warn", "rules_sync_failed", "server unreachable")
                }
            } catch (t: Throwable) {
                _startupError.value = t.stackTraceToString()
            }
        }

        setContent {
            val lang by languageCode.collectAsState()
            val strings = remember(lang) { appStringsForLanguageCode(lang) }
            val errorText by startupError.collectAsState()
            val themeMode by themeManager.themeMode.collectAsState(initial = ThemeManager.ThemeMode.SYSTEM)
            val darkTheme = when (themeMode) {
                ThemeManager.ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeManager.ThemeMode.LIGHT -> false
                ThemeManager.ThemeMode.DARK -> true
            }

            val permissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { isGranted ->
                if (isGranted) {
                    lifecycleScope.launch {
                        runSmsSync(strings)
                    }
                } else {
                    Toast.makeText(this@MainActivity, "SMS permission required", Toast.LENGTH_SHORT).show()
                }
            }

            val doSyncSmsHistory: () -> Unit = {
                when (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.READ_SMS)) {
                    android.content.pm.PackageManager.PERMISSION_GRANTED -> {
                        lifecycleScope.launch { runSmsSync(strings) }
                    }
                    else -> {
                        permissionLauncher.launch(Manifest.permission.READ_SMS)
                    }
                }
            }

            // File picker for restore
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
                                applicationContext, tempFile,
                                db.expenseDao(), db.categoryRuleDao()
                            )
                            Toast.makeText(
                                this@MainActivity,
                                if (success) "Backup restored" else "Restore failed",
                                Toast.LENGTH_SHORT
                            ).show()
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
                    } else {
                    CompositionLocalProvider(LocalAppStrings provides strings) {
                        KharchAINavHost(
                            strings = strings,
                            activationManager = activationManager,
                            updateChecker = updateChecker,
                            repository = repository,
                            modelManager = modelManager,
                            summaryFlow = summary,
                            draftsFlow = drafts,
                            expensesFlow = expenses,
                            onLanguageChange = { _languageCode.value = it },
                            currentLanguageCode = lang,
                            currentThemeMode = themeMode,
                            onThemeChange = { mode ->
                                lifecycleScope.launch { themeManager.setThemeMode(mode) }
                            },
                            onShareCsv = { shareCsv() },
                            onShareJson = { shareJson() },
                            onBackupEncrypted = { backupEncrypted() },
                            onRestoreBackup = { restoreLauncher.launch("*/*") },
                            onOpenUrl = { openUrl(it) },
                            showToast = { Toast.makeText(this, it, Toast.LENGTH_SHORT).show() },
                            onSyncSmsHistory = doSyncSmsHistory
                        )
                    }
                    }
                }
            }
        }
    }

    private suspend fun runSmsSync(strings: AppStrings) {
        try {
            val report = smsHistorySync.syncLastMonths(months = 6)
            LogReporter.log("info", "sms_sync", "imported=${report.imported} skipped=${report.skipped} failed=${report.failed}")
            val msg = if (report.imported > 0) {
                String.format(strings.syncHistoryDone, report.imported)
            } else {
                strings.syncHistoryNone
            }
            Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
        } catch (t: Throwable) {
            LogReporter.log("error", "sms_sync_failed", "${t.javaClass.simpleName}: ${t.message}")
            Toast.makeText(this@MainActivity, "Sync failed", Toast.LENGTH_SHORT).show()
        }
    }

    private fun handleUpdateIntent(intent: android.content.Intent?) {
        val url = intent?.getStringExtra(UpdateNotifier.EXTRA_DOWNLOAD_URL) ?: return
        val version = intent.getStringExtra(UpdateNotifier.EXTRA_DOWNLOAD_VERSION) ?: "update"
        intent.removeExtra(UpdateNotifier.EXTRA_DOWNLOAD_URL)
        LogReporter.log("info", "update_tap", version)
        UpdateDownloader.start(applicationContext, url, version)
        Toast.makeText(this, "Downloading update in background…", Toast.LENGTH_SHORT).show()
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        handleUpdateIntent(intent)
    }

    private fun shareCsv() {
        lifecycleScope.launch {
            val file = repository.exportCsv(DEFAULT_PROFILE_ID)
            val uri = FileProvider.getUriForFile(
                this@MainActivity,
                "${applicationContext.packageName}.fileprovider",
                file
            )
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
            val file = BackupManager.exportJson(applicationContext, db.expenseDao(), db.categoryRuleDao())
            val uri = FileProvider.getUriForFile(
                this@MainActivity,
                "${applicationContext.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, "Export KharchAI JSON"))
        }
    }

    private fun backupEncrypted() {
        lifecycleScope.launch {
            try {
                val file = BackupManager.exportEncrypted(applicationContext, db.expenseDao(), db.categoryRuleDao())
                val uri = FileProvider.getUriForFile(
                    this@MainActivity,
                    "${applicationContext.packageName}.fileprovider",
                    file
                )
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
    updateChecker: UpdateChecker,
    repository: ExpenseRepository,
    modelManager: com.insightsforgelabs.kharchai.data.ai.ModelManager,
    summaryFlow: StateFlow<Summary?>,
    draftsFlow: StateFlow<List<ExpenseEntity>>,
    expensesFlow: StateFlow<List<ExpenseEntity>>,
    onLanguageChange: (String) -> Unit,
    currentLanguageCode: String,
    currentThemeMode: ThemeManager.ThemeMode,
    onThemeChange: (ThemeManager.ThemeMode) -> Unit,
    onShareCsv: () -> Unit,
    onShareJson: () -> Unit,
    onBackupEncrypted: () -> Unit,
    onRestoreBackup: () -> Unit,
    onOpenUrl: (String) -> Unit,
    showToast: (String) -> Unit,
    onSyncSmsHistory: () -> Unit
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val isActivated by activationManager.isActivated().collectAsState(initial = false)
    val summary by summaryFlow.collectAsState()
    val drafts by draftsFlow.collectAsState()
    val expenses by expensesFlow.collectAsState()
    var activationInvalid by remember { mutableStateOf(false) }

    // Plain briefing: local rules instantly, Kimi backend refreshes when online
    var briefing by remember { mutableStateOf<List<String>>(emptyList()) }
    var briefingProcessedLabel by remember { mutableStateOf("") }
    LaunchedEffect(summary) {
        scope.launch {
            val now = java.text.SimpleDateFormat("dd MMM yyyy, hh:mm a", java.util.Locale.getDefault())
                .format(java.util.Date())
            val local = repository.buildLocalBriefing()
            briefing = local
            briefingProcessedLabel = "Processed $now · offline rules"
            try {
                val ctx = repository.buildAiContextJson()
                val remote = com.insightsforgelabs.kharchai.data.remote.ApiClient()
                    .briefing(LogReporter.deviceId(), BuildConfig.VERSION_NAME, ctx)
                if (remote != null && remote.isNotEmpty()) {
                    briefing = remote
                    briefingProcessedLabel = "Processed $now · Kimi AI"
                    LogReporter.log("info", "briefing_remote", "points=${remote.size}")
                } else {
                    LogReporter.log("warn", "briefing_local", "points=${local.size}")
                }
            } catch (_: Exception) { /* offline — keep local briefing */ }
        }
    }

    val startDestination = if (isActivated) Screen.Home.route else Screen.Onboarding.route

    // Screen-view + usage analytics: every route change is logged server-side
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    LaunchedEffect(navBackStackEntry) {
        navBackStackEntry?.destination?.route?.let { route ->
            LogReporter.log("info", "screen_view", route)
        }
    }


    NavHost(navController = navController, startDestination = startDestination) {
        composable(Screen.Onboarding.route) {
            OnboardingScreen(
                strings = strings,
                onContinue = { name, pin ->
                    scope.launch {
                        try {
                            repository // ensure default profile exists with the chosen name
                            kotlinx.coroutines.withContext(Dispatchers.IO) {
                                val dao = KharchaiDatabase.getInstance(navController.context.applicationContext).profileDao()
                                if (dao.getById(MainActivity.DEFAULT_PROFILE_ID) == null) {
                                    dao.insert(ProfileEntity(name = name.ifBlank { "Personal" }, pin = pin?.ifBlank { null }))
                                }
                            }
                            navController.navigate(Screen.Activation.route) {
                                popUpTo(Screen.Onboarding.route) { inclusive = true }
                            }
                        } catch (t: Throwable) {
                            // Surface the failure instead of a silent stuck button
                            kotlinx.coroutines.withContext(Dispatchers.Main) {
                                android.widget.Toast.makeText(
                                    navController.context,
                                    "Setup error: ${t.message}",
                                    android.widget.Toast.LENGTH_LONG
                                ).show()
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
                monthLabel = java.text.SimpleDateFormat("MMMM yyyy", java.util.Locale.getDefault())
                    .format(java.util.Date()),
                processedLabel = briefingProcessedLabel,
                onAddExpense = { navController.navigate(Screen.AddExpense.route) },
                onNavigateToDrafts = { navController.navigate(Screen.Drafts.route) },
                onNavigateToHistory = { navController.navigate(Screen.History.route) },
                onNavigateToInsights = { navController.navigate(Screen.Insights.route) },
                onNavigateToAi = { navController.navigate(Screen.Ai.route) },
                onNavigateToSettings = { navController.navigate(Screen.Settings.route) },
                onSyncSmsHistory = onSyncSmsHistory
            )
        }
        composable(Screen.AddExpense.route) {
            AddExpenseScreen(
                strings = strings,
                onBack = { navController.popBackStack() },
                onSave = { amountPaise, category, note ->
                    scope.launch {
                        repository.addExpense(
                            ExpenseEntity(
                                amountPaise = amountPaise,
                                category = category,
                                note = note,
                                source = "manual",
                                occurredAt = System.currentTimeMillis(),
                                profileId = MainActivity.DEFAULT_PROFILE_ID,
                                isDraft = false
                            )
                        )
                        navController.popBackStack()
                    }
                }
            )
        }
        composable(Screen.Drafts.route) {
            DraftsScreen(
                strings = strings,
                drafts = drafts,
                onBack = { navController.popBackStack() },
                onConfirm = { id -> scope.launch { repository.confirmDraft(id) } },
                onEdit = { expense -> scope.launch { repository.addExpense(expense.copy(isDraft = false)) } },
                onDiscard = { id ->
                    scope.launch {
                        val dao = KharchaiDatabase.getInstance(navController.context.applicationContext).expenseDao()
                        dao.getById(id)?.let { repository.deleteExpense(it) }
                    }
                },
                onApplyRule = { expenseId, newCategory, keyword, applyRetro ->
                    scope.launch {
                        val n = repository.applyRuleFromTransaction(
                            expenseId, newCategory, keyword, "KEYWORD", applyRetro
                        )
                        showToast("Rule created${if (n > 0) ", $n past transactions updated" else ""}")
                    }
                }
            )
        }
        composable(Screen.History.route) {
            HistoryScreen(
                strings = strings,
                expenses = expenses,
                onBack = { navController.popBackStack() },
                onConfirmDraft = { id -> scope.launch { repository.confirmDraft(id) } }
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
        composable(Screen.Ai.route) {
            AiScreen(
                strings = strings,
                modelManager = modelManager,
                onBack = { navController.popBackStack() },
                onAsk = { q ->
                    // Backend Kimi AI first (connected app); deterministic local rules as offline fallback
                    val ctx = repository.buildAiContextJson()
                    val remote = com.insightsforgelabs.kharchai.data.remote.ApiClient()
                        .chat(LogReporter.deviceId(), BuildConfig.VERSION_NAME, q, ctx)
                    if (remote != null) {
                        LogReporter.log("info", "ai_answer_remote", q.take(80))
                        remote
                    } else {
                        LogReporter.log("warn", "ai_fallback_local", q.take(80))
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
                onBackupEncrypted = { onBackupEncrypted() },
                onRestoreBackup = { onRestoreBackup() },
                onCheckUpdates = {
                    scope.launch {
                        val latest = updateChecker.check()
                        if (latest != null) {
                            onOpenUrl(latest.apkUrl)
                        } else {
                            showToast("You're on the latest version")
                        }
                    }
                },
                onSyncSmsHistory = onSyncSmsHistory,
                onRecategorize = {
                    scope.launch {
                        val n = repository.recategorizeAll()
                        LogReporter.log("info", "recategorize", "updated=$n")
                        showToast(String.format(strings.recategorizeDone, n))
                    }
                }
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
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = "KharchAI hit a startup error",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.error
        )
        Text(
            text = "Please screenshot or copy this and send it to hello@insightsforgelabs.com",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 8.dp)
        )
        Button(
            onClick = { clipboard.setText(AnnotatedString(errorText)) },
            modifier = Modifier.padding(top = 16.dp)
        ) {
            Text("Copy error details")
        }
        Text(
            text = errorText,
            fontFamily = FontFamily.Monospace,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 16.dp)
        )
    }
}
