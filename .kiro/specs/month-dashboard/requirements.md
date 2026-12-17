# Month Dashboard: Requirements

## Introduction
When the user opens a month, they see where the money went as a dashboard: a donut by category, needs versus wants, spending by day, top categories and merchants, and a comparison with the previous month. This is the first use of the period reporting engine, which takes any date range so that 3 month, 6 month, year, financial year and custom reports can reuse it later. All data stays on the device. Currency is INR.

## Requirements

### 1. Open the dashboard
**User story:** As a user, I want to open a month and see its split at a glance.

Acceptance criteria
1. WHEN the user taps Dashboard on the month card of the home screen THEN the system SHALL open the dashboard for the selected month.
2. WHEN the user taps the previous or next month arrow on the dashboard THEN the system SHALL show that month, and SHALL NOT go beyond the current month.
3. WHEN the month has no expenses and no income THEN the system SHALL show an empty state instead of empty charts.

### 2. Month summary
Acceptance criteria
1. The system SHALL show total spent as the hero number, counting up when it appears.
2. The system SHALL show total income, and what is left (income minus spent).
3. The system SHALL show the change in spending against the previous month as an amount and a percentage, in words ("₹2,400 more than last month"). IF the previous month had no spending THEN the system SHALL say there is nothing to compare.
4. The system SHALL show the amount invested (savings categories) separately and SHALL NOT count it as spent.

### 3. Split by category
Acceptance criteria
1. The system SHALL show a donut chart of spending, with the total in the centre.
2. The user SHALL be able to switch the donut between category groups and categories.
3. The donut SHALL show at most 6 slices and merge the rest into "Others".
4. Beside the donut the system SHALL list each slice with its name, amount and percentage, so that meaning is never carried by colour alone.
5. The system SHALL compute each category's spending from split lines, so a split order counts toward every category it contains.
6. Percentages SHALL be whole numbers computed with integer arithmetic.

### 4. Needs and wants
Acceptance criteria
1. The system SHALL show spending on Needs and on Wants as a segmented bar with amounts and percentages.
2. Categories marked as savings SHALL appear as a separate "Invested" segment and SHALL NOT be part of spending.

### 5. Spending by day
Acceptance criteria
1. The system SHALL show a bar chart with one bar per day of the month.
2. The system SHALL name the highest-spending day and its amount.
3. Days with no spending SHALL show no bar.

### 6. Top categories and merchants
Acceptance criteria
1. The system SHALL list the top 5 categories with amount, share and change against the previous month.
2. The system SHALL list the top 5 merchants by spending.
3. WHEN the user taps a category row THEN the system SHALL open the expense list for that month filtered to that category.

### 7. Reporting engine
Acceptance criteria
1. The system SHALL compute every figure above from one engine that takes a half-open date range (start inclusive, end exclusive) and a time zone.
2. Totals by category, by group, by kind, by day and by merchant SHALL each add up exactly to the spending total, in tests.
3. Deleted expenses and deleted income SHALL NOT be counted.

## Non-functional
- Charts are drawn with Compose Canvas, with no new library.
- Chart colours come from theme tokens, and meet 3:1 contrast against the card surface. Adjacent slices have a gap.
- Charts reveal with a short animation (200 to 350 ms for the reveal of each element, up to about 650 ms for the whole chart) and skip it when system animations are off.
- Every chart has a TalkBack description that reads the same facts as the legend.
- Works at 200% font scale and in dark and light themes.
