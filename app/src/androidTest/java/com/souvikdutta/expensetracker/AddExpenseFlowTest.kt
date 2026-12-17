package com.souvikdutta.expensetracker

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.souvikdutta.expensetracker.data.db.AppDatabase
import com.souvikdutta.expensetracker.data.seed.CategorySeeder
import com.souvikdutta.expensetracker.ui.TestTags
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import javax.inject.Inject

/** End-to-end checks of expense-entry requirements 1 and 4 on a device. */
@HiltAndroidTest
class AddExpenseFlowTest {

    @get:Rule(order = 0) val hilt = HiltAndroidRule(this)
    @get:Rule(order = 1) val compose = createAndroidComposeRule<MainActivity>()

    @Inject lateinit var db: AppDatabase
    @Inject lateinit var seeder: CategorySeeder

    @Before fun setUp() {
        hilt.inject()
        runBlocking {
            withContext(Dispatchers.IO) { db.clearAllTables() }
            seeder.seedIfNeeded()
        }
    }

    private fun tapKeys(digits: String) =
        digits.forEach { compose.onNodeWithContentDescription(it.toString()).performClick() }

    private fun waitForText(text: String, substring: Boolean = false) = compose.waitUntil(5_000) {
        compose.onAllNodes(hasText(text, substring = substring)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun pickCategory(name: String) {
        waitForText(name)
        compose.onNodeWithText(name).performClick()
    }

    @Test fun quickAddShowsTheExpenseInTheList() {
        compose.onNodeWithTag(TestTags.ADD_EXPENSE_FAB).performClick()
        tapKeys("731")
        compose.onNodeWithTag(TestTags.CATEGORY_BUTTON).performClick()
        pickCategory("Groceries")
        compose.onNodeWithTag(TestTags.SAVE_BUTTON).performClick()

        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText("₹731.00")).fetchSemanticsNodes().size >= 2
        }
        compose.onNodeWithText("Groceries").assertIsDisplayed()
        compose.waitUntil(5_000) {
            runCatching { compose.onNodeWithTag(TestTags.MONTH_TOTAL).assertContentDescriptionEquals("₹731.00") }.isSuccess
        }
    }

    @Test fun deleteWithAccessibilityActionThenUndo() {
        compose.onNodeWithTag(TestTags.ADD_EXPENSE_FAB).performClick()
        tapKeys("42")
        compose.onNodeWithTag(TestTags.CATEGORY_BUTTON).performClick()
        pickCategory("Groceries")
        compose.onNodeWithTag(TestTags.SAVE_BUTTON).performClick()
        waitForText("₹42.00")

        // TalkBack users cannot swipe, so the row offers a "Delete" action.
        val row = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions)).fetchSemanticsNode()
        compose.runOnUiThread { row.config[SemanticsActions.CustomActions].single { it.label == "Delete" }.action() }
        waitForText("No expenses yet")

        compose.onNodeWithText("Undo").performClick()
        waitForText("₹42.00")
    }

    @Test fun savingWithoutAmountShowsAnError() {
        compose.onNodeWithTag(TestTags.ADD_EXPENSE_FAB).performClick()
        compose.onNodeWithTag(TestTags.SAVE_BUTTON).performClick()
        compose.onNodeWithText("Enter an amount greater than zero").assertIsDisplayed()
    }

    @Test fun splitOrderMustBalanceBeforeSaving() {
        compose.onNodeWithTag(TestTags.ADD_EXPENSE_FAB).performClick()
        tapKeys("850")
        compose.onNodeWithTag(TestTags.SPLIT_SWITCH).performClick()
        compose.onNodeWithTag(TestTags.LINE_CATEGORY).performClick()
        pickCategory("Groceries")
        // The first item starts with the full amount, so the order is balanced.
        waitForText("Balanced", substring = true)
        compose.onNodeWithTag(TestTags.ADD_LINE).performClick()
        tapKeys("100")
        waitForText("over the total", substring = true)
    }
}
