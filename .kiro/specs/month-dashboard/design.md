# Month Dashboard: Design

## Reporting engine (`domain/report`)
```kotlin
data class DateRange(val from: Instant, val to: Instant)          // half-open
fun YearMonth.toRange(zone: ZoneId): DateRange

data class Slice(val id: Long?, val label: String, val amount: Money, val percent: Int)
data class DayAmount(val date: LocalDate, val amount: Money)
data class PeriodReport(
    val range: DateRange,
    val spent: Money, val income: Money, val invested: Money,
    val byCategory: List<Slice>, val byGroup: List<Slice>,
    val need: Money, val want: Money,
    val daily: List<DayAmount>,            // one entry per day in the range
    val byMerchant: List<Slice>,           // includes a "No merchant" bucket so it adds up to spent
    val expenseCount: Int,
) { val left get() = income - spent; fun topMerchants(max: Int): List<Slice>; val highestDay: DayAmount? }

object ReportEngine {
    fun build(range, zone, expenses, incomes, categories, groups): PeriodReport
    fun percent(part: Money, whole: Money): Int      // half up, integer maths, 0 when whole is zero
    fun comparison(current: Money, previous: Money): Comparison   // Same, NoBaseline, Up(amount, percent), Down(amount, percent)
    fun topWithOthers(slices: List<Slice>, max: Int): List<Slice> // merges the tail into "Others"
}
```
- Inputs are domain models already loaded by the repositories. The engine does no I/O, so it is covered by JVM tests.
- A line counts as spending when its category kind is not SAVINGS. SAVINGS lines add to `invested`.
- Category and group totals use line amounts. Discount lines are negative and reduce their category.
- `need` and `want` come from the category kind. `spent == need + want`.
- Days are bucketed in the report zone with `occurredAt.atZone(zone).toLocalDate()`.
- Percentages: `(part * 100 + whole / 2) / whole` with `Long` maths. Because of rounding the shown percentages can differ from 100 by 1 or 2. This is acceptable and noted in the spec.

## Data access
`MonthDashboardViewModel` combines `ExpenseRepository.observe(filter)` for the month and for the previous month, `IncomeRepository.observe(range)`, and the category repositories. It builds two `PeriodReport`s and exposes `MonthDashboardUiState`.

## UI (`ui/dashboard`)
- Route `dashboard?month={yyyy-MM}`. `HOME` navigates to it from a Dashboard button on the month card. `MainActivity` wires it.
- `MonthDashboardScreen`: header with month arrows, then cards in a `LazyColumn`:
  1. Summary card: hero `AnimatedAmountText`, income, left, comparison sentence, invested.
  2. Donut card: `DonutChart` plus legend rows, and a Groups or Categories toggle.
  3. Needs and wants card: `SegmentedBar` plus two rows.
  4. Daily card: `DailyBars` and a "Highest day" line.
  5. Top categories card (tap opens the filtered list) and top merchants card.
- Charts live in `ui/dashboard/Charts.kt` and take plain data, so they have previews and no ViewModel dependency.
- Palette: `AppColors.chart` is a list of 6 slice colours plus `chartOthers`, defined for dark and light in `Color.kt`.
- Motion: sweep for the donut, grow for the bars, both driven by one `Animatable` progress value, skipped when `rememberReduceMotion()` is true.
- Accessibility: each chart has `semantics { contentDescription = ... }` built from the same slices as the legend; legend rows are text.
- Tapping a top category row sets the home category filter. The home ViewModel takes an optional initial category and month from the route arguments `category` and `month`.

## Testing
- JVM: `ReportEngineTest` (sums, savings excluded, split lines, discounts, days, percent rounding, comparison cases, Others merge, deleted data not counted by the caller, empty month).
- Robolectric: `MonthDashboardViewModelTest` over an in-memory database.
- Previews: each chart in dark, light and font scale 2.
