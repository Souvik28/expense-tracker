package com.souvikdutta.expensetracker.ui.dashboard

import android.content.Context
import androidx.lifecycle.SavedStateHandle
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
import com.souvikdutta.expensetracker.domain.report.Comparison
import com.souvikdutta.expensetracker.domain.report.ReportEngine
import com.souvikdutta.expensetracker.domain.report.TrendDirection
import com.souvikdutta.expensetracker.domain.split.SplitLine
import com.souvikdutta.expensetracker.domain.usecase.DeleteExpense
import com.souvikdutta.expensetracker.domain.usecase.SaveExpense
import com.souvikdutta.expensetracker.domain.usecase.SaveIncome
import com.souvikdutta.expensetracker.domain.usecase.ValidateExpense
import com.souvikdutta.expensetracker.domain.usecase.ValidateIncome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MonthDashboardViewModelTest {
    private val clock = Clock.fixed(Instant.parse("2026-05-20T10:00:00Z"), ZoneOffset.UTC)
    private val zone = ZoneId.systemDefault()
    private lateinit var db: AppDatabase
    private lateinit var expenses: ExpenseRepositoryImpl
    private lateinit var incomes: IncomeRepositoryImpl
    private lateinit var categories: CategoryRepositoryImpl
    private lateinit var saveExpense: SaveExpense
    private lateinit var saveIncome: SaveIncome
    private val ids = HashMap<String, Long>()

    @Before fun setUp() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        expenses = ExpenseRepositoryImpl(db.expenseDao(), db.tagDao())
        incomes = IncomeRepositoryImpl(db.incomeDao())
        categories = CategoryRepositoryImpl(db.categoryDao())
        saveExpense = SaveExpense(ValidateExpense(clock), expenses, MerchantRepositoryImpl(db.merchantDao()), categories, PaymentMethodRepositoryImpl(db.paymentMethodDao()), clock)
        saveIncome = SaveIncome(ValidateIncome(clock), incomes, clock)
        runBlocking { CategorySeeder(db).seedIfNeeded() }
    }

    @After fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    private fun category(name: String) = ids.getOrPut(name) { runBlocking { categories.findByName(name)!!.id } }
    private fun day(month: Int, day: Int): Instant = LocalDate.of(2026, month, day).atTime(12, 0).atZone(zone).toInstant()
    private fun day2(year: Int, month: Int, day: Int): Instant = LocalDate.of(year, month, day).atTime(12, 0).atZone(zone).toInstant()

    private fun spend(rupees: Long, at: Instant, categoryName: String = "Groceries", merchant: String? = null) = runBlocking {
        saveExpense(ExpenseDraft(
            total = Money.rupees(rupees), occurredAt = at, zoneId = zone, merchantName = merchant,
            lines = listOf(SplitLine(category(categoryName), Money.rupees(rupees))),
        ))
    }

    private fun earn(rupees: Long, at: Instant) = runBlocking {
        saveIncome(IncomeDraft(amount = Money.rupees(rupees), source = IncomeSource.SALARY, occurredAt = at, zoneId = zone))
    }

    private fun viewModel(month: String? = null) = MonthDashboardViewModel(
        savedState = SavedStateHandle(if (month != null) mapOf(MonthDashboardViewModel.ARG_MONTH to month) else emptyMap()),
        expenses = expenses, incomes = incomes, categories = categories, clock = clock,
    )

    private fun MonthDashboardViewModel.await(predicate: (MonthDashboardUiState) -> Boolean): MonthDashboardUiState =
        runBlocking { withTimeout(10_000) { state.first { !it.loading && predicate(it) } } }

    @Test fun `opens on the current month and builds the report`() {
        spend(1_200, day(5, 3), "Groceries", merchant = "Blinkit")
        spend(300, day(5, 9), "Dining out")
        earn(60_000, day(5, 1))
        val s = viewModel().await { it.report?.spent?.isPositive == true }
        assertEquals(YearMonth.of(2026, 5), s.month)
        assertTrue(s.isCurrentMonth)
        assertEquals(Money.rupees(1_500), s.report!!.spent)
        assertEquals(Money.rupees(60_000), s.report!!.income)
        assertEquals(Money.rupees(58_500), s.report!!.left)
        assertEquals(listOf("Blinkit"), s.topMerchants.map { it.label })
        assertEquals(listOf("Groceries", "Dining out"), s.topCategories.map { it.slice.label })
    }

    @Test fun `the month in the route opens that month, and a bad value opens the current one`() {
        spend(700, day(4, 10))
        assertEquals(YearMonth.of(2026, 4), viewModel("2026-04").await { it.report?.spent?.isPositive == true }.month)
        assertEquals(YearMonth.of(2026, 5), viewModel("garbage").await { true }.month)
    }

    @Test fun `comparison with the previous month is worked out and shown per category`() {
        spend(1_000, day(4, 10), "Groceries")
        spend(1_500, day(5, 10), "Groceries")
        spend(500, day(5, 11), "Dining out")
        val s = viewModel().await { it.report?.spent?.isPositive == true }
        assertEquals(Money.rupees(1_000), s.previousSpent)
        assertEquals(Comparison.Up(Money.rupees(1_000), 100), s.comparison)
        val groceries = s.topCategories.first { it.slice.label == "Groceries" }
        assertEquals(Comparison.Up(Money.rupees(500), 50), groceries.change)
        assertEquals(Comparison.NoBaseline, s.topCategories.first { it.slice.label == "Dining out" }.change)
    }

    @Test fun `a month with no data is empty and has no comparison`() {
        val s = viewModel().await { true }
        assertTrue(s.isEmpty)
        assertEquals(Comparison.NoBaseline, s.comparison)
        assertTrue(s.donutSlices.isEmpty())
    }

    @Test fun `income alone is not an empty month`() {
        earn(5_000, day(5, 2))
        val s = viewModel().await { it.report?.income?.isPositive == true }
        assertTrue(!s.isEmpty)
    }

    @Test fun `navigation stops at the current month and goes back freely`() {
        spend(100, day(4, 2))
        val vm = viewModel()
        vm.await { true }
        vm.nextMonth()
        assertEquals(YearMonth.of(2026, 5), vm.await { true }.month)
        vm.previousMonth()
        val april = vm.await { it.month == YearMonth.of(2026, 4) && it.report?.spent?.isPositive == true }
        assertTrue(!april.isCurrentMonth)
        assertEquals(Money.rupees(100), april.report!!.spent)
        vm.nextMonth()
        assertTrue(vm.await { it.month == YearMonth.of(2026, 5) }.isCurrentMonth)
    }

    @Test fun `donut has at most 6 slices with the rest merged into Others, and can switch to categories`() {
        val names = listOf("Groceries", "Fuel", "Medicines", "Gym membership", "Books and stationery", "Clothing and footwear", "Pets", "Water bill")
        names.forEachIndexed { i, n -> spend(1_000L - i * 50L, day(5, 5 + i), n) }
        val vm = viewModel()
        val groups = vm.await { it.report?.spent?.isPositive == true }
        assertEquals(6, groups.donutSlices.size)
        assertEquals(ReportEngine.OTHERS, groups.donutSlices.last().label)
        assertNull(groups.donutSlices.last().id)
        assertEquals(groups.report!!.spent, groups.donutSlices.fold(Money.ZERO) { a, s -> a + s.amount })

        vm.setDonutMode(DonutMode.CATEGORIES)
        val cats = vm.await { it.donutMode == DonutMode.CATEGORIES }
        assertEquals(6, cats.donutSlices.size)
        assertEquals("Groceries", cats.donutSlices.first().label)
        assertEquals(cats.report!!.spent, cats.donutSlices.fold(Money.ZERO) { a, s -> a + s.amount })
    }

    @Test fun `3 months covers the selected month and the two before it, and compares with the 3 before that`() {
        spend(1_000, day2(2025, 11, 10)) // previous period (Nov to Jan), so tracking covers it
        spend(2_000, day(2, 10))
        spend(3_000, day(3, 10))
        spend(4_000, day(4, 10))
        spend(5_000, day(5, 10)) // after the period
        val vm = viewModel("2026-04")
        vm.setPeriod(DashboardPeriod.THREE_MONTHS)
        val s = vm.await { it.period == DashboardPeriod.THREE_MONTHS && it.report?.spent?.isPositive == true }
        assertEquals(YearMonth.of(2026, 2), s.firstMonth)
        assertEquals(Money.rupees(9_000), s.report!!.spent) // Feb, Mar, Apr
        assertEquals(Money.rupees(1_000), s.previousSpent)
        assertEquals(Comparison.Up(Money.rupees(8_000), 800), s.comparison)
    }

    @Test fun `the trend chart shows 6 months, and the current month gets a month-end and 3 future forecasts`() {
        // Clock: 20 May 2026. Four full months before it, rising by 1,000 a month, each with rent on the 1st.
        listOf(1 to 10_000L, 2 to 11_000L, 3 to 12_000L, 4 to 13_000L).forEach { (m, total) ->
            spend(8_000, day(m, 1), "House rent")
            spend(total - 8_000 - 1_000, day(m, 10))
            spend(1_000, day(m, 25)) // after the 20th
        }
        spend(8_000, day(5, 1), "House rent")
        spend(2_500, day(5, 12))
        val s = viewModel().await { it.monthEndForecast != null }
        assertEquals(6 + 3, s.trendBars.size)
        assertEquals(YearMonth.of(2025, 12), s.trendBars.first().month)
        val may = s.trendBars.first { it.month == YearMonth.of(2026, 5) }
        assertEquals(Money.rupees(10_500), may.spent)
        // Each earlier month spent 1,000 after the 20th, so May is heading for 11,500.
        assertEquals(Money.rupees(11_500), s.monthEndForecast)
        assertEquals(Money.rupees(1_000), may.forecast)
        assertEquals(TrendDirection.RISING, s.trend!!.direction)
        assertEquals(Money.rupees(1_000), s.trend!!.perMonth)
        val future = s.trendBars.filter { it.isFuture }
        assertEquals(listOf(YearMonth.of(2026, 6), YearMonth.of(2026, 7), YearMonth.of(2026, 8)), future.map { it.month })
        assertEquals(listOf(15_000L, 16_000L, 17_000L).map(Money::rupees), future.map { it.forecast })
    }

    @Test fun `a past month shows no forecast, and too little history shows no trend`() {
        spend(500, day(4, 10))
        val s = viewModel("2026-04").await { it.report?.spent?.isPositive == true }
        assertNull(s.monthEndForecast)
        assertTrue(s.trendBars.none { it.isFuture })
        assertNull(s.trend)
    }

    @Test fun `mid-month the comparison uses the same days of last month`() {
        // Clock: 20 May. April spending on the 10th counts, on the 28th does not yet.
        spend(1_000, day(4, 10))
        spend(5_000, day(4, 28))
        spend(1_500, day(5, 12))
        val s = viewModel().await { it.report?.spent?.isPositive == true }
        assertTrue(s.comparedSoFar)
        assertEquals(Money.rupees(1_000), s.previousSpent)
        assertEquals(Comparison.Up(Money.rupees(500), 50), s.comparison)
        assertEquals("this time last month", s.comparisonLabel)
    }

    @Test fun `a finished month is compared with the whole month before`() {
        spend(1_000, day(3, 10))
        spend(5_000, day(3, 28))
        spend(2_000, day(4, 12))
        val s = viewModel("2026-04").await { it.report?.spent?.isPositive == true }
        assertTrue(!s.comparedSoFar)
        assertEquals(Money.rupees(6_000), s.previousSpent)
        assertEquals("last month", s.comparisonLabel)
    }

    @Test fun `Year covers 12 months, compares with the 12 before, and charts all 12 with a forecast`() {
        // Clock: 20 May 2026. Spending from May 2025 to April 2026 grows by 100 a month, with one entry in June 2024 and one in May 2024.
        spend(9_000, day2(2024, 6, 10))
        spend(7_000, day2(2024, 5, 10)) // before the earlier 12 months
        (0 until 12).forEach { i ->
            val ym = YearMonth.of(2025, 5).plusMonths(i.toLong())
            spend(1_000L + i * 100L, day2(ym.year, ym.monthValue, 10))
        }
        spend(500, day(5, 5))
        val vm = viewModel()
        vm.setPeriod(DashboardPeriod.YEAR)
        val s = vm.await { it.period == DashboardPeriod.YEAR && it.report?.spent?.isPositive == true }
        assertEquals(YearMonth.of(2025, 6), s.firstMonth)
        // Jun 2025 to May 2026: eleven months at 1,100 to 2,100, plus 500 so far in May.
        assertEquals(Money.rupees((1..11).sumOf { 1_000L + it * 100L } + 500), s.report!!.spent)
        assertTrue(s.comparedSoFar)
        // The 12 months before, cut to the same point: Jun 2024 to 20 May 2025.
        assertEquals(Money.rupees(9_000 + 1_000), s.previousSpent)
        assertEquals(12 + 3, s.trendBars.size)
        assertEquals(YearMonth.of(2025, 6), s.trendBars.first().month)
        assertTrue(s.trendBars.filter { !it.isFuture }.all { it.inPeriod })
        assertEquals(TrendDirection.RISING, s.trend!!.direction)
        assertEquals(12, s.trend!!.months)
        assertEquals(Money.rupees(100), s.trend!!.perMonth)
    }

    @Test fun `no comparison when tracking started part way through the earlier period`() {
        // Clock: 20 May 2026. Tracking began in April; the 3 months before Mar to May are Dec to Feb, with no data.
        spend(1_000, day(2, 10))
        spend(2_000, day(4, 10))
        val vm = viewModel()
        vm.setPeriod(DashboardPeriod.THREE_MONTHS)
        val s = vm.await { it.period == DashboardPeriod.THREE_MONTHS && it.report?.spent?.isPositive == true }
        assertEquals(Comparison.NoBaseline, s.comparison)
        assertTrue(s.notEnoughHistory)
        assertTrue(s.topCategories.all { it.change == Comparison.NoBaseline })
    }

    @Test fun `a deleted expense is not counted`() {
        spend(900, day(5, 4))
        spend(100, day(5, 5))
        val id = runBlocking { expenses.observe(com.souvikdutta.expensetracker.domain.model.ExpenseFilter()).first() }.first { it.total == Money.rupees(900) }.id
        runBlocking { DeleteExpense(expenses, clock)(id) }
        val s = viewModel().await { it.report?.spent?.isPositive == true }
        assertEquals(Money.rupees(100), s.report!!.spent)
    }
}
