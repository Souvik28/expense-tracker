# Month Dashboard: Tasks
Prerequisite: the income spec is complete (tasks 1 to 5), because the dashboard shows income.

- [x] 1. `DateRange`, `PeriodReport` and `ReportEngine` (totals, groups, kinds, days, merchants, percent, comparison, Others merge). JVM tests with exact-sum checks. _Requirements: 2.3, 2.4, 3.3, 3.5, 3.6, 4.1, 4.2, 5.1 to 5.3, 6.1, 6.2, 7.1 to 7.3_
- [x] 2. Chart colour tokens in the theme and `Charts.kt`: `DonutChart`, `SegmentedBar`, `DailyBars`, with animation, TalkBack descriptions and previews. _Requirements: Non-functional_
- [x] 3. `MonthDashboardViewModel` and `MonthDashboardUiState`, with Robolectric tests. _Requirements: 1.2, 1.3, 2.1 to 2.4, 3.2, 7.3_
- [x] 4. `MonthDashboardScreen`, the route, the Dashboard button on the home month card and a flow test. _Requirements: 1.1 to 1.3, 3.1, 3.4, 5.2, 6.1, 6.2_
- [ ] 5. Tap a top category to open the home list filtered to it. _Requirements: 6.3_
- [x] 6. `Forecaster` (trend, next months, month-end) with JVM tests. _Requirements: 9.2, 9.3, 9.5, 9.6, 9.7_
- [x] 7. Dashboard periods (Month, 3 months, 6 months) in the ViewModel, trend bars and forecasts, with Robolectric tests. _Requirements: 8.1 to 8.4, 9.1 to 9.3, 9.6_
- [x] 8. `TrendChart`, period switch, trend card with words and the estimate note, previews. _Requirements: 8.2, 9.1, 9.4, 9.5, 9.8, 9.9_
- [x] 9. Year view: 12-month period, 12 bars with short labels, trend over 12 months. Tests. _Requirements: 8.1, 9.1, 9.10_
Each task ends with a passing build and tests, and one Conventional Commit.
