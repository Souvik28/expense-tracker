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
- `CategorySeeder`: loads the defaults from `categories.md` (kept in code as `DefaultCategories`, versioned for future additions), the default mixed merchants and the UPI and Cash payment methods. It runs on every launch. Categories are inserted only when the table is empty. Mixed merchants and payment methods are inserted only when missing. Adding new defaults to existing installs (using `DefaultCategories.VERSION`) is left for a later migration.
- Use cases for list, search and filter, delete and undo, and merchant suggestions.

## UI
- Add screen: custom numeric keypad, large amount display, a category button that opens a bottom sheet of chips grouped by category group, merchant field with suggestions, a date and time chip (opens Material date and time pickers), payment method chip, a Split toggle that reveals editable lines with a remaining-amount indicator, note and tags. State is a single `AddExpenseUiState`.
- List screen: one month at a time with previous and next month buttons, day-grouped list with daily totals, filters (tag, category, merchant), swipe to delete with Snackbar Undo. Totals leave out Savings lines (investments). Custom date ranges come with the reporting engine in phase 3.
- Needs-review screen: lists unsplit mixed-merchant orders, and opens the split editor.
- Manage screen: categories (add, rename, move between groups, Need, Want or Savings mark, archive) and merchants (rename, mixed flag).
- Styling follows `design.md` in steering. Shared components live in `ui/components`: `AppCard`, `Keypad`, `CategoryPickerSheet`, the date and time pickers, and the motion helpers in `Motion.kt`.

## Category picker (requirement 7)
The pattern follows common money-tracker apps: suggestions inline, then search plus a group grid with drill-down. There is no long scrolling list.
- `domain/category/CategorySuggester`: a pure function. Input: active categories, the matched merchant (last category, usual split), usage stats and the default starter names. Output: up to 6 categories in the order of requirement 7.2.
- `domain/category/CategorySearch`: a pure function. Normalises to lowercase and matches the start of any word in the category or group name, plus synonyms from `DefaultCategories.synonyms` (keyed by category name). Results are ordered: exact name, name prefix, word prefix, synonym, then by name.
- Usage stats come from one DAO query over `expense_lines` joined to live expenses since a cut-off (90 days by `Clock`): `categoryId`, use count, last use. There is no schema change.
- `ui/components/CategoryIcons`: maps the default group names to Material icons (Apache-2.0, from `material-icons-extended`; R8 removes unused icons from release builds). Unknown groups get a generic icon.
- `CategorySuggestionRow` on the add screen: a wrapping row of `FilterChip`s with a check mark on the selected one, and a "More" chip.
- `CategoryPickerSheet`: a search field, then either search results or the browse view. Browse shows "Suggested" chips and a 3-column grid of group tiles (icon in a tinted circle, group name, category count). Tapping a tile switches the sheet to that group's categories as 48 dp rows with a check on the selected one and a back arrow. The switch animates with `AnimatedContent`, which snaps when animations are off.
- The split editor's line button opens the same sheet. Its suggestions come from the merchant's usual split, then the fee category.

## Motion and accessibility
- `Motion.kt` holds the motion tokens: enter 280 ms, counter 650 ms, 40 ms stagger, 0.96 press scale. `bouncyClickable` gives press feedback, `revealOnEnter` fades list items in, and `AnimatedAmountText` counts totals up. All three check the system animator scale and skip the animation when it is 0.
- Haptics on save, on delete and on keypad presses.
- TalkBack: the keypad keys, amount display and remove buttons have labels. The split toggle row is a single switch that includes its label. Each list row has a Delete accessibility action, because swipe is not available to screen reader users. `AnimatedAmountText` reads out the final amount, not the animating one.
- Text wraps instead of clipping at large font sizes. Touch targets are at least 48 dp.

## Backup
`allowBackup` is off, and the backup rules exclude the database, preferences and files, so financial data never goes to Google cloud backup. Encrypted export comes in phase 8.

## Error handling
Validation errors appear as state on the field. Database failures show a Snackbar and keep the user's input.

## Testing
- Unit (JVM): `Money`, `AmountInput`, `SplitCalculator` (paise remainders, fees and discount lines).
- Robolectric with an in-memory Room database: DAO queries, `CategorySeeder`, the use cases (`ValidateExpense`, `SaveExpense`, delete and undo, usual split) and `AddExpenseViewModel`.
- Instrumented (Hilt test runner, on an emulator): quick add, empty amount error, split balance, and delete through the accessibility action followed by undo.
- UI tests find controls by the tags in `ui/TestTags.kt`, not by visible text, so design changes do not break them.
