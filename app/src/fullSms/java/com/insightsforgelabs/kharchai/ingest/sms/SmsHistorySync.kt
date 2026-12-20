package com.insightsforgelabs.kharchai.ingest.sms

import android.content.Context
import android.provider.Telephony
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.insightsforgelabs.kharchai.data.dao.ExpenseDao
import com.insightsforgelabs.kharchai.data.model.ExpenseEntity
import com.insightsforgelabs.kharchai.data.repo.ExpenseRepository
import com.insightsforgelabs.kharchai.ingest.parser.BankParser
import com.insightsforgelabs.kharchai.ingest.parser.SignalType
import com.insightsforgelabs.kharchai.ingest.parser.TxnType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val Context.smsSyncDataStore by preferencesDataStore(name = "sms_sync")

/** Structured sync outcome — never throws for per-message failures. */
data class SyncReport(
    val imported: Int,
    val scanned: Int,
    val skipped: Int,
    val failed: Int
)

class SmsHistorySync(
    private val context: Context,
    private val expenseDao: ExpenseDao,
    private val repository: ExpenseRepository
) {
    private val lastSyncKey = longPreferencesKey("last_sync_timestamp")

    /**
     * Scans the phone's SMS inbox for bank/UPI transaction messages from the last [months]
     * and inserts them as categorized draft expenses, in batches.
     *
     * Recovery contract: a malformed message or a failed parse never aborts the batch —
     * it is counted in [SyncReport.failed] and processing continues.
     *
     * Deduping:
     * 1. Only processes SMS newer than the last successful sync timestamp.
     * 2. Skips drafts whose (note + amount + date) already exists within ±1 day.
     */
    suspend fun syncLastMonths(months: Int = 6, onProgress: (String) -> Unit = {}): SyncReport = withContext(Dispatchers.IO) {
        repository.seedCategoryRulesIfNeeded()
        onProgress("Scanning SMS inbox…")

        val now = System.currentTimeMillis()
        val cutoff = now - months * 30L * 24L * 60L * 60L * 1000L
        val lastSync = context.smsSyncDataStore.data
            .map { prefs -> prefs[lastSyncKey] ?: 0L }
            .first()
        val effectiveStart = maxOf(cutoff, lastSync)

        var skipped = 0
        var failed = 0
        var processed = 0
        val batch = mutableListOf<ExpenseEntity>()
        val importedDates = mutableListOf<Long>()
        val dayMillis = 24L * 60L * 60L * 1000L

        suspend fun flush() {
            if (batch.isNotEmpty()) {
                expenseDao.insertAll(batch.toList())
                batch.clear()
            }
        }

        val cursor = context.contentResolver.query(
            Telephony.Sms.Inbox.CONTENT_URI,
            arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE),
            "${Telephony.Sms.DATE} >= ?",
            arrayOf(effectiveStart.toString()),
            "${Telephony.Sms.DATE} ASC"
        ) ?: throw IllegalStateException("SMS inbox query returned no cursor")
        onProgress("Reading SMS history…")
        cursor.use {
            val idxAddress = cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
            val idxBody = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)
            val idxDate = cursor.getColumnIndexOrThrow(Telephony.Sms.DATE)

            while (cursor.moveToNext()) {
                processed++
                try {
                    val address = cursor.getString(idxAddress)
                    val body = cursor.getString(idxBody) ?: continue
                    val date = cursor.getLong(idxDate)

                    val hash = BankParser.messageHash(address, body)
                    if (expenseDao.existsBySmsHash(hash)) { skipped++; continue }

                    val parsed = BankParser.parse(address, body)
                    if (parsed == null) { skipped++; continue }

                    // Route signals through repository (upcoming/failed/lifecycle)
                    if (parsed.signalType != SignalType.NONE) {
                        repository.onParsedTxn(parsed.copy(smsHash = hash, source = "sms"))
                        importedDates.add(date)
                        continue
                    }

                    val note = buildString {
                        append("${parsed.bank}: ${parsed.merchant}")
                        parsed.accountHint?.let { append(" · A/c $it") }
                    }

                    val exists = expenseDao.existsByNoteAmountDateRange(
                        note = note,
                        amountPaise = parsed.amountPaise,
                        start = date - dayMillis,
                        end = date + dayMillis
                    )
                    if (exists) { skipped++; continue }

                    var category = when (parsed.txnType) {
                        TxnType.INCOME -> "Income"
                        TxnType.TRANSFER -> "Transfer"
                        else -> repository.categorize(note, parsed.merchant)
                    }
                    var txnType = if (parsed.creditCategory == com.insightsforgelabs.kharchai.ingest.parser.CreditCategory.TRANSFER_IN) TxnType.TRANSFER else parsed.txnType
                    // Person/contact transfer with no merchant rule match → own "Transfer" category
                    if (category == "Uncategorized" && parsed.personTransfer &&
                        parsed.direction == com.insightsforgelabs.kharchai.ingest.parser.Direction.DEBIT) {
                        category = "Transfer"
                        txnType = TxnType.TRANSFER
                    }

                    // Resolve account from hint
                    val accountId = parsed.accountHint?.let { hint ->
                        repository.resolveOrCreateAccount(hint, parsed.bank)
                    }

                    // Store balance snapshot if present
                    parsed.balancePaise?.let { balance ->
                        accountId?.let { acctId ->
                            repository.insertBalanceSnapshot(acctId, balance, date)
                        }
                    }

                    batch.add(
                        ExpenseEntity(
                            amountPaise = parsed.amountPaise,
                            category = category,
                            note = note,
                            source = "sms",
                            occurredAt = date,
                            profileId = 1L,
                            isDraft = true,
                            smsHash = hash,
                            txnType = txnType.name,
                            paymentMode = parsed.paymentMode.name,
                            direction = parsed.direction.name,
                            accountId = accountId
                        )
                    )
                    importedDates.add(date)
                    if (batch.size >= 100) {
                        flush()
                        onProgress("Processed $processed messages, found ${importedDates.size} transactions…")
                    }
                } catch (_: Throwable) {
                    failed++ // per-message isolation: batch continues
                }
            }
        }
        flush()

        if (importedDates.isNotEmpty()) {
            context.smsSyncDataStore.edit { prefs ->
                prefs[lastSyncKey] = importedDates.max()
            }
        }

        repository.recordSync(count = importedDates.size)
        onProgress("Sync complete — ${importedDates.size} new transactions")
        SyncReport(
            imported = importedDates.size,
            scanned = processed,
            skipped = skipped,
            failed = failed
        )
    }
}
