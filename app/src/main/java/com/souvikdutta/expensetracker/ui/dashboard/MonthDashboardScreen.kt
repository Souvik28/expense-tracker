package com.souvikdutta.expensetracker.ui.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.souvikdutta.expensetracker.domain.money.Money
import com.souvikdutta.expensetracker.domain.report.Comparison
import com.souvikdutta.expensetracker.domain.report.TrendDirection
import com.souvikdutta.expensetracker.data.db.PaymentMethodType
import com.souvikdutta.expensetracker.domain.report.PeriodReport
import com.souvikdutta.expensetracker.domain.report.ReportEngine
import com.souvikdutta.expensetracker.domain.report.Slice
import com.souvikdutta.expensetracker.ui.TestTags
import com.souvikdutta.expensetracker.ui.components.AnimatedAmountText
import com.souvikdutta.expensetracker.ui.components.AppCard
import com.souvikdutta.expensetracker.ui.components.appSegmentedColors
import com.souvikdutta.expensetracker.ui.components.formatLong
import com.souvikdutta.expensetracker.ui.components.revealOnEnter
import com.souvikdutta.expensetracker.ui.theme.AppTheme
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun MonthDashboardScreen(onBack: () -> Unit, viewModel: MonthDashboardViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LazyColumn(
        modifier = Modifier.fillMaxSize().systemBarsPadding().testTag(TestTags.DASHBOARD_SCREEN),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { DashboardHeader(state, viewModel, onBack) }
        item { PeriodSwitch(state.period, viewModel::setPeriod) }
        val report = state.report
        if (report != null) {
            if (state.isEmpty) {
                item { EmptyDashboard(state) }
                if (state.trendBars.any { it.spent.isPositive }) item { TrendCard(state) }
            } else {
                item { Reveal(0) { SummaryCard(state, report) } }
                if (report.spent.isPositive) {
                    item { Reveal(1) { DonutCard(state, report, viewModel::setDonutMode) } }
                    item { Reveal(2) { NeedsWantsCard(report) } }
                    item { Reveal(3) { TrendCard(state) } }
                    if (state.period == DashboardPeriod.MONTH) item { Reveal(4) { DailyCard(report) } }
                    if (state.topCategories.isNotEmpty()) item { Reveal(4) { TopCategoriesCard(state) } }
                    if (state.topMerchants.isNotEmpty()) item { Reveal(5) { TopMerchantsCard(state.topMerchants) } }
                    if (report.byPayment.isNotEmpty()) item { Reveal(5) { PaymentCard(report) } }
                }
            }
        }
    }
}

@Composable
private fun Reveal(index: Int, content: @Composable () -> Unit) {
    Column(Modifier.revealOnEnter(index)) { content() }
}

@Composable
private fun DashboardHeader(state: MonthDashboardUiState, vm: MonthDashboardViewModel, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
        IconButton(onClick = vm::previousMonth) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous month") }
        Text(
            periodTitle(state.firstMonth, state.month),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = vm::nextMonth, enabled = !state.isCurrentMonth) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next month") }
    }
}

/** Month, 3 months, 6 months or a year, ending with the month in the header (trends requirement 8.1). */
@Composable
private fun PeriodSwitch(selected: DashboardPeriod, onSelect: (DashboardPeriod) -> Unit) {
    val periods = DashboardPeriod.entries
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        periods.forEachIndexed { index, p ->
            SegmentedButton(
                selected = p == selected,
                onClick = { onSelect(p) },
                shape = SegmentedButtonDefaults.itemShape(index, periods.size),
                colors = appSegmentedColors(),
                modifier = Modifier.testTag(TestTags.period(p.name)).semantics { contentDescription = p.spoken },
            ) { Text(p.label, maxLines = 1) }
        }
    }
}

/** Spending by month with the forecast, and the trend in words (trends requirements 2 and 3). */
@Composable
private fun TrendCard(state: MonthDashboardUiState) {
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Text("Trend and forecast", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        val forecast = state.monthEndForecast
        val today = state.today
        val spentNow = state.trendBars.firstOrNull { it.month == state.month && !it.isFuture }?.spent ?: Money.ZERO
        if (forecast != null && today != null) {
            Text(
                monthEndText(forecast, spentNow, today),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 8.dp).testTag(TestTags.MONTH_END_FORECAST),
            )
        }
        Column(modifier = Modifier.padding(vertical = 12.dp)) { TrendChart(state.trendBars) }
        val tone = when (state.trend?.direction) {
            TrendDirection.RISING -> AppTheme.colors.caution
            TrendDirection.FALLING -> AppTheme.colors.positive
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }
        Text(trendText(state.trend), style = MaterialTheme.typography.bodyMedium, color = tone, modifier = Modifier.testTag(TestTags.TREND_TEXT))
        Text(ESTIMATE_NOTE, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun EmptyDashboard(state: MonthDashboardUiState) {
    AppCard(modifier = Modifier.fillMaxWidth().testTag(TestTags.DASHBOARD_EMPTY)) {
        Text("Nothing to show yet", style = MaterialTheme.typography.titleMedium)
        Text(
            "No expenses or income in ${periodTitle(state.firstMonth, state.month)}. Add some and the split appears here.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SummaryCard(state: MonthDashboardUiState, report: PeriodReport) {
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Text("Spent", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        AnimatedAmountText(
            report.spent,
            modifier = Modifier.testTag(TestTags.DASHBOARD_SPENT),
            style = MaterialTheme.typography.displayMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        val tone = when (state.comparison) {
            is Comparison.Up -> AppTheme.colors.caution
            is Comparison.Down -> AppTheme.colors.positive
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }
        Text(if (state.notEnoughHistory) notEnoughHistoryText(state.period.previousLabel) else comparisonText(state.comparison, state.comparisonLabel), style = MaterialTheme.typography.bodyMedium, color = tone, modifier = Modifier.testTag(TestTags.DASHBOARD_COMPARISON))
        if (report.income.isPositive) {
            val left = report.left
            Row(modifier = Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LabelledAmount("Income", report.income, Modifier.weight(1f))
                LabelledAmount(if (left.isNegative) "Over income" else "Left", if (left.isNegative) -left else left, Modifier.weight(1f))
            }
        }
        if (report.invested.isPositive) {
            Text(
                "Invested ${report.invested.format(showPaise = false)}, not counted as spending",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun LabelledAmount(label: String, amount: Money, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(amount.format(), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun DonutCard(state: MonthDashboardUiState, report: PeriodReport, onMode: (DonutMode) -> Unit) {
    val title = if (state.donutMode == DonutMode.GROUPS) "Spending by group" else "Spending by category"
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Text("Where it went", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
            val modes = DonutMode.entries
            modes.forEachIndexed { index, mode ->
                SegmentedButton(
                    selected = mode == state.donutMode,
                    onClick = { onMode(mode) },
                    shape = SegmentedButtonDefaults.itemShape(index, modes.size),
                    colors = appSegmentedColors(),
                    modifier = Modifier.testTag(if (mode == DonutMode.GROUPS) TestTags.DONUT_GROUPS else TestTags.DONUT_CATEGORIES),
                ) { Text(if (mode == DonutMode.GROUPS) "Groups" else "Categories") }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            DonutChart(
                slices = state.donutSlices,
                description = donutDescription(title, state.donutSlices, report.spent),
                modifier = Modifier.width(220.dp).testTag(TestTags.DONUT),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 40.dp)) {
                    Text("Spent", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(report.spent.format(showPaise = false), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
        Column(modifier = Modifier.padding(top = 12.dp)) {
            state.donutSlices.forEachIndexed { i, s -> LegendRow(sliceColor(s, i), s.label, s.amount, s.percent) }
        }
    }
}

@Composable
private fun NeedsWantsCard(report: PeriodReport) {
    val need = AppTheme.colors.sliceColor(0)
    val want = AppTheme.colors.sliceColor(1)
    val invested = AppTheme.colors.sliceColor(2)
    val needPct = ReportEngine.percent(report.need, report.spent)
    val wantPct = ReportEngine.percent(report.want, report.spent)
    val description = "Needs ${report.need.format()}, $needPct percent of spending. Wants ${report.want.format()}, $wantPct percent." +
        if (report.invested.isPositive) " Invested ${report.invested.format()}." else ""
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Text("Needs and wants", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        Column(modifier = Modifier.padding(vertical = 12.dp)) {
            SegmentedBar(
                segments = listOf(
                    BarSegment("Needs", report.need, need),
                    BarSegment("Wants", report.want, want),
                    BarSegment("Invested", report.invested, invested),
                ),
                description = description,
            )
        }
        LegendRow(need, "Needs", report.need, needPct)
        LegendRow(want, "Wants", report.want, wantPct)
        if (report.invested.isPositive) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Invested (not spending)", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text(report.invested.format(showPaise = false), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun DailyCard(report: PeriodReport) {
    val highest = report.highestDay
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Text("Spending by day", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        Column(modifier = Modifier.padding(vertical = 12.dp)) {
            DailyBars(report.daily, dailyDescription(report.daily, highest), highlight = highest?.date)
        }
        if (highest != null) {
            Text(
                "Highest day: ${highest.date.formatLong()}, ${highest.amount.format(showPaise = false)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag(TestTags.DASHBOARD_HIGHEST_DAY),
            )
        }
    }
}

@Composable
private fun TopCategoriesCard(state: MonthDashboardUiState) {
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Text("Top categories", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        state.topCategories.forEachIndexed { i, top ->
            Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp).testTag(TestTags.topCategory(top.slice.label))) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${i + 1}. ${top.slice.label}", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Text("${top.slice.percent}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(top.slice.amount.format(showPaise = false), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 12.dp))
                }
                if (!state.notEnoughHistory) Text(comparisonText(top.change, state.comparisonLabel), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun PaymentCard(report: PeriodReport) {
    AppCard(modifier = Modifier.fillMaxWidth().testTag(TestTags.PAYMENT_CARD)) {
        Text("Paid with", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        if (report.creditCardSpent.isPositive) {
            Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("On credit cards, to pay later", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                Text(report.creditCardSpent.format(showPaise = false), style = MaterialTheme.typography.titleMedium)
            }
        }
        report.byPayment.forEach { p ->
            val kind = when (p.type) {
                PaymentMethodType.CREDIT_CARD -> "Credit card"
                PaymentMethodType.DEBIT_CARD -> "Debit card"
                else -> null
            }
            Row(modifier = Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(p.label, style = MaterialTheme.typography.bodyLarge)
                    // A custom card name may not say what kind of card it is, so the type is written out.
                    if (kind != null && !p.label.contains(kind, ignoreCase = true)) {
                        Text(kind, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Text("${p.percent}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(p.amount.format(showPaise = false), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 12.dp))
            }
        }
    }
}

@Composable
private fun TopMerchantsCard(merchants: List<Slice>) {
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Text("Top merchants", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        merchants.forEachIndexed { i, m ->
            Row(modifier = Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${i + 1}. ${m.label}", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Text("${m.percent}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(m.amount.format(showPaise = false), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 12.dp))
            }
        }
    }
}
