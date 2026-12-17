# Expense Entry: Design

## Architecture
MVVM with three layers, single Gradle module for now, packages under `com.souvikdutta.expensetracker`:

- `data`: Room database, DAOs, entities, repository implementations.
- `domain`: models, repository interfaces, use cases, and pure Kotlin logic (money, split calculation). No Android imports, so it is unit-testable.
- `ui`: Compose screens, ViewModels (state exposed as `StateFlow`), theme.
- `di`: Hilt modules.

## Money and time
- `Money` is a value class over `Long` paise. Parsing accepts up to 2 decimals. Formatting uses the `en-IN` locale grouping with the rupee symbol.
- Timestamps are stored as `occurredAtUtcMillis: Long` plus `zoneId: String`. The UI converts with `java.time` (desugaring enabled for API 24).

## Data model (Room)
| Entity | Fields |
|---|---|
| `CategoryGroup` | id, name, sortOrder, archived |
| `Category` | id, groupId, name, kind (NEED, WANT, SAVINGS), icon, archived |
| `Merchant` | id, name, isMixed, lastCategoryId, defaultSplitJson (nullable) |
| `PaymentMethod` | id, name, type, last4, lastUsedAt, archived (shared with the EMI feature) |
| `Expense` | id, totalPaise, occurredAtUtcMillis, zoneId, merchantId?, paymentMethodId?, note, needsReview, createdAt, updatedAt, deletedAt? |
| `ExpenseLine` | id, expenseId, categoryId, amountPaise (negative for discounts), label |
| `Tag` and `ExpenseTag` | many-to-many |

Every expense has at least one line. A non-split expense has exactly one line equal to the total. `deletedAt` supports undo. Indexes on `occurredAtUtcMillis`, `categoryId` and `merchantId`, since reports query by date range.

Invariant: sum of line amounts equals `totalPaise`, and `totalPaise > 0`. It is enforced in a domain use case, not only in the UI.

## Domain logic
- `SplitCalculator`: applies a percentage split to a total in paise, gives the rounding remainder to the largest line, and computes the remaining amount for a manual split.
- `ValidateExpense`: checks amount, line sum and future date confirmation.
- `SaveExpense`: writes the expense and lines in one transaction, updates the merchant's last category and, for mixed merchants with a split, its default split.
- `SeedCategories`: loads defaults from `categories.md` on first run (as a Kotlin list, versioned for future additions).
- Use cases for list, search and filter, delete and undo, and merchant suggestions.

## UI
- Add screen: custom numeric keypad, large amount display, category chips grouped by category group, merchant field with suggestions, a date and time chip (opens Material date and time pickers), payment method chip, a Split toggle that reveals editable lines with a remaining-amount indicator, note and tags. State is a single `AddExpenseUiState`.
- List screen: day-grouped list with daily totals, filters (tag, category, merchant, date range), swipe to delete with Snackbar Undo.
- Needs-review screen: lists unsplit mixed-merchant orders, and opens the split editor.
- Styling follows `design.md` in steering.

## Error handling
Validation errors appear as state on the field. Database failures show a Snackbar and keep the user's input.

## Testing
- Unit: `Money`, `SplitCalculator` (including paise remainders and discount lines), `ValidateExpense`.
- Room: DAO tests for transactions, soft delete and date-range queries.
- ViewModel: add flow, split flow, review list.
- Compose UI: add an expense end to end.
