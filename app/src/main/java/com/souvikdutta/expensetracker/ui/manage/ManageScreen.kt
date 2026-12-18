package com.souvikdutta.expensetracker.ui.manage

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.souvikdutta.expensetracker.data.db.CategoryKind
import com.souvikdutta.expensetracker.domain.model.Category
import com.souvikdutta.expensetracker.domain.model.Merchant
import com.souvikdutta.expensetracker.ui.components.AppCard

private fun CategoryKind.label() = when (this) {
    CategoryKind.NEED -> "Need"
    CategoryKind.WANT -> "Want"
    CategoryKind.SAVINGS -> "Savings"
}

@Composable
fun ManageScreen(onBack: () -> Unit, onLegal: () -> Unit = {}, viewModel: ManageViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var tab by remember { mutableStateOf(0) }
    LaunchedEffect(state.message) {
        state.message?.let { snackbar.showSnackbar(it); viewModel.consumeMessage() }
    }
    Scaffold(
        modifier = Modifier.systemBarsPadding(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp)) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                    Text("Manage", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    androidx.compose.material3.TextButton(onClick = onLegal, modifier = Modifier.testTag(com.souvikdutta.expensetracker.ui.TestTags.LEGAL_BUTTON)) { Text("Privacy and legal") }
                }
                TabRow(selectedTabIndex = tab, containerColor = MaterialTheme.colorScheme.background) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Categories") })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Merchants") })
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (tab == 0) CategoriesTab(state, viewModel) else MerchantsTab(state.merchants, viewModel)
        }
    }
}

@Composable
private fun CategoriesTab(state: ManageUiState, vm: ManageViewModel) {
    var editing by remember { mutableStateOf<Category?>(null) }
    var addingTo by remember { mutableStateOf<Long?>(null) }
    var addingGroup by remember { mutableStateOf(false) }
    var renamingGroup by remember { mutableStateOf<Pair<Long, String>?>(null) }

    LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        state.groups.forEach { g ->
            item(key = "g-${g.id}") {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 12.dp)) {
                    Text(
                        g.name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f).clickable { renamingGroup = g.id to g.name },
                    )
                    TextButton(onClick = { addingTo = g.id }) { Text("Add category") }
                }
            }
            items(state.categories.filter { it.groupId == g.id }, key = { "c-${it.id}" }) { c ->
                AppCard(modifier = Modifier.fillMaxWidth().clickable { editing = c }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            c.name + if (c.archived) " (archived)" else "",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (c.archived) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Text(c.kind.label(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item { OutlinedButton(onClick = { addingGroup = true }, modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) { Text("Add group") } }
    }

    editing?.let { c -> CategoryEditDialog(c, state, vm) { editing = null } }
    addingTo?.let { gid ->
        NameDialog("New category", "Name", "", "Add", { name -> vm.addCategory(gid, name, CategoryKind.WANT) }) { addingTo = null }
    }
    if (addingGroup) NameDialog("New group", "Name", "", "Add", { vm.addGroup(it) }) { addingGroup = false }
    renamingGroup?.let { (id, name) -> NameDialog("Rename group", "Name", name, "Save", { vm.renameGroup(id, it) }) { renamingGroup = null } }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryEditDialog(category: Category, state: ManageUiState, vm: ManageViewModel, onDone: () -> Unit) {
    var name by remember(category.id) { mutableStateOf(category.name) }
    var menu by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text("Edit category") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
                Text("Counts as", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CategoryKind.entries.forEach { k ->
                        FilterChip(selected = category.kind == k, onClick = { vm.setKind(category.id, k) }, label = { Text(k.label()) })
                    }
                }
                Text("Group", style = MaterialTheme.typography.labelMedium)
                Box {
                    OutlinedButton(onClick = { menu = true }) { Text(state.groups.firstOrNull { it.id == category.groupId }?.name ?: "Group") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        state.groups.forEach { g -> DropdownMenuItem(text = { Text(g.name) }, onClick = { vm.moveCategory(category.id, g.id); menu = false }) }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Archived", modifier = Modifier.weight(1f))
                    Switch(checked = category.archived, onCheckedChange = { vm.archiveCategory(category.id, it) })
                }
                Text("Archiving hides the category from new entries. Past expenses keep it.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(onClick = { vm.renameCategory(category.id, name); onDone() }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDone) { Text("Close") } },
    )
}

@Composable
private fun MerchantsTab(merchants: List<Merchant>, vm: ManageViewModel) {
    var renaming by remember { mutableStateOf<Merchant?>(null) }
    var adding by remember { mutableStateOf(false) }
    LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text(
                "Mixed merchants sell groceries, snacks and household items together. Their orders can be split and are listed for review when left unsplit.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(merchants, key = { it.id }) { m ->
            AppCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).clickable { renaming = m }.heightIn(min = 48.dp)) {
                        Text(m.name, style = MaterialTheme.typography.titleMedium)
                        Text(if (m.isMixed) "Mixed" else "Single category", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = m.isMixed, onCheckedChange = { vm.setMerchantMixed(m.id, it) })
                }
            }
        }
        item { OutlinedButton(onClick = { adding = true }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("Add merchant") } }
    }
    renaming?.let { m -> NameDialog("Rename merchant", "Name", m.name, "Save", { vm.renameMerchant(m.id, it) }) { renaming = null } }
    if (adding) NameDialog("New merchant", "Name", "", "Add", { vm.addMerchant(it, mixed = false) }) { adding = false }
}

@Composable
private fun NameDialog(title: String, label: String, initial: String, action: String, onConfirm: (String) -> Unit, onDone: () -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text(title) },
        text = { OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text(label) }, singleLine = true) },
        confirmButton = { TextButton(onClick = { onConfirm(text); onDone() }, enabled = text.isNotBlank()) { Text(action) } },
        dismissButton = { TextButton(onClick = onDone) { Text("Cancel") } },
    )
}
