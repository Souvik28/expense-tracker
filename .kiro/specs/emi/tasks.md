# EMI: Tasks

Prerequisite: the expense-entry spec is complete (build setup, theme, Money, Room database version 1, DI, navigation and the shared UI components).

Notes from the current code:
- `PaymentMethodType` already has CREDIT_CARD, DEBIT_CARD, UPI, CASH, BANK_LOAN, NBFC and OTHER. EMI only adds fields to `PaymentMethodEntity`.
- The database is at version 1 with an exported schema in `app/schemas/`. Task 3 must add a migration to version 2 and a migration test, not a destructive fallback.
- The EMI categories (Car EMI, Credit card EMI and so on) and "Bank charges and interest" are already seeded.
- Screens use `AppCard`, `bouncyClickable`, `revealOnEnter` and `AnimatedAmountText` from `ui/components`, and UI tests find controls through `ui/TestTags.kt`.

- [ ] 1. Implement `EmiCalculator` (EMI, tenure, principal and rate solving, `BigDecimal`, half-up rounding to paise). Unit tests against known loan examples and the zero-rate case. _Requirements: 2.2, Non-functional_
- [ ] 2. Implement `ScheduleGenerator` (installments, month-end due-day clamping, last installment clears the balance). Unit tests. _Requirements: 2.3_
- [ ] 3. Extend `PaymentMethod` with `creditLimitPaise`, `billingDay`, `dueDay` and add `EmiPurchase`, `EmiPlan`, `EmiInstallment` entities and DAOs. Add `sourceInstallmentId` and `sourcePlanId` to `Expense`. Write the Room migration and DAO tests. _Requirements: 1.1, 1.2, 2.1, 3.1_
- [ ] 4. Implement the payment source repository and use cases: add, edit, archive (history kept). Unit tests. _Requirements: 1.1, 1.2, 1.3_
- [ ] 5. Implement `CreateEmiPlan` (saves the plan with fees and down payment, generates installments in one transaction) and `EditEmiPlan` (regenerates only pending installments). Unit tests, including that paid installments stay unchanged. _Requirements: 2.1, 2.3, 2.4, 2.5_
- [ ] 6. Implement `CreateSplitPurchase` with sum validation across linked plans. Unit tests. _Requirements: 5.3, 5.4_
- [ ] 7. Implement `MarkInstallmentPaid` and `UndoInstallmentPaid`, including the late fee line, plan completion, and the rule that a financed purchase is never counted as an expense. Unit tests that each paid installment creates exactly one expense and undo removes it. _Requirements: 3.2, 3.3, 3.4, 3.5, 7.2_
- [ ] 8. Implement `ForecloseEmiPlan`. Unit tests. _Requirements: 7.1_
- [ ] 9. Implement dashboard queries and use cases: per-source totals, remaining balance, payoff date, next 12 months, used credit limit, plan end and freed-up cash. Room and unit tests. _Requirements: 5.1, 5.2, 5.5, 6.3_
- [ ] 10. Implement the EMI burden calculation and the editable threshold in DataStore. Unit tests, including the no-income case. _Requirements: 6.1, 6.2_
- [ ] 11. Build the cards and lenders screens: list, add, edit, archive. Compose tests. _Requirements: 1.1, 1.2, 1.3_
- [ ] 12. Build the plan editor: four-field calculator, no-cost toggle, fees and down payment, and "Add another card" for split purchases. ViewModel tests. _Requirements: 2.1, 2.2, 2.4, 5.3, 5.4_
- [ ] 13. Build the plan detail screen: schedule with status chips, mark paid with late fee, undo, skip, foreclose. ViewModel and Compose tests. _Requirements: 3.1, 3.2, 3.4, 3.5, 7.1, 7.2_
- [ ] 14. Build the EMI dashboard: per-card cards, limit usage, 12-month chart, burden indicator and warning. Compose tests and previews in dark, light and large font. _Requirements: 5.1, 5.2, 5.5, 6.1, 6.2, 6.3_
- [ ] 15. Implement `EmiReminderWorker` with a daily schedule, the notification channel and the "Mark paid" action. Add the Android 13 permission flow and the in-app banner for denied permission. Worker tests with a test clock. _Requirements: 4.1, 4.2, 4.3_
- [ ] 16. Add paid-EMI totals and per-source breakdown to the reporting engine for the 1, 3, 6-month and yearly reports. Unit tests. _Requirements: 8.1_
- [ ] 17. Add EMI to the navigation graph and home screen (upcoming EMIs card). Run a Compose UI test that creates a plan, marks an installment paid, and checks the expense appears in the list.
- [ ] 18. Verify on API 24 and the latest API (emulator), update the README, and commit.

Each task ends with a passing build and tests, and one Conventional Commit.
