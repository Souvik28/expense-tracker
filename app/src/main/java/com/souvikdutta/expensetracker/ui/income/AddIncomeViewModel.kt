package com.souvikdutta.expensetracker.ui.income

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.souvikdutta.expensetracker.data.db.IncomeSource
import com.souvikdutta.expensetracker.domain.model.IncomeDraft
import com.souvikdutta.expensetracker.domain.money.AmountInput
import com.souvikdutta.expensetracker.domain.money.Money
import com.souvikdutta.expensetracker.domain.repository.IncomeRepository
import com.souvikdutta.expensetracker.domain.usecase.DeleteIncome
import com.souvikdutta.expensetracker.domain.usecase.IncomeError
import com.souvikdutta.expensetracker.domain.usecase.IncomeSaveResult
import com.souvikdutta.expensetracker.domain.usecase.SaveIncome
import com.souvikdutta.expensetracker.ui.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

data class AddIncomeUiState(
    val isEdit: Boolean = false,
    val loaded: Boolean = false,
    val amountText: String = "",
    /** Null until the user picks one. Saving without a source stores "Other income" (requirement 1.4). */
    val source: IncomeSource? = null,
    val occurredAt: Instant,
    val zoneId: ZoneId,
    val note: String = "",
    val showErrors: Boolean = false,
    val askFutureConfirmation: Boolean = false,
    val saved: Boolean = false,
) {
    val amount: Money? get() = AmountInput.evaluate(amountText)
    val amountError: Boolean get() = showErrors && amount?.isPositive != true
}

@HiltViewModel
class AddIncomeViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val saveIncome: SaveIncome,
    private val deleteIncome: DeleteIncome,
    private val incomes: IncomeRepository,
    clock: Clock,
) : ViewModel() {

    private val editId: Long? = savedState.get<Long>(Routes.INCOME_ID)?.takeIf { it > 0 }
    private val _state = MutableStateFlow(
        AddIncomeUiState(isEdit = editId != null, occurredAt = clock.instant(), zoneId = ZoneId.systemDefault())
    )
    val state: StateFlow<AddIncomeUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            if (editId == null) {
                _state.update { it.copy(loaded = true) }
                return@launch
            }
            val income = incomes.get(editId)
            if (income == null) {
                _state.update { it.copy(loaded = true, saved = true) } // Gone or deleted: close the screen.
                return@launch
            }
            _state.update {
                it.copy(
                    loaded = true,
                    amountText = income.amount.toPlainString().removeSuffix(".00"),
                    source = income.source,
                    occurredAt = income.occurredAt,
                    zoneId = income.zoneId,
                    note = income.note,
                )
            }
        }
    }

    fun onKey(key: String) = _state.update { it.copy(amountText = AmountInput.press(it.amountText, key)) }
    fun onSource(source: IncomeSource) = _state.update { it.copy(source = source) }
    fun onNote(text: String) = _state.update { it.copy(note = text.take(200)) }
    fun onDateTime(at: Instant) = _state.update { it.copy(occurredAt = at, askFutureConfirmation = false) }
    fun onDismissFutureConfirmation() = _state.update { it.copy(askFutureConfirmation = false) }

    fun onSave(confirmFutureDate: Boolean = false) {
        val s = _state.value
        _state.update { it.copy(showErrors = true, askFutureConfirmation = false) }
        val amount = s.amount ?: return
        val draft = IncomeDraft(
            id = editId,
            amount = amount,
            source = s.source ?: IncomeSource.OTHER,
            occurredAt = s.occurredAt,
            zoneId = s.zoneId,
            note = s.note,
        )
        viewModelScope.launch {
            when (val result = saveIncome(draft, confirmFutureDate)) {
                is IncomeSaveResult.Saved -> _state.update { it.copy(saved = true) }
                is IncomeSaveResult.Invalid ->
                    _state.update { it.copy(askFutureConfirmation = result.errors.any { e -> e == IncomeError.FutureDate }) }
            }
        }
    }

    fun onDelete() {
        val id = editId ?: return
        viewModelScope.launch {
            deleteIncome(id)
            _state.update { it.copy(saved = true) }
        }
    }
}
