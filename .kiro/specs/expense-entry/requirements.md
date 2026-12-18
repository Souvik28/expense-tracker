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
1. The system SHALL provide default category groups, each with default categories, as listed in `categories.md` in this folder.
2. Each category SHALL belong to one group, and reports SHALL be viewable by group and by category.
3. Each category SHALL be marked as Need, Want or Savings, which the budgeting suggestions use. The user MAY change this mark.
4. WHEN the user types a merchant name THEN the system SHALL suggest previously used merchants.
5. WHEN the user picks a merchant used before THEN the system SHALL preselect the category last used with that merchant.
6. The user SHALL be able to add, rename, move between groups and archive categories and groups. Archiving SHALL keep existing expenses linked.
7. Bill categories (electricity, water, internet, mobile, gas) and membership categories (gym, subscriptions) MAY be set as recurring, using the recurring-entry feature.

### 4. Split lines
**User story:** As a user, I want to split one order across categories so that a Blinkit order is not one lump.

Acceptance criteria
1. WHEN the user enables Split THEN the system SHALL let them add lines, each with a category and amount.
2. IF the lines do not sum to the order total THEN the system SHALL show the remaining amount and block saving until it is zero, or let the user assign the remainder to one line.
3. WHEN an order is saved without a split and its merchant is flagged as mixed (for example Blinkit, Zepto, Instamart) THEN the system SHALL add it to the "Needs review" list.
4. WHEN the user splits an order from the review list THEN the system SHALL remove it from that list.
5. Reports SHALL count each split line under its own category and the order total once.

### 4a. Mixed merchants, default splits and fees
**User story:** As a user, I want Blinkit-style orders to be split quickly and consistently so that I do not repeat the same split every time.

Acceptance criteria
1. The user SHALL be able to flag or unflag any merchant as "mixed". Blinkit, Zepto, Instamart, BigBasket and Amazon SHALL be flagged by default.
2. WHEN the user saves a split for a mixed merchant THEN the system SHALL store the category percentages as that merchant's default split.
3. WHEN the user enters an amount for a mixed merchant that has a default split THEN the system SHALL offer "Apply usual split", which fills the lines by percentage and assigns any paise rounding remainder to the largest line.
4. WHEN the user applies the usual split THEN the system SHALL let them adjust any line before saving.
5. The user MAY record delivery, handling or surge fees and discounts as separate lines on an order. Fees SHALL be assigned to a "Delivery and fees" category by default, and discounts SHALL be entered as negative lines.
6. The sum of all lines, including fees and discounts, SHALL equal the amount paid, and the amount paid SHALL be greater than zero.

### 5. Edit, delete and list
Acceptance criteria
1. The system SHALL list expenses newest first, grouped by day, with the daily total.
2. WHEN the user deletes an expense THEN the system SHALL offer Undo for a few seconds.
3. WHEN the user edits an expense THEN the system SHALL keep its original creation time.
4. WHEN a screen reader is on THEN the system SHALL offer Delete as an accessibility action on each expense, because swipe gestures are not available.
5. Daily and monthly totals SHALL leave out lines in Savings categories.

### 6. Tags
Acceptance criteria
1. The user MAY add tags such as #impulse, #needed and #treat to an expense.
2. The system SHALL allow filtering the list by tag, category and merchant, and SHALL show one month at a time with controls to move between months. Custom date ranges are covered by the reporting engine.

### 7. Category picker
**User story:** As a user, I want to pick a category in one tap most of the time, and find any other category without scrolling, so that adding an expense stays fast with about 80 categories.

Acceptance criteria
1. The add screen SHALL show up to 6 suggested categories as chips, plus a "More" chip that opens the full picker.
2. Suggestions SHALL be ordered as: the merchant's last category, then the merchant's usual split categories, then the categories used most in the last 90 days (ties broken by most recent use), then default starters (Groceries, Food delivery, Dining out, Snacks and beverages, Fuel, Cab and auto) for a new user. Archived categories SHALL NOT be suggested.
3. IF the selected category is not among the suggestions THEN the system SHALL show it as the first chip, selected.
4. The full picker SHALL open with a search field, a Suggested row (the same suggestions as 7.2), and the category groups as a grid of icon tiles that fits on one screen without scrolling on a typical phone.
5. WHEN the user taps a group tile THEN the system SHALL show only that group's categories, with a way back to the groups.
6. WHEN the user types in search THEN the system SHALL list matching categories with their group name. Matching SHALL ignore case, match the start of any word in the category or group name, and match common synonyms (for example "petrol" for Fuel, "netflix" for OTT, "maid" for Maid and domestic help, "jio" for Mobile and telephone).
7. IF search finds nothing THEN the system SHALL say so and offer to clear the search.
8. Split lines SHALL use the same picker. For a mixed merchant, the suggestions SHALL lead with that merchant's usual split categories.
9. The selected category SHALL be marked by more than colour (a check mark), and every tile and chip SHALL have an accessible label.

### 8. Keypad calculator
**User story:** As a user, I want to add up several amounts on the keypad, so that I can enter a bill made of many items without a separate calculator.

Acceptance criteria
1. The keypad SHALL offer plus, minus, times, divide and equals keys above the digits.
2. WHEN the user types an expression such as 120 + 80 Ã— 3 THEN the system SHALL show the expression and its result (â‚¹360) as they type.
3. Times and divide SHALL be worked out before plus and minus, left to right.
4. The result SHALL be worked out exactly and rounded half up to whole paise only at the end.
5. Each number in the expression SHALL follow the amount rules: one decimal point, at most 2 decimals and 9 integer digits.
6. WHEN the user presses equals THEN the system SHALL replace the expression with its result, if the result is greater than zero.
7. Pressing an operator right after another SHALL replace it. A trailing operator SHALL be ignored.
8. IF the result is zero or less, or the expression divides by zero THEN the system SHALL block saving and say the sum must come to more than zero.
9. The same keypad SHALL work for the expense amount, split line amounts and income.
10. TalkBack SHALL read the expression in words and its total.
## Non-functional
- Works fully offline, on API 24 and above.
- Add screen opens in under 300 ms on a mid-range device.
- Amount input supports Indian digit grouping while typing.
- Screens support TalkBack, 48dp touch targets and font scaling.
- Animations are skipped when the system animator duration scale is 0.
- Financial data is excluded from Android cloud backup and device transfer.
