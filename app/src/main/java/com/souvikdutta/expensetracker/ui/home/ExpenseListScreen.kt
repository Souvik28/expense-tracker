package com.souvikdutta.expensetracker.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.souvikdutta.expensetracker.domain.model.Expense
import com.souvikdutta.expensetracker.domain.money.Money
import com.souvikdutta.expensetracker.ui.TestTags
import com.souvikdutta.expensetracker.ui.components.AnimatedAmountText
import com.souvikdutta.expensetracker.ui.components.AppCard
import com.souvikdutta.expensetracker.ui.components.bouncyClickable
import com.souvikdutta.expensetracker.ui.components.revealOnEnter
import com.souvikdutta.expensetracker.ui.components.formatLong
import com.souvikdutta.expensetracker.ui.components.formatTime
import kotlinx.coroutines.launch
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun ExpenseListScreen(
    onAdd: () -> Unit,
    onEdit: (Long) -> Unit,
    onAddIncome: () -> Unit,
    onEditIncome: (Long) -> Unit,
    onDashboard: (java.time.YearMonth) -> Unit,
    onReview: () -> Unit,
    onManage: () -> Unit,
    onImport: () -> Unit,
    viewModel: ExpenseListViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(Unit) { viewModel.refreshWaitingInvoices() }

    Scaffold(
        modifier = Modifier.systemBarsPadding(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            if (state.tab == HomeTab.INCOME) {
                ExtendedFloatingActionButton(onClick = onAddIncome, modifier = Modifier.testTag(TestTags.ADD_INCOME_FAB), icon = { Icon(Icons.Filled.Add, null) }, text = { Text("Add income") })
            } else {
                ExtendedFloatingActionButton(onClick = onAdd, modifier = Modifier.testTag(TestTags.ADD_EXPENSE_FAB), icon = { Icon(Icons.Filled.Add, null) }, text = { Text("Add expense") })
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { Header(state, viewModel, onManage, onImport, onDashboard) }
            item { TabSwitch(state.tab, viewModel::setTab) }
            if (state.tab == HomeTab.INCOME) {
                incomeItems(state, onEditIncome, onDelete = { i ->
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    viewModel.deleteIncome(i.id)
                    scope.launch {
                        snackbar.currentSnackbarData?.dismiss()
                        val r = snackbar.showSnackbar("Income deleted", actionLabel = "Undo", duration = SnackbarDuration.Short)
                        if (r == SnackbarResult.ActionPerformed) viewModel.undoDeleteIncome(i.id)
                    }
                })
                return@LazyColumn
            }
            if (state.waitingInvoices > 0) item { InvoicesWaitingBanner(state.waitingInvoices, onImport) }
            if (state.reviewCount > 0) item { ReviewBanner(state.reviewCount, onReview) }
            item { FilterRow(state, viewModel) }
            if (!state.loading && state.days.isEmpty()) item { EmptyState(state.filters.isActive) }
            if (state.days.isNotEmpty()) item { DeleteTip() }
            state.days.forEach { day ->
                item(key = "h-${day.date}") { DayHeader(day) }
                itemsIndexed(day.expenses, key = { _, e -> e.id }) { index, e ->
                    SwipeRow(
                        modifier = Modifier.animateItem().revealOnEnter(index),
                        expense = e,
                        names = state.categoryNames,
                        onClick = { onEdit(e.id) },
                        onDelete = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.delete(e.id)
                            scope.launch {
                                snackbar.currentSnackbarData?.dismiss()
                                val r = snackbar.showSnackbar("Expense deleted", actionLabel = "Undo", duration = SnackbarDuration.Short)
                                if (r == SnackbarResult.ActionPerformed) viewModel.undo(e.id)
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun Header(state: ExpenseListUiState, vm: ExpenseListViewModel, onManage: () -> Unit, onImport: () -> Unit, onDashboard: (java.time.YearMonth) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = vm::previousMonth) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous month") }
            Text(
                "${state.month.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} ${state.month.year}",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = vm::nextMonth, enabled = !state.isCurrentMonth) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next month") }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onImport, modifier = Modifier.testTag(TestTags.IMPORT_BUTTON)) { Text("Import") }
            TextButton(onClick = onManage) { Text("Manage") }
        }
        AppCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                if (state.filters.isActive) "Spent (filtered)" else "Spent",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AnimatedAmountText(state.monthTotal, modifier = Modifier.testTag(TestTags.MONTH_TOTAL), style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.onSurface)
            if (state.showIncomeSummary) IncomeSummary(state)
            TextButton(onClick = { onDashboard(state.month) }, modifier = Modifier.testTag(TestTags.DASHBOARD_BUTTON)) { Text("Dashboard") }
        }
    }
}

@Composable
private fun InvoicesWaitingBanner(count: Int, onClick: () -> Unit) {
    AppCard(modifier = Modifier.fillMaxWidth().bouncyClickable(onClick = onClick)) {
        Text(
            if (count == 1) "1 invoice ready to import" else "$count invoices ready to import",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Text("From your invoices folder. Tap to review and save.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ReviewBanner(count: Int, onClick: () -> Unit) {
    AppCard(modifier = Modifier.fillMaxWidth().bouncyClickable(onClick = onClick)) {
        Text(
            if (count == 1) "1 order needs review" else "$count orders need review",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Text("Split them by category for accurate reports", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun FilterRow(state: ExpenseListUiState, vm: ExpenseListViewModel) {
    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 4.dp)) {
        item {
            FilterMenu(
                label = "Category", selected = state.filters.categoryId?.let { state.categoryNames[it] },
                options = state.categories.map { it.id to it.name }, onPick = vm::setCategory,
            )
        }
        item {
            FilterMenu(
                label = "Merchant", selected = state.filters.merchantId?.let { id -> state.merchants.firstOrNull { it.id == id }?.name },
                options = state.merchants.map { it.id to it.name }, onPick = vm::setMerchant,
            )
        }
        item {
            FilterMenu(
                label = "Tag", selected = state.filters.tagId?.let { id -> state.tags.firstOrNull { it.id == id }?.name?.let { "#$it" } },
                options = state.tags.map { it.id to "#${it.name}" }, onPick = vm::setTag,
            )
        }
        if (state.filters.isActive) item { TextButton(onClick = vm::clearFilters) { Text("Clear") } }
    }
}

@Composable
private fun FilterMenu(label: String, selected: String?, options: List<Pair<Long, String>>, onPick: (Long?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        FilterChip(selected = selected != null, onClick = { open = true }, label = { Text(selected ?: label) })
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (selected != null) DropdownMenuItem(text = { Text("Any") }, onClick = { onPick(null); open = false })
            options.forEach { (id, name) -> DropdownMenuItem(text = { Text(name) }, onClick = { onPick(id); open = false }) }
        }
    }
}

@Composable
private fun DayHeader(day: DayGroup) {
    Row(modifier = Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(day.date.formatLong(), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(day.total.format(), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SwipeRow(modifier: Modifier, expense: Expense, names: Map<Long, String>, onClick: () -> Unit, onDelete: () -> Unit) {
    SwipeToDelete(modifier, "expense", onDelete) { askDelete -> ExpenseRow(expense, names, onClick, askDelete) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SwipeToDelete(modifier: Modifier, what: String, onDelete: () -> Unit, content: @Composable (askDelete: () -> Unit) -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Delete this $what?") },
            text = { Text("You can undo this for a few seconds after deleting.") },
            confirmButton = {
                TextButton(onClick = { confirm = false; onDelete() }, modifier = Modifier.testTag(TestTags.DELETE_CONFIRM)) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Keep") } },
        )
    }
    val dismiss = rememberSwipeToDismissBoxState(confirmValueChange = {
        if (it == SwipeToDismissBoxValue.EndToStart) { onDelete(); true } else false
    })
    SwipeToDismissBox(
        // Swiping is not available to TalkBack users, so deleting is also offered as an accessibility action.
        modifier = modifier.semantics { customActions = listOf(CustomAccessibilityAction("Delete") { onDelete(); true }) },
        state = dismiss,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(Modifier.fillMaxSize().padding(horizontal = 20.dp), contentAlignment = Alignment.CenterEnd) {
                Text("Delete", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelLarge)
            }
        },
    ) { content { confirm = true } }
}

@Composable
private fun ExpenseRow(expense: Expense, names: Map<Long, String>, onClick: () -> Unit, onLongPress: () -> Unit) {
    val title = expense.merchant?.name ?: expense.lines.firstOrNull()?.let { names[it.categoryId] } ?: "Expense"
    val subtitle = buildString {
        append(expense.occurredAt.formatTime(expense.zoneId))
        if (expense.isSplit) append("  ·  Split into ${expense.lines.size}")
        else expense.lines.firstOrNull()?.let { names[it.categoryId] }?.let { if (expense.merchant != null) append("  ·  $it") }
        expense.paymentMethod?.let { append("  ·  ${it.name}") }
    }
    AppCard(modifier = Modifier.fillMaxWidth().bouncyClickable(onLongClickLabel = "Delete", onLongClick = onLongPress, onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (expense.needsReview) Text("Needs review", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                if (expense.tags.isNotEmpty()) Text(expense.tags.joinToString(" ") { "#$it" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(expense.total.format(), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/** Tells the user how to remove a wrong entry. */
@Composable
internal fun DeleteTip() {
    Text(
        "Entered something by mistake? Swipe it left or press and hold to delete.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun EmptyState(filtered: Boolean) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(if (filtered) "No expenses match these filters" else "No expenses yet", style = MaterialTheme.typography.titleMedium)
        Text(
            if (filtered) "Try clearing a filter." else "Tap Add expense to record your first one.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
