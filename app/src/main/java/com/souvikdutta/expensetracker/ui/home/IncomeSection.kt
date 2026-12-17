package com.souvikdutta.expensetracker.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.souvikdutta.expensetracker.domain.model.Income
import com.souvikdutta.expensetracker.ui.TestTags
import com.souvikdutta.expensetracker.ui.components.AppCard
import com.souvikdutta.expensetracker.ui.components.appSegmentedColors
import com.souvikdutta.expensetracker.ui.components.bouncyClickable
import com.souvikdutta.expensetracker.ui.components.formatLong
import com.souvikdutta.expensetracker.ui.components.formatTime
import com.souvikdutta.expensetracker.ui.components.revealOnEnter
import com.souvikdutta.expensetracker.ui.income.label
import com.souvikdutta.expensetracker.ui.theme.AppTheme

/** Expenses and Income tabs (income spec requirement 3.1). */
@Composable
internal fun TabSwitch(selected: HomeTab, onSelect: (HomeTab) -> Unit) {
    val tabs = HomeTab.entries
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        tabs.forEachIndexed { index, tab ->
            SegmentedButton(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                shape = SegmentedButtonDefaults.itemShape(index, tabs.size),
                colors = appSegmentedColors(),
                modifier = Modifier.testTag(if (tab == HomeTab.INCOME) TestTags.INCOME_TAB else TestTags.EXPENSES_TAB),
            ) { Text(if (tab == HomeTab.INCOME) "Income" else "Expenses") }
        }
    }
}

/** Income and what is left, inside the month card (requirements 4.1 and 4.2). The wording carries the meaning, not the colour. */
@Composable
internal fun IncomeSummary(state: ExpenseListUiState) {
    val left = state.left
    Row(modifier = Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Income", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(state.monthIncome.format(), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.testTag(TestTags.MONTH_INCOME))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(if (left.isNegative) "Over income" else "Left", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                (if (left.isNegative) -left else left).format(),
                style = MaterialTheme.typography.titleMedium,
                color = if (left.isNegative) AppTheme.colors.negative else AppTheme.colors.positive,
                modifier = Modifier.testTag(TestTags.MONTH_LEFT),
            )
        }
    }
}

internal fun LazyListScope.incomeItems(
    state: ExpenseListUiState,
    onEdit: (Long) -> Unit,
    onDelete: (Income) -> Unit,
) {
    if (!state.loading && state.incomeDays.isEmpty()) {
        item { IncomeEmptyState() }
    }
    if (state.incomeDays.isNotEmpty()) item { DeleteTip() }
    state.incomeDays.forEach { day ->
        item(key = "ih-${day.date}") {
            Row(modifier = Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(day.date.formatLong(), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                Text(day.total.format(), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        itemsIndexed(day.incomes, key = { _, i -> "i-${i.id}" }) { index, income ->
            SwipeToDelete(
                modifier = Modifier.animateItem().revealOnEnter(index),
                what = "income",
                onDelete = { onDelete(income) },
            ) { askDelete -> IncomeRow(income, onClick = { onEdit(income.id) }, onLongPress = askDelete) }
        }
    }
}

@Composable
private fun IncomeRow(income: Income, onClick: () -> Unit, onLongPress: () -> Unit) {
    val subtitle = buildString {
        append(income.occurredAt.formatTime(income.zoneId))
        if (income.note.isNotBlank()) append("  ·  ${income.note}")
    }
    AppCard(modifier = Modifier.fillMaxWidth().bouncyClickable(onLongClickLabel = "Delete", onLongClick = onLongPress, onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(income.source.label(), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("+" + income.amount.format(), style = MaterialTheme.typography.titleMedium, color = AppTheme.colors.positive)
        }
    }
}

@Composable
private fun IncomeEmptyState() {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("No income this month", style = MaterialTheme.typography.titleMedium)
        Text("Tap Add income to record your salary or other money received.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
