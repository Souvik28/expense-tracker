package com.souvikdutta.expensetracker.domain.usecase

import com.souvikdutta.expensetracker.domain.model.IncomeDraft
import com.souvikdutta.expensetracker.domain.repository.IncomeRepository
import java.time.Clock
import java.time.Duration
import javax.inject.Inject

sealed interface IncomeError {
    data object AmountNotPositive : IncomeError
    /** The date is more than 2 minutes in the future. The user must confirm before saving. */
    data object FutureDate : IncomeError
}

class ValidateIncome @Inject constructor(private val clock: Clock) {
    private val clockSkew = Duration.ofMinutes(2)

    operator fun invoke(draft: IncomeDraft): List<IncomeError> {
        val errors = mutableListOf<IncomeError>()
        if (!draft.amount.isPositive) errors += IncomeError.AmountNotPositive
        if (draft.occurredAt.isAfter(clock.instant().plus(clockSkew))) errors += IncomeError.FutureDate
        return errors
    }
}

sealed interface IncomeSaveResult {
    data class Saved(val id: Long) : IncomeSaveResult
    data class Invalid(val errors: List<IncomeError>) : IncomeSaveResult
}

class SaveIncome @Inject constructor(
    private val validate: ValidateIncome,
    private val incomes: IncomeRepository,
    private val clock: Clock,
) {
    /** Validates and saves. A future date is accepted only when [confirmFutureDate] is true. */
    suspend operator fun invoke(draft: IncomeDraft, confirmFutureDate: Boolean = false): IncomeSaveResult {
        val errors = validate(draft).filterNot { it == IncomeError.FutureDate && confirmFutureDate }
        if (errors.isNotEmpty()) return IncomeSaveResult.Invalid(errors)
        return IncomeSaveResult.Saved(incomes.save(draft.copy(note = draft.note.trim()), clock.instant()))
    }
}

class DeleteIncome @Inject constructor(private val incomes: IncomeRepository, private val clock: Clock) {
    suspend operator fun invoke(id: Long) = incomes.softDelete(id, clock.instant())
}

class UndoDeleteIncome @Inject constructor(private val incomes: IncomeRepository) {
    suspend operator fun invoke(id: Long) = incomes.restore(id)
}
