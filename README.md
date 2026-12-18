# Expense Tracker

A personal expense tracker for Android, built for Indian users (INR). All data stays on the device. There is no account, no server and no bank link. The only network use is downloading an invoice from a link you share with the app.

## What works today
- Quick add: amount on a built-in keypad, category, save. Date and time default to now and can be changed.
- The keypad is also a calculator: type 120 + 80 Ã— 3 and the app saves â‚¹360. Plus, minus, times, divide and equals.
- Indian number format (₹1,23,456.00). Amounts are stored as whole paise, never as floating point.
- One-tap category suggestions based on the merchant and your recent use. "More" opens search (understands words like petrol, netflix, jio, maid) and a grid of category groups, so there is no long list to scroll.
- Merchants with suggestions. The app remembers each merchant's last category.
- Split one order across categories, for example a Blinkit order into groceries, snacks and household items. Delivery fees and discounts are separate lines, and the items must add up to the amount paid.
- "Apply usual split" reuses a mixed merchant's last split. Unsplit orders from mixed merchants go to a Needs review list.
- Invoice import: share or paste a Blinkit invoice link, share or pick a PDF (Swiggy Instamart, Amazon, Flipkart, Myntra or Nykaa), or save PDFs into a folder such as Download/Invoices. The app reads the invoice on the phone, puts each item in a category, adds fees on their own line, and shows it for review before saving. Corrections are remembered for next time, the same invoice is never imported twice, and folder files are deleted after saving.
- Tags such as #impulse, #needed and #treat.
- Month-by-month list grouped by day, with filters by category, merchant and tag.
- Delete a wrong entry by swiping it left, pressing and holding it, or with the Delete button on its edit screen. Undo is offered after deleting from the list.
- Income: salary, freelance, interest, rent received, refunds and gifts, on their own tab. The month card shows spent, income and what is left.
- Dashboard for one month, 3 months, 6 months or a year (the last 12 months): a donut chart by group or category, needs versus wants, spending by day, top categories and merchants, and the change from the period before.
- Trend and forecast: spending for the last 6 months, where this month is heading, the next 3 months on the trend line, and whether spending is rising, falling or steady.
- Privacy and legal pages in the app: the privacy policy, terms and open-source licences.
- Manage categories (groups, Need, Want or Savings, archive) and merchants (mixed flag, rename).
- Dark and light themes, haptics, press and list animations that respect the system "remove animations" setting, and TalkBack support.

## Planned
- EMI plans across cards and lenders, with reminders (spec ready in `.kiro/specs/emi/`)
- Budgets, and reports for the calendar year, the Indian financial year and custom ranges
- SIP and mutual fund holdings, and recurring entries
- Rule-based budgeting suggestions
- Export to CSV or XLSX (opens in Google Sheets) and sharing through WhatsApp or any app
- App lock, encrypted backup and a home-screen widget

## Tech
Kotlin, Jetpack Compose with Material 3, MVVM, Room, Hilt, Navigation Compose, DataStore and PdfBox-Android (Apache-2.0) for reading invoices. `minSdk` 24 (Android 7.0), `targetSdk` 37. Core library desugaring provides `java.time` on older devices. Fonts: Inter (SIL Open Font License, see `licenses/`).

## Build and test
Requirements: Android Studio with its bundled JDK, and Android SDK 37.

```
./gradlew assembleDebug                 # build the app
./gradlew testDebugUnitTest             # JVM and Robolectric tests, no device needed
./gradlew connectedDebugAndroidTest     # UI tests on a running emulator or device
./gradlew lintDebug                     # Android lint
```

On Windows, use `gradlew.bat`. Keep the emulator screen unlocked while UI tests run.

## Project layout
See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for the layers, data model, main flows and rules, and [docs/PLAY_STORE.md](docs/PLAY_STORE.md) for the privacy and publishing checklist.

- `domain/`: money, split logic, models, use cases. Plain Kotlin.
- `data/`: Room database, repositories, default categories.
- `ui/`: Compose screens, theme and shared components.
- `.kiro/specs/`: requirements, design and tasks for each feature.
- `.kiro/steering/`: product, tech, design and workflow rules.
- `.kiro/skills/`: repeatable workflows for working on this project.

## License
Apache-2.0
