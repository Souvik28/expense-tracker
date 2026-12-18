package com.souvikdutta.expensetracker

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import com.souvikdutta.expensetracker.ui.theme.ExpenseTrackerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test

/** Icons and text outside a Scaffold must stay readable: they take the theme's on-background colour, not black. */
class ThemeContentColorTest {
    @get:Rule val compose = createComposeRule()

    private fun contentColor(dark: Boolean): Pair<Color, Color> {
        var content = Color.Unspecified
        var expected = Color.Unspecified
        compose.setContent {
            ExpenseTrackerTheme(darkTheme = dark) {
                content = LocalContentColor.current
                expected = MaterialTheme.colorScheme.onBackground
            }
        }
        compose.waitForIdle()
        return content to expected
    }

    @Test fun darkThemeUsesALightContentColor() {
        val (content, expected) = contentColor(dark = true)
        assertEquals(expected, content)
        assertNotEquals(Color.Black, content)
    }
}
