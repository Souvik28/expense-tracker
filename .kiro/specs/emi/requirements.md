# EMI: Requirements

## Introduction
Track EMIs and loans, including EMIs spread across several cards or lenders. Examples: a car loan of ₹18,000 a month for 3 years, an HDFC credit card EMI of about ₹12,000 a month for 6 months, and another card EMI of ₹3,000 a month for 3 months. All data is local and in INR.

## Requirements

### 1. Cards and lenders
**User story:** As a user, I want to register my cards and lenders so that I see EMIs per card.

Acceptance criteria
1. The user SHALL be able to add, edit and archive a payment source with a name, type (credit card, debit card, bank loan, NBFC, other), last four digits, billing day and due day.
2. The user MAY set a credit limit for a card.
3. Archiving a source SHALL keep its EMIs and history.

### 2. EMI plans
**User story:** As a user, I want to record an EMI plan so that each monthly installment is tracked.

Acceptance criteria
1. The user SHALL be able to create a plan with: name, category (default Car EMI, Home loan EMI, Credit card EMI and so on), payment source, principal or purchase amount, interest rate (0 for no-cost EMI), tenure in months, EMI amount, first installment date and due day.
2. WHEN the user enters any three of principal, rate, tenure and EMI amount THEN the system SHALL calculate the fourth. The user MAY override the EMI amount with the one in the lender's statement.
3. WHEN a plan is saved THEN the system SHALL generate all installments with due dates.
4. The user MAY record processing fees, GST and a down payment as part of the plan.
5. The user SHALL be able to edit the plan. Edits to the EMI amount or tenure SHALL apply to unpaid installments only.

### 3. Installments
Acceptance criteria
1. Each installment SHALL have a status: Upcoming, Due, Paid or Skipped.
2. WHEN the user marks an installment Paid THEN the system SHALL record the paid date and time, and the amount actually paid, and SHALL create one expense in the plan's category, linked to the installment.
3. The original purchase SHALL NOT be counted as an expense when it is financed by an EMI. Only installments are counted.
4. WHEN the user undoes a paid installment THEN the system SHALL remove its linked expense.
5. IF a payment is late THEN the system SHALL allow a late fee line.

### 4. Reminders
Acceptance criteria
1. The system SHALL send a notification a chosen number of days before each due date, default 3 days, and again on the due date.
2. IF notification permission is denied on Android 13 and above THEN the system SHALL show due items in the app and explain how to enable notifications.
3. Reminders SHALL survive device reboot and work on Android 7.0 and above.

### 5. EMIs split across cards
**User story:** As a user, I want to see EMIs by card so that I know what each card needs every month.

Acceptance criteria
1. The EMI dashboard SHALL group active plans by payment source, and show for each source: total EMI due this month, number of active plans, remaining balance and the final payoff date.
2. The dashboard SHALL show the total EMI across all sources for the current month and the next 12 months.
3. WHEN the user creates a plan THEN the system SHALL allow splitting one purchase into several plans on different cards, each with its own amount, tenure and EMI amount. The split plans SHALL be linked as one purchase.
4. For linked plans, the sum of the plan principals SHALL equal the purchase amount.
5. IF a card has a credit limit THEN the system SHALL show used limit from active EMI principal balances.

### 6. Burden and insights
Acceptance criteria
1. The system SHALL show EMI as a percentage of monthly income.
2. IF EMI exceeds 40% of income THEN the system SHALL show a warning. The user MAY change the 40% threshold.
3. The system SHALL show a month-by-month schedule of EMI outgo for the next 12 months, and show when each plan ends and how much monthly cash that frees up.

### 7. Closing a plan
Acceptance criteria
1. The user SHALL be able to foreclose a plan with a foreclosure amount and fee. The system SHALL cancel the unpaid installments and record the payment as an expense in the plan's category.
2. WHEN all installments are Paid THEN the system SHALL mark the plan Completed and keep it in history.

### 8. Period reports
Acceptance criteria
1. The 1-month, 3-month, 6-month and yearly reports SHALL include total EMI paid and EMI per source.

## Non-functional
- Money is stored as integer paise. Interest calculations use a documented rounding rule, with unit tests against known loan examples.
- Works offline on API 24 and above.
