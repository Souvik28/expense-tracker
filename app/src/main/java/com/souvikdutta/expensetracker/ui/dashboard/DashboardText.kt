package com.souvikdutta.expensetracker.ui.dashboard

import com.souvikdutta.expensetracker.domain.money.Money
import com.souvikdutta.expensetracker.domain.report.Comparison
import com.souvikdutta.expensetracker.domain.report.Trend
import com.souvikdutta.expensetracker.domain.report.TrendDirection
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/** Plain words for a change in spending, so the meaning never depends on colour (month-dashboard requirement 2.3). */
internal fun comparisonText(change: Comparison, period: String = "last month"): String = when (change) {
    Comparison.NoBaseline -> "Nothing to compare with $period"
    Comparison.Same -> "Same as $period"
    is Comparison.Up -> "${change.amount.format(showPaise = false)} more than $period (${change.percent}% up)"
    is Comparison.Down -> "${change.amount.format(showPaise = false)} less than $period (${change.percent}% down)"
}

/** Shown instead of a comparison when tracking started part way through the earlier period. */
internal fun notEnoughHistoryText(period: String): String = "Not enough earlier data yet to compare with $period."

/** The trend in words (trends requirement 3). */
internal fun trendText(trend: Trend?): String = when {
    trend == null -> "Add expenses for at least 3 months to see your trend."
    trend.direction == TrendDirection.RISING ->
        "Rising: about ${trend.perMonth.format(showPaise = false)} more each month over the last ${trend.months} months."
    trend.direction == TrendDirection.FALLING ->
        "Falling: about ${trend.perMonth.format(showPaise = false)} less each month over the last ${trend.months} months."
    else -> "Steady: about ${trend.average.format(showPaise = false)} a month over the last ${trend.months} months."
}

/** "On track for about ₹52,000 by 31 Dec (₹48,078 so far)." */
internal fun monthEndText(forecast: Money, spentSoFar: Money, today: LocalDate): String {
    val last = YearMonth.from(today).atEndOfMonth()
    val month = last.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
    return "On track for about ${forecast.format(showPaise = false)} by ${last.dayOfMonth} $month (${spentSoFar.format(showPaise = false)} so far)."
}

/** "December 2026", or "Oct to Dec 2026", or "Jul 2026 to Jan 2027". */
internal fun periodTitle(first: YearMonth, last: YearMonth): String {
    if (first == last) return "${last.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} ${last.year}"
    val a = first.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
    val b = last.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
    return if (first.year == last.year) "$a to $b ${last.year}" else "$a ${first.year} to $b ${last.year}"
}

const val ESTIMATE_NOTE = "Estimates from your own past spending, worked out on this phone. Not financial advice."
