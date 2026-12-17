# Month Dashboard: Tasks
Prerequisite: the income spec is complete (tasks 1 to 5), because the dashboard shows income.

- [x] 1. `DateRange`, `PeriodReport` and `ReportEngine` (totals, groups, kinds, days, merchants, percent, comparison, Others merge). JVM tests with exact-sum checks. _Requirements: 2.3, 2.4, 3.3, 3.5, 3.6, 4.1, 4.2, 5.1 to 5.3, 6.1, 6.2, 7.1 to 7.3_
- [ ] 2. Chart colour tokens in the theme and `Charts.kt`: `DonutChart`, `SegmentedBar`, `DailyBars`, with animation, TalkBack descriptions and previews. _Requirements: Non-functional_
- [ ] 3. `MonthDashboardViewModel` and `MonthDashboardUiState`, with Robolectric tests. _Requirements: 1.2, 1.3, 2.1 to 2.4, 3.2, 7.3_
- [ ] 4. `MonthDashboardScreen`, the route, the Dashboard button on the home month card and a flow test. _Requirements: 1.1 to 1.3, 3.1, 3.4, 5.2, 6.1, 6.2_
- [ ] 5. Tap a top category to open the home list filtered to it. _Requirements: 6.3_
Each task ends with a passing build and tests, and one Conventional Commit.
