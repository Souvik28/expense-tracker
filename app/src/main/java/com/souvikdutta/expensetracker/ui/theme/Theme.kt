package com.souvikdutta.expensetracker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Gold,
    onPrimary = OnGold,
    primaryContainer = GoldDeep,
    onPrimaryContainer = Color(0xFFFFF1D0),
    secondary = TextMuted,
    onSecondary = Ink,
    background = Ink,
    onBackground = TextHigh,
    surface = Charcoal,
    onSurface = TextHigh,
    surfaceVariant = CharcoalHigh,
    onSurfaceVariant = TextMuted,
    surfaceContainerLowest = Ink,
    surfaceContainerLow = Charcoal,
    surfaceContainer = Charcoal,
    surfaceContainerHigh = CharcoalHigh,
    surfaceContainerHighest = CharcoalHighest,
    outline = OutlineDark,
    outlineVariant = OutlineDark,
    error = Negative,
    onError = Ink,
)

private val LightColors = lightColorScheme(
    primary = GoldDeep,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE9B8),
    onPrimaryContainer = OnGold,
    secondary = TextMutedLight,
    onSecondary = Color.White,
    background = Paper,
    onBackground = TextHighLight,
    surface = PaperRaised,
    onSurface = TextHighLight,
    surfaceVariant = PaperHigh,
    onSurfaceVariant = TextMutedLight,
    surfaceContainerLowest = Paper,
    surfaceContainerLow = PaperRaised,
    surfaceContainer = PaperRaised,
    surfaceContainerHigh = PaperHigh,
    surfaceContainerHighest = PaperHigh,
    outline = OutlineLight,
    outlineVariant = OutlineLight,
    error = NegativeLight,
    onError = Color.White,
)

/** Semantic colours that Material 3 has no slot for. */
@Immutable
data class AppColors(
    val positive: Color,
    val caution: Color,
    val negative: Color,
    /** Slice colours for charts, in order. Use [sliceColor] to pick one by index. */
    val chart: List<Color>,
    val chartOthers: Color,
) {
    fun sliceColor(index: Int): Color = chart[index % chart.size]
}

private val DarkAppColors = AppColors(Positive, Caution, Negative, ChartDark, ChartOthersDark)
private val LightAppColors = AppColors(PositiveLight, CautionLight, NegativeLight, ChartLight, ChartOthersLight)

val LocalAppColors = staticCompositionLocalOf { DarkAppColors }

object AppTheme {
    val colors: AppColors
        @Composable @ReadOnlyComposable get() = LocalAppColors.current
}

@Composable
fun ExpenseTrackerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    // Dynamic colour is off on purpose so the brand look stays consistent.
    val scheme: ColorScheme = if (darkTheme) DarkColors else LightColors
    val appColors = if (darkTheme) DarkAppColors else LightAppColors
    CompositionLocalProvider(LocalAppColors provides appColors) {
        MaterialTheme(
            colorScheme = scheme,
            typography = Typography,
            shapes = AppShapes,
        ) {
            // Icons and text that set no colour use LocalContentColor, which is black by default. Screens that are not
            // inside a Scaffold or Surface (dashboard, add screens, legal) would then draw black on the dark background.
            CompositionLocalProvider(LocalContentColor provides scheme.onBackground, content = content)
        }
    }
}
