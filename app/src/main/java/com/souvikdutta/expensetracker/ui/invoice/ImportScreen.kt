package com.souvikdutta.expensetracker.ui.invoice

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.souvikdutta.expensetracker.domain.invoice.ImportLine
import com.souvikdutta.expensetracker.ui.TestTags
import com.souvikdutta.expensetracker.ui.components.AppCard
import com.souvikdutta.expensetracker.ui.components.CategoryPickerSheet
import com.souvikdutta.expensetracker.ui.components.DatePickerDialogFor
import com.souvikdutta.expensetracker.ui.components.formatDate
import com.souvikdutta.expensetracker.ui.components.revealOnEnter
import com.souvikdutta.expensetracker.ui.theme.AppTheme

@Composable
fun ImportScreen(onBack: () -> Unit, viewModel: ImportViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(state.message, state.duplicateFile) {
        val message = state.message ?: return@LaunchedEffect
        val duplicate = state.duplicateFile
        val result = snackbar.showSnackbar(
            message,
            actionLabel = if (duplicate != null) "Delete file" else null,
            duration = if (duplicate != null) SnackbarDuration.Long else SnackbarDuration.Short,
        )
        if (result == SnackbarResult.ActionPerformed) viewModel.onDeleteDuplicate() else viewModel.consumeMessage()
    }

    Scaffold(
        modifier = Modifier.systemBarsPadding().imePadding(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp)) {
                    IconButton(onClick = { if (state.review != null) viewModel.onDiscard(deleteFile = false) else onBack() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Text(if (state.review != null) "Review invoice" else "Import invoice", style = MaterialTheme.typography.titleLarge)
                }
                if (state.busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        },
    ) { padding ->
        val review = state.review
        if (review == null) Sources(state, viewModel, Modifier.padding(padding))
        else Review(state, review, viewModel, Modifier.padding(padding))
    }
}

@Composable
private fun Sources(state: ImportUiState, vm: ImportViewModel, modifier: Modifier) {
    val pickPdf = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm::readPickedFile) }
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri -> uri?.let(vm::onFolderChosen) }
    LaunchedEffect(Unit) { vm.refreshFolder() }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                "The app reads the invoice on your phone and splits it by category. You check it before anything is saved.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            SourceCard(icon = { Icon(Icons.Rounded.Link, null, tint = MaterialTheme.colorScheme.primary) }, title = "Invoice link") {
                Text(
                    "Paste the invoice link from Blinkit, or share it to Expense Tracker.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = state.linkText,
                    onValueChange = vm::onLinkText,
                    placeholder = { Text("https://…") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { vm.readLink() }),
                    modifier = Modifier.fillMaxWidth().testTag(TestTags.IMPORT_LINK),
                )
                Button(
                    onClick = vm::readLink,
                    enabled = state.linkText.isNotBlank() && !state.busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text("Read invoice") }
            }
        }
        item {
            SourceCard(icon = { Icon(Icons.Rounded.Description, null, tint = MaterialTheme.colorScheme.primary) }, title = "Invoice PDF") {
                Text(
                    "Pick a downloaded invoice, for example from Swiggy Instamart.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = { pickPdf.launch(arrayOf("application/pdf")) },
                    enabled = !state.busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text("Choose PDF") }
            }
        }
        item {
            SourceCard(icon = { Icon(Icons.Rounded.Folder, null, tint = MaterialTheme.colorScheme.primary) }, title = "Invoices folder") {
                if (!state.folderChosen) {
                    Text(
                        "Choose a folder such as Download/Invoices. Invoices you save there are imported here, and each file is deleted after you save it.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = { pickFolder.launch(null) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text("Choose folder") }
                } else {
                    Text(
                        "${state.folderName ?: "Folder"}: " + when (state.waiting.size) {
                            0 -> "no invoices waiting"
                            1 -> "1 invoice waiting"
                            else -> "${state.waiting.size} invoices waiting"
                        },
                        style = MaterialTheme.typography.titleSmall,
                    )
                    state.waiting.forEach { file ->
                        TextButton(onClick = { vm.readFolderFile(file) }, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) {
                            Text(file.name, modifier = Modifier.weight(1f), maxLines = 1)
                            Text("Import")
                        }
                    }
                    Row {
                        TextButton(onClick = vm::refreshFolder) { Text("Refresh") }
                        TextButton(onClick = { pickFolder.launch(null) }) { Text("Change folder") }
                        TextButton(onClick = vm::onStopUsingFolder) { Text("Stop using") }
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceCard(icon: @Composable () -> Unit, title: String, content: @Composable () -> Unit) {
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                icon()
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            content()
        }
    }
}

@Composable
private fun Review(state: ImportUiState, review: ReviewState, vm: ImportViewModel, modifier: Modifier) {
    val draft = review.draft
    val names = state.categoryNames
    val haptics = LocalHapticFeedback.current
    var pickerFor by remember { mutableStateOf<Int?>(null) }
    var showDate by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                AppCard(modifier = Modifier.fillMaxWidth()) {
                    Text(draft.merchantName ?: "Invoice", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(draft.total.format(), style = MaterialTheme.typography.displaySmall)
                    AssistChip(onClick = { showDate = true }, label = { Text(draft.occurredAt.formatDate(draft.zoneId)) })
                    val checks = draft.lines.count { it.needsCheck }
                    Text(
                        "${draft.lines.size} lines" + if (checks > 0) ", $checks to check" else ", all categorised",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (checks > 0) AppTheme.colors.caution else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            itemsIndexed(draft.lines) { index, line ->
                LineCard(
                    line = line,
                    categoryName = names[line.categoryId] ?: "Choose category",
                    onCategory = { pickerFor = index },
                    onRemove = { vm.onRemoveLine(index) },
                    modifier = Modifier.revealOnEnter(index),
                )
            }
            item { Balance(draft, onAddUnmatched = vm::onAddUnmatched) }
        }
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Button(
                onClick = { haptics.performHapticFeedback(HapticFeedbackType.Confirm); vm.onSave() },
                enabled = draft.canSave && !state.busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag(TestTags.IMPORT_SAVE),
            ) { Text("Save expense", style = MaterialTheme.typography.titleMedium) }
            TextButton(
                onClick = { if (review.source is InvoiceSource.FolderFile) confirmDiscard = true else vm.onDiscard(deleteFile = false) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Discard") }
        }
    }

    pickerFor?.let { index ->
        val selected = draft.lines.getOrNull(index)?.categoryId
        CategoryPickerSheet(
            groups = state.groups,
            suggestions = state.lineSuggestions(),
            selectedId = selected,
            search = state::searchCategories,
            onPick = { vm.onLineCategory(index, it); pickerFor = null },
            onDismiss = { pickerFor = null },
        )
    }
    if (showDate) DatePickerDialogFor(draft.occurredAt, draft.zoneId, { vm.onDate(it); showDate = false }, { showDate = false })
    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("Discard this invoice?") },
            text = { Text("Nothing will be saved. You can keep the PDF in the folder to import later, or delete it.") },
            confirmButton = { TextButton(onClick = { confirmDiscard = false; vm.onDiscard(deleteFile = true) }) { Text("Delete PDF") } },
            dismissButton = { TextButton(onClick = { confirmDiscard = false; vm.onDiscard(deleteFile = false) }) { Text("Keep PDF") } },
        )
    }
}

@Composable
private fun LineCard(line: ImportLine, categoryName: String, onCategory: () -> Unit, onRemove: () -> Unit, modifier: Modifier = Modifier) {
    AppCard(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Top) {
            Text(line.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text(line.amount.format(), style = MaterialTheme.typography.titleMedium)
            IconButton(onClick = onRemove) { Icon(Icons.Rounded.Close, contentDescription = "Remove ${line.label}") }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip(onClick = onCategory, label = { Text(categoryName) })
            if (line.needsCheck) Text("Check category", style = MaterialTheme.typography.labelMedium, color = AppTheme.colors.caution)
        }
    }
}

@Composable
private fun Balance(draft: com.souvikdutta.expensetracker.domain.invoice.ImportDraft, onAddUnmatched: () -> Unit) {
    val remaining = draft.remaining
    val (text, color) = when {
        remaining.isZero -> "Balanced. Lines add up to the total." to AppTheme.colors.positive
        remaining.isPositive -> "${remaining.format()} not on any line" to AppTheme.colors.caution
        else -> "Lines are ${(-remaining).format()} over the total" to AppTheme.colors.negative
    }
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(text, style = MaterialTheme.typography.titleSmall, color = color)
        if (!remaining.isZero) TextButton(onClick = onAddUnmatched) { Text("Add the difference as a line") }
    }
}
