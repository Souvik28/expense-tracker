package com.souvikdutta.expensetracker.ui.dashboard

import com.souvikdutta.expensetracker.domain.report.Comparison

/** Plain words for a change in spending, so the meaning never depends on colour (month-dashboard requirement 2.3). */
internal fun comparisonText(change: Comparison, period: String = "last month"): String = when (change) {
    Comparison.NoBaseline -> "Nothing to compare with $period"
    Comparison.Same -> "Same as $period"
    is Comparison.Up -> "${change.amount.format(showPaise = false)} more than $period (${change.percent}% up)"
    is Comparison.Down -> "${change.amount.format(showPaise = false)} less than $period (${change.percent}% down)"
}
