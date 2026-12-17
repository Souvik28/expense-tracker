package com.souvikdutta.expensetracker.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.souvikdutta.expensetracker.data.db.CategoryKind
import com.souvikdutta.expensetracker.domain.model.Category
import com.souvikdutta.expensetracker.domain.model.Expense
import com.souvikdutta.expensetracker.domain.model.Income
import com.souvikdutta.expensetracker.domain.model.ExpenseFilter
import com.souvikdutta.expensetracker.domain.model.Merchant
import com.souvikdutta.expensetracker.domain.model.Tag
import com.souvikdutta.expensetracker.domain.money.Money
import com.souvikdutta.expensetracker.domain.repository.CategoryRepository
import com.souvikdutta.expensetracker.domain.repository.ExpenseRepository
import com.souvikdutta.expensetracker.domain.repository.IncomeRepository
import com.souvikdutta.expensetracker.domain.repository.MerchantRepository
import com.souvikdutta.expensetracker.domain.usecase.DeleteExpense
import com.souvikdutta.expensetracker.domain.usecase.DeleteIncome
import com.souvikdutta.expensetracker.domain.usecase.UndoDeleteIncome
import com.souvikdutta.expensetracker.domain.usecase.UndoDeleteExpense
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
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject

data class DayGroup(val date: LocalDate, val total: Money, val expenses: List<Expense>)
data class IncomeDayGroup(val date: LocalDate, val total: Money, val incomes: List<Income>)

/** The two lists on the home screen (income spec requirement 3.1). */
enum class HomeTab { EXPENSES, INCOME }

data class ListFilters(val categoryId: Long? = null, val merchantId: Long? = null, val tagId: Long? = null) {
    val isActive get() = categoryId != null || merchantId != null || tagId != null
}

data class ExpenseListUiState(
    val month: YearMonth,
    val isCurrentMonth: Boolean = true,
    val filters: ListFilters = ListFilters(),
    val days: List<DayGroup> = emptyList(),
    val monthTotal: Money = Money.ZERO,
    val reviewCount: Int = 0,
    val categories: List<Category> = emptyList(),
    val merchants: List<Merchant> = emptyList(),
    val tags: List<Tag> = emptyList(),
    val loading: Boolean = true,
    val waitingInvoices: Int = 0,
    val tab: HomeTab = HomeTab.EXPENSES,
    val incomeDays: List<IncomeDayGroup> = emptyList(),
    val monthIncome: Money = Money.ZERO,
) {
    /** Income minus spending. Only meaningful when no filter narrows the spending figure. */
    val left: Money get() = monthIncome - monthTotal
    val showIncomeSummary: Boolean get() = monthIncome.isPositive && !filters.isActive
    val categoryNames: Map<Long, String> get() = categories.associate { it.id to it.name }
}

/** Counts only lines that are spending, so investments (savings) never inflate the total. */
internal fun spendingOf(expense: Expense, kinds: Map<Long, CategoryKind>, onlyCategory: Long?): Money =
    expense.lines.fold(Money.ZERO) { acc, l ->
        val counts = if (onlyCategory != null) l.categoryId == onlyCategory else kinds[l.categoryId] != CategoryKind.SAVINGS
        if (counts) acc + l.amount else acc
    }

internal fun groupByDay(expenses: List<Expense>, kinds: Map<Long, CategoryKind>, onlyCategory: Long?): List<DayGroup> =
    expenses.groupBy { it.occurredAt.atZone(it.zoneId).toLocalDate() }
        .map { (date, list) ->
            DayGroup(date, list.fold(Money.ZERO) { a, e -> a + spendingOf(e, kinds, onlyCategory) }, list)
        }
        .sortedByDescending { it.date }

internal fun groupIncomeByDay(incomes: List<Income>): List<IncomeDayGroup> =
    incomes.groupBy { it.occurredAt.atZone(it.zoneId).toLocalDate() }
        .map { (date, list) -> IncomeDayGroup(date, list.fold(Money.ZERO) { a, i -> a + i.amount }, list) }
        .sortedByDescending { it.date }

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ExpenseListViewModel @Inject constructor(
    private val expenses: ExpenseRepository,
    private val categories: CategoryRepository,
    private val merchants: MerchantRepository,
    private val incomes: IncomeRepository,
    private val deleteExpense: DeleteExpense,
    private val undoDelete: UndoDeleteExpense,
    private val deleteIncome: DeleteIncome,
    private val undoDeleteIncome: UndoDeleteIncome,
    private val invoiceFolder: com.souvikdutta.expensetracker.data.invoice.InvoiceFolder,
    clock: Clock,
) : ViewModel() {

    private val zone: ZoneId = ZoneId.systemDefault()
    private val currentMonth = YearMonth.from(clock.instant().atZone(zone))
    private val month = MutableStateFlow(currentMonth)
    private val filters = MutableStateFlow(ListFilters())
    private val waiting = MutableStateFlow(0)
    private val tab = MutableStateFlow(HomeTab.EXPENSES)

    val state: StateFlow<ExpenseListUiState> = combine(combine(month, filters) { m, f -> m to f }.flatMapLatest { (m, f) -> monthState(m, f) }, waiting, tab) { s, w, t -> s.copy(waitingInvoices = w, tab = t) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ExpenseListUiState(month = currentMonth))

    /** Smart-split requirement 5.2: count PDFs waiting in the invoices folder. Called when the screen opens. */
    fun refreshWaitingInvoices() = viewModelScope.launch { waiting.value = invoiceFolder.scan().size }

    private fun monthState(m: YearMonth, f: ListFilters): Flow<ExpenseListUiState> {
            val range = ExpenseFilter(
                from = m.atDay(1).atStartOfDay(zone).toInstant(),
                to = m.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant(),
                merchantId = f.merchantId, categoryId = f.categoryId, tagId = f.tagId,
            )
            val base = combine(
                expenses.observe(range), categories.observeAllCategories(), merchants.observeAll(),
                expenses.observeTags(), expenses.observeNeedsReviewCount(),
            ) { list, cats, ms, tags, review ->
                val kinds = cats.associate { it.id to it.kind }
                val days = groupByDay(list, kinds, f.categoryId)
                ExpenseListUiState(
                    month = m, isCurrentMonth = m == currentMonth, filters = f, days = days,
                    monthTotal = days.fold(Money.ZERO) { a, d -> a + d.total },
                    reviewCount = review, categories = cats.filterNot { it.archived }, merchants = ms, tags = tags, loading = false,
                )
            }
            return combine(base, incomes.observe(range.from, range.to)) { s, inc ->
                s.copy(incomeDays = groupIncomeByDay(inc), monthIncome = inc.fold(Money.ZERO) { a, i -> a + i.amount })
            }
    }

    fun previousMonth() = month.update { it.minusMonths(1) }
    fun nextMonth() = month.update { if (it < currentMonth) it.plusMonths(1) else it }
    fun setCategory(id: Long?) = filters.update { it.copy(categoryId = id) }
    fun setMerchant(id: Long?) = filters.update { it.copy(merchantId = id) }
    fun setTag(id: Long?) = filters.update { it.copy(tagId = id) }
    fun clearFilters() { filters.value = ListFilters() }

    fun delete(id: Long) = viewModelScope.launch { deleteExpense(id) }
    fun undo(id: Long) = viewModelScope.launch { undoDelete(id) }
    fun setTab(value: HomeTab) { tab.value = value }
    fun deleteIncome(id: Long) = viewModelScope.launch { deleteIncome.invoke(id) }
    fun undoDeleteIncome(id: Long) = viewModelScope.launch { undoDeleteIncome.invoke(id) }
}
