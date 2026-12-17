# Income: Design

## Data
New table `incomes`, database version 3 with an automatic migration (a new table only).

| Column | Type | Notes |
|---|---|---|
| id | Long PK | auto |
| amountPaise | Long | greater than zero |
| source | `IncomeSource` enum | stored by name |
| occurredAtUtcMillis | Long | indexed |
| zoneId | String | IANA ID |
| note | String | up to 200 characters |
| createdAt, updatedAt | Long | |
| deletedAt | Long? | soft delete, for Undo |

`IncomeSource`: SALARY, BUSINESS, INTEREST, RENT_RECEIVED, REFUND, GIFT, OTHER. The enum lives beside `CategoryKind`. User-defined sources are not needed yet.

## Domain
- `Income(id, amount: Money, source, occurredAt, zoneId, note)` and `IncomeDraft`.
- `IncomeRepository`: `save`, `get`, `observe(from, to)`, `softDelete`, `restore`.
- Use cases: `SaveIncome` (validates amount and future date like `ValidateExpense`, defaults source to OTHER), `DeleteIncome`, `UndoDeleteIncome`.
- `DeleteExpense` and `UndoDeleteExpense` already exist and are reused for requirement 5.

## UI
- `AddIncomeScreen` and `AddIncomeViewModel`, route `income?incomeId={id}`. Reuses `Keypad`, `AmountInput`, `DatePickerDialogFor`, `TimePickerDialogFor`, `AppCard`.
- Source is a row of filter chips (wraps, 48 dp targets).
- `ExpenseListScreen` gets a two-tab switch (Expenses, Income). The FAB label follows the tab. The Income tab uses the same swipe, Undo, haptic and reveal behaviour as expenses.
- `AddExpenseScreen` gets a Delete action in the top bar when editing, with a confirmation dialog. `AddExpenseViewModel.onDelete()` calls `DeleteExpense`.
- The month card shows Spent as the hero number and two smaller rows: Income, and Left (or Over income).

## Totals
`MonthSummary(spent, income)`; `left = income - spent`. Spent uses the existing `spendingOf` rule that leaves out savings categories.
