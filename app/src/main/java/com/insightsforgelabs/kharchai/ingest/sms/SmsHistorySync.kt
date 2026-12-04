package com.insightsforgelabs.kharchai.ingest.sms

import android.content.Context
import android.net.Uri
import android.provider.Telephony
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.insightsforgelabs.kharchai.data.dao.ExpenseDao
import com.insightsforgelabs.kharchai.data.model.ExpenseEntity
import com.insightsforgelabs.kharchai.ingest.parser.BankParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val Context.smsSyncDataStore by preferencesDataStore(name = "sms_sync")

class SmsHistorySync(
    private val context: Context,
    private val expenseDao: ExpenseDao
) {
    private val lastSyncKey = longPreferencesKey("last_sync_timestamp")

    /**
     * Scans the phone's SMS inbox for bank/UPI transaction messages from the last [months]
     * and inserts them as draft expenses. Returns the count of newly imported transactions.
     *
     * Deduping:
     * 1. Only processes SMS newer than the last successful sync timestamp.
     * 2. Skips drafts whose (note + amount + date) already exists within ±1 day.
     */
    suspend fun syncLastMonths(months: Int = 6): Int = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val cutoff = now - months * 30L * 24L * 60L * 60L * 1000L

        val lastSync = context.smsSyncDataStore.data
            .map { prefs -> prefs[lastSyncKey] ?: 0L }
            .first()

        // Only look at messages newer than both cutoff and last sync
        val effectiveStart = maxOf(cutoff, lastSync)

        val uri = Telephony.Sms.Inbox.CONTENT_URI
        val projection = arrayOf(
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE
        )
        val selection = "${Telephony.Sms.DATE} >= ?"
        val selectionArgs = arrayOf(effectiveStart.toString())
        val sortOrder = "${Telephony.Sms.DATE} ASC"

        val imported = mutableListOf<Long>() // track SMS dates for last-sync update

        context.contentResolver.query(uri, projection, selection, selectionArgs, sortOrder)?.use { cursor ->
            val idxAddress = cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
            val idxBody = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)
            val idxDate = cursor.getColumnIndexOrThrow(Telephony.Sms.DATE)

            while (cursor.moveToNext()) {
                val address = cursor.getString(idxAddress)
                val body = cursor.getString(idxBody)
                val date = cursor.getLong(idxDate)

                val parsed = BankParser.parse(address, body) ?: continue
                if (parsed.direction != com.insightsforgelabs.kharchai.ingest.parser.Direction.DEBIT) continue

                val note = "${parsed.bank}: ${parsed.merchant}"
                val dayMillis = 24L * 60L * 60L * 1000L

                // Dedupe against existing expenses (live SMS or prior sync)
                val exists = expenseDao.existsByNoteAmountDateRange(
                    note = note,
                    amountPaise = parsed.amountPaise,
                    start = date - dayMillis,
                    end = date + dayMillis
                )
                if (exists) continue

                val draft = ExpenseEntity(
                    amountPaise = parsed.amountPaise,
                    category = "Uncategorized",
                    note = note,
                    source = "sms",
                    occurredAt = date,
                    profileId = 1L,
                    isDraft = true
                )
                expenseDao.insert(draft)
                imported.add(date)
            }
        }

        if (imported.isNotEmpty()) {
            val newest = imported.max()
            context.smsSyncDataStore.edit { prefs ->
                prefs[lastSyncKey] = newest
            }
        }

        imported.size
    }
}
