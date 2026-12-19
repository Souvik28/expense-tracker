package com.souvikdutta.expensetracker.domain.report

import com.souvikdutta.expensetracker.data.db.CategoryKind
import com.souvikdutta.expensetracker.data.db.PaymentMethodType
import com.souvikdutta.expensetracker.domain.model.Category
import com.souvikdutta.expensetracker.domain.model.CategoryGroup
import com.souvikdutta.expensetracker.domain.model.Expense
import com.souvikdutta.expensetracker.domain.model.Income
import com.souvikdutta.expensetracker.domain.money.Money
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** A half-open span of time: [from] is inside, [to] is not. Every report takes one of these. */
data class DateRange(val from: Instant, val to: Instant) {
    init { require(!to.isBefore(from)) { "to must not be before from" } }
    operator fun contains(instant: Instant) = !instant.isBefore(from) && instant.isBefore(to)
}

/** The first instant of the month to the first instant of the next month, in [zone]. */
fun YearMonth.toRange(zone: ZoneId) =
    DateRange(atDay(1).atStartOfDay(zone).toInstant(), plusMonths(1).atDay(1).atStartOfDay(zone).toInstant())

/** One slice of a breakdown. [id] is null for merged ("Others") and for "No merchant". */
data class Slice(val id: Long?, val label: String, val amount: Money, val percent: Int)

/** Spending on one payment method. [id] and [type] are null for expenses saved without one. */
data class PaymentSlice(val id: Long?, val label: String, val type: PaymentMethodType?, val amount: Money, val percent: Int)

data class DayAmount(val date: LocalDate, val amount: Money)

data class PeriodReport(
    val range: DateRange,
    /** Spending: every line except those in savings categories. */
    val spent: Money,
    val income: Money,
    /** Lines in savings categories (SIP, PPF and so on). Not part of [spent]. */
    val invested: Money,
    /** Largest first. Together they add up to [spent]. */
    val byCategory: List<Slice>,
    val byGroup: List<Slice>,
    val byMerchant: List<Slice>,
    val need: Money,
    val want: Money,
    /** One entry for every day of the range. */
    val daily: List<DayAmount>,
    val expenseCount: Int,
    /** Spending by how it was paid (each card, UPI, cash), largest first. Adds up to [spent]. */
    val byPayment: List<PaymentSlice> = emptyList(),
) {
    /** Everything paid with credit cards. */
    val creditCardSpent: Money get() = byPayment.filter { it.type == PaymentMethodType.CREDIT_CARD }.fold(Money.ZERO) { a, s -> a + s.amount }
    val left: Money get() = income - spent

    /** Named merchants only, largest first. */
    fun topMerchants(max: Int): List<Slice> = byMerchant.filter { it.id != null }.take(max)

    /** The day with the most spending, or null when nothing was spent. */
    val highestDay: DayAmount? get() = daily.filter { it.amount.isPositive }.maxByOrNull { it.amount }
}

sealed interface Comparison {
    /** There is no spending in the earlier period to compare with. */
    data object NoBaseline : Comparison
    data object Same : Comparison
    data class Up(val amount: Money, val percent: Int) : Comparison
    data class Down(val amount: Money, val percent: Int) : Comparison
}

/**
 * The period reporting engine. It takes data already loaded by the repositories and a date range, and does no I/O.
 * Amounts are [Money] (whole paise). Percentages use integer maths and round half up.
 */
object ReportEngine {

    const val OTHERS = "Others"
    const val NO_MERCHANT = "No merchant"
    const val NO_PAYMENT_METHOD = "Not specified"

    fun build(
        range: DateRange,
        zone: ZoneId,
        expenses: List<Expense>,
        incomes: List<Income>,
        categories: List<Category>,
        groups: List<CategoryGroup>,
    ): PeriodReport {
        val categoryById = categories.associateBy { it.id }
        val groupNames = groups.associate { it.id to it.name }
        val inRange = expenses.filter { it.occurredAt in range }

        val byCategory = HashMap<Long, Money>()
        val byGroup = HashMap<Long, Money>()
        val byMerchant = HashMap<Long?, Money>()
        val byDay = HashMap<LocalDate, Money>()
        val byPayment = HashMap<Long?, Money>()
        var spent = Money.ZERO
        var invested = Money.ZERO
        var need = Money.ZERO
        var want = Money.ZERO

        for (expense in inRange) {
            val date = expense.occurredAt.atZone(zone).toLocalDate()
            for (line in expense.lines) {
                val category = categoryById[line.categoryId]
                if (category?.kind == CategoryKind.SAVINGS) {
                    invested += line.amount
                    continue
                }
                spent += line.amount
                if (category?.kind == CategoryKind.NEED) need += line.amount else want += line.amount
                byCategory.merge(line.categoryId, line.amount, Money::plus)
                byGroup.merge(category?.groupId ?: UNKNOWN_GROUP, line.amount, Money::plus)
                byMerchant.merge(expense.merchant?.id, line.amount, Money::plus)
                byPayment.merge(expense.paymentMethod?.id, line.amount, Money::plus)
                byDay.merge(date, line.amount, Money::plus)
            }
        }

        val merchantNames = inRange.mapNotNull { it.merchant }.associate { it.id to it.name }
        val income = incomes.filter { it.occurredAt in range }.fold(Money.ZERO) { a, i -> a + i.amount }

        return PeriodReport(
            range = range,
            spent = spent,
            income = income,
            invested = invested,
            byCategory = slices(byCategory, spent) { categoryById[it]?.name ?: "Unknown category" },
            byGroup = slices(byGroup, spent) { groupNames[it] ?: "Other" },
            byMerchant = slices(byMerchant, spent) { id -> id?.let { merchantNames[it] } ?: NO_MERCHANT },
            need = need,
            want = want,
            daily = daysOf(range, zone).map { DayAmount(it, byDay[it] ?: Money.ZERO) },
            expenseCount = inRange.size,
            byPayment = byPayment.filterValues { !it.isZero }.map { (id, amount) ->
                val method = inRange.firstNotNullOfOrNull { e -> e.paymentMethod?.takeIf { it.id == id } }
                PaymentSlice(id, method?.let { it.name + (it.last4?.let { d -> " ••$d" } ?: "") } ?: NO_PAYMENT_METHOD, method?.type, amount, percent(amount, spent))
            }.sortedWith(compareByDescending<PaymentSlice> { it.amount }.thenBy { it.label }),
        )
    }

    private const val UNKNOWN_GROUP = -1L

    private fun <K> slices(totals: Map<K, Money>, spent: Money, label: (K) -> String): List<Slice> =
        totals.filterValues { !it.isZero }
            .map { (id, amount) ->
                Slice(id as? Long, label(id), amount, percent(amount, spent))
            }
            .sortedWith(compareByDescending<Slice> { it.amount }.thenBy { it.label })

    /** Every local date from the start of [range] up to, and not including, its end. */
    private fun daysOf(range: DateRange, zone: ZoneId): List<LocalDate> {
        val days = ArrayList<LocalDate>()
        var date = range.from.atZone(zone).toLocalDate()
        while (date.atStartOfDay(zone).toInstant().isBefore(range.to)) {
            days += date
            date = date.plusDays(1)
        }
        return days
    }

    /**
     * Whole-number percentage of [part] in [whole], rounded half up, using only integer arithmetic.
     * Returns 0 when [whole] is zero or negative. Because each share is rounded on its own, shares can add up to 99 or 101.
     */
    fun percent(part: Money, whole: Money): Int {
        if (!whole.isPositive) return 0
        val scaled = Math.multiplyExact(part.paise, 100L)
        return Math.floorDiv(scaled + whole.paise / 2, whole.paise).toInt()
    }

    /** How [current] spending moved against [previous]. The percentage is of [previous], rounded half up. */
    fun comparison(current: Money, previous: Money): Comparison {
        if (!previous.isPositive) return Comparison.NoBaseline
        val diff = current - previous
        return when {
            diff.isZero -> Comparison.Same
            diff.isPositive -> Comparison.Up(diff, percent(diff, previous))
            else -> Comparison.Down(-diff, percent(-diff, previous))
        }
    }

    /**
     * Keeps the largest positive [slices] up to [max] and merges the rest into one "Others" slice, for a chart.
     * [total] is the spending total the percentages refer to. When nothing needs merging the list is returned as is.
     */
    fun topWithOthers(slices: List<Slice>, max: Int, total: Money): List<Slice> {
        require(max >= 2) { "max must leave room for Others" }
        val positive = slices.filter { it.amount.isPositive }.sortedByDescending { it.amount }
        if (positive.size <= max) return positive
        val head = positive.take(max - 1)
        val tail = positive.drop(max - 1)
        val merged = tail.fold(Money.ZERO) { a, s -> a + s.amount }
        return head + Slice(null, OTHERS, merged, percent(merged, total))
    }
}
