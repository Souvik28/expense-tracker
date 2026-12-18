# Architecture

This document describes how the Expense Tracker app is built: its layers, data model, main flows and the rules every change has to follow. It covers the code as it is today. Planned work is listed at the end.

For what the app does, see the [README](../README.md). For the reasoning behind each feature, see the specs in `.kiro/specs/<feature>/`.

## Goals and constraints

The architecture follows from a few product decisions in `.kiro/steering/`:

| Constraint | Consequence in the code |
|---|---|
| Single user, offline, India only | No backend, no accounts, no sync. One Room database on the device is the only source of truth. |
| Data never leaves the phone | No analytics, ads or crash reporting SDKs. `allowBackup="false"`. The only network call downloads an invoice from a link the user shares, and only from allowlisted HTTPS hosts. |
| INR, exact amounts | Money is a `Long` count of paise wrapped in `Money`. Floating point is never used for amounts. |
| Correct dates across time zones | Instants are stored as UTC epoch millis plus the IANA zone ID. Report periods are half-open ranges. |
| Fast manual entry | Amount, category, save in 3 taps or fewer. The add screen opens with the keypad ready and date and time set to now. |
| Android 7.0 and later | `minSdk` 24 with core library desugaring, so `java.time` works everywhere. |
| Public repository | No keys, keystores or `local.properties` in Git. Only Apache-2.0 or MIT libraries. |

## Layers

The app is one Gradle module (`:app`) with three layers in separate packages. Dependencies point inwards: `ui` depends on `domain`, `data` implements interfaces from `domain`.

```mermaid
flowchart TD
    subgraph ui["ui (Jetpack Compose)"]
        Screens["Screens"] --> VMs["ViewModels (StateFlow of UiState)"]
    end
    subgraph domain["domain (plain Kotlin)"]
        UseCases["Use cases"]
        Engine["ReportEngine, SplitCalculator, InvoiceParser, ItemCategorizer"]
        Models["Models and Money"]
        RepoIf["Repository interfaces"]
    end
    subgraph data["data (Android)"]
        RepoImpl["Repository implementations"]
        Room[("Room database")]
        Store[("DataStore settings")]
        Files["Invoice reader and folder (SAF, PdfBox)"]
    end
    VMs --> UseCases
    VMs --> Engine
    VMs --> RepoIf
    UseCases --> RepoIf
    UseCases --> Engine
    RepoImpl -. implements .-> RepoIf
    RepoImpl --> Room
    VMs --> Files
    Files --> Store
```

- **ui**: Compose screens and ViewModels. A ViewModel exposes one `UiState` data class as a `StateFlow`, and screens collect it with `collectAsStateWithLifecycle()`. Screens never touch DAOs.
- **domain**: business rules with no Android imports except a few shared enums (`CategoryKind`, `IncomeSource`, `PaymentMethodType`) that live beside the entities. Almost all of it runs in plain JVM tests.
- **data**: Room entities, DAOs, repository implementations, mappers between entities and domain models, seed data and the invoice file readers.

Dependency injection uses Hilt. `di/AppModule.kt` provides the database, the DAOs, DataStore and a UTC `Clock`, and binds each repository interface to its implementation.

## Package map

```
com.souvikdutta.expensetracker
├── ExpenseTrackerApp.kt        Hilt application, seeds default data on first launch
├── MainActivity.kt             Single activity, edge to edge, receives shared invoices
├── di/AppModule.kt             Database, DAOs, DataStore, Clock, repository bindings
├── domain/
│   ├── money/                  Money (paise), AmountInput (keypad editing rules)
│   ├── model/                  Expense, ExpenseDraft, Income, IncomeDraft, Category, Merchant ...
│   ├── split/                  SplitCalculator, SplitLine, SplitShare
│   ├── category/               Category suggestions and search with Indian synonyms
│   ├── invoice/                InvoiceParser, ItemCategorizer, ItemKeywords, BuildImportDraft
│   ├── report/                 ReportEngine, DateRange, PeriodReport, Slice, Comparison
│   ├── repository/             Repository interfaces
│   └── usecase/                SaveExpense, DeleteExpense, SaveIncome, DeleteIncome, invoice use cases ...
├── data/
│   ├── db/                     Entities, DAOs, AppDatabase (version 3)
│   ├── repo/                   Repository implementations and mappers
│   ├── seed/                   DefaultCategories, CategorySeeder
│   └── invoice/                InvoiceReader (PdfBox), InvoiceFolder (SAF), InvoiceSources (link allowlist)
└── ui/
    ├── theme/                  Colours, typography (Inter), shapes, AppColors (semantic and chart colours)
    ├── components/             AppCard, Keypad, CategoryPicker, DateTime, Motion, SegmentedColors
    ├── navigation/             Routes and AppNavHost
    ├── home/                   Month list with Expenses and Income tabs
    ├── add/                    Add and edit expense, split editor
    ├── income/                 Add and edit income
    ├── dashboard/              Month dashboard and Canvas charts
    ├── review/                 Needs review list
    ├── manage/                 Categories and merchants
    ├── invoice/                Invoice import and review
    └── TestTags.kt             Stable tags for UI tests
```

## Data model

```mermaid
erDiagram
    category_groups ||--o{ categories : contains
    categories ||--o{ expense_lines : "classifies"
    expenses ||--|{ expense_lines : "split into"
    merchants |o--o{ expenses : "sold"
    payment_methods |o--o{ expenses : "paid with"
    expenses ||--o{ expense_tags : has
    tags ||--o{ expense_tags : labels
    categories ||--o{ item_rules : "learned for"
    expenses |o--o{ imported_invoices : "created from"
    incomes
```

| Table | Purpose | Notes |
|---|---|---|
| `category_groups`, `categories` | Groups such as Housing and utilities, and categories such as House rent | Each category is NEED, WANT or SAVINGS. Archived rather than deleted, so old expenses keep their names. |
| `expenses` | One payment | `totalPaise`, `occurredAtUtcMillis`, `zoneId`, optional merchant and payment method, `needsReview`, `deletedAt` for soft delete. |
| `expense_lines` | The split of an expense across categories | Every expense has at least one line. Lines add up exactly to the total. Discounts are negative lines. |
| `merchants` | Shops and apps | `isMixed` (Blinkit, Zepto ...), last category and the usual split as JSON basis points. |
| `payment_methods` | UPI, cash, cards | Seeded with UPI and Cash. |
| `tags`, `expense_tags` | Free tags such as #impulse | Many to many. |
| `item_rules` | Categories the user taught for invoice item names | Version 2. |
| `imported_invoices` | Invoice keys already imported | Version 2. Stops the same invoice being imported twice while its expense exists. |
| `incomes` | Money received | Version 3. `amountPaise`, `source`, `occurredAtUtcMillis`, `zoneId`, `deletedAt`. |

**Deleting** is a soft delete. `deletedAt` is set, every query filters `deletedAt IS NULL`, and Undo clears it again. Nothing is removed from the database by the delete or swipe actions.

**Migrations**: every schema change bumps the version, exports the schema to `app/schemas/`, and ships with a migration test (`MigrationTest`) that builds the old schema, inserts data and opens it with the current database. Destructive fallback is never used.

| Version | Change |
|---|---|
| 1 | Expenses, lines, categories, merchants, payment methods, tags |
| 2 | `item_rules` and `imported_invoices` (smart split) |
| 3 | `incomes` |

## Money and time

These rules are enforced in review and covered by tests. The full checklist is in `.kiro/skills/money-time-rules/SKILL.md`.

- `Money` is a value class over `Long` paise. `+` and `-` use `Math.addExact` and `Math.subtractExact`, so overflow fails loudly.
- Input is parsed with `Money.parse` and edited with `AmountInput.press`. Both reject more than 2 decimals. The keypad accepts expressions (+ âˆ’ Ã— Ã·); `AmountInput.evaluate` works them out with `BigDecimal` and rounds half up to paise.
- Display uses `Money.format()`, which gives Indian grouping with the rupee sign, for example ₹1,23,456.00.
- Splitting a total (`SplitCalculator`) floors each share and gives the leftover paise to the largest share, so lines always add up exactly.
- Percentages in reports use integer arithmetic and round half up. Each share is rounded on its own, so a breakdown can add up to 99% or 101%.
- "Now" always comes from the injected `Clock`, so tests fix the time.
- Ranges are half-open: start inclusive, end exclusive. A month is `YearMonth.toRange(zone)`, from the first instant of the month to the first instant of the next one.
- A date more than 2 minutes in the future needs confirmation before saving.

## Main flows

### Saving an expense

```mermaid
sequenceDiagram
    participant S as AddExpenseScreen
    participant VM as AddExpenseViewModel
    participant UC as SaveExpense
    participant R as Repositories
    participant DB as Room
    S->>VM: keypad keys, category, Save
    VM->>UC: ExpenseDraft
    UC->>UC: ValidateExpense (amount, lines add up, future date)
    UC->>R: find or create merchant
    UC->>R: save ExpenseRecord
    R->>DB: insert expense, lines and tags in one transaction
    UC->>R: remember merchant category or usual split, touch payment method
    UC-->>VM: Saved(id) or Invalid(errors)
    VM-->>S: UiState(saved = true) closes the screen
    DB-->>S: the home list updates through its Flow
```

Lists are reactive. DAOs return `Flow`, repositories map entities to domain models, and ViewModels `combine` the flows they need. After a save or delete, every open screen updates without manual refresh.

A merchant marked as mixed with a single line goes to the Needs review list. Splitting it later clears the flag and saves the split as the merchant's usual split.

### Deleting a wrong entry

Expenses and income share the same behaviour:

1. Swipe a row left, or press and hold it and confirm, or open it and tap **Delete this expense** (or **Delete this income**) and confirm. TalkBack users get a Delete accessibility action on each row.
2. The use case (`DeleteExpense` or `DeleteIncome`) sets `deletedAt` using the `Clock`.
3. From the list, a snackbar offers Undo, which calls `UndoDeleteExpense` or `UndoDeleteIncome`.

### Reports and the month dashboard

All figures come from `ReportEngine.build(range, zone, expenses, incomes, categories, groups)`. It is a pure function over data that the repositories already loaded, so the 3-month, 6-month, calendar year, financial year and custom reports can reuse it with a different `DateRange`.

```mermaid
flowchart LR
    E["expenses in range"] --> B["ReportEngine.build"]
    I["incomes in range"] --> B
    C["categories and groups"] --> B
    B --> P["PeriodReport"]
    P --> T["spent, income, invested, left"]
    P --> K["byCategory, byGroup, byMerchant"]
    P --> N["need and want"]
    P --> D["daily, one entry per day"]
```

- A line counts as spending unless its category kind is SAVINGS. Savings lines go to `invested` instead.
- `Forecaster` adds trends and forecasts: a least-squares line through the last full months (at least 3), the next months on that line, and a month-end estimate from what was spent after today's date in the 3 months before. It uses `BigDecimal` and rounds half up to paise.
- `byCategory`, `byGroup`, `byMerchant`, `need + want` and `daily` each add up exactly to `spent`. Tests check this.
- `MonthDashboardViewModel` builds a report for the month and one for the previous month, then derives the comparison, the donut slices (at most 6, the rest merged into Others) and the top categories and merchants.
- The home screen month card uses the same spending rule (`spendingOf`), and adds income and what is left.

### Invoice import

```mermaid
flowchart LR
    Share["Share link or PDF, pick a file, or invoices folder"] --> Read["InvoiceReader: PdfBox text extraction on device"]
    Link["Shared link"] --> Check["InvoiceSources: HTTPS and allowlisted host only"] --> Read
    Read --> Parse["InvoiceParser: Instamart, Blinkit, Amazon, Flipkart, Nykaa, Myntra layouts"]
    Parse --> Cat["ItemCategorizer: learned rules, then keywords"]
    Cat --> Draft["BuildImportDraft: lines that add up to the paid total"]
    Draft --> Review["ImportScreen: user reviews and corrects"]
    Review --> Save["Save expense, learn corrections, record invoice key"]
```

The invoices folder is chosen through the Storage Access Framework, so the app needs no storage permission. Its URI is kept in DataStore. Files in the folder are deleted after they are saved as expenses.

## UI

- **Navigation**: one activity with Navigation Compose. Routes are in `ui/navigation/AppNavHost.kt`: `home`, `add?expenseId=`, `income?incomeId=`, `dashboard?month=yyyy-MM`, `review`, `manage`, `import`. Transitions are short fades and slides (260 ms).
- **Theme**: Material 3 customised through one theme. Colours, type and shapes live in `ui/theme`. Screens use `MaterialTheme` and `AppTheme.colors` (positive, caution, negative, chart colours), never raw colours. Dark and light themes are both supported, and dynamic colour is off so the brand look stays the same.
- **Charts**: drawn with Compose `Canvas` in `ui/dashboard/Charts.kt` (`DonutChart`, `SegmentedBar`, `DailyBars`). Chart colours have at least 3:1 contrast against the card, which a unit test checks. Every chart has a TalkBack description built from the same data as its legend.
- **Motion**: `ui/components/Motion.kt` holds the tokens and helpers: `bouncyClickable` (springy press, with optional long-press), `revealOnEnter` (staggered list entry), `AnimatedAmountText` (counting totals with integer maths). All of them skip animation when the system animator scale is 0.
- **Accessibility**: 48 dp touch targets, content descriptions on icons, text that wraps at 200% font size, and meaning carried by words as well as colour (for example "Over income" and "₹2,400 more than last month").

## Security and privacy

- No accounts, no server and no analytics. All data stays in the app's private storage.
- `android:allowBackup="false"`, with backup and data extraction rules that exclude the database, so financial data does not go to cloud backups.
- `INTERNET` is used only to download a shared invoice. Links must be HTTPS and from an allowlisted host. Cleartext traffic is disabled.
- Secrets, keystores, `local.properties` and `google-services.json` are ignored by Git.
- The privacy policy, terms and open-source licences ship in `assets/legal` and are shown under Manage, then Privacy and legal. `PrivacyGuardTest` fails the build if the manifest, backup rules or dependencies stop matching the policy. See `docs/PLAY_STORE.md`.
- Database encryption, app lock and encrypted export are planned (phase 8) and not built yet.

## Testing

| Level | Where | What it covers |
|---|---|---|
| JVM unit tests | `app/src/test/.../domain` | Money, keypad input, split maths, invoice parsing and categorising, report engine |
| Robolectric with in-memory Room | `app/src/test/.../data`, `.../ui` | DAOs, migrations, repositories, use cases, ViewModels over real repositories |
| Instrumented Compose tests | `app/src/androidTest` | User flows on a device: quick add, split balance, category search, delete by swipe action, press and hold and the Delete button, income add and delete, invoice import |

UI tests find controls by `ui/TestTags.kt`, so changes to wording or styling do not break them. Commands and known problems are in `.kiro/skills/android-build-test/SKILL.md`.

## How work is organised

Each feature has a spec in `.kiro/specs/<feature>/`: `requirements.md` (user stories with EARS acceptance criteria), `design.md` and `tasks.md`. Tasks are done in order, with tests, and each task is one Conventional Commit (`feat:`, `fix:`, `docs:`, `test:`, `chore:`).

| Spec | Status |
|---|---|
| `expense-entry` | Done |
| `smart-split` (invoice import) | Done |
| `income` | Done |
| `month-dashboard` | Done except task 5 (tap a top category to open the filtered list). Includes 3, 6 and 12 month periods, trend and forecast. |
| `play-store` | Icon, legal pages and privacy guards done. Name, trademark search and policy hosting are for the owner. |
| `emi` | Spec written, not built |

## Known gaps and next steps

- Reports for the calendar year, financial year and custom ranges. The engine already takes any range; the dashboard offers 1, 3, 6 and 12 months today.
- Budgets and the budget ring on the home screen.
- EMI plans and reminders (WorkManager).
- Recurring entries and the rule-based suggestion engine.
- Export to CSV or XLSX and sharing summaries.
- App lock, encrypted database and encrypted backup.
- Baseline Profiles and screenshot tests.
