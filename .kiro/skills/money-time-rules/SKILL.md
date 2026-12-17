---
name: money-time-rules
description: Rules and review checklist for amounts in INR and for dates and times in the Expense Tracker. Use when writing or reviewing code that stores, calculates, formats or parses money, splits, EMIs, interest, totals, report periods, timestamps or time zones.
---

# Money and time rules

## Money
- Store and pass amounts as `Money`, a value class over `Long` paise in `domain/money/Money.kt`. Never use `Float` or `Double` for money, including in intermediate steps.
- Entities store `...Paise: Long` columns. Convert to and from `Money` in the mappers only.
- Parse user input with `Money.parse`. It returns null for empty input, more than 2 decimals, a minus sign or other characters. Keypad editing goes through `AmountInput.press`.
- Format with `Money.format()`, which gives Indian grouping and the rupee symbol: `₹1,23,456.00`. Do not use `String.format` or `NumberFormat` with a default locale.
- Arithmetic uses `+` and `-` on `Money`, which throw on overflow (`Math.addExact`).
- Splitting a total uses `SplitCalculator`. Each line gets the floored share, and the leftover paise go to the largest share. Lines must always add up to the total exactly.
- Interest and EMI calculations use `BigDecimal` with an explicit rounding mode (half up, to the paise), then convert to `Long` paise. Document the rounding rule next to the code and test it with a known loan example, such as ₹1,00,000 at 12% for 12 months giving ₹8,884.88.
- Discounts are negative lines. A total paid must be greater than zero.
- Totals of spending leave out lines in `CategoryKind.SAVINGS` categories (SIP, PPF and so on).

## Time
- Store an instant as UTC epoch millis plus the IANA zone ID string (`occurredAtUtcMillis`, `zoneId`). Use `java.time` (desugared for API 24). Do not use `java.util.Date` or `Calendar`.
- Get "now" from the injected `Clock`, never `System.currentTimeMillis()` or `Instant.now()` directly, so tests can fix the time.
- Display in the expense's own zone with the helpers in `ui/components/DateTime.kt` (`formatDate`, `formatTime`), which use the en-IN locale and a 12-hour clock.
- Date ranges are half-open: start inclusive, end exclusive. Build month ranges from `YearMonth.atDay(1).atStartOfDay(zone)`.
- The Indian financial year runs from 1 April to 31 March.
- A date more than 2 minutes in the future needs the user's confirmation before saving.
- For due days that do not exist in a month (for example the 31st in April), use the last day of that month.

## Review checklist
- [ ] No `Float` or `Double` holds an amount.
- [ ] Every rounding step names its rounding mode and has a test.
- [ ] Split lines, EMI schedules and report totals add up exactly to their totals in tests.
- [ ] "Now" comes from `Clock`.
- [ ] Range queries use start inclusive and end exclusive.
- [ ] Amounts on screen use `Money.format()`.
