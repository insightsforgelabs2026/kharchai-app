package com.insightsforgelabs.kharchai.ui.home

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.insightsforgelabs.kharchai.data.i18n.EnStrings
import com.insightsforgelabs.kharchai.data.repo.Summary
import com.insightsforgelabs.kharchai.domain.BriefingPoint
import com.insightsforgelabs.kharchai.domain.BriefingTarget
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class HomeScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun balanceUsesCreditsMinusDebitsAndBriefingLinksOpenSupportingRows() {
        val categoryPoint = BriefingPoint("Shopping: ₹5,000.00 at Amazon.", BriefingTarget.HISTORY, "Shopping")
        val plannedPoint = BriefingPoint("Upcoming: ₹499.00 for Netflix.", BriefingTarget.PLANNED)
        var opened: BriefingPoint? = null
        composeRule.setContent {
            HomeScreen(
                strings = EnStrings,
                summary = Summary(
                    totalThisMonthPaise = 300_00,
                    byCategory = emptyMap(),
                    subscriptions = emptyList(),
                    unusualAlerts = emptyList(),
                    forecastNextMonthPaise = 0,
                    suggestions = emptyList(),
                    creditThisMonthPaise = 1000_00,
                    debitThisMonthPaise = 300_00
                ),
                briefingPoints = listOf(categoryPoint, plannedPoint),
                monthLabel = "December 2026",
                processedLabel = "Processed now · offline rules",
                syncLabel = "",
                isSyncing = false,
                onAddExpense = {},
                onNavigateToDrafts = {},
                onNavigateToHistory = {},
                onNavigateToInsights = {},
                onNavigateToAi = {},
                onNavigateToSettings = {},
                onNavigateToAccounts = {},
                onNavigateToPlanned = {},
                onOpenBriefing = { opened = it },
                onSyncSmsHistory = {},
                onImportStatement = {},
                onPasteSms = {}
            )
        }

        composeRule.onNodeWithText("Balance").assertIsDisplayed()
        composeRule.onNodeWithText("₹700.00").assertIsDisplayed()
        composeRule.onNodeWithText("Credits: ₹1,000.00").assertIsDisplayed()
        composeRule.onNodeWithText("Debits: ₹300.00").assertIsDisplayed()
        composeRule.onNodeWithText("View transactions").performScrollTo().performClick()
        assertEquals(categoryPoint, opened)
        composeRule.onNodeWithText("View planned").performScrollTo().performClick()
        assertEquals(plannedPoint, opened)
    }
}
