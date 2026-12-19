package com.souvikdutta.expensetracker.ui.add

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.souvikdutta.expensetracker.data.seed.DefaultCategories
import com.souvikdutta.expensetracker.domain.category.CategoryMatch
import com.souvikdutta.expensetracker.domain.category.CategorySearch
import com.souvikdutta.expensetracker.domain.category.CategorySuggester
import com.souvikdutta.expensetracker.domain.category.CategoryUsage
import com.souvikdutta.expensetracker.domain.model.Category
import com.souvikdutta.expensetracker.domain.model.CategoryGroup
import com.souvikdutta.expensetracker.domain.model.ExpenseDraft
import com.souvikdutta.expensetracker.domain.model.Merchant
import com.souvikdutta.expensetracker.data.db.PaymentMethodType
import com.souvikdutta.expensetracker.domain.model.PaymentMethod
import com.souvikdutta.expensetracker.domain.model.Tag
import com.souvikdutta.expensetracker.domain.money.AmountInput
import com.souvikdutta.expensetracker.domain.money.Money
import com.souvikdutta.expensetracker.domain.repository.CategoryRepository
import com.souvikdutta.expensetracker.domain.repository.ExpenseRepository
import com.souvikdutta.expensetracker.domain.repository.MerchantRepository
import com.souvikdutta.expensetracker.domain.repository.PaymentMethodRepository
import com.souvikdutta.expensetracker.domain.split.SplitLine
import com.souvikdutta.expensetracker.domain.usecase.ApplyUsualSplit
import com.souvikdutta.expensetracker.domain.usecase.GetEntryDefaults
import com.souvikdutta.expensetracker.domain.usecase.SaveExpense
import com.souvikdutta.expensetracker.domain.usecase.SaveResult
import com.souvikdutta.expensetracker.domain.usecase.SuggestMerchants
import com.souvikdutta.expensetracker.ui.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

/** One row of the split editor. [amountText] is always positive, [isDiscount] makes it count as negative. */
data class LineUi(
    val key: Long,
    val categoryId: Long?,
    val amountText: String = "",
    val label: String = "",
    val isDiscount: Boolean = false,
) {
    val amount: Money? get() = AmountInput.evaluate(amountText)?.takeIf { !it.isNegative }?.let { if (isDiscount) -it else it }
}

sealed interface KeypadTarget {
    data object Total : KeypadTarget
    data class Line(val key: Long) : KeypadTarget
}

data class CategoryGroupUi(val group: CategoryGroup, val categories: List<Category>)

data class AddExpenseUiState(
    val isEdit: Boolean = false,
    val loaded: Boolean = false,
    val amountText: String = "",
    val categoryId: Long? = null,
    val merchantText: String = "",
    val merchantSuggestions: List<Merchant> = emptyList(),
    val matchedMerchant: Merchant? = null,
    val occurredAt: Instant = Instant.EPOCH,
    val zoneId: ZoneId = ZoneId.systemDefault(),
    val paymentMethodId: Long? = null,
    val note: String = "",
    val tags: List<String> = emptyList(),
    val tagInput: String = "",
    val splitEnabled: Boolean = false,
    val lines: List<LineUi> = emptyList(),
    val target: KeypadTarget = KeypadTarget.Total,
    val groups: List<CategoryGroupUi> = emptyList(),
    val categories: List<Category> = emptyList(),
    val categoryUsage: List<CategoryUsage> = emptyList(),
    val paymentMethods: List<PaymentMethod> = emptyList(),
    val knownTags: List<Tag> = emptyList(),
    val feeCategoryId: Long? = null,
    val showErrors: Boolean = false,
    val askFutureConfirmation: Boolean = false,
    val saved: Boolean = false,
) {
    /** The keypad works as a calculator, so the total is the result of what was typed (requirement 8). */
    val total: Money? get() = AmountInput.evaluate(amountText)?.takeIf { it.isPositive }
    val amountError: Boolean get() = showErrors && total == null
    val categoryError: Boolean get() = showErrors && !splitEnabled && categoryId == null
    val lineSum: Money get() = lines.fold(Money.ZERO) { a, l -> a + (l.amount ?: Money.ZERO) }

    /** Amount still to assign. Positive when lines are short, negative when they exceed the total. */
    val remaining: Money? get() = total?.let { it - lineSum }
    val splitBalanced: Boolean get() = remaining?.isZero == true
    val splitError: Boolean get() = showErrors && splitEnabled && (lines.any { it.categoryId == null || it.amount?.isZero != false } || !splitBalanced)
    val canApplyUsualSplit: Boolean get() = splitEnabled && total != null && matchedMerchant?.usualSplit?.isNotEmpty() == true

    /** Quick picks for the main category (requirement 7.2, 7.3). The selected category is always shown first. */
    val suggestions: List<Category> get() = withSelectedFirst(
        CategorySuggester.suggest(categories, matchedMerchant, categoryUsage), categoryId,
    )

    /** Quick picks for a split line: the merchant's usual split first, then the fee category (requirement 7.8). */
    fun lineSuggestions(selectedId: Long?): List<Category> {
        val base = CategorySuggester.suggest(categories, matchedMerchant, categoryUsage, preferSplit = true, limit = CategorySuggester.MAX - 1)
        val fee = categories.firstOrNull { it.id == feeCategoryId }
        return withSelectedFirst((base + listOfNotNull(fee)).distinctBy { it.id }, selectedId)
    }

    fun searchCategories(query: String): List<CategoryMatch> =
        CategorySearch.search(query, categories, groups.map { it.group }, DefaultCategories.synonyms)

    private fun withSelectedFirst(list: List<Category>, selectedId: Long?): List<Category> {
        val selected = selectedId?.let { id -> categories.firstOrNull { it.id == id } } ?: return list
        return (listOf(selected) + list.filter { it.id != selected.id }).take(CategorySuggester.MAX)
    }
}

@HiltViewModel
class AddExpenseViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val saveExpense: SaveExpense,
    private val deleteExpense: com.souvikdutta.expensetracker.domain.usecase.DeleteExpense,
    private val suggestMerchants: SuggestMerchants,
    private val applyUsualSplit: ApplyUsualSplit,
    private val getEntryDefaults: GetEntryDefaults,
    private val expenses: ExpenseRepository,
    private val merchants: MerchantRepository,
    private val categories: CategoryRepository,
    private val paymentMethods: PaymentMethodRepository,
    private val clock: Clock,
) : ViewModel() {

    private val editId: Long? = savedState.get<Long>(Routes.EXPENSE_ID)?.takeIf { it > 0 }
    private val _state = MutableStateFlow(
        AddExpenseUiState(isEdit = editId != null, occurredAt = clock.instant(), zoneId = ZoneId.systemDefault())
    )
    val state: StateFlow<AddExpenseUiState> = _state.asStateFlow()

    private companion object {
        /** Requirement 7.2: suggestions look at the last 90 days. */
        val SUGGESTION_WINDOW: Duration = Duration.ofDays(90)
    }

    private var nextKey = 1L
    private var categoryTouched = false

    init {
        viewModelScope.launch {
            combine(
                categories.observeGroups(), categories.observeActiveCategories(),
                paymentMethods.observeActive(), expenses.observeTags(),
                expenses.observeCategoryUsage(clock.instant().minus(SUGGESTION_WINDOW)),
            ) { groups, cats, methods, tags, usage ->
                val byGroup = cats.groupBy { it.groupId }
                _state.update { s ->
                    s.copy(
                        groups = groups.mapNotNull { g -> byGroup[g.id]?.let { CategoryGroupUi(g, it) } },
                        categories = cats,
                        categoryUsage = usage,
                        paymentMethods = methods,
                        knownTags = tags,
                        feeCategoryId = cats.firstOrNull { it.name == DefaultCategories.DELIVERY_FEES }?.id,
                    )
                }
            }.collect {}
        }
        viewModelScope.launch {
            if (editId != null) loadForEdit(editId) else {
                val defaults = getEntryDefaults()
                _state.update { it.copy(paymentMethodId = defaults.paymentMethodId, loaded = true) }
            }
        }
    }

    private suspend fun loadForEdit(id: Long) {
        val e = expenses.get(id) ?: run { _state.update { it.copy(loaded = true, saved = true) }; return }
        categoryTouched = true
        val split = e.lines.size > 1
        _state.update {
            it.copy(
                loaded = true,
                amountText = e.total.toPlainString().removeSuffix(".00"),
                categoryId = e.lines.firstOrNull()?.categoryId,
                merchantText = e.merchant?.name.orEmpty(),
                matchedMerchant = e.merchant,
                occurredAt = e.occurredAt,
                zoneId = e.zoneId,
                paymentMethodId = e.paymentMethod?.id,
                note = e.note,
                tags = e.tags,
                splitEnabled = split,
                lines = if (split) e.lines.map { l ->
                    LineUi(nextKey++, l.categoryId, l.amount.abs().toPlainString().removeSuffix(".00"), l.label, l.amount.isNegative)
                } else emptyList(),
            )
        }
    }

    private fun Money.abs() = if (isNegative) -this else this

    // ----- amount keypad -----

    fun onKey(key: String) = _state.update { s ->
        when (val t = s.target) {
            KeypadTarget.Total -> s.copy(amountText = AmountInput.press(s.amountText, key))
            is KeypadTarget.Line -> s.copy(lines = s.lines.map { if (it.key == t.key) it.copy(amountText = AmountInput.press(it.amountText, key)) else it })
        }
    }

    fun onSelectTotal() = _state.update { it.copy(target = KeypadTarget.Total) }
    fun onSelectLine(key: Long) = _state.update { it.copy(target = KeypadTarget.Line(key)) }

    // ----- category, merchant, payment, time, note, tags -----

    fun onCategory(id: Long) {
        categoryTouched = true
        _state.update { it.copy(categoryId = id) }
    }

    fun onMerchantText(text: String) {
        _state.update { it.copy(merchantText = text, matchedMerchant = null) }
        viewModelScope.launch {
            val suggestions = suggestMerchants(text)
            val exact = merchants.findByName(text)
            _state.update { s ->
                if (s.merchantText != text) s else s.copy(merchantSuggestions = suggestions, matchedMerchant = exact)
            }
            exact?.let { applyMerchantDefaults(it) }
        }
    }

    fun onPickMerchant(m: Merchant) {
        _state.update { it.copy(merchantText = m.name, matchedMerchant = m, merchantSuggestions = emptyList()) }
        applyMerchantDefaults(m)
    }

    /** Requirement 3.3: preselect the category last used with this merchant, unless the user already chose one. */
    private fun applyMerchantDefaults(m: Merchant) {
        if (!categoryTouched && m.lastCategoryId != null) _state.update { it.copy(categoryId = m.lastCategoryId) }
    }

    fun onPaymentMethod(id: Long?) = _state.update { it.copy(paymentMethodId = id) }

    /** Saves a card the user names (for example "HDFC Regalia", last 4 digits 1234) and selects it for this expense. */
    fun onAddCard(name: String, last4: String, type: PaymentMethodType) {
        val clean = name.trim().take(30)
        val digits = last4.filter(Char::isDigit).takeLast(4).takeIf { it.length == 4 }
        if (clean.isEmpty() || type !in listOf(PaymentMethodType.CREDIT_CARD, PaymentMethodType.DEBIT_CARD)) return
        viewModelScope.launch { onPaymentMethod(paymentMethods.add(clean, type, digits)) }
    }
    fun onNote(text: String) = _state.update { it.copy(note = text.take(200)) }
    fun onDateTime(at: Instant) = _state.update { it.copy(occurredAt = at, askFutureConfirmation = false) }

    fun onTagInput(text: String) = _state.update { it.copy(tagInput = text) }
    fun onAddTag(raw: String = _state.value.tagInput) {
        val tag = raw.trim().removePrefix("#").trim()
        if (tag.isEmpty()) return
        _state.update { s ->
            if (s.tags.any { it.equals(tag, true) }) s.copy(tagInput = "") else s.copy(tags = s.tags + tag, tagInput = "")
        }
    }
    fun onRemoveTag(tag: String) = _state.update { it.copy(tags = it.tags - tag) }

    // ----- split -----

    fun onSplitToggle(enabled: Boolean) = _state.update { s ->
        if (!enabled) return@update s.copy(splitEnabled = false, target = KeypadTarget.Total)
        if (s.lines.isNotEmpty()) return@update s.copy(splitEnabled = true)
        val first = LineUi(nextKey++, s.categoryId, s.amountText)
        s.copy(splitEnabled = true, lines = listOf(first), target = KeypadTarget.Line(first.key))
    }

    fun onAddLine(isDiscount: Boolean = false, isFee: Boolean = false) = _state.update { s ->
        val line = LineUi(
            key = nextKey++,
            categoryId = if (isFee || isDiscount) s.feeCategoryId else null,
            label = when { isFee -> "Delivery or fee"; isDiscount -> "Discount"; else -> "" },
            isDiscount = isDiscount,
        )
        s.copy(lines = s.lines + line, target = KeypadTarget.Line(line.key))
    }

    fun onLineCategory(key: Long, categoryId: Long) =
        _state.update { s -> s.copy(lines = s.lines.map { if (it.key == key) it.copy(categoryId = categoryId) else it }) }

    fun onRemoveLine(key: Long) = _state.update { s ->
        val remaining = s.lines.filterNot { it.key == key }
        val target = if (s.target == KeypadTarget.Line(key)) KeypadTarget.Total else s.target
        s.copy(lines = remaining, target = target)
    }

    /** Requirement 4.2: put the leftover amount on one line. */
    fun onAssignRemainder(key: Long) = _state.update { s ->
        val total = s.total ?: return@update s
        val line = s.lines.firstOrNull { it.key == key } ?: return@update s
        val others = s.lines.filter { it.key != key }.fold(Money.ZERO) { a, l -> a + (l.amount ?: Money.ZERO) }
        val needed = total - others
        val value = if (line.isDiscount) -needed else needed
        if (!value.isPositive) return@update s
        s.copy(lines = s.lines.map { if (it.key == key) it.copy(amountText = value.toPlainString().removeSuffix(".00")) else it })
    }

    /** Requirement 4a.3 and 4a.4: fill lines from the merchant's usual split. Lines stay editable. */
    fun onApplyUsualSplit() = _state.update { s ->
        val total = s.total ?: return@update s
        val merchant = s.matchedMerchant ?: return@update s
        // Fees and discounts already entered stay as they are. The usual split covers the rest of the amount paid.
        val extras = s.lines.filter { it.isDiscount || it.categoryId == s.feeCategoryId }
        val extrasSum = extras.fold(Money.ZERO) { a, l -> a + (l.amount ?: Money.ZERO) }
        val filled = applyUsualSplit(total - extrasSum, merchant) ?: return@update s
        val lines = filled.map { LineUi(nextKey++, it.categoryId, it.amount.toPlainString().removeSuffix(".00")) }
        s.copy(splitEnabled = true, lines = lines + extras, target = KeypadTarget.Total)
    }

    // ----- save -----

    fun onSave(confirmFutureDate: Boolean = false) {
        val s = _state.value
        _state.update { it.copy(showErrors = true, askFutureConfirmation = false) }
        val total = s.total ?: return
        val lines: List<SplitLine> = if (s.splitEnabled) {
            if (s.lines.any { it.categoryId == null }) return
            s.lines.map { SplitLine(it.categoryId!!, it.amount ?: return, it.label) }
        } else {
            listOf(SplitLine(s.categoryId ?: return, total))
        }
        val draft = ExpenseDraft(
            id = editId,
            total = total,
            occurredAt = s.occurredAt,
            zoneId = s.zoneId,
            merchantName = s.merchantText.takeIf { it.isNotBlank() },
            paymentMethodId = s.paymentMethodId,
            note = s.note,
            lines = lines,
            tags = s.tags,
        )
        viewModelScope.launch {
            when (val result = saveExpense(draft, confirmFutureDate)) {
                is SaveResult.Saved -> _state.update { it.copy(saved = true) }
                is SaveResult.Invalid -> {
                    val future = result.errors.any { it == com.souvikdutta.expensetracker.domain.usecase.ExpenseError.FutureDate }
                    _state.update { it.copy(askFutureConfirmation = future) }
                }
            }
        }
    }

    fun onDismissFutureConfirmation() = _state.update { it.copy(askFutureConfirmation = false) }

    /** Income spec requirement 5: delete the expense being edited. It is a soft delete, so reports stop counting it. */
    fun onDelete() {
        val id = editId ?: return
        viewModelScope.launch {
            deleteExpense(id)
            _state.update { it.copy(saved = true) }
        }
    }
}
