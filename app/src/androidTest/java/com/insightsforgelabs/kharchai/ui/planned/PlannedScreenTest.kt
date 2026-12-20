package com.insightsforgelabs.kharchai.ui.planned

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.insightsforgelabs.kharchai.data.i18n.EnStrings
import com.insightsforgelabs.kharchai.data.model.FailedPaymentEventEntity
import com.insightsforgelabs.kharchai.data.model.UpcomingPaymentEntity
import org.junit.Rule
import org.junit.Test

class PlannedScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun upcomingAndFailedPaymentsCanShareNumericIds() {
        composeRule.setContent {
            PlannedScreen(
                strings = EnStrings,
                upcoming = listOf(UpcomingPaymentEntity(id = 1, amountPaise = 49900, expectedDate = 0, merchant = "Netflix")),
                failed = listOf(FailedPaymentEventEntity(id = 1, amountPaise = 19900, merchant = "Kuku FM")),
                onBack = {},
                onConfirmInactive = { _, _ -> }
            )
        }

        composeRule.onNodeWithText("Netflix").assertIsDisplayed()
        composeRule.onNodeWithText("Kuku FM").assertIsDisplayed()
    }
}
