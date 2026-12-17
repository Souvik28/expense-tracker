package com.souvikdutta.expensetracker.ui.dashboard

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.souvikdutta.expensetracker.domain.money.Money
import com.souvikdutta.expensetracker.domain.report.DayAmount
import com.souvikdutta.expensetracker.domain.report.ReportEngine
import com.souvikdutta.expensetracker.domain.report.Slice
import com.souvikdutta.expensetracker.ui.components.Motion
import com.souvikdutta.expensetracker.ui.components.rememberReduceMotion
import com.souvikdutta.expensetracker.ui.theme.AppTheme
import com.souvikdutta.expensetracker.ui.theme.ExpenseTrackerTheme
import java.time.LocalDate

// ----- shared -----

/** One progress value from 0 to 1 that drives a chart reveal. It jumps to 1 when system animations are off. */
@Composable
private fun rememberReveal(key: Any?): Float {
    val reduce = rememberReduceMotion()
    val progress = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(key, reduce) {
        if (reduce) progress.snapTo(1f)
        else {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(Motion.COUNTER_MS, easing = FastOutSlowInEasing))
        }
    }
    return progress.value
}

/** The colour of a slice by its position, with a neutral colour for "Others". */
@Composable
internal fun sliceColor(slice: Slice, index: Int): Color =
    if (slice.id == null && slice.label == ReportEngine.OTHERS) AppTheme.colors.chartOthers else AppTheme.colors.sliceColor(index)

// ----- donut -----

/** Words for TalkBack. It carries the same facts as the legend. */
internal fun donutDescription(title: String, slices: List<Slice>, total: Money): String =
    if (slices.isEmpty()) "$title. No spending." else
        "$title. Total ${total.format()}. " + slices.joinToString(". ") { "${it.label}, ${it.amount.format()}, ${it.percent} percent" }

/**
 * A ring split by [slices] (positive amounts, largest first). The ring grows round once when it first appears.
 * [center] sits in the hole, for the total.
 */
@Composable
fun DonutChart(
    slices: List<Slice>,
    description: String,
    modifier: Modifier = Modifier,
    center: @Composable () -> Unit = {},
) {
    val reveal = rememberReveal(slices)
    val colors = slices.mapIndexed { i, s -> sliceColor(s, i) }
    val track = MaterialTheme.colorScheme.outline
    val total = slices.fold(0L) { a, s -> a + s.amount.paise }
    Box(
        modifier = modifier.aspectRatio(1f).clearAndSetSemantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            val stroke = 26.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(inset, inset)
            drawArc(track, 0f, 360f, useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(stroke))
            if (total <= 0L) return@Canvas
            // A small gap keeps neighbouring slices apart without relying on colour difference alone.
            val gap = if (slices.size > 1) 3f else 0f
            var start = -90f
            slices.forEachIndexed { i, s ->
                val fraction = s.amount.paise.toFloat() / total.toFloat()
                val sweep = fraction * 360f
                val drawn = ((sweep - gap) * reveal).coerceAtLeast(0f)
                drawArc(colors[i], start + gap / 2, drawn, useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
                start += sweep
            }
        }
        center()
    }
}

/** A legend row: colour swatch, name, share and amount. The text carries the meaning, the swatch only links it to the chart. */
@Composable
fun LegendRow(color: Color, label: String, amount: Money, percent: Int, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth().heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(12.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(10.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        Text("$percent%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(amount.format(showPaise = false), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

// ----- segmented bar -----

data class BarSegment(val label: String, val amount: Money, val color: Color)

/** One horizontal bar split by [segments]. Segments with no positive amount are left out. */
@Composable
fun SegmentedBar(segments: List<BarSegment>, description: String, modifier: Modifier = Modifier) {
    val reveal = rememberReveal(segments)
    val shown = segments.filter { it.amount.isPositive }
    Box(
        modifier = modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.outline)
            .clearAndSetSemantics { contentDescription = description },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(16.dp).graphicsLayer {
                scaleX = reveal
                transformOrigin = TransformOrigin(0f, 0.5f)
            },
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            shown.forEach { seg -> Box(Modifier.weight(seg.amount.paise.toFloat()).height(16.dp).background(seg.color)) }
        }
    }
}

// ----- daily bars -----

internal fun dailyDescription(days: List<DayAmount>, highest: DayAmount?): String =
    if (highest == null) "Spending by day. No spending." else
        "Spending by day. Highest day ${highest.date.dayOfMonth}, ${highest.amount.format()}."

/** One bar per day, scaled to the biggest day. Days with no spending have no bar. */
@Composable
fun DailyBars(days: List<DayAmount>, description: String, modifier: Modifier = Modifier, highlight: LocalDate? = null) {
    val reveal = rememberReveal(days)
    val base = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
    val strong = MaterialTheme.colorScheme.primary
    val line = MaterialTheme.colorScheme.outline
    val max = days.maxOfOrNull { it.amount.paise } ?: 0L
    Column(modifier = modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description }) {
        Canvas(Modifier.fillMaxWidth().height(140.dp)) {
            val n = days.size.coerceAtLeast(1)
            val gap = 2.dp.toPx()
            val barWidth = ((size.width - gap * (n - 1)) / n).coerceAtLeast(1f)
            drawLine(line, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
            if (max <= 0L) return@Canvas
            days.forEachIndexed { i, d ->
                if (!d.amount.isPositive) return@forEachIndexed
                val h = size.height * (d.amount.paise.toFloat() / max.toFloat()) * reveal
                drawRoundRect(
                    color = if (d.date == highlight) strong else base,
                    topLeft = Offset(i * (barWidth + gap), size.height - h),
                    size = Size(barWidth, h),
                    cornerRadius = CornerRadius(barWidth.coerceAtMost(6.dp.toPx()) / 2),
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(days.firstOrNull()?.date?.dayOfMonth?.toString() ?: "", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(days.lastOrNull()?.date?.dayOfMonth?.toString() ?: "", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ----- previews -----

private val previewSlices = listOf(
    Slice(1, "Housing", Money.rupees(24_000), 48),
    Slice(2, "Food and groceries", Money.rupees(11_500), 23),
    Slice(3, "Transport", Money.rupees(6_000), 12),
    Slice(4, "Shopping", Money.rupees(4_800), 10),
    Slice(null, ReportEngine.OTHERS, Money.rupees(3_700), 7),
)

private val previewDays = (1..31).map { DayAmount(LocalDate.of(2026, 5, it), if (it % 4 == 0) Money.ZERO else Money.rupees((it * 37 % 900 + 50).toLong())) }

@Composable
private fun ChartsPreview(dark: Boolean) = ExpenseTrackerTheme(darkTheme = dark) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            val total = Money.rupees(50_000)
            DonutChart(previewSlices, donutDescription("Spending by group", previewSlices, total), Modifier.width(220.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Spent", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(total.format(showPaise = false), style = MaterialTheme.typography.titleLarge)
                }
            }
            Column {
                previewSlices.forEachIndexed { i, s -> LegendRow(sliceColor(s, i), s.label, s.amount, s.percent) }
            }
            SegmentedBar(
                listOf(
                    BarSegment("Needs", Money.rupees(34_000), AppTheme.colors.sliceColor(0)),
                    BarSegment("Wants", Money.rupees(16_000), AppTheme.colors.sliceColor(1)),
                ),
                description = "Needs 68 percent, wants 32 percent",
            )
            DailyBars(previewDays, "Spending by day", highlight = LocalDate.of(2026, 5, 22))
        }
    }
}

@Preview(name = "Charts dark", heightDp = 900) @Composable private fun ChartsDark() = ChartsPreview(dark = true)
@Preview(name = "Charts light", heightDp = 900) @Composable private fun ChartsLight() = ChartsPreview(dark = false)
@Preview(name = "Charts large font", heightDp = 1200, fontScale = 2f) @Composable private fun ChartsLarge() = ChartsPreview(dark = true)
