package com.souvikdutta.expensetracker.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.souvikdutta.expensetracker.data.db.CategoryKind
import com.souvikdutta.expensetracker.domain.category.CategoryMatch
import com.souvikdutta.expensetracker.domain.model.Category
import com.souvikdutta.expensetracker.domain.model.CategoryGroup
import com.souvikdutta.expensetracker.ui.TestTags
import com.souvikdutta.expensetracker.ui.add.CategoryGroupUi
import com.souvikdutta.expensetracker.ui.theme.ExpenseTrackerTheme

private const val GRID_COLUMNS = 3

/**
 * Quick-pick chips on the add screen (requirement 7.1). The selected chip has a check mark, so the
 * choice is not shown by colour alone.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategorySuggestionRow(
    suggestions: List<Category>,
    selectedId: Long?,
    isError: Boolean,
    onPick: (Long) -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            "Category",
            style = MaterialTheme.typography.labelMedium,
            color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
            suggestions.forEach { c ->
                CategoryChip(c, selected = c.id == selectedId, tag = TestTags.categoryChip(c.name)) { onPick(c.id) }
            }
            AssistChip(
                onClick = onMore,
                label = { Text("More") },
                trailingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag(TestTags.CATEGORY_MORE).semantics { contentDescription = "More categories" },
            )
        }
        if (isError) {
            Text("Choose a category", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun CategoryChip(category: Category, selected: Boolean, tag: String, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(category.name) },
        leadingIcon = if (selected) {
            { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
        } else null,
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            selectedBorderColor = MaterialTheme.colorScheme.primary,
            selectedBorderWidth = 1.dp,
        ),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            selectedLabelColor = MaterialTheme.colorScheme.onSurface,
            selectedLeadingIconColor = MaterialTheme.colorScheme.primary,
        ),
        // Material adds a 48 dp touch area around the 32 dp chip, so the chip itself keeps its standard size.
        modifier = Modifier.testTag(tag),
    )
}

/** Full category picker: search, suggestions, group grid and drill-down (requirement 7.4 to 7.7). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryPickerSheet(
    groups: List<CategoryGroupUi>,
    suggestions: List<Category>,
    selectedId: Long?,
    search: (String) -> List<CategoryMatch>,
    onPick: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        CategoryPickerContent(groups, suggestions, selectedId, search, onPick, Modifier.navigationBarsPadding())
    }
}

private sealed interface PickerView {
    data object Browse : PickerView
    data class Group(val id: Long) : PickerView
    data object Search : PickerView
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryPickerContent(
    groups: List<CategoryGroupUi>,
    suggestions: List<Category>,
    selectedId: Long?,
    search: (String) -> List<CategoryMatch>,
    onPick: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var openGroupId by rememberSaveable { mutableStateOf<Long?>(null) }
    val reduceMotion = rememberReduceMotion()
    val view: PickerView = when {
        query.isNotBlank() -> PickerView.Search
        openGroupId != null -> PickerView.Group(openGroupId!!)
        else -> PickerView.Browse
    }

    Column(modifier = modifier.padding(horizontal = 20.dp).padding(bottom = 16.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search: petrol, netflix, rent", maxLines = 1) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, contentDescription = "Clear search") }
            },
            singleLine = true,
            shape = MaterialTheme.shapes.extraLarge,
            modifier = Modifier.fillMaxWidth().testTag(TestTags.CATEGORY_SEARCH),
        )
        Spacer(Modifier.size(12.dp))

        AnimatedContent(
            targetState = view,
            transitionSpec = { pickerTransition(initialState, targetState, reduceMotion) },
            label = "pickerView",
        ) { current ->
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                when (current) {
                    PickerView.Search -> SearchResults(search(query), selectedId, onPick, onClear = { query = "" })
                    is PickerView.Group -> {
                        val group = groups.firstOrNull { it.group.id == current.id }
                        if (group == null) {
                            // The group was archived while open. Go back to the grid.
                            LaunchedEffect(current.id) { openGroupId = null }
                        } else {
                            GroupCategories(group, selectedId, onPick, onBack = { openGroupId = null })
                        }
                    }
                    PickerView.Browse -> Browse(groups, suggestions, selectedId, onPick, onOpenGroup = { openGroupId = it })
                }
            }
        }
    }
}

private fun pickerTransition(from: PickerView, to: PickerView, reduceMotion: Boolean): ContentTransform {
    if (reduceMotion) return EnterTransition.None togetherWith ExitTransition.None
    val forward = to is PickerView.Group || (to is PickerView.Search && from !is PickerView.Search)
    val ms = Motion.ENTER_MS - 60
    return (fadeIn(tween(ms)) + slideInHorizontally(tween(ms)) { w -> if (forward) w / 10 else -w / 10 }) togetherWith
        (fadeOut(tween(ms)) + slideOutHorizontally(tween(ms)) { w -> if (forward) -w / 10 else w / 10 })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Browse(
    groups: List<CategoryGroupUi>,
    suggestions: List<Category>,
    selectedId: Long?,
    onPick: (Long) -> Unit,
    onOpenGroup: (Long) -> Unit,
) {
    if (suggestions.isNotEmpty()) {
        SectionLabel("Suggested")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            suggestions.forEach { c -> CategoryChip(c, c.id == selectedId, tag = "picker_" + TestTags.categoryChip(c.name)) { onPick(c.id) } }
        }
        Spacer(Modifier.size(12.dp))
    }
    SectionLabel("All categories")
    groups.chunked(GRID_COLUMNS).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
            row.forEach { g ->
                GroupTile(
                    group = g,
                    containsSelected = g.categories.any { it.id == selectedId },
                    onClick = { onOpenGroup(g.group.id) },
                    modifier = Modifier.weight(1f),
                )
            }
            repeat(GRID_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun GroupTile(group: CategoryGroupUi, containsSelected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val count = group.categories.size
    val label = "${group.group.name}, $count categories" + if (containsSelected) ", contains your selection" else ""
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        border = BorderStroke(1.dp, if (containsSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
        modifier = modifier
            .heightIn(min = 96.dp)
            .bouncyClickable(onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = label }
            .testTag(TestTags.groupTile(group.group.name)),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(40.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f), CircleShape),
            ) {
                Icon(CategoryIcons.forGroup(group.group.name), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Text(
                shortGroupName(group.group.name),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
        }
    }
}

/** Tile labels use the first part of long group names, for example "Hobbies" for "Hobbies, arts and weekend". */
internal fun shortGroupName(name: String): String {
    val first = name.substringBefore(',').substringBefore(" and ")
    return if (first.length in 3..14) first else name
}

@Composable
private fun GroupCategories(group: CategoryGroupUi, selectedId: Long?, onPick: (Long) -> Unit, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to all categories") }
        Icon(CategoryIcons.forGroup(group.group.name), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(10.dp))
        Text(group.group.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
    }
    group.categories.forEach { c -> CategoryRow(c, subtitle = null, selected = c.id == selectedId) { onPick(c.id) } }
}

@Composable
private fun SearchResults(results: List<CategoryMatch>, selectedId: Long?, onPick: (Long) -> Unit, onClear: () -> Unit) {
    if (results.isEmpty()) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp)) {
            Text("No matching category", style = MaterialTheme.typography.titleMedium)
            Text(
                "Try another word, or browse the groups.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = onClear) { Text("Clear search") }
        }
        return
    }
    results.forEach { m -> CategoryRow(m.category, subtitle = m.group?.name, selected = m.category.id == selectedId) { onPick(m.category.id) } }
}

@Composable
private fun CategoryRow(category: Category, subtitle: String?, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .bouncyClickable(onClick = onClick)
            .semantics(mergeDescendants = true) { this.selected = selected }
            .testTag(TestTags.categoryRow(category.name))
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(category.name, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (selected) Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 6.dp),
    )
}

// ----- previews -----

private val previewGroups: List<CategoryGroupUi> = run {
    var id = 100L
    com.souvikdutta.expensetracker.data.seed.DefaultCategories.groups.mapIndexed { gi, g ->
        CategoryGroupUi(CategoryGroup(gi + 1L, g.name), g.categories.map { Category(id++, gi + 1L, it.name, CategoryKind.WANT) })
    }
}
private val previewSuggestions = previewGroups.flatMap { it.categories }.take(5)

@Composable
private fun PickerPreview(dark: Boolean) = ExpenseTrackerTheme(darkTheme = dark) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        CategoryPickerContent(previewGroups, previewSuggestions, previewSuggestions.first().id, { emptyList() }, {})
    }
}

@Preview(name = "Picker dark", heightDp = 820) @Composable private fun PickerDark() = PickerPreview(dark = true)
@Preview(name = "Picker light", heightDp = 820) @Composable private fun PickerLight() = PickerPreview(dark = false)
@Preview(name = "Picker large font", heightDp = 820, fontScale = 2f) @Composable private fun PickerLarge() = PickerPreview(dark = true)

@Preview(name = "Suggestion row")
@Composable
private fun SuggestionRowPreview() = ExpenseTrackerTheme(darkTheme = true) {
    Surface(color = MaterialTheme.colorScheme.background) {
        CategorySuggestionRow(previewSuggestions, previewSuggestions.first().id, isError = false, onPick = {}, onMore = {}, modifier = Modifier.padding(16.dp))
    }
}
