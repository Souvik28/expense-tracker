package com.souvikdutta.expensetracker.ui.dashboard

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.souvikdutta.expensetracker.domain.money.Money
import com.souvikdutta.expensetracker.ui.TestTags
import com.souvikdutta.expensetracker.ui.components.Motion
import com.souvikdutta.expensetracker.ui.components.rememberReduceMotion
import com.souvikdutta.expensetracker.ui.theme.ExpenseTrackerTheme
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

internal fun YearMonth.shortName(): String = month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)

/** Bar labels: "Jan" when there is room, "J" when the chart has more than 9 bars (the Year view). */
internal fun barLabel(month: YearMonth, bars: Int): String = if (bars > 9) month.shortName().take(1) else month.shortName()

/** TalkBack reads the same facts the bars show. */
internal fun trendDescription(bars: List<TrendBar>): String {
    if (bars.isEmpty()) return "Spending by month. No data."
    val actual = bars.filter { !it.isFuture }.joinToString(". ") { b ->
        val base = "${b.month.shortName()} ${b.spent.format(showPaise = false)}"
        if (b.forecast.isPositive) "$base so far, heading for about ${(b.spent + b.forecast).format(showPaise = false)}" else base
    }
    val future = bars.filter { it.isFuture }
    val ahead = if (future.isEmpty()) "" else ". Forecast: " + future.joinToString(", ") { "${it.month.shortName()} about ${it.forecast.format(showPaise = false)}" }
    return "Spending by month. $actual$ahead."
}

/**
 * Monthly spending with a forecast. Spent amounts are solid bars. The estimated rest of the current month and
 * future months are lighter bars with a dashed outline. Months outside the selected period are dimmed.
 */
@Composable
fun TrendChart(bars: List<TrendBar>, modifier: Modifier = Modifier) {
    val reduce = rememberReduceMotion()
    val progress = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(bars, reduce) {
        if (reduce) progress.snapTo(1f) else {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(Motion.COUNTER_MS, easing = FastOutSlowInEasing))
        }
    }
    val solid = MaterialTheme.colorScheme.primary
    val axis = MaterialTheme.colorScheme.outline
    val max = bars.maxOfOrNull { it.spent.paise + it.forecast.paise } ?: 0L
    Column(modifier = modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = trendDescription(bars) }.testTag(TestTags.TREND_CHART)) {
        Canvas(Modifier.fillMaxWidth().height(160.dp)) {
            val n = bars.size.coerceAtLeast(1)
            val gap = 8.dp.toPx()
            val w = ((size.width - gap * (n - 1)) / n).coerceAtLeast(2f)
            val r = CornerRadius(6.dp.toPx())
            drawLine(axis, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
            if (max <= 0L) return@Canvas
            val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
            bars.forEachIndexed { i, b ->
                val x = i * (w + gap)
                val spentH = size.height * (b.spent.paise.toFloat() / max) * progress.value
                val forecastH = size.height * (b.forecast.paise.toFloat() / max) * progress.value
                val alpha = if (b.inPeriod || b.isFuture) 1f else 0.45f
                if (spentH > 0f) {
                    drawRoundRect(solid.copy(alpha = alpha), Offset(x, size.height - spentH), Size(w, spentH), r)
                }
                if (forecastH > 0f) {
                    val top = size.height - spentH - forecastH
                    drawRoundRect(solid.copy(alpha = 0.18f), Offset(x, top), Size(w, forecastH), r)
                    drawRoundRect(solid.copy(alpha = 0.8f), Offset(x, top), Size(w, forecastH), r, style = Stroke(width = 1.5.dp.toPx(), pathEffect = dash))
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            bars.forEach { b ->
                Text(
                    barLabel(b.month, bars.size),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (b.inPeriod) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Row(modifier = Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(12.dp).background(solid, RoundedCornerShape(3.dp)))
            Spacer(Modifier.width(6.dp))
            Text("Spent", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(16.dp))
            Box(Modifier.size(12.dp).background(solid.copy(alpha = 0.18f), RoundedCornerShape(3.dp)).border(1.dp, solid, RoundedCornerShape(3.dp)))
            Spacer(Modifier.width(6.dp))
            Text("Forecast", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private val previewBars = run {
    val start = YearMonth.of(2026, 7)
    val spent = listOf(41_000L, 43_500L, 39_800L, 45_200L, 46_100L, 30_400L)
    spent.mapIndexed { i, r ->
        val ym = start.plusMonths(i.toLong())
        TrendBar(ym, Money.rupees(r), if (i == 5) Money.rupees(17_000) else Money.ZERO, inPeriod = i >= 3, isFuture = false)
    } + listOf(48_100L, 49_300L, 50_500L).mapIndexed { i, r ->
        TrendBar(start.plusMonths(6L + i), Money.ZERO, Money.rupees(r), inPeriod = false, isFuture = true)
    }
}

@Composable
private fun TrendPreview(dark: Boolean) = ExpenseTrackerTheme(darkTheme = dark) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) { TrendChart(previewBars, Modifier.padding(20.dp)) }
}

@Preview(name = "Trend dark") @Composable private fun TrendDark() = TrendPreview(dark = true)
@Preview(name = "Trend light") @Composable private fun TrendLight() = TrendPreview(dark = false)
@Preview(name = "Trend large font", fontScale = 2f) @Composable private fun TrendLarge() = TrendPreview(dark = true)
