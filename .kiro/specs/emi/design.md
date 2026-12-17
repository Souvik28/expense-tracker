# EMI: Design

EMI is a feature module inside the Expense Tracker app. It shares the Room database, `Category`, `PaymentMethod`, `Expense` and `Money` types with the expense-entry feature. It depends on tasks 1 to 8 of expense-entry (build setup, Money, database, DI).

## Architecture
Same layering as the rest of the app, under `com.souvikdutta.expensetracker`:
- `domain/emi`: `EmiCalculator`, `ScheduleGenerator`, use cases, models. Pure Kotlin.
- `data/emi`: entities, DAOs, repositories.
- `ui/emi`: dashboard, plan editor, plan detail, card/lender management.
- `work/emi`: `EmiReminderWorker`, scheduling and notification helpers.

## Data model (Room)
`PaymentMethod` is shared with expense-entry and gains these fields: `creditLimitPaise?`, `billingDay?`, `dueDay?`. Types: CREDIT_CARD, DEBIT_CARD, BANK_LOAN, NBFC, OTHER.

| Entity | Fields |
|---|---|
| `EmiPurchase` | id, name, totalPaise, purchaseDate. Groups plans that finance one purchase (requirement 5.3). |
| `EmiPlan` | id, purchaseId?, name, categoryId, paymentMethodId, principalPaise, downPaymentPaise, processingFeePaise, gstPaise, annualRateBps (basis points, 0 for no-cost), tenureMonths, emiPaise, firstDueDate, dueDay, reminderDaysBefore, status (ACTIVE, COMPLETED, FORECLOSED), createdAt |
| `EmiInstallment` | id, planId, number, dueDate, emiPaise, principalPartPaise, interestPartPaise, status (PENDING, PAID, SKIPPED), paidAtUtcMillis?, paidZoneId?, paidAmountPaise?, lateFeePaise, expenseId? |

`Expense` gains a nullable `sourceInstallmentId`. An expense created from an installment points back to it, so undo can remove it (requirement 3.4). A foreclosure expense uses `sourcePlanId`.

Status "Due" is derived, not stored. An installment is Due when it is PENDING and its due date is today or earlier. Otherwise it is Upcoming (requirement 3.1).

Indexes: `EmiInstallment(planId)`, `EmiInstallment(dueDate, status)`.

## Calculation (`EmiCalculator`)
Reducing-balance method. With monthly rate `r = annualRate / 12` and `n` months:
- EMI: `P * r * (1+r)^n / ((1+r)^n - 1)`. If `r = 0`, EMI = `P / n`.
- Tenure from EMI: `n = -ln(1 - P*r/E) / ln(1+r)`, rounded up. It returns an error if `E <= P*r`.
- Principal from EMI: `E * ((1+r)^n - 1) / (r * (1+r)^n)`.
- Rate from EMI: solved by bisection on the monthly rate to a tolerance of 1e-9, with a limit of 100 iterations.
- Given any three of principal, rate, tenure, EMI, the fourth is computed (requirement 2.2). The user can override the EMI with the lender's figure, and the schedule then uses the entered EMI.

Rounding rule (documented in code and tests): each month's interest is rounded half-up to the paise. Principal part = EMI minus interest. The last installment is adjusted to clear the remaining balance exactly, so the schedule always ends at zero. Calculations use `BigDecimal`, and results are stored as paise `Long`.

## Schedule generation (`ScheduleGenerator`)
Creates `n` installments from `firstDueDate` and `dueDay`. When the due day does not exist in a month (for example 31 in April), it uses the last day of that month. Generated in one transaction with the plan (requirement 2.3).

Editing a plan regenerates only PENDING installments from the next unpaid one, using the remaining balance. PAID installments are never changed (requirement 2.5).

## Paying and undoing (requirement 3)
- `MarkInstallmentPaid(installmentId, paidAt, paidAmount, lateFee)`: in one transaction, sets the installment PAID and creates one `Expense` with one line for the paid amount in the plan's category. The late fee becomes a second line in the "Bank charges and interest" category. The expense uses the plan's payment method. If every installment is now PAID or SKIPPED, the plan becomes COMPLETED (requirement 7.2).
- `UndoInstallmentPaid`: soft-deletes the linked expense and sets the installment back to PENDING.
- Financed purchases are never entered as an expense. The plan screen explains this (requirement 3.3).

## Foreclosure (requirement 7.1)
`ForecloseEmiPlan(planId, amount, fee, paidAt)`: marks remaining PENDING installments SKIPPED, sets the plan FORECLOSED, and creates one expense in the plan's category for the amount and a fee line.

## Split across cards (requirement 5.3, 5.4)
The plan editor can add several plans under one `EmiPurchase`. A use case validates that the sum of plan principals (plus down payment where recorded) equals the purchase total, and blocks saving otherwise.

## Dashboard queries (requirement 5, 6)
- Per payment method: sum of PENDING EMIs due this month, count of ACTIVE plans, remaining principal (from the schedule), and the last due date.
- Next 12 months: sum of PENDING installments grouped by month.
- Used limit: sum of remaining principal on ACTIVE plans for the card, compared with `creditLimitPaise`.
- Burden: this month's EMI total divided by income for the month. The warning threshold (default 40%) lives in DataStore and is editable. When no income is entered, the app shows a prompt to add income instead of a percentage.
- Plan end and freed-up cash: from each plan's last installment date and EMI amount.

Reports (requirement 8): the reporting engine reads paid EMI expenses by category and payment method. EMI per source uses the expense's payment method.

## Reminders (requirement 4)
- A daily `PeriodicWorkRequest` (WorkManager) at about 9 AM checks PENDING installments. It posts a notification when the due date minus `reminderDaysBefore` equals today, and again on the due date.
- WorkManager keeps periodic work across reboots, and works on API 24 and above. Exact timing is not needed, so no exact-alarm permission is requested.
- On Android 13 and above, the app asks for `POST_NOTIFICATIONS` at a sensible moment (when the first plan is saved). If denied, the dashboard shows an "Enable notifications" banner and due items stay visible in the app.
- Notification channel "EMI reminders". Tapping a notification opens the installment, with a "Mark paid" action.

## UI
- EMI dashboard: hero number for this month's EMI total, then one card per payment source with that month's amount, active plans, remaining balance, payoff date, and a limit-usage bar. A 12-month bar chart sits below.
- Plan editor: the four-field calculator (enter any three), a toggle for no-cost EMI, optional fees and down payment, and "Add another card" to split a purchase.
- Plan detail: schedule list with status chips, a progress ring, and actions to mark paid, undo, skip and foreclose.
- Styling follows steering `design.md`.

## Testing
- Unit: `EmiCalculator` against known loan examples (for example ₹1,00,000 at 12% for 12 months gives an EMI of ₹8,884.88), zero-rate EMI, and the solve-for-each-field cases. `ScheduleGenerator` (month-end due days, last installment clears the balance, schedule sums).
- Use cases: mark paid creates exactly one expense, undo removes it, foreclosure, split-purchase sum validation, plan edit leaves PAID installments unchanged.
- Room: DAO and dashboard query tests.
- Worker: reminder timing with a test clock, and the permission-denied path.
- Compose UI: create a plan and mark an installment paid.
