package com.insightsforgelabs.kharchai.ui.history

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.insightsforgelabs.kharchai.data.i18n.EnStrings
import com.insightsforgelabs.kharchai.data.model.ExpenseEntity
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class HistoryScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun historyShowsLegacyDraftWithoutConfirmationAndEditsItsCategory() {
        var edit: Pair<Long, String>? = null
        composeRule.setContent {
            HistoryScreen(
                strings = EnStrings,
                expenses = listOf(
                    ExpenseEntity(
                        id = 42,
                        amountPaise = 1250_00,
                        category = "Food & Dining",
                        note = "HDFC: Swiggy",
                        source = "sms",
                        occurredAt = 0,
                        profileId = 1,
                        isDraft = true
                    )
                ),
                onBack = {},
                onEditCategory = { id, category -> edit = id to category }
            )
        }

        composeRule.onNodeWithText("Confirm").assertDoesNotExist()
        composeRule.onNodeWithText("Draft").assertDoesNotExist()
        composeRule.onNodeWithText("Edit category").performScrollTo().performClick()
        composeRule.onNode(hasSetTextAction()).performTextReplacement("  Custom Category  ")
        composeRule.onNodeWithText("Save").performClick()

        assertEquals(42L to "Custom Category", edit)
    }

    @Test
    fun categoryLinkShowsOnlySupportingTransactions() {
        composeRule.setContent {
            HistoryScreen(
                strings = EnStrings,
                expenses = listOf(
                    ExpenseEntity(
                        id = 1,
                        amountPaise = 100_00,
                        category = "Food & Dining",
                        note = "UPI: Swiggy",
                        source = "sms",
                        occurredAt = 0,
                        profileId = 1
                    ),
                    ExpenseEntity(
                        id = 2,
                        amountPaise = 5000_00,
                        category = "Shopping",
                        note = "HDFC: Amazon",
                        source = "sms",
                        occurredAt = 0,
                        profileId = 1
                    )
                ),
                onBack = {},
                onEditCategory = { _, _ -> },
                initialCategory = "Food & Dining"
            )
        }

        composeRule.onNodeWithText("UPI: Swiggy").assertIsDisplayed()
        composeRule.onNodeWithText("HDFC: Amazon").assertDoesNotExist()
    }
}
