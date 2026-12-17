package com.souvikdutta.expensetracker.ui.dashboard

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.souvikdutta.expensetracker.domain.model.ExpenseFilter
import com.souvikdutta.expensetracker.domain.money.Money
import com.souvikdutta.expensetracker.domain.repository.CategoryRepository
import com.souvikdutta.expensetracker.domain.repository.ExpenseRepository
import com.souvikdutta.expensetracker.domain.repository.IncomeRepository
import com.souvikdutta.expensetracker.domain.report.Comparison
import com.souvikdutta.expensetracker.domain.report.PeriodReport
import com.souvikdutta.expensetracker.domain.report.ReportEngine
import com.souvikdutta.expensetracker.domain.report.Slice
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
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject

enum class DonutMode { GROUPS, CATEGORIES }

/** A category in the top list, with how it moved against the previous month. */
data class TopCategory(val slice: Slice, val change: Comparison)

data class MonthDashboardUiState(
    val month: YearMonth,
    val isCurrentMonth: Boolean = true,
    val loading: Boolean = true,
    val report: PeriodReport? = null,
    /** Spending in the month before [month]. */
    val previousSpent: Money = Money.ZERO,
    val comparison: Comparison = Comparison.NoBaseline,
    val donutMode: DonutMode = DonutMode.GROUPS,
    /** At most [MonthDashboardViewModel.MAX_SLICES], the rest merged into Others. */
    val donutSlices: List<Slice> = emptyList(),
    val topCategories: List<TopCategory> = emptyList(),
    val topMerchants: List<Slice> = emptyList(),
) {
    /** Nothing at all to chart: no spending, no income and no investments (requirement 1.3). */
    val isEmpty: Boolean
        get() = report?.let { it.expenseCount == 0 && !it.income.isPositive } ?: false
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MonthDashboardViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val expenses: ExpenseRepository,
    private val incomes: IncomeRepository,
    private val categories: CategoryRepository,
    clock: Clock,
) : ViewModel() {

    private val zone: ZoneId = ZoneId.systemDefault()
    private val currentMonth: YearMonth = YearMonth.from(clock.instant().atZone(zone))
    private val month = MutableStateFlow(parseMonth(savedState.get<String>(ARG_MONTH)) ?: currentMonth)
    private val donutMode = MutableStateFlow(DonutMode.GROUPS)

    val state: StateFlow<MonthDashboardUiState> =
        combine(month.flatMapLatest { reportsFor(it) }, donutMode) { data, mode -> data.toState(mode) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MonthDashboardUiState(month = month.value))

    private class Data(val month: YearMonth, val isCurrent: Boolean, val current: PeriodReport, val previous: PeriodReport)

    private fun reportsFor(m: YearMonth): Flow<Data> {
        val range = m.toRange(zone)
        val previousRange = m.minusMonths(1).toRange(zone)
        return combine(
            expenses.observe(ExpenseFilter(from = range.from, to = range.to)),
            expenses.observe(ExpenseFilter(from = previousRange.from, to = previousRange.to)),
            incomes.observe(range.from, range.to),
            categories.observeAllCategories(),
            categories.observeAllGroups(),
        ) { current, previous, income, cats, groups ->
            Data(
                month = m,
                isCurrent = m == currentMonth,
                current = ReportEngine.build(range, zone, current, income, cats, groups),
                previous = ReportEngine.build(previousRange, zone, previous, emptyList(), cats, groups),
            )
        }
    }

    private fun Data.toState(mode: DonutMode): MonthDashboardUiState {
        val source = if (mode == DonutMode.GROUPS) current.byGroup else current.byCategory
        val top = current.byCategory.filter { it.amount.isPositive }.take(TOP_COUNT).map { slice ->
            val before = previous.byCategory.firstOrNull { it.id == slice.id }?.amount ?: Money.ZERO
            TopCategory(slice, ReportEngine.comparison(slice.amount, before))
        }
        return MonthDashboardUiState(
            month = month,
            isCurrentMonth = isCurrent,
            loading = false,
            report = current,
            previousSpent = previous.spent,
            comparison = ReportEngine.comparison(current.spent, previous.spent),
            donutMode = mode,
            donutSlices = ReportEngine.topWithOthers(source, MAX_SLICES, current.spent),
            topCategories = top,
            topMerchants = current.topMerchants(TOP_COUNT),
        )
    }

    fun previousMonth() = month.update { it.minusMonths(1) }
    fun nextMonth() = month.update { if (it < currentMonth) it.plusMonths(1) else it }
    fun setDonutMode(mode: DonutMode) { donutMode.value = mode }

    companion object {
        const val ARG_MONTH = "month"
        const val MAX_SLICES = 6
        const val TOP_COUNT = 5

        /** Reads "2026-05". Returns null for anything else, so a bad link opens the current month. */
        internal fun parseMonth(text: String?): YearMonth? =
            try { text?.let { YearMonth.parse(it) } } catch (_: DateTimeException) { null }
    }
}
