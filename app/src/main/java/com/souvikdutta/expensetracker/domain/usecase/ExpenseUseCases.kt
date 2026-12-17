package com.souvikdutta.expensetracker.domain.usecase

import com.souvikdutta.expensetracker.data.seed.DefaultCategories
import com.souvikdutta.expensetracker.domain.model.ExpenseDraft
import com.souvikdutta.expensetracker.domain.model.ExpenseFilter
import com.souvikdutta.expensetracker.domain.model.Merchant
import com.souvikdutta.expensetracker.domain.money.Money
import com.souvikdutta.expensetracker.domain.repository.CategoryRepository
import com.souvikdutta.expensetracker.domain.repository.ExpenseRecord
import com.souvikdutta.expensetracker.domain.repository.ExpenseRepository
import com.souvikdutta.expensetracker.domain.repository.MerchantRepository
import com.souvikdutta.expensetracker.domain.repository.PaymentMethodRepository
import com.souvikdutta.expensetracker.domain.split.SplitCalculator
import com.souvikdutta.expensetracker.domain.split.SplitLine
import java.time.Clock
import java.time.Duration
import javax.inject.Inject

sealed interface ExpenseError {
    data object AmountNotPositive : ExpenseError
    data object NoLines : ExpenseError
    data object LineAmountZero : ExpenseError
    /** [remaining] is positive when the lines are short, negative when they exceed the total. */
    data class LinesDoNotAddUp(val remaining: Money) : ExpenseError
    /** The date is in the future. The user must confirm before saving. */
    data object FutureDate : ExpenseError
}

class ValidateExpense @Inject constructor(private val clock: Clock) {
    /** Small allowance so that "now" typed a moment ago is not treated as the future. */
    private val clockSkew = Duration.ofMinutes(2)

    operator fun invoke(draft: ExpenseDraft): List<ExpenseError> {
        val errors = mutableListOf<ExpenseError>()
        if (!draft.total.isPositive) errors += ExpenseError.AmountNotPositive
        if (draft.lines.isEmpty()) {
            errors += ExpenseError.NoLines
        } else {
            if (draft.lines.any { it.amount.isZero }) errors += ExpenseError.LineAmountZero
            if (draft.total.isPositive) {
                val remaining = SplitCalculator.remaining(draft.total, draft.lines)
                if (!remaining.isZero) errors += ExpenseError.LinesDoNotAddUp(remaining)
            }
        }
        if (draft.occurredAt.isAfter(clock.instant().plus(clockSkew))) errors += ExpenseError.FutureDate
        return errors
    }
}

sealed interface SaveResult {
    data class Saved(val id: Long) : SaveResult
    data class Invalid(val errors: List<ExpenseError>) : SaveResult
}

class SaveExpense @Inject constructor(
    private val validate: ValidateExpense,
    private val expenses: ExpenseRepository,
    private val merchants: MerchantRepository,
    private val categories: CategoryRepository,
    private val paymentMethods: PaymentMethodRepository,
    private val clock: Clock,
) {
    /**
     * Validates and saves. A future date is accepted only when [confirmFutureDate] is true.
     * A mixed merchant with a single line goes to the review list. A mixed merchant with a split
     * saves the shares as its usual split.
     */
    suspend operator fun invoke(draft: ExpenseDraft, confirmFutureDate: Boolean = false): SaveResult {
        val errors = validate(draft).filterNot { it == ExpenseError.FutureDate && confirmFutureDate }
        if (errors.isNotEmpty()) return SaveResult.Invalid(errors)

        val now = clock.instant()
        val merchant = draft.merchantName?.trim()?.takeIf { it.isNotEmpty() }?.let { merchants.findOrCreate(it, now) }
        val isSplit = draft.lines.size > 1
        val needsReview = merchant?.isMixed == true && !isSplit

        val id = expenses.save(
            ExpenseRecord(
                id = draft.id,
                totalPaise = draft.total.paise,
                occurredAt = draft.occurredAt,
                zoneId = draft.zoneId,
                merchantId = merchant?.id,
                paymentMethodId = draft.paymentMethodId,
                note = draft.note.trim(),
                needsReview = needsReview,
                lines = draft.lines,
                tagIds = expenses.resolveTagIds(draft.tags),
                now = now,
            )
        )

        if (merchant != null) {
            val feeCategoryIds = listOfNotNull(categories.findByName(DefaultCategories.DELIVERY_FEES)?.id).toSet()
            val shares = if (merchant.isMixed && isSplit) {
                SplitCalculator.toShares(draft.total, draft.lines, feeCategoryIds)
            } else null
            val mainCategory = draft.lines.filter { it.categoryId !in feeCategoryIds && it.amount.isPositive }
                .maxByOrNull { it.amount }?.categoryId
            merchants.recordUse(merchant.id, mainCategory, shares, now)
        }
        draft.paymentMethodId?.let { paymentMethods.touch(it, now) }
        return SaveResult.Saved(id)
    }
}

class DeleteExpense @Inject constructor(private val expenses: ExpenseRepository, private val clock: Clock) {
    suspend operator fun invoke(id: Long) = expenses.softDelete(id, clock.instant())
}

class UndoDeleteExpense @Inject constructor(private val expenses: ExpenseRepository) {
    suspend operator fun invoke(id: Long) = expenses.restore(id)
}

class SuggestMerchants @Inject constructor(private val merchants: MerchantRepository) {
    suspend operator fun invoke(prefix: String): List<Merchant> =
        if (prefix.isBlank()) emptyList() else merchants.suggest(prefix.trim())
}

/** Fills split lines from a merchant's usual split ("Apply usual split"). Returns null when none is saved. */
class ApplyUsualSplit @Inject constructor() {
    operator fun invoke(total: Money, merchant: Merchant): List<SplitLine>? {
        if (!total.isPositive || merchant.usualSplit.isEmpty()) return null
        return SplitCalculator.applyShares(total, merchant.usualSplit)
    }
}

class ObserveExpenses @Inject constructor(private val expenses: ExpenseRepository) {
    operator fun invoke(filter: ExpenseFilter) = expenses.observe(filter)
}

/** Category and payment method defaults for a new expense. */
class GetEntryDefaults @Inject constructor(
    private val merchants: MerchantRepository,
    private val paymentMethods: PaymentMethodRepository,
) {
    data class Defaults(val paymentMethodId: Long?, val merchant: Merchant?)

    suspend operator fun invoke(merchantName: String? = null): Defaults = Defaults(
        paymentMethodId = paymentMethods.mostRecentlyUsed()?.id,
        merchant = merchantName?.trim()?.takeIf { it.isNotEmpty() }?.let { merchants.findByName(it) },
    )
}
