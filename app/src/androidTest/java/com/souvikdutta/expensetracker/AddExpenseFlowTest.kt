package com.souvikdutta.expensetracker

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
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

    private fun waitForTag(tag: String) = compose.waitUntil(5_000) {
        compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
    }

    /** Requirement 7.1: a suggested category is one tap on the add screen. */
    private fun pickSuggested(name: String) {
        waitForTag(TestTags.categoryChip(name))
        compose.onNodeWithTag(TestTags.categoryChip(name)).performClick()
    }

    @Test fun searchFindsFuelForPetrolAndSaves() {
        compose.onNodeWithTag(TestTags.ADD_EXPENSE_FAB).performClick()
        tapKeys("500")
        compose.onNodeWithTag(TestTags.CATEGORY_MORE).performClick()
        waitForTag(TestTags.CATEGORY_SEARCH)
        compose.onNodeWithTag(TestTags.CATEGORY_SEARCH).performTextInput("petrol")
        waitForTag(TestTags.categoryRow("Fuel"))
        compose.onNodeWithTag(TestTags.categoryRow("Fuel")).performClick()
        // The sheet closes and Fuel is the selected suggestion.
        waitForTag(TestTags.categoryChip("Fuel"))
        compose.onNodeWithTag(TestTags.categoryChip("Fuel")).assertIsSelected()
        compose.onNodeWithTag(TestTags.SAVE_BUTTON).performClick()
        waitForText("Fuel")
        waitForText("₹500.00")
    }

    @Test fun groupTileOpensItsCategories() {
        compose.onNodeWithTag(TestTags.ADD_EXPENSE_FAB).performClick()
        compose.onNodeWithTag(TestTags.CATEGORY_MORE).performClick()
        waitForTag(TestTags.groupTile("Health and fitness"))
        compose.onNodeWithTag(TestTags.groupTile("Health and fitness")).performClick()
        waitForTag(TestTags.categoryRow("Gym membership"))
        compose.onNodeWithTag(TestTags.categoryRow("Gym membership")).performClick()
        waitForTag(TestTags.categoryChip("Gym membership"))
        compose.onNodeWithTag(TestTags.categoryChip("Gym membership")).assertIsSelected()
    }

    @Test fun searchWithNoMatchOffersToClear() {
        compose.onNodeWithTag(TestTags.ADD_EXPENSE_FAB).performClick()
        compose.onNodeWithTag(TestTags.CATEGORY_MORE).performClick()
        waitForTag(TestTags.CATEGORY_SEARCH)
        compose.onNodeWithTag(TestTags.CATEGORY_SEARCH).performTextInput("zzzz")
        waitForText("No matching category")
        compose.onNodeWithText("Clear search").performClick()
        waitForTag(TestTags.groupTile("Transport"))
    }

    @Test fun quickAddShowsTheExpenseInTheList() {
        compose.onNodeWithTag(TestTags.ADD_EXPENSE_FAB).performClick()
        tapKeys("731")
        pickSuggested("Groceries")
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
        pickSuggested("Groceries")
        compose.onNodeWithTag(TestTags.SAVE_BUTTON).performClick()
        waitForText("₹42.00")

        // TalkBack users cannot swipe, so the row offers a "Delete" action.
        val row = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions)).fetchSemanticsNode()
        compose.runOnUiThread { row.config[SemanticsActions.CustomActions].single { it.label == "Delete" }.action() }
        waitForText("No expenses yet")

        compose.onNodeWithText("Undo").performClick()
        waitForText("₹42.00")
    }

    @Test fun keypadAddsUpAmountsBeforeSaving() {
        compose.onNodeWithTag(TestTags.ADD_EXPENSE_FAB).performClick()
        tapKeys("120")
        compose.onNodeWithTag(TestTags.key(com.souvikdutta.expensetracker.domain.money.AmountInput.PLUS)).performClick()
        tapKeys("80")
        compose.onNodeWithTag(TestTags.key(com.souvikdutta.expensetracker.domain.money.AmountInput.TIMES)).performClick()
        tapKeys("2")
        compose.onNodeWithTag(TestTags.AMOUNT_RESULT, useUnmergedTree = true).assertTextEquals("= ₹280")
        pickSuggested("Groceries")
        compose.onNodeWithTag(TestTags.SAVE_BUTTON).performClick()
        waitForText("₹280.00")
    }

    @Test fun pressAndHoldAsksThenDeletesTheExpense() {
        compose.onNodeWithTag(TestTags.ADD_EXPENSE_FAB).performClick()
        tapKeys("57")
        pickSuggested("Groceries")
        compose.onNodeWithTag(TestTags.SAVE_BUTTON).performClick()
        waitForText("₹57.00")

        compose.onAllNodes(hasText("₹57.00"))[1].performTouchInput { longClick() }
        waitForText("Delete this expense?")
        compose.onNodeWithTag(TestTags.DELETE_CONFIRM).performClick()
        waitForText("No expenses yet")
    }

    @Test fun deleteButtonOnTheEditScreenRemovesTheExpense() {
        compose.onNodeWithTag(TestTags.ADD_EXPENSE_FAB).performClick()
        tapKeys("63")
        pickSuggested("Groceries")
        compose.onNodeWithTag(TestTags.SAVE_BUTTON).performClick()
        waitForText("₹63.00")

        compose.onAllNodes(hasText("₹63.00"))[1].performClick()
        waitForTag(TestTags.DELETE_BUTTON)
        compose.onNodeWithTag(TestTags.DELETE_BUTTON).performScrollTo().performClick()
        compose.onNodeWithTag(TestTags.DELETE_CONFIRM).performClick()
        waitForText("No expenses yet")
    }

    @Test fun incomeCanBeAddedThenDeletedByPressAndHold() {
        compose.onNodeWithTag(TestTags.INCOME_TAB).performClick()
        compose.onNodeWithTag(TestTags.ADD_INCOME_FAB).performClick()
        tapKeys("5000")
        compose.onNodeWithTag(TestTags.incomeSource("SALARY")).performClick()
        compose.onNodeWithTag(TestTags.SAVE_INCOME).performClick()
        waitForText("+₹5,000.00")

        compose.onNodeWithText("+₹5,000.00").performTouchInput { longClick() }
        waitForText("Delete this income?")
        compose.onNodeWithTag(TestTags.DELETE_CONFIRM).performClick()
        waitForText("No income this month")
    }

    @Test fun savingWithoutAmountShowsAnError() {
        compose.onNodeWithTag(TestTags.ADD_EXPENSE_FAB).performClick()
        compose.onNodeWithTag(TestTags.SAVE_BUTTON).performClick()
        compose.onNodeWithText("Enter an amount greater than zero").assertIsDisplayed()
    }

    @Test fun splitOrderMustBalanceBeforeSaving() {
        compose.onNodeWithTag(TestTags.ADD_EXPENSE_FAB).performClick()
        tapKeys("850")
        compose.onNodeWithTag(TestTags.SPLIT_SWITCH).performScrollTo().performClick()
        waitForTag(TestTags.LINE_CATEGORY)
        compose.onNodeWithTag(TestTags.LINE_CATEGORY).performScrollTo().performClick()
        waitForTag("picker_" + TestTags.categoryChip("Groceries"))
        compose.onNodeWithTag("picker_" + TestTags.categoryChip("Groceries")).performClick()
        // The first item starts with the full amount, so the order is balanced.
        waitForText("Balanced", substring = true)
        compose.onNodeWithTag(TestTags.ADD_LINE).performClick()
        tapKeys("100")
        waitForText("over the total", substring = true)
    }
}
