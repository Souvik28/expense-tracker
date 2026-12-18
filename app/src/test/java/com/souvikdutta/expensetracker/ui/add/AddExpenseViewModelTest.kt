package com.souvikdutta.expensetracker.ui.add

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.souvikdutta.expensetracker.data.db.AppDatabase
import com.souvikdutta.expensetracker.data.repo.CategoryRepositoryImpl
import com.souvikdutta.expensetracker.data.repo.ExpenseRepositoryImpl
import com.souvikdutta.expensetracker.data.repo.MerchantRepositoryImpl
import com.souvikdutta.expensetracker.data.repo.PaymentMethodRepositoryImpl
import com.souvikdutta.expensetracker.data.seed.CategorySeeder
import com.souvikdutta.expensetracker.domain.model.ExpenseFilter
import com.souvikdutta.expensetracker.domain.money.Money
import com.souvikdutta.expensetracker.domain.usecase.ApplyUsualSplit
import com.souvikdutta.expensetracker.domain.usecase.GetEntryDefaults
import com.souvikdutta.expensetracker.domain.usecase.SaveExpense
import com.souvikdutta.expensetracker.domain.usecase.SuggestMerchants
import com.souvikdutta.expensetracker.domain.usecase.ValidateExpense
import com.souvikdutta.expensetracker.ui.navigation.Routes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AddExpenseViewModelTest {

    private val now = Instant.parse("2026-05-10T10:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)

    private lateinit var db: AppDatabase
    private lateinit var expenses: ExpenseRepositoryImpl
    private lateinit var merchants: MerchantRepositoryImpl
    private lateinit var categories: CategoryRepositoryImpl
    private lateinit var methods: PaymentMethodRepositoryImpl

    private var groceries = 0L
    private var snacks = 0L
    private var household = 0L

    @Before fun setUp() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        expenses = ExpenseRepositoryImpl(db.expenseDao(), db.tagDao())
        merchants = MerchantRepositoryImpl(db.merchantDao())
        categories = CategoryRepositoryImpl(db.categoryDao())
        methods = PaymentMethodRepositoryImpl(db.paymentMethodDao())
        runBlocking {
            CategorySeeder(db).seedIfNeeded()
            groceries = categories.findByName("Groceries")!!.id
            snacks = categories.findByName("Snacks and beverages")!!.id
            household = categories.findByName("Household items and supplies")!!.id
        }
    }

    @After fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    private fun viewModel(expenseId: Long? = null) = AddExpenseViewModel(
        savedState = SavedStateHandle(if (expenseId != null) mapOf(Routes.EXPENSE_ID to expenseId) else emptyMap()),
        saveExpense = SaveExpense(ValidateExpense(clock), expenses, merchants, categories, methods, clock),
        deleteExpense = com.souvikdutta.expensetracker.domain.usecase.DeleteExpense(expenses, clock),
        suggestMerchants = SuggestMerchants(merchants),
        applyUsualSplit = ApplyUsualSplit(),
        getEntryDefaults = GetEntryDefaults(merchants, methods),
        expenses = expenses,
        merchants = merchants,
        categories = categories,
        paymentMethods = methods,
        clock = clock,
    )

    private fun AddExpenseViewModel.type(text: String) = text.forEach { onKey(it.toString()) }

    private fun <T> AddExpenseViewModel.await(predicate: (AddExpenseUiState) -> Boolean, then: (AddExpenseUiState) -> T): T =
        runBlocking { withTimeout(10_000) { then(state.first(predicate)) } }

    private fun AddExpenseViewModel.ready() = await({ it.loaded && it.groups.isNotEmpty() }) {}

    private fun allExpenses() = runBlocking { expenses.observe(ExpenseFilter()).first() }

    @Test fun `quick add saves amount, category and current time`() {
        val vm = viewModel().also { it.ready() }
        vm.type("600")
        vm.onCategory(groceries)
        vm.onSave()
        vm.await({ it.saved }) {}
        val saved = allExpenses().single()
        assertEquals(Money.rupees(600), saved.total)
        assertEquals(listOf(groceries), saved.lines.map { it.categoryId })
        assertEquals(now, saved.occurredAt)
    }

    @Test fun `empty amount blocks saving and shows an error`() {
        val vm = viewModel().also { it.ready() }
        vm.onCategory(groceries)
        vm.onSave()
        assertTrue(vm.state.value.amountError)
        assertFalse(vm.state.value.saved)
        assertTrue(allExpenses().isEmpty())
    }

    @Test fun `missing category blocks saving and shows an error`() {
        val vm = viewModel().also { it.ready() }
        vm.type("100")
        vm.onSave()
        assertTrue(vm.state.value.categoryError)
        assertTrue(allExpenses().isEmpty())
    }

    @Test fun `picking a known merchant preselects its last category`() {
        val first = viewModel().also { it.ready() }
        first.type("250"); first.onMerchantText("Zomato"); first.onCategory(snacks); first.onSave()
        first.await({ it.saved }) {}

        val second = viewModel().also { it.ready() }
        second.onMerchantText("zomato")
        second.await({ it.categoryId != null }) { assertEquals(snacks, it.categoryId) }
    }

    @Test fun `a category chosen by the user is not overridden by the merchant default`() {
        val first = viewModel().also { it.ready() }
        first.type("250"); first.onMerchantText("Zomato"); first.onCategory(snacks); first.onSave()
        first.await({ it.saved }) {}

        val second = viewModel().also { it.ready() }
        second.onCategory(groceries)
        second.onMerchantText("Zomato")
        second.await({ it.matchedMerchant != null }) { assertEquals(groceries, it.categoryId) }
    }

    @Test fun `split must balance before it can be saved`() {
        val vm = viewModel().also { it.ready() }
        vm.type("850")
        vm.onSplitToggle(true)
        val first = vm.state.value.lines.single()
        vm.onLineCategory(first.key, groceries)
        vm.onSelectLine(first.key)
        // line starts with the typed total; replace it with 500
        repeat(3) { vm.onKey(com.souvikdutta.expensetracker.domain.money.AmountInput.BACKSPACE) }
        vm.type("500")
        assertEquals(Money.rupees(350), vm.state.value.remaining)

        vm.onSave()
        assertTrue(vm.state.value.splitError)
        assertTrue(allExpenses().isEmpty())

        vm.onAddLine()
        val second = vm.state.value.lines.last()
        vm.onLineCategory(second.key, snacks)
        vm.onAssignRemainder(second.key)
        assertTrue(vm.state.value.splitBalanced)
        vm.onSave()
        vm.await({ it.saved }) {}
        val saved = allExpenses().single()
        assertEquals(listOf(Money.rupees(500), Money.rupees(350)), saved.lines.map { it.amount })
    }

    @Test fun `fee and discount lines balance a quick commerce order`() {
        val vm = viewModel().also { it.ready() }
        vm.type("850")
        vm.onSplitToggle(true)
        val l1 = vm.state.value.lines.single()
        vm.onLineCategory(l1.key, groceries); vm.onSelectLine(l1.key)
        repeat(3) { vm.onKey(com.souvikdutta.expensetracker.domain.money.AmountInput.BACKSPACE) }
        vm.type("830")
        vm.onAddLine(isFee = true); vm.type("40")
        vm.onAddLine(isDiscount = true); vm.type("20")
        assertTrue(vm.state.value.splitBalanced)
        vm.onSave()
        vm.await({ it.saved }) {}
        assertEquals(listOf(Money.rupees(830), Money.rupees(40), -Money.rupees(20)), allExpenses().single().lines.map { it.amount })
    }

    @Test fun `usual split is offered for a mixed merchant and fills the lines`() {
        val first = viewModel().also { it.ready() }
        first.type("1000"); first.onMerchantText("Blinkit")
        first.onSplitToggle(true)
        val l = first.state.value.lines.single()
        first.onLineCategory(l.key, groceries); first.onSelectLine(l.key)
        repeat(4) { first.onKey(com.souvikdutta.expensetracker.domain.money.AmountInput.BACKSPACE) }
        first.type("600")
        first.onAddLine(); val b = first.state.value.lines.last(); first.onLineCategory(b.key, snacks); first.type("250")
        first.onAddLine(); val c = first.state.value.lines.last(); first.onLineCategory(c.key, household); first.type("150")
        first.onSave(); first.await({ it.saved }) {}

        val second = viewModel().also { it.ready() }
        second.type("2000"); second.onMerchantText("Blinkit")
        second.await({ it.matchedMerchant != null }) {}
        second.onSplitToggle(true)
        assertTrue(second.state.value.canApplyUsualSplit)
        second.onApplyUsualSplit()
        assertEquals(listOf(Money.rupees(1200), Money.rupees(500), Money.rupees(300)), second.state.value.lines.map { it.amount })
        assertTrue(second.state.value.splitBalanced)
    }

    @Test fun `unsplit mixed merchant order goes to review and splitting it clears the review flag`() {
        val vm = viewModel().also { it.ready() }
        vm.type("700"); vm.onMerchantText("Blinkit"); vm.onCategory(groceries); vm.onSave()
        vm.await({ it.saved }) {}
        assertEquals(1, runBlocking { expenses.observeNeedsReviewCount().first() })
        val id = allExpenses().single().id

        val edit = viewModel(id).also { it.await({ s -> s.loaded && s.amountText.isNotEmpty() }) {} }
        edit.onSplitToggle(true)
        val l = edit.state.value.lines.first()
        edit.onSelectLine(l.key)
        repeat(3) { edit.onKey(com.souvikdutta.expensetracker.domain.money.AmountInput.BACKSPACE) }
        edit.type("500")
        edit.onAddLine(); val b = edit.state.value.lines.last(); edit.onLineCategory(b.key, snacks); edit.onAssignRemainder(b.key)
        edit.onSave(); edit.await({ it.saved }) {}
        assertEquals(0, runBlocking { expenses.observeNeedsReviewCount().first() })
        assertEquals(2, allExpenses().single().lines.size)
    }

    @Test fun `future date asks for confirmation then saves when confirmed`() {
        val vm = viewModel().also { it.ready() }
        vm.type("100"); vm.onCategory(groceries)
        vm.onDateTime(now.plusSeconds(86_400))
        vm.onSave()
        assertTrue(vm.state.value.askFutureConfirmation)
        assertTrue(allExpenses().isEmpty())
        vm.onSave(confirmFutureDate = true)
        vm.await({ it.saved }) {}
        assertNotNull(allExpenses().singleOrNull())
    }

    @Test fun `tags are added without duplicates and saved`() {
        val vm = viewModel().also { it.ready() }
        vm.type("100"); vm.onCategory(groceries)
        vm.onAddTag("#impulse"); vm.onAddTag("Impulse"); vm.onAddTag("  ")
        assertEquals(listOf("impulse"), vm.state.value.tags)
        vm.onSave(); vm.await({ it.saved }) {}
        assertEquals(listOf("impulse"), allExpenses().single().tags)
    }

    @Test fun `new user sees starter suggestions`() {
        val vm = viewModel().also { it.ready() }
        assertEquals(
            com.souvikdutta.expensetracker.domain.category.CategorySuggester.STARTERS,
            vm.state.value.suggestions.map { it.name },
        )
    }

    @Test fun `suggestions follow the merchant and recent use, and the selected category is shown first`() {
        val first = viewModel().also { it.ready() }
        first.type("250"); first.onMerchantText("Zomato"); first.onCategory(household); first.onSave()
        first.await({ it.saved }) {}

        val second = viewModel().also { it.ready() }
        second.await({ it.categoryUsage.isNotEmpty() }) {}
        assertEquals(household, second.state.value.suggestions.first().id) // used recently
        second.onMerchantText("Zomato")
        second.await({ it.matchedMerchant != null }) { s -> assertEquals(household, s.suggestions.first().id) }

        second.onCategory(categories.let { runBlocking { it.findByName("Gifts")!!.id } })
        assertEquals("Gifts", second.state.value.suggestions.first().name)
        assertTrue(second.state.value.suggestions.size <= 6)
    }

    @Test fun `split line suggestions lead with the usual split and include the fee category`() {
        val first = viewModel().also { it.ready() }
        first.type("1000"); first.onMerchantText("Blinkit"); first.onSplitToggle(true)
        val l = first.state.value.lines.single()
        first.onLineCategory(l.key, snacks); first.onSelectLine(l.key)
        repeat(4) { first.onKey(com.souvikdutta.expensetracker.domain.money.AmountInput.BACKSPACE) }
        first.type("700")
        first.onAddLine(); val b = first.state.value.lines.last(); first.onLineCategory(b.key, groceries); first.type("300")
        first.onSave(); first.await({ it.saved }) {}

        val second = viewModel().also { it.ready() }
        second.onMerchantText("Blinkit")
        second.await({ it.matchedMerchant?.usualSplit?.isNotEmpty() == true }) { s ->
            val names = s.lineSuggestions(null).map { it.name }
            assertEquals(listOf("Snacks and beverages", "Groceries"), names.take(2))
            assertTrue(com.souvikdutta.expensetracker.data.seed.DefaultCategories.DELIVERY_FEES in names)
        }
    }

    @Test fun `search finds categories by synonym with their group`() {
        val vm = viewModel().also { it.ready() }
        val hit = vm.state.value.searchCategories("petrol").first()
        assertEquals("Fuel", hit.category.name)
        assertEquals("Transport", hit.group?.name)
    }

    @Test fun `the keypad adds up amounts and the result is what is saved`() {
        val vm = viewModel().also { it.ready() }
        vm.type("120+80+45.50"); vm.onCategory(groceries)
        assertEquals(Money(24550), vm.state.value.total)
        vm.onSave(); vm.await({ it.saved }) {}
        assertEquals(Money(24550), allExpenses().single().total)
    }

    @Test fun `a sum that comes to zero or less cannot be saved`() {
        val vm = viewModel().also { it.ready() }
        vm.type("50" + com.souvikdutta.expensetracker.domain.money.AmountInput.MINUS + "80"); vm.onCategory(groceries)
        vm.onSave()
        assertTrue(vm.state.value.amountError)
        assertTrue(allExpenses().isEmpty())
    }

    @Test fun `deleting from the edit screen removes the expense and closes the screen`() {
        val vm = viewModel().also { it.ready() }
        vm.type("75"); vm.onCategory(groceries); vm.onSave(); vm.await({ it.saved }) {}
        val id = allExpenses().single().id
        val edit = viewModel(id)
        edit.await({ it.loaded && it.amountText.isNotEmpty() }) {}
        edit.onDelete()
        edit.await({ it.saved }) {}
        assertTrue(allExpenses().isEmpty())
        assertEquals(null, runBlocking { expenses.get(id) })
    }

    @Test fun `editing loads the saved expense and keeps its creation time`() {
        val vm = viewModel().also { it.ready() }
        vm.type("120.50"); vm.onCategory(groceries); vm.onSave(); vm.await({ it.saved }) {}
        val original = allExpenses().single()

        val edit = viewModel(original.id)
        edit.await({ it.loaded && it.amountText.isNotEmpty() }) { assertEquals("120.50", it.amountText) }
        repeat(3) { edit.onKey(com.souvikdutta.expensetracker.domain.money.AmountInput.BACKSPACE) } // 120.50 -> 120
        edit.onSave(); edit.await({ it.saved }) {}
        val after = allExpenses().single()
        assertEquals(original.id, after.id)
        assertEquals(original.createdAt, after.createdAt)
        assertEquals(Money.rupees(120), after.total)
    }
}
