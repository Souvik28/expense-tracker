package com.souvikdutta.expensetracker.ui.home

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.souvikdutta.expensetracker.data.db.AppDatabase
import com.souvikdutta.expensetracker.data.db.IncomeSource
import com.souvikdutta.expensetracker.data.repo.CategoryRepositoryImpl
import com.souvikdutta.expensetracker.data.repo.ExpenseRepositoryImpl
import com.souvikdutta.expensetracker.data.repo.IncomeRepositoryImpl
import com.souvikdutta.expensetracker.data.repo.MerchantRepositoryImpl
import com.souvikdutta.expensetracker.data.repo.PaymentMethodRepositoryImpl
import com.souvikdutta.expensetracker.data.seed.CategorySeeder
import com.souvikdutta.expensetracker.domain.model.ExpenseDraft
import com.souvikdutta.expensetracker.domain.model.IncomeDraft
import com.souvikdutta.expensetracker.domain.money.Money
import com.souvikdutta.expensetracker.domain.split.SplitLine
import com.souvikdutta.expensetracker.domain.usecase.DeleteExpense
import com.souvikdutta.expensetracker.domain.usecase.DeleteIncome
import com.souvikdutta.expensetracker.domain.usecase.SaveExpense
import com.souvikdutta.expensetracker.domain.usecase.SaveIncome
import com.souvikdutta.expensetracker.domain.usecase.UndoDeleteExpense
import com.souvikdutta.expensetracker.domain.usecase.UndoDeleteIncome
import com.souvikdutta.expensetracker.domain.usecase.ValidateExpense
import com.souvikdutta.expensetracker.domain.usecase.ValidateIncome
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExpenseListViewModelTest {
    private val now = Instant.parse("2026-05-20T10:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private val zone = ZoneId.systemDefault()
    private lateinit var db: AppDatabase
    private lateinit var expenses: ExpenseRepositoryImpl
    private lateinit var incomes: IncomeRepositoryImpl
    private lateinit var saveExpense: SaveExpense
    private lateinit var saveIncome: SaveIncome
    private var groceries = 0L
    private var sip = 0L

    @Before fun setUp() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        expenses = ExpenseRepositoryImpl(db.expenseDao(), db.tagDao())
        incomes = IncomeRepositoryImpl(db.incomeDao())
        val merchants = MerchantRepositoryImpl(db.merchantDao())
        val categories = CategoryRepositoryImpl(db.categoryDao())
        saveExpense = SaveExpense(ValidateExpense(clock), expenses, merchants, categories, PaymentMethodRepositoryImpl(db.paymentMethodDao()), clock)
        saveIncome = SaveIncome(ValidateIncome(clock), incomes, clock)
        runBlocking {
            CategorySeeder(db).seedIfNeeded()
            groceries = categories.findByName("Groceries")!!.id
            sip = categories.findByName("SIP and mutual funds")!!.id
        }
    }

    @After fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    private fun viewModel() = ExpenseListViewModel(
        expenses = expenses,
        categories = CategoryRepositoryImpl(db.categoryDao()),
        merchants = MerchantRepositoryImpl(db.merchantDao()),
        incomes = incomes,
        deleteExpense = DeleteExpense(expenses, clock),
        undoDelete = UndoDeleteExpense(expenses),
        deleteIncome = DeleteIncome(incomes, clock),
        undoDeleteIncome = UndoDeleteIncome(incomes),
        invoiceFolder = mockk(relaxed = true),
        clock = clock,
    )

    /** Noon on a day of May 2026 in the device zone, so the test does not depend on the machine's zone. */
    private fun may(day: Int) = java.time.LocalDate.of(2026, 5, day).atTime(12, 0).atZone(zone).toInstant()
    private fun april(day: Int) = java.time.LocalDate.of(2026, 4, day).atTime(12, 0).atZone(zone).toInstant()

    private fun spend(rupees: Long, at: Instant, category: Long = groceries) = runBlocking {
        saveExpense(ExpenseDraft(total = Money.rupees(rupees), occurredAt = at, zoneId = zone, lines = listOf(SplitLine(category, Money.rupees(rupees)))))
    }

    private fun earn(rupees: Long, at: Instant, source: IncomeSource = IncomeSource.SALARY) = runBlocking {
        saveIncome(IncomeDraft(amount = Money.rupees(rupees), source = source, occurredAt = at, zoneId = zone))
    }

    private fun ExpenseListViewModel.await(predicate: (ExpenseListUiState) -> Boolean): ExpenseListUiState =
        runBlocking { withTimeout(10_000) { state.first { !it.loading && predicate(it) } } }

    @Test fun `month card shows spent, income and what is left, and income is not counted as spending`() {
        spend(1_000, may(5))
        earn(50_000, may(1))
        val s = viewModel().await { it.monthIncome.isPositive && it.monthTotal.isPositive }
        assertEquals(Money.rupees(1_000), s.monthTotal)
        assertEquals(Money.rupees(50_000), s.monthIncome)
        assertEquals(Money.rupees(49_000), s.left)
        assertTrue(s.showIncomeSummary)
    }

    @Test fun `spending above income gives a negative left`() {
        spend(8_000, may(5))
        earn(5_000, may(1))
        val s = viewModel().await { it.monthIncome.isPositive && it.monthTotal.isPositive }
        assertEquals(Money.rupees(-3_000), s.left)
        assertTrue(s.left.isNegative)
    }

    @Test fun `investments are not counted as spending`() {
        spend(2_000, may(5), category = sip)
        spend(500, may(6))
        earn(10_000, may(1))
        val s = viewModel().await { it.monthIncome.isPositive && it.monthTotal.isPositive }
        assertEquals(Money.rupees(500), s.monthTotal)
        assertEquals(Money.rupees(9_500), s.left)
    }

    @Test fun `income list is for the selected month only, grouped by day, newest first`() {
        earn(50_000, may(1))
        earn(2_000, may(1), IncomeSource.INTEREST)
        earn(1_000, may(12), IncomeSource.GIFT)
        earn(40_000, april(28))
        val vm = viewModel()
        vm.setTab(HomeTab.INCOME)
        val s = vm.await { it.tab == HomeTab.INCOME && it.incomeDays.size == 2 }
        assertEquals(listOf(12, 1), s.incomeDays.map { it.date.dayOfMonth })
        assertEquals(Money.rupees(52_000), s.incomeDays[1].total)
        assertEquals(Money.rupees(53_000), s.monthIncome)
        vm.previousMonth()
        val april = vm.await { it.month.monthValue == 4 && it.monthIncome.isPositive }
        assertEquals(Money.rupees(40_000), april.monthIncome)
    }

    @Test fun `deleting income removes it and undo brings it back`() {
        earn(7_000, may(3))
        val vm = viewModel()
        val id = vm.await { it.incomeDays.isNotEmpty() }.incomeDays.single().incomes.single().id
        vm.deleteIncome(id)
        assertEquals(Money.ZERO, vm.await { it.incomeDays.isEmpty() }.monthIncome)
        vm.undoDeleteIncome(id)
        assertEquals(Money.rupees(7_000), vm.await { it.incomeDays.isNotEmpty() }.monthIncome)
    }

    @Test fun `no income hides the income summary`() {
        spend(300, may(5))
        val s = viewModel().await { it.monthTotal.isPositive }
        assertEquals(Money.ZERO, s.monthIncome)
        assertTrue(!s.showIncomeSummary)
    }
}
