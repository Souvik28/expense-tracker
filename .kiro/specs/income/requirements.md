# Income: Requirements

## Introduction
Record money coming in (salary, freelance, interest and so on) next to expenses, so the app can show income, spending and what is left for a month. Also lets the user delete an old expense from its edit screen. All data stays on the device. Currency is INR.

## Requirements

### 1. Add income
**User story:** As a user, I want to record income in a few taps so that I can see how much I earned.

Acceptance criteria
1. WHEN the user taps Add income THEN the system SHALL show an amount field, an income source, a date and time, and a note, with the amount focused and the numeric keypad visible.
2. WHEN the user enters an amount, picks a source and taps Save THEN the system SHALL store the income with the current date and time unless the user changed them.
3. IF the amount is empty, zero or negative THEN the system SHALL block saving and show an error on the amount field.
4. IF no source is chosen THEN the system SHALL use "Other income".
5. The system SHALL provide these sources: Salary, Business or freelance, Interest and dividends, Rent received, Refund or cashback, Gift, Other income.
6. The system SHALL store the amount as integer paise and the time as UTC epoch millis with the time zone ID.
7. IF the date is more than 2 minutes in the future THEN the system SHALL ask for confirmation before saving.

### 2. Edit and delete income
**User story:** As a user, I want to fix or remove an income entry so that my records stay correct.

Acceptance criteria
1. WHEN the user taps an income entry THEN the system SHALL open it for editing with the saved values.
2. WHEN the user swipes an income entry away THEN the system SHALL remove it from the list and offer Undo for a short time.
3. WHEN the user taps Undo THEN the system SHALL restore the entry with its original values.
4. WHEN the user edits an income entry THEN the system SHALL offer a Delete action that asks for confirmation.
5. The system SHALL give swipe-delete an equivalent accessibility action.

### 3. Income list
**User story:** As a user, I want to see my income for a month so that I can check it against my bank.

Acceptance criteria
1. The home screen SHALL offer an Expenses tab and an Income tab for the selected month.
2. WHEN the Income tab is shown THEN the system SHALL list the month's income newest first, grouped by day, with source, time, note and amount.
3. WHEN the Income tab is shown THEN the primary button SHALL read Add income.
4. WHEN no income exists for the month THEN the system SHALL show an empty state that says how to add one.

### 4. Month summary
**User story:** As a user, I want income, spending and what is left in one place so that I know how the month went.

Acceptance criteria
1. The month card SHALL show total spent, total income and the difference (income minus spent).
2. IF spent is more than income THEN the difference SHALL be shown as a negative amount with the words "over income", not by colour alone.
3. Income SHALL NOT be counted as an expense, and investments (savings categories) SHALL NOT be counted as spending.

### 5. Delete an old expense
**User story:** As a user, I want to delete an old expense I entered by mistake, even from a past month.

Acceptance criteria
1. WHEN the user edits an existing expense THEN the system SHALL show a Delete action.
2. WHEN the user taps Delete THEN the system SHALL ask for confirmation, and on confirm remove the expense and close the screen.
3. WHEN an expense is deleted THEN the system SHALL keep it recoverable (soft delete) so reports no longer count it.
4. The user SHALL be able to reach any past month with the month arrows to find an old entry.
5. WHEN the user presses and holds an expense or income row THEN the system SHALL ask for confirmation and, on confirm, delete it and offer Undo.
6. The edit screens SHALL show a labelled "Delete this expense" or "Delete this income" button, not only an icon.
7. The lists SHALL show a short tip that entries can be deleted by swiping left or pressing and holding.

## Non-functional
- Same look, motion, haptics and accessibility rules as expense entry.
- Database changes ship with a tested migration. No destructive fallback.
