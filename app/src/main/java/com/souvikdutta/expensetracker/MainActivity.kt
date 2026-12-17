package com.souvikdutta.expensetracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.souvikdutta.expensetracker.ui.components.AppCard
import com.souvikdutta.expensetracker.ui.theme.AppTheme
import com.souvikdutta.expensetracker.ui.theme.ExpenseTrackerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ExpenseTrackerTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    ThemePreviewScreen(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}

/** Temporary home screen that shows the theme tokens. Replaced when the real screens land. */
@Composable
fun ThemePreviewScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("This month", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        AppCard(modifier = Modifier.fillMaxWidth()) {
            Text("Spent", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("₹48,200.00", style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.onSurface)
            Text("₹3,100 under budget", style = MaterialTheme.typography.bodyMedium, color = AppTheme.colors.positive)
        }
        AppCard(modifier = Modifier.fillMaxWidth()) {
            Text("Food delivery", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text("80% of budget used", style = MaterialTheme.typography.bodyMedium, color = AppTheme.colors.caution)
        }
        AppCard(modifier = Modifier.fillMaxWidth()) {
            Text("Shopping", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text("Over budget by ₹1,200", style = MaterialTheme.typography.bodyMedium, color = AppTheme.colors.negative)
        }
    }
}

@Preview(name = "Dark", showBackground = true, backgroundColor = 0xFF0B0B0F)
@Composable
private fun ThemePreviewDark() {
    ExpenseTrackerTheme(darkTheme = true) { ThemePreviewScreen() }
}

@Preview(name = "Light", showBackground = true)
@Composable
private fun ThemePreviewLight() {
    ExpenseTrackerTheme(darkTheme = false) { ThemePreviewScreen() }
}

@Preview(name = "Dark large font", showBackground = true, backgroundColor = 0xFF0B0B0F, fontScale = 2f)
@Composable
private fun ThemePreviewLargeFont() {
    ExpenseTrackerTheme(darkTheme = true) { ThemePreviewScreen() }
}
