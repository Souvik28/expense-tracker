package com.souvikdutta.expensetracker.domain.report

import com.souvikdutta.expensetracker.domain.money.Money
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.YearMonth

data class MonthTotal(val month: YearMonth, val amount: Money)

enum class TrendDirection { RISING, FALLING, STEADY }

/**
 * Which way monthly spending is moving. [perMonth] is the size of the change per month (never negative),
 * [average] the average monthly spending over the months looked at.
 */
data class Trend(val direction: TrendDirection, val perMonth: Money, val average: Money, val months: Int)

/**
 * Simple, explainable forecasts from the user's own past spending. Nothing leaves the device.
 *
 * Rounding rule: all maths uses [BigDecimal] with 20 significant digits, and each result is rounded
 * half up to whole paise. No floating point is used.
 */
object Forecaster {

    /** At least this many full months are needed before a trend or forecast is shown. */
    const val MIN_MONTHS = 3

    /** A change smaller than this share of the average (in percent) per month counts as steady. */
    const val STEADY_PERCENT = 3

    private val MC = MathContext(20, RoundingMode.HALF_UP)
    private val HUNDRED = BigDecimal(100)

    private fun BigDecimal.toMoney(): Money = Money(setScale(0, RoundingMode.HALF_UP).longValueExact())

    private class Line(val slope: BigDecimal, val intercept: BigDecimal, val mean: BigDecimal)

    /** Least-squares straight line through the months, with x = 0, 1, 2 ... */
    private fun fit(history: List<MonthTotal>): Line? {
        val n = history.size
        if (n < MIN_MONTHS) return null
        val bn = BigDecimal(n)
        var sumX = BigDecimal.ZERO
        var sumY = BigDecimal.ZERO
        var sumXY = BigDecimal.ZERO
        var sumXX = BigDecimal.ZERO
        history.forEachIndexed { i, m ->
            val x = BigDecimal(i)
            val y = BigDecimal(m.amount.paise)
            sumX += x; sumY += y; sumXY += x * y; sumXX += x * x
        }
        val denominator = bn * sumXX - sumX * sumX
        if (denominator.signum() == 0) return null
        val slope = (bn * sumXY - sumX * sumY).divide(denominator, MC)
        val intercept = (sumY - slope * sumX).divide(bn, MC)
        return Line(slope, intercept, sumY.divide(bn, MC))
    }

    /** Direction and size of the monthly change over [history] (oldest first), or null with too few months. */
    fun trend(history: List<MonthTotal>): Trend? {
        val line = fit(history) ?: return null
        val perMonth = line.slope.abs()
        val steady = line.mean.signum() <= 0 || perMonth * HUNDRED < line.mean * BigDecimal(STEADY_PERCENT)
        val direction = when {
            steady -> TrendDirection.STEADY
            line.slope.signum() > 0 -> TrendDirection.RISING
            else -> TrendDirection.FALLING
        }
        return Trend(direction, perMonth.toMoney(), line.mean.toMoney(), history.size)
    }

    /**
     * The next [ahead] months on the trend line through [history] (oldest first, full months only).
     * A forecast never goes below zero. Empty with fewer than [MIN_MONTHS] months.
     */
    fun nextMonths(history: List<MonthTotal>, ahead: Int): List<MonthTotal> {
        val line = fit(history) ?: return emptyList()
        val last = history.last().month
        return (1..ahead).map { k ->
            val x = BigDecimal(history.size - 1 + k)
            val y = (line.intercept + line.slope * x).max(BigDecimal.ZERO)
            MonthTotal(last.plusMonths(k.toLong()), y.toMoney())
        }
    }

    /**
     * Where this month is heading: what was spent up to and including [day], plus the average of what was
     * spent after that day in [earlierMonths]. Because the earlier months' own pattern is used, a rent paid on
     * the 1st is not counted again. Null when there are no earlier months.
     */
    fun monthEnd(spentSoFar: Money, day: Int, earlierMonths: List<List<DayAmount>>): Money? {
        if (earlierMonths.isEmpty()) return null
        val rest = earlierMonths.map { days -> days.filter { it.date.dayOfMonth > day }.fold(Money.ZERO) { a, d -> a + d.amount } }
        val sum = rest.fold(BigDecimal.ZERO) { a, m -> a + BigDecimal(m.paise) }
        val average = sum.divide(BigDecimal(rest.size), MC).max(BigDecimal.ZERO)
        return spentSoFar + average.toMoney()
    }
}
