# KharchAI Android — SPEC v0.2.4.2-friends (single source of truth)

Offline-first, privacy-first expense tracker for India. Kotlin + Jetpack Compose.
**Absolute rules:** no analytics/ads/tracking SDKs; no Firebase; offline by default; Android backup disabled in manifest. The safe flavor has no SMS or Internet permission. In fullSms, online AI, operational telemetry, rules, and automatic update checks require explicit opt-in. User-initiated update checks, model downloads, exports, and backups are explicit actions. Raw SMS is never sent. Complete transaction rows, including notes, are sent only through the explicitly enabled online AI path.

## Tech stack & config
- Kotlin 2.x, Jetpack Compose (BOM 2024.x), Material 3, minSdk 26, target/compileSdk 34, arm64-first
- Gradle Kotlin DSL. Package: `com.insightsforgelabs.kharchai`
- Deps: Compose BOM, material3, navigation-compose, lifecycle-viewmodel-compose, Room (+KSP), SQLCipher for Android (net.zetetic:sqlcipher-android), kotlinx-coroutines, DataStore preferences. Nothing else.
- versionName "0.2.4.2-friends", versionCode 30; database version 5 with transaction direction stored on each expense

## Module boundaries (files owned per agent — no overlap)

### Agent DATA — owns: gradle files, manifest, `data/`, `domain/`
Files:
- `settings.gradle.kts`, `build.gradle.kts` (root), `app/build.gradle.kts`, `app/proguard-rules.pro`, `gradle.properties`, `.gitignore`
- `app/src/main/AndroidManifest.xml` — POST_NOTIFICATIONS only in the common manifest; fullSms adds RECEIVE_SMS, READ_SMS, INTERNET, ACCESS_NETWORK_STATE, and REQUEST_INSTALL_PACKAGES; `android:allowBackup="false"`, `android:fullBackupContent="false"`; receivers for SMS; NotificationListenerService declaration; single MainActivity (exported, launcher).
- `data/db/` — `KharchaiDatabase` (Room over SQLCipher, passphrase from Android Keystore via `data/security/KeyStoreManager`), entities below, DAOs below.
- `data/model/` — entities:
  - `ExpenseEntity(id: Long, amountPaise: Long, category: String, note: String, source: String /*manual|sms|notification|voice*/, occurredAt: Long, profileId: Long, isDraft: Boolean)`
  - `ProfileEntity(id: Long, name: String, pin: String?, createdAt: Long)`
  - `CategoryRuleEntity(merchantKeyword: String, category: String)`
- `data/dao/` — ExpenseDao (insert, update, delete, observeByProfile, drafts, exportAll), ProfileDao, CategoryRuleDao.
- `data/repo/ExpenseRepository` — suspend funs: addExpense, confirmDraft(id), deleteExpense, exportCsv(profileId): File (writes to app-specific external files dir), observeSummary(profileId): Flow<Summary>. `Summary(totalThisMonthPaise: Long, byCategory: Map<String,Long>, subscriptions: List<RecurringItem>, unusualAlerts: List<String>, forecastNextMonthPaise: Long)`. Recurring detection: same category+amount±5% across ≥2 months. Unusual: category month-total > 1.5× rolling 3-month average.
- `domain/ActivationManager` — `activate(code: String): Boolean`, `isActivated(): Flow<Boolean>`; DataStore-backed; accepted codes: prefix `KHARCHAI-` + any 8+ alphanumerics (v0.1 gate; real codes verified offline by HMAC in later version — keep TODO).
- `domain/UpdateChecker` — GET https://kharchai.insightsforgelabs.com/api/latest.json (OkHttp or HttpURLConnection), data class `LatestInfo(versionName: String, versionCode: Int, apkUrl: String)`; compare to BuildConfig.
- `data/i18n/Strings.kt` — interface AppStrings + object EnStrings, HiStrings, TaStrings, TeStrings covering ALL UI copy keys (core keys translated; obscure keys may fall back to English constants with TODO).

### Agent UI — owns: `ui/`, `MainActivity.kt`, theme
Files:
- `MainActivity.kt` — single activity, Compose content, NavHost.
- `ui/theme/` — Theme.kt: emerald/gold brand colors (primary #0B5D3B, secondary #C9A227, background #FAF7F0), Material 3, light default + dark scheme.
- `ui/onboarding/OnboardingScreen.kt` + `ActivationScreen.kt` — welcome, create profile (name, optional PIN), activation code entry calling `domain/ActivationManager`.
- `ui/home/HomeScreen.kt` — large monthly balance (all confirmed credits minus debits), credit/debit totals, concise category and upcoming-payment briefing points with supporting-row links, FAB to add.
- `ui/add/AddExpenseScreen.kt` — amount keypad, category chips, note, save as a confirmed row via `data/repo/ExpenseRepository`; Room immediately updates Home, History, Insights, and AI context.
- `ui/drafts/DraftsScreen.kt` — review any remaining or restored isDraft expenses; confirm/edit/discard.
- `ui/history/HistoryScreen.kt` — complete transaction ledger with automatic Room updates, per-transaction category editing, payment/category filters, and category deep links from the Home briefing.
- `ui/insights/InsightsScreen.kt` — subscriptions list, forecast, "Ask AI" entry → `ui/ai/AiScreen.kt` (stub: shows built-in summary + "Download Local AI model" placeholder card with copy from SPEC §AI).
- `ui/settings/SettingsScreen.kt` — language picker (EN/HI/TA/TE), profile switcher, CSV export button, privacy info, version row, "Check for updates" calling `domain/UpdateChecker`.
- `ui/nav/Nav.kt` — routes: onboarding, activation, home, add, drafts, insights, ai, settings.
- All text via `data/i18n/AppStrings` current-language provider (simple CompositionLocal is fine).

### Agent INGEST — owns: `ingest/`
Files:
- `ingest/sms/SmsReceiver.kt` — BroadcastReceiver for SMS_RECEIVED; extract sender+body → `ingest/parser/BankParser`.
- `ingest/notify/UpiNotificationListener.kt` — NotificationListenerService; filter bank/UPI apps (package allowlist: com.google.android.apps.nbu.paisa.user, com.phonepe.app, net.one97.paytm, in.org.npci.upiapp, etc.) → BankParser.
- `ingest/parser/BankParser.kt` — `fun parse(sender: String?, text: String): ParsedTxn?`; `ParsedTxn(amountPaise: Long, merchant: String, direction: DEBIT|CREDIT, bank: String)`. Template regexes for: HDFC, ICICI, SBI, Axis, Kotak, Yes Bank, PNB, Bank of Baroda, Canara, IDFC FIRST + GPay/PhonePe/Paytm/BHIM notification formats. Parsed transactions are categorized by deterministic rules and saved as confirmed ExpenseEntity records (isDraft=false, source=sms|notification) via repository callback interface `ingest/IngestSink` (implemented by DATA agent's repository; define interface in INGEST, wire in MainActivity/ViewModel with TODO if needed).
- `ingest/permissions/PermissionFlows.kt` — helpers checking/requesting SMS + notification-listener access (settings intent for listener), all optional.
- Unit-test-style doc comment block in BankParser.kt with ≥10 sample real-world SMS formats covered.

## AI model and online behavior
Built-in deterministic answers work offline in both flavors. fullSms can download the Qwen model file after an explicit tap, with working cancellation/retry/delete, but on-device inference is not wired in this build. Optional online Kimi answers use the user's question plus every expense, upcoming-payment, and failed-payment row with all columns after opt-in; offline rules remain the fallback. playProtectSafe shows only offline-rule answers and no model download.

## Quality bar
- Everything must compile conceptually: imports complete, no pseudo-code, no "// rest here".
- Comments minimal and meaningful. Package structure exactly as above.
- Network calls are limited to the consented/documented AI, telemetry, rules, update, and model-download paths.
- Confirmed financial aggregates exclude drafts and update continuously from Room. Amount entry uses integer minor units. Row-listing AI requests are answered locally with one dated line per transaction, preserving duplicate amounts and draft status in both online and offline modes.
- Portable backups include every financial table, use passphrase-derived AES-GCM, and restore inside one transaction.

## Row-level financial briefing module

Additive, isolated module under `domain/briefing` plus `data/dao/FinancialTransactionDao.kt` and
`data/model/FinancialTransactionEntity.kt`. It targets a `financial_transactions` table with the
exact ledger contract in the entity; it is not registered in the existing v5 database and therefore
does not change current app behavior or require a migration.

- SQL selects every transaction row without status, category, direction, or privacy filtering. Rows are
  ordered by occurrence timestamp and ID. The revision query covers the complete table.
- Application code performs no totals, deltas, percentages, rankings, grouping, or anomaly aggregation
  for this pipeline. Every row and every ledger column is serialized independently.
- `FinancialLedger` is the sole LLM input. It contains integer minor units, currency metadata, and complete
  transaction entities. Equal amounts, merchants, categories, or timestamps remain separate rows when IDs differ.
- `generateBriefingIfNeeded(ledgerJson, forceRefresh)` calls an injected LLM only for a new ledger
  revision or explicit refresh. Unchanged input returns the cached narrative. LLM failure/offline
  returns a fixed fallback without calculating financial metrics.
- JSON schema: `docs/financial_ledger.schema.json`. Runtime prompt:
  `domain/briefing/RuntimeSystemPrompt.kt`.
- Tests cover complete row/column preservation, duplicate values, unfiltered statuses and categories,
  serialization, LLM gating, and fallback output.
