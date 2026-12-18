package com.souvikdutta.expensetracker.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import com.souvikdutta.expensetracker.domain.money.AmountInput
import com.souvikdutta.expensetracker.domain.money.Money
import com.souvikdutta.expensetracker.ui.TestTags

/** The total of a keypad entry, shown with paise only when there are any: "₹360" or "₹360.50". */
fun Money.formatEntry(): String = format(showPaise = paise % 100 != 0L)

/** What TalkBack reads for a keypad entry: the sum as typed, then its total. */
fun amountDescription(label: String, text: String): String =
    if (!AmountInput.isExpression(text)) "$label, ${AmountInput.display(text)}"
    else "$label, ${AmountInput.spoken(text)}, total ${AmountInput.evaluate(text)?.formatEntry() ?: "not valid"}"

/**
 * Shows what the user typed on the keypad. A plain amount appears as is. A sum such as "120 + 80 × 3" appears
 * small, with its total in large type below it, so the user sees both what they typed and what will be saved.
 */
@Composable
fun AmountDisplay(text: String, isError: Boolean, modifier: Modifier = Modifier, large: TextStyle = MaterialTheme.typography.displayMedium) {
    val color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Column(modifier) {
        if (AmountInput.isExpression(text)) {
            Text(
                AmountInput.display(text),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag(TestTags.AMOUNT_EXPRESSION),
            )
            val result = AmountInput.evaluate(text)
            Text(
                "= " + (result?.formatEntry() ?: "?"),
                style = large,
                color = color,
                modifier = Modifier.testTag(TestTags.AMOUNT_RESULT),
            )
        } else {
            Text(AmountInput.display(text), style = large, color = color)
        }
    }
}
