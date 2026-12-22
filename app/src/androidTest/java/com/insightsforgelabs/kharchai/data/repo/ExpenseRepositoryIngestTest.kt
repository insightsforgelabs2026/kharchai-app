package com.insightsforgelabs.kharchai.data.repo

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.insightsforgelabs.kharchai.data.db.KharchaiDatabase
import com.insightsforgelabs.kharchai.data.model.ExpenseEntity
import com.insightsforgelabs.kharchai.ingest.parser.BankParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpenseRepositoryIngestTest {

    @Test
    fun syncedSmsIsCategorizedConfirmedAndImmediatelyEditable() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, KharchaiDatabase::class.java).build()
        val repository = ExpenseRepository(
            database.expenseDao(), database.profileDao(), database.categoryRuleDao(),
            database.accountDao(), database.upcomingPaymentDao(), database.failedPaymentEventDao(),
            database.balanceSnapshotDao(), context,
            CoroutineScope(SupervisorJob() + Dispatchers.IO)
        )

        try {
            val parsed = BankParser.parse(
                "VM-HDFCBK",
                "Rs.1250.00 debited from A/c XX1234 to Swiggy. UPI Ref: 9876543210"
            )
            assertNotNull(parsed)
            repository.onParsedTxn(parsed!!.copy(smsHash = "synced-sms-hash", source = "sms"))

            var savedExpense: com.insightsforgelabs.kharchai.data.model.ExpenseEntity? = null
            withTimeout(5000) {
                while (savedExpense == null) {
                    savedExpense = database.expenseDao().exportAll().singleOrNull()
                    if (savedExpense == null) delay(25)
                }
            }
            val expense = savedExpense!!
            assertFalse(expense.isDraft)
            assertEquals("Food & Dining", expense.category)
            assertEquals(expense, repository.observeByProfile(1).first().single())

            repository.updateCategory(expense.id, "Custom Category")
            val updated = repository.observeByProfile(1).first {
                it.singleOrNull()?.category == "Custom Category"
            }.single()
            assertEquals(expense.id, updated.id)
            assertFalse(updated.isDraft)
        } finally {
            database.close()
        }
    }

    @Test
    fun manualRowsPropagateToSummaryHistoryInsightsAndAi() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, KharchaiDatabase::class.java).build()
        val repository = ExpenseRepository(
            database.expenseDao(), database.profileDao(), database.categoryRuleDao(),
            database.accountDao(), database.upcomingPaymentDao(), database.failedPaymentEventDao(),
            database.balanceSnapshotDao(), context,
            CoroutineScope(SupervisorJob() + Dispatchers.IO)
        )

        try {
            listOf("First manual row", "Second manual row").forEach { note ->
                repository.addExpense(
                    ExpenseEntity(
                        amountPaise = 500_00,
                        category = "Food",
                        note = note,
                        source = "manual",
                        occurredAt = System.currentTimeMillis(),
                        profileId = 1
                    )
                )
            }

            val history = repository.observeByProfile(1).first { it.size == 2 }
            val summary = repository.observeSummary(1).first { it.byCategory["Food"] == 1000_00L }
            assertEquals(setOf("First manual row", "Second manual row"), history.map { it.note }.toSet())
            assertEquals(1000_00L, summary.debitThisMonthPaise)
            assertEquals(1000_00L, summary.byCategory["Food"])

            val answer = repository.answerQuestion(
                "List every transaction separately with its date, amount, note, category, and draft status. Do not combine duplicate amounts."
            )
            assertEquals(2, answer.lines().size)
            assertTrue(answer.contains("First manual row"))
            assertTrue(answer.contains("Second manual row"))
            assertTrue(answer.lines().all { it.contains("Draft status: Confirmed") })
            assertEquals(2, repository.buildAiContextJson().getJSONArray("transactions").length())
        } finally {
            database.close()
        }
    }
}
