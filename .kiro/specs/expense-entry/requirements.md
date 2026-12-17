# Expense Entry: Requirements

## Introduction
Fast manual entry of expenses with date and time, categories, merchants, payment method and split lines for mixed orders. All data is stored locally. Currency is INR.

## Requirements

### 1. Quick add
**User story:** As a user, I want to add an expense in a few taps so that I record it right after buying.

Acceptance criteria
1. WHEN the user opens the add screen THEN the system SHALL show amount, category, merchant, date and time, payment method and note fields, with the amount field focused.
2. WHEN the user enters an amount and selects a category and taps Save THEN the system SHALL store the expense with the current date and time and the last used payment method.
3. IF the amount is empty, zero or negative THEN the system SHALL block saving and show an error on the amount field.
4. The system SHALL accept amounts up to 2 decimal places and store them as integer paise.

### 2. Date and time
**User story:** As a user, I want to set the exact date and time so that back-dated entries are correct.

Acceptance criteria
1. WHEN an expense is created THEN the system SHALL default the timestamp to the current time in the device time zone.
2. WHEN the user edits the date or time THEN the system SHALL accept past and present values.
3. IF the user picks a future date THEN the system SHALL ask for confirmation before saving.
4. The system SHALL store the timestamp as UTC epoch millis together with the time zone ID, and display it in the user's zone.

### 3. Categories and merchants
**User story:** As a user, I want categories and merchants so that spending is grouped meaningfully.

Acceptance criteria
1. The system SHALL provide default categories: Groceries, Food delivery, Dining out, Snacks, Household, Transport, Bills, Health, Shopping, Entertainment, EMI, Other.
2. WHEN the user types a merchant name THEN the system SHALL suggest previously used merchants.
3. WHEN the user picks a merchant used before THEN the system SHALL preselect the category last used with that merchant.
4. The user SHALL be able to add, rename and archive categories. Archiving a category SHALL keep existing expenses linked to it.

### 4. Split lines
**User story:** As a user, I want to split one order across categories so that a Blinkit order is not one lump.

Acceptance criteria
1. WHEN the user enables Split THEN the system SHALL let them add lines, each with a category and amount.
2. IF the lines do not sum to the order total THEN the system SHALL show the remaining amount and block saving until it is zero, or let the user assign the remainder to one line.
3. WHEN an order is saved without a split and its merchant is flagged as mixed (for example Blinkit, Zepto, Instamart) THEN the system SHALL add it to the "Needs review" list.
4. WHEN the user splits an order from the review list THEN the system SHALL remove it from that list.
5. Reports SHALL count each split line under its own category and the order total once.

### 5. Edit, delete and list
Acceptance criteria
1. The system SHALL list expenses newest first, grouped by day, with the daily total.
2. WHEN the user deletes an expense THEN the system SHALL offer Undo for a few seconds.
3. WHEN the user edits an expense THEN the system SHALL keep its original creation time.

### 6. Tags
Acceptance criteria
1. The user MAY add tags such as #impulse, #needed and #treat to an expense.
2. The system SHALL allow filtering the list by tag, category, merchant and date range.

## Non-functional
- Works fully offline, on API 24 and above.
- Add screen opens in under 300 ms on a mid-range device.
- Amount input supports Indian digit grouping while typing.
- Screens support TalkBack, 48dp touch targets and font scaling.
