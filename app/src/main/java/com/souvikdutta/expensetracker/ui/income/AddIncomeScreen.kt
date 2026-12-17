package com.souvikdutta.expensetracker.ui.income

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.souvikdutta.expensetracker.data.db.IncomeSource
import com.souvikdutta.expensetracker.domain.money.AmountInput
import com.souvikdutta.expensetracker.ui.TestTags
import com.souvikdutta.expensetracker.ui.components.AppCard
import com.souvikdutta.expensetracker.ui.components.DatePickerDialogFor
import com.souvikdutta.expensetracker.ui.components.Keypad
import com.souvikdutta.expensetracker.ui.components.TimePickerDialogFor
import com.souvikdutta.expensetracker.ui.components.formatDate
import com.souvikdutta.expensetracker.ui.components.formatTime

@Composable
fun AddIncomeScreen(onClose: () -> Unit, viewModel: AddIncomeViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(state.saved) {
        if (state.saved) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            onClose()
        }
    }
    AddIncomeContent(state, viewModel, onClose)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddIncomeContent(state: AddIncomeUiState, vm: AddIncomeViewModel, onClose: () -> Unit) {
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val imeVisible = WindowInsets.isImeVisible
    val haptics = LocalHapticFeedback.current

    Column(modifier = Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Close") }
            Text(
                if (state.isEdit) "Edit income" else "Add income",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
            if (state.isEdit) {
                IconButton(onClick = { confirmDelete = true }, modifier = Modifier.testTag(TestTags.DELETE_INCOME)) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete income")
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val description = "Amount received, ${AmountInput.display(state.amountText)}"
            AppCard(modifier = Modifier.fillMaxWidth().semantics { contentDescription = description }) {
                Text("Amount", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Text(
                    AmountInput.display(state.amountText),
                    style = MaterialTheme.typography.displayMedium,
                    color = if (state.amountError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                )
                if (state.amountError) {
                    Text("Enter an amount greater than zero", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AssistChip(onClick = { showDate = true }, label = { Text(state.occurredAt.formatDate(state.zoneId)) })
                AssistChip(onClick = { showTime = true }, label = { Text(state.occurredAt.formatTime(state.zoneId)) })
            }

            Text("Source", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                IncomeSource.entries.forEach { source ->
                    FilterChip(
                        selected = state.source == source,
                        onClick = { vm.onSource(source) },
                        label = { Text(source.label()) },
                        modifier = Modifier.testTag(TestTags.incomeSource(source.name)),
                    )
                }
            }

            OutlinedTextField(
                value = state.note,
                onValueChange = vm::onNote,
                label = { Text("Note (optional)") },
                modifier = Modifier.fillMaxWidth(),
            )
            if (state.isEdit) {
                OutlinedButton(
                    onClick = { confirmDelete = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag(TestTags.DELETE_BUTTON),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                ) { Text("Delete this income", color = MaterialTheme.colorScheme.error) }
            }
        }

        if (!imeVisible) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Button(
                    onClick = { haptics.performHapticFeedback(HapticFeedbackType.Confirm); vm.onSave() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag(TestTags.SAVE_INCOME),
                ) { Text(if (state.isEdit) "Save changes" else "Save", style = MaterialTheme.typography.titleMedium) }
                Keypad(onKey = vm::onKey)
            }
        }
    }

    if (showDate) DatePickerDialogFor(state.occurredAt, state.zoneId, { vm.onDateTime(it); showDate = false }, { showDate = false })
    if (showTime) TimePickerDialogFor(state.occurredAt, state.zoneId, { vm.onDateTime(it); showTime = false }, { showTime = false })
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this income?") },
            text = { Text("It will no longer count in your totals.") },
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
            text = { Text("This income is dated ${state.occurredAt.formatDate(state.zoneId)}. Save it anyway?") },
            confirmButton = { TextButton(onClick = { vm.onSave(confirmFutureDate = true) }) { Text("Save anyway") } },
            dismissButton = { TextButton(onClick = vm::onDismissFutureConfirmation) { Text("Change date") } },
        )
    }
}
