package com.souvikdutta.expensetracker.ui.add

import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.souvikdutta.expensetracker.data.db.PaymentMethodType
import com.souvikdutta.expensetracker.domain.money.AmountInput
import com.souvikdutta.expensetracker.domain.money.Money
import com.souvikdutta.expensetracker.ui.TestTags
import com.souvikdutta.expensetracker.ui.components.AmountDisplay
import com.souvikdutta.expensetracker.ui.components.AppCard
import com.souvikdutta.expensetracker.ui.components.amountDescription
import com.souvikdutta.expensetracker.ui.components.formatEntry
import com.souvikdutta.expensetracker.ui.components.bouncyClickable
import com.souvikdutta.expensetracker.ui.components.CategoryPickerSheet
import com.souvikdutta.expensetracker.ui.components.CategorySuggestionRow
import com.souvikdutta.expensetracker.ui.components.DatePickerDialogFor
import com.souvikdutta.expensetracker.ui.components.Keypad
import com.souvikdutta.expensetracker.ui.components.TimePickerDialogFor
import com.souvikdutta.expensetracker.ui.components.formatDate
import com.souvikdutta.expensetracker.ui.components.formatTime
import com.souvikdutta.expensetracker.ui.theme.AppTheme

@Composable
fun AddExpenseScreen(onClose: () -> Unit, viewModel: AddExpenseViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(state.saved) {
        if (state.saved) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            onClose()
        }
    }
    AddExpenseContent(state, viewModel, onClose)
}

private sealed interface Picker {
    data object None : Picker
    data object Main : Picker
    data class ForLine(val key: Long) : Picker
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddExpenseContent(state: AddExpenseUiState, vm: AddExpenseViewModel, onClose: () -> Unit) {
    var picker by remember { mutableStateOf<Picker>(Picker.None) }
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val names = remember(state.groups) { state.groups.flatMap { it.categories }.associate { it.id to it.name } }
    val imeVisible = WindowInsets.isImeVisible
    val haptics = LocalHapticFeedback.current

    Column(modifier = Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Close") }
            Text(
                if (state.isEdit) "Edit expense" else "Add expense",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
            if (state.isEdit) {
                IconButton(onClick = { confirmDelete = true }, modifier = Modifier.testTag(TestTags.DELETE_EXPENSE)) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete expense")
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            AmountHero(state, onClick = vm::onSelectTotal)

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AssistChip(onClick = { showDate = true }, label = { Text(state.occurredAt.formatDate(state.zoneId)) })
                AssistChip(onClick = { showTime = true }, label = { Text(state.occurredAt.formatTime(state.zoneId)) })
                PaymentChip(state, vm)
            }

            OutlinedTextField(
                value = state.merchantText,
                onValueChange = vm::onMerchantText,
                label = { Text("Merchant (optional)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
                supportingText = {
                    if (state.matchedMerchant?.isMixed == true) Text("Mixed orders can be split by category")
                },
            )
            if (state.merchantSuggestions.isNotEmpty() && state.merchantText.isNotBlank()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.merchantSuggestions.forEach { m ->
                        SuggestionChip(onClick = { vm.onPickMerchant(m) }, label = { Text(m.name) })
                    }
                }
            }

            if (!state.splitEnabled) {
                CategorySuggestionRow(
                    suggestions = state.suggestions,
                    selectedId = state.categoryId,
                    isError = state.categoryError,
                    onPick = vm::onCategory,
                    onMore = { picker = Picker.Main },
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                // The whole row is one switch for TalkBack, and the label is part of the touch target.
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(TestTags.SPLIT_SWITCH)
                    .toggleable(value = state.splitEnabled, role = Role.Switch, onValueChange = vm::onSplitToggle),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Split this order", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Groceries, snacks, fees and more in one order",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = state.splitEnabled, onCheckedChange = null)
            }

            if (state.splitEnabled) SplitEditor(state, vm, names, onPickCategory = { picker = Picker.ForLine(it) })

            OutlinedTextField(
                value = state.note,
                onValueChange = vm::onNote,
                label = { Text("Note (optional)") },
                modifier = Modifier.fillMaxWidth(),
            )
            TagEditor(state, vm)
            if (state.isEdit) {
                OutlinedButton(
                    onClick = { confirmDelete = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag(TestTags.DELETE_BUTTON),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                ) { Text("Delete this expense", color = MaterialTheme.colorScheme.error) }
            }
        }

        if (!imeVisible) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Button(
                    onClick = { haptics.performHapticFeedback(HapticFeedbackType.Confirm); vm.onSave() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag(TestTags.SAVE_BUTTON),
                ) { Text(if (state.isEdit) "Save changes" else "Save", style = MaterialTheme.typography.titleMedium) }
                Keypad(onKey = vm::onKey)
            }
        }
    }

    when (val p = picker) {
        Picker.None -> Unit
        Picker.Main -> CategoryPickerSheet(
            groups = state.groups,
            suggestions = state.suggestions,
            selectedId = state.categoryId,
            search = state::searchCategories,
            onPick = { vm.onCategory(it); picker = Picker.None },
            onDismiss = { picker = Picker.None },
        )
        is Picker.ForLine -> {
            val selected = state.lines.firstOrNull { it.key == p.key }?.categoryId
            CategoryPickerSheet(
                groups = state.groups,
                suggestions = state.lineSuggestions(selected),
                selectedId = selected,
                search = state::searchCategories,
                onPick = { vm.onLineCategory(p.key, it); picker = Picker.None },
                onDismiss = { picker = Picker.None },
            )
        }
    }
    if (showDate) DatePickerDialogFor(state.occurredAt, state.zoneId, { vm.onDateTime(it); showDate = false }, { showDate = false })
    if (showTime) TimePickerDialogFor(state.occurredAt, state.zoneId, { vm.onDateTime(it); showTime = false }, { showTime = false })
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this expense?") },
            text = { Text("It will no longer count in your totals and reports.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; vm.onDelete() }, modifier = Modifier.testTag(TestTags.DELETE_CONFIRM)) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Keep") } },
        )
    }
    if (state.askFutureConfirmation) {
        AlertDialog(
            onDismissRequest = vm::onDismissFutureConfirmation,
            title = { Text("Date is in the future") },
            text = { Text("This expense is dated ${state.occurredAt.formatDate(state.zoneId)}. Save it anyway?") },
            confirmButton = { TextButton(onClick = { vm.onSave(confirmFutureDate = true) }) { Text("Save anyway") } },
            dismissButton = { TextButton(onClick = vm::onDismissFutureConfirmation) { Text("Change date") } },
        )
    }
}

@Composable
private fun AmountHero(state: AddExpenseUiState, onClick: () -> Unit) {
    val active = state.target == KeypadTarget.Total
    val description = amountDescription("Amount paid", state.amountText)
    AppCard(
        modifier = Modifier.fillMaxWidth().bouncyClickable(onClick = onClick).semantics { contentDescription = description },
    ) {
        Text(
            if (state.splitEnabled) "Total paid" else "Amount",
            style = MaterialTheme.typography.labelMedium,
            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AmountDisplay(state.amountText, isError = state.amountError)
        if (state.amountError) Text(if (AmountInput.isExpression(state.amountText)) "The sum must come to more than zero" else "Enter an amount greater than zero", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun PaymentChip(state: AddExpenseUiState, vm: AddExpenseViewModel) {
    var open by remember { mutableStateOf(false) }
    var addingCard by remember { mutableStateOf(false) }
    val current = state.paymentMethods.firstOrNull { it.id == state.paymentMethodId }
    androidx.compose.foundation.layout.Box {
        AssistChip(onClick = { open = true }, label = { Text(current?.let { it.name + (it.last4?.let { d -> " ••$d" } ?: "") } ?: "Payment method") })
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            state.paymentMethods.forEach { m ->
                DropdownMenuItem(text = { Text(m.name + (m.last4?.let { " ••$it" } ?: "")) }, onClick = { vm.onPaymentMethod(m.id); open = false })
            }
            DropdownMenuItem(text = { Text("Add a card…") }, onClick = { open = false; addingCard = true })
        }
    }
    if (addingCard) AddCardDialog(onDismiss = { addingCard = false }, onSave = { name, last4, type -> vm.onAddCard(name, last4, type); addingCard = false })
}

@Composable
private fun AddCardDialog(onDismiss: () -> Unit, onSave: (String, String, PaymentMethodType) -> Unit) {
    var name by remember { mutableStateOf("") }
    var last4 by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(PaymentMethodType.CREDIT_CARD) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add a card") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(PaymentMethodType.CREDIT_CARD to "Credit card", PaymentMethodType.DEBIT_CARD to "Debit card").forEach { (t, label) ->
                        androidx.compose.material3.FilterChip(selected = type == t, onClick = { type = t }, label = { Text(label) })
                    }
                }
                OutlinedTextField(value = name, onValueChange = { name = it.take(30) }, label = { Text("Card name, for example HDFC Regalia") }, singleLine = true)
                OutlinedTextField(
                    value = last4,
                    onValueChange = { last4 = it.filter(Char::isDigit).take(4) },
                    label = { Text("Last 4 digits (optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(name, last4, type) }, enabled = name.isNotBlank()) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SplitEditor(
    state: AddExpenseUiState,
    vm: AddExpenseViewModel,
    names: Map<Long, String>,
    onPickCategory: (Long) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (state.canApplyUsualSplit) {
            OutlinedButton(onClick = vm::onApplyUsualSplit, modifier = Modifier.fillMaxWidth()) { Text("Apply usual split for ${state.matchedMerchant?.name}") }
        }
        state.lines.forEach { line ->
            val active = state.target == KeypadTarget.Line(line.key)
            AppCard(
                modifier = Modifier.fillMaxWidth().bouncyClickable { vm.onSelectLine(line.key) },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (line.isDiscount) "Discount" else "Item",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { vm.onRemoveLine(line.key) }) { Icon(Icons.Filled.Close, contentDescription = "Remove line") }
                }
                val amountShown = (if (line.isDiscount) "-" else "") + AmountInput.display(line.amountText) +
            (if (AmountInput.isExpression(line.amountText)) " = " + (AmountInput.evaluate(line.amountText)?.formatEntry() ?: "?") else "")
                Text(amountShown, style = MaterialTheme.typography.headlineMedium, color = if (line.isDiscount) AppTheme.colors.positive else MaterialTheme.colorScheme.onSurface)
                val missingCategory = state.showErrors && line.categoryId == null
                TextButton(onClick = { onPickCategory(line.key) }, modifier = Modifier.testTag(TestTags.LINE_CATEGORY)) {
                    Text(
                        line.categoryId?.let { names[it] } ?: "Choose category",
                        color = if (missingCategory) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    )
                }
                if (active && state.remaining?.isZero == false) {
                    TextButton(onClick = { vm.onAssignRemainder(line.key) }) { Text("Put the remaining amount here") }
                }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            AssistChip(onClick = { vm.onAddLine() }, label = { Text("Add item") }, modifier = Modifier.testTag(TestTags.ADD_LINE))
            AssistChip(onClick = { vm.onAddLine(isFee = true) }, label = { Text("Add fee") })
            AssistChip(onClick = { vm.onAddLine(isDiscount = true) }, label = { Text("Add discount") })
        }
        RemainingIndicator(state)
    }
}

@Composable
private fun RemainingIndicator(state: AddExpenseUiState) {
    val remaining = state.remaining ?: return
    val (text, color) = when {
        remaining.isZero -> "Balanced. Items add up to the total." to AppTheme.colors.positive
        remaining.isPositive -> "${remaining.format()} still to assign" to AppTheme.colors.caution
        else -> "${(-remaining).format()} over the total" to AppTheme.colors.negative
    }
    Text(text, style = MaterialTheme.typography.titleSmall, color = if (state.splitError && !remaining.isZero) MaterialTheme.colorScheme.error else color)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagEditor(state: AddExpenseUiState, vm: AddExpenseViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = state.tagInput,
            onValueChange = vm::onTagInput,
            label = { Text("Tags, for example impulse, needed, treat") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { vm.onAddTag() }),
            modifier = Modifier.fillMaxWidth(),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            state.tags.forEach { tag ->
                InputChip(
                    selected = true,
                    onClick = { vm.onRemoveTag(tag) },
                    label = { Text("#$tag") },
                    trailingIcon = { Icon(Icons.Filled.Close, contentDescription = "Remove tag $tag", modifier = Modifier.padding(0.dp)) },
                )
            }
            val suggestions = listOf("impulse", "needed", "treat").filter { s -> state.tags.none { it.equals(s, true) } }
            suggestions.forEach { s -> SuggestionChip(onClick = { vm.onAddTag(s) }, label = { Text("#$s") }) }
        }
    }
}
