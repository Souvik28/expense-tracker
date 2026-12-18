package com.souvikdutta.expensetracker.ui.dashboard

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.souvikdutta.expensetracker.domain.model.Category
import com.souvikdutta.expensetracker.domain.model.CategoryGroup
import com.souvikdutta.expensetracker.domain.model.Expense
import com.souvikdutta.expensetracker.domain.model.ExpenseFilter
import com.souvikdutta.expensetracker.domain.money.Money
import com.souvikdutta.expensetracker.domain.repository.CategoryRepository
import com.souvikdutta.expensetracker.domain.repository.ExpenseRepository
import com.souvikdutta.expensetracker.domain.repository.IncomeRepository
import com.souvikdutta.expensetracker.domain.report.Comparison
import com.souvikdutta.expensetracker.domain.report.DateRange
import com.souvikdutta.expensetracker.domain.report.Forecaster
import com.souvikdutta.expensetracker.domain.report.MonthTotal
import com.souvikdutta.expensetracker.domain.report.PeriodReport
import com.souvikdutta.expensetracker.domain.report.ReportEngine
import com.souvikdutta.expensetracker.domain.report.Slice
import com.souvikdutta.expensetracker.domain.report.Trend
import com.souvikdutta.expensetracker.domain.report.toRange
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.Clock
import java.time.DateTimeException
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject

enum class DonutMode { GROUPS, CATEGORIES }

/** How many months the dashboard covers, ending with the selected month (trends requirement 1). */
enum class DashboardPeriod(
    val months: Int,
    /** Short label for the switch, as in the design rules (Month, 3M, 6M, Year). */
    val label: String,
    /** What TalkBack reads for [label]. */
    val spoken: String,
    val previousLabel: String,
    val sameTimeLabel: String,
) {
    MONTH(1, "Month", "Month", "last month", "this time last month"),
    THREE_MONTHS(3, "3M", "3 months", "the 3 months before", "the same point in the 3 months before"),
    SIX_MONTHS(6, "6M", "6 months", "the 6 months before", "the same point in the 6 months before"),
    YEAR(12, "Year", "12 months", "the 12 months before", "the same point in the 12 months before"),
}

/** A category in the top list, with how it moved against the previous period. */
data class TopCategory(val slice: Slice, val change: Comparison)

/**
 * One bar of the trend chart. [spent] is what was actually spent. [forecast] is the estimated extra:
 * the rest of the current month, or the whole amount for a future month.
 */
data class TrendBar(val month: YearMonth, val spent: Money, val forecast: Money, val inPeriod: Boolean, val isFuture: Boolean)

data class MonthDashboardUiState(
    val month: YearMonth,
    val period: DashboardPeriod = DashboardPeriod.MONTH,
    val isCurrentMonth: Boolean = true,
    val loading: Boolean = true,
    val report: PeriodReport? = null,
    /**
     * Spending in the period just before this one, of the same length. While the period is still running it is
     * cut to the same number of days, so half a month is not compared with a whole one.
     */
    val previousSpent: Money = Money.ZERO,
    /** True when [previousSpent] covers only the same days of the previous period. */
    val comparedSoFar: Boolean = false,
    /**
     * True when tracking started part way through the previous period, so comparing with it would mislead
     * (for example 1 month of data against 12). No comparison is shown then.
     */
    val notEnoughHistory: Boolean = false,
    val comparison: Comparison = Comparison.NoBaseline,
    val donutMode: DonutMode = DonutMode.GROUPS,
    /** At most [MonthDashboardViewModel.MAX_SLICES], the rest merged into Others. */
    val donutSlices: List<Slice> = emptyList(),
    val topCategories: List<TopCategory> = emptyList(),
    val topMerchants: List<Slice> = emptyList(),
    /** The last 6 months up to the selected one, then up to 3 forecast months when it is the current month. */
    val trendBars: List<TrendBar> = emptyList(),
    /** Over the full months before the current one, or up to the selected past month. Null with fewer than 3. */
    val trend: Trend? = null,
    /** Where the current month is heading. Only for the current month. */
    val monthEndForecast: Money? = null,
    val today: LocalDate? = null,
) {
    /** Nothing at all to chart: no spending, no income and no investments (requirement 1.3). */
    val isEmpty: Boolean
        get() = report?.let { it.expenseCount == 0 && !it.income.isPositive } ?: false
    val firstMonth: YearMonth get() = month.minusMonths(period.months - 1L)
    val comparisonLabel: String get() = if (comparedSoFar) period.sameTimeLabel else period.previousLabel
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MonthDashboardViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val expenses: ExpenseRepository,
    private val incomes: IncomeRepository,
    private val categories: CategoryRepository,
    private val clock: Clock,
) : ViewModel() {

    private val zone: ZoneId = ZoneId.systemDefault()
    private val currentMonth: YearMonth = YearMonth.from(clock.instant().atZone(zone))
    private val month = MutableStateFlow(parseMonth(savedState.get<String>(ARG_MONTH)) ?: currentMonth)
    private val period = MutableStateFlow(DashboardPeriod.MONTH)
    private val donutMode = MutableStateFlow(DonutMode.GROUPS)

    val state: StateFlow<MonthDashboardUiState> =
        combine(combine(month, period) { m, p -> m to p }.flatMapLatest { (m, p) -> dataFor(m, p) }, donutMode) { data, mode -> data.toState(mode) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MonthDashboardUiState(month = month.value))

    private class Data(
        val month: YearMonth,
        val period: DashboardPeriod,
        val current: PeriodReport,
        val previous: PeriodReport,
        val months: Map<YearMonth, PeriodReport>,
        val comparedSoFar: Boolean,
        val hasHistory: Boolean,
    )

    private fun span(last: YearMonth, months: Int) =
        DateRange(last.minusMonths(months - 1L).toRange(zone).from, last.toRange(zone).to)

    private fun dataFor(m: YearMonth, p: DashboardPeriod): Flow<Data> {
        val range = span(m, p.months)
        val previousRange = span(m.minusMonths(p.months.toLong()), p.months)
        // One query covers this period, the one before it and the trend history.
        val history = maxOf(2 * p.months, trendMonths(p) + 1)
        val all = span(m, history)
        return combine(
            expenses.observe(ExpenseFilter(from = all.from, to = all.to)),
            incomes.observe(range.from, range.to),
            categories.observeAllCategories(),
            categories.observeAllGroups(),
        ) { list, income, cats, groups ->
            fun build(r: DateRange, withIncome: Boolean) = ReportEngine.build(r, zone, list, if (withIncome) income else emptyList(), cats, groups)
            // While this period is running, compare with the same stretch of the previous one.
            val now = clock.instant()
            val running = now.isBefore(range.to) && now.isAfter(range.from)
            val compareTo = if (running) {
                val end = previousRange.from.plus(java.time.Duration.between(range.from, now))
                DateRange(previousRange.from, minOf(end, previousRange.to))
            } else previousRange
            Data(
                month = m,
                period = p,
                current = build(range, withIncome = true),
                previous = build(compareTo, withIncome = false),
                comparedSoFar = running,
                // Tracking must reach back into the first month of the earlier period.
                hasHistory = m.minusMonths(2L * p.months - 1).toRange(zone).to.let { end -> list.any { it.occurredAt.isBefore(end) } },
                months = (0..trendMonths(p)).associate { back -> m.minusMonths(back.toLong()).let { it to monthReport(it, list, cats, groups) } },
            )
        }
    }

    private fun monthReport(ym: YearMonth, list: List<Expense>, cats: List<Category>, groups: List<CategoryGroup>) =
        ReportEngine.build(ym.toRange(zone), zone, list, emptyList(), cats, groups)

    private fun Data.toState(mode: DonutMode): MonthDashboardUiState {
        val source = if (mode == DonutMode.GROUPS) current.byGroup else current.byCategory
        val top = current.byCategory.filter { it.amount.isPositive }.take(TOP_COUNT).map { slice ->
            val before = previous.byCategory.firstOrNull { it.id == slice.id }?.amount ?: Money.ZERO
            TopCategory(slice, if (hasHistory) ReportEngine.comparison(slice.amount, before) else Comparison.NoBaseline)
        }

        val isCurrent = month == currentMonth
        val today = clock.instant().atZone(zone).toLocalDate()
        val firstInPeriod = month.minusMonths(period.months - 1L)
        // Full months only for the trend: the current month is not over yet.
        val window = trendMonths(period)
        val fullMonths = (if (isCurrent) (window downTo 1) else (window - 1 downTo 0))
            .map { month.minusMonths(it.toLong()) }
            .map { MonthTotal(it, months[it]?.spent ?: Money.ZERO) }
            .dropWhile { !it.amount.isPositive } // months before the user started tracking are not zeros
        val trend = Forecaster.trend(fullMonths)
        val monthEnd = if (isCurrent) {
            val earlier = (1..FORECAST_BASE_MONTHS).mapNotNull { months[month.minusMonths(it.toLong())] }
                .filter { it.spent.isPositive }.map { it.daily }
            Forecaster.monthEnd(months[month]?.spent ?: Money.ZERO, today.dayOfMonth, earlier)
        } else null

        val shown = (window - 1 downTo 0).map { month.minusMonths(it.toLong()) }
        val bars = shown.map { ym ->
            val spent = months[ym]?.spent ?: Money.ZERO
            val extra = if (ym == currentMonth && monthEnd != null) (monthEnd - spent).takeIf { it.isPositive } ?: Money.ZERO else Money.ZERO
            TrendBar(ym, spent, extra, inPeriod = ym >= firstInPeriod, isFuture = false)
        } + if (isCurrent) Forecaster.nextMonths(fullMonths, FORECAST_AHEAD + 1).drop(1).map {
            // The line runs through the full months; its first point is this month, which has its own estimate.
            TrendBar(it.month, Money.ZERO, it.amount, inPeriod = false, isFuture = true)
        } else emptyList()

        return MonthDashboardUiState(
            month = month,
            period = period,
            isCurrentMonth = isCurrent,
            loading = false,
            report = current,
            previousSpent = previous.spent,
            comparedSoFar = comparedSoFar,
            comparison = if (hasHistory) ReportEngine.comparison(current.spent, previous.spent) else Comparison.NoBaseline,
            notEnoughHistory = !hasHistory && previous.spent.isPositive,
            donutMode = mode,
            donutSlices = ReportEngine.topWithOthers(source, MAX_SLICES, current.spent),
            topCategories = top,
            topMerchants = current.topMerchants(TOP_COUNT),
            trendBars = bars,
            trend = trend,
            monthEndForecast = monthEnd,
            today = today,
        )
    }

    fun previousMonth() = month.update { it.minusMonths(1) }
    fun nextMonth() = month.update { if (it < currentMonth) it.plusMonths(1) else it }
    fun setDonutMode(mode: DonutMode) { donutMode.value = mode }
    fun setPeriod(value: DashboardPeriod) { period.value = value }

    companion object {
        const val ARG_MONTH = "month"
        const val MAX_SLICES = 6
        const val TOP_COUNT = 5
        /** Full months looked at for the trend line, and bars on the chart, unless the period is longer. */
        const val HISTORY_MONTHS = 6

        /** 6 months normally, all 12 for the Year view. */
        fun trendMonths(period: DashboardPeriod) = maxOf(HISTORY_MONTHS, period.months)
        const val FORECAST_AHEAD = 3
        /** Earlier months used to estimate the rest of the current month. */
        const val FORECAST_BASE_MONTHS = 3

        /** Reads "2026-05". Returns null for anything else, so a bad link opens the current month. */
        internal fun parseMonth(text: String?): YearMonth? =
            try { text?.let { YearMonth.parse(it) } } catch (_: DateTimeException) { null }
    }
}
