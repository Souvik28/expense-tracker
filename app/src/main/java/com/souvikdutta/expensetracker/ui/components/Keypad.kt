package com.souvikdutta.expensetracker.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.souvikdutta.expensetracker.domain.money.AmountInput
import com.souvikdutta.expensetracker.ui.TestTags
import com.souvikdutta.expensetracker.ui.theme.ExpenseTrackerTheme

/** Calculator keys above the digits: add up several amounts, take one off, multiply by a quantity or split. */
private val operatorRow = listOf(AmountInput.DIVIDE, AmountInput.TIMES, AmountInput.MINUS, AmountInput.PLUS, AmountInput.EQUALS)

private val rows = listOf(
    listOf("1", "2", "3"),
    listOf("4", "5", "6"),
    listOf("7", "8", "9"),
    listOf(".", "0", AmountInput.BACKSPACE),
)

/** Numeric keypad for amounts, with a row of calculator keys. Every key is at least 48dp tall. */
@Composable
fun Keypad(onKey: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            operatorRow.forEach { key -> KeypadKey(key, onKey, isOperator = true) }
        }
        rows.forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { key -> KeypadKey(key, onKey, isOperator = false) }
            }
        }
    }
}

private fun describe(key: String): String = when (key) {
    AmountInput.BACKSPACE -> "Backspace"
    "." -> "Decimal point"
    AmountInput.PLUS -> "Plus"
    AmountInput.MINUS -> "Minus"
    AmountInput.TIMES -> "Times"
    AmountInput.DIVIDE -> "Divided by"
    AmountInput.EQUALS -> "Equals, show the total"
    else -> key
}

@Composable
private fun RowScope.KeypadKey(key: String, onKey: (String) -> Unit, isOperator: Boolean) {
    val haptics = LocalHapticFeedback.current
    val description = describe(key)
    val operatorBackground = if (isOperator) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else Color.Transparent
    Box(
        modifier = Modifier
            .weight(1f)
            .height(if (isOperator) 48.dp else 56.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(operatorBackground)
            .bouncyClickable(role = Role.Button) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onKey(key)
            }
            .semantics { contentDescription = description }
            .testTag(TestTags.key(key))
            .padding(4.dp),
        contentAlignment = Alignment.Center,
    ) {
        val label = if (key == AmountInput.BACKSPACE) "\u232B" else key
        Text(
            label,
            style = if (isOperator) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
            color = if (isOperator) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun KeypadPreview(dark: Boolean) = ExpenseTrackerTheme(darkTheme = dark) {
    Surface(color = MaterialTheme.colorScheme.background) { Keypad(onKey = {}, modifier = Modifier.padding(12.dp)) }
}

@Preview(name = "Keypad dark") @Composable private fun KeypadDark() = KeypadPreview(dark = true)
@Preview(name = "Keypad light") @Composable private fun KeypadLight() = KeypadPreview(dark = false)
@Preview(name = "Keypad large font", fontScale = 2f) @Composable private fun KeypadLarge() = KeypadPreview(dark = true)
