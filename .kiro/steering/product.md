# Product

Personal, offline expense tracker for Android. Single user, INR only, India market. No backend, no sign-in, no bank integration in v1.

## Principles
- Manual entry must be fast: amount, category, save, in 3 taps or fewer. Date and time default to now and are editable.
- Mixed orders (Blinkit, Zepto, Instamart) can be split into several categories. Unsplit orders go to a "needs review" list.
- Invoices (shared link, shared or picked PDF, or a watched folder) are read on the phone, and each item is categorised automatically. The user confirms before saving.
- Investments (SIP, mutual funds) are savings, not expenses.
- EMIs are plans with generated installments. A paid installment is the expense; the original purchase is not counted twice.
- Reports cover: month, 3 months, 6 months, calendar year, Indian financial year (Apr-Mar), custom range. All use one reporting engine that takes a date range.
- Budget suggestions are rule-based, run on-device, and use 3-month and 6-month averages as baselines. They carry a "not financial advice" note.
- Export to CSV/XLSX (opens in Google Sheets). Share text, image or PDF summaries through the Android share sheet.

## Security
- No accounts, no auth providers. All data stays on the device and nothing is ever uploaded.
- The only network use is downloading an invoice PDF from a link the user shares or pastes (smart-split spec), from an allowlist of invoice hosts, over https, with no cookies, no redirects and a size limit. Nothing runs in the background.
- Invoice files are read and then discarded. Only the items, amounts and categories are stored.
- Protect data with an optional biometric or PIN app lock, an encrypted local database (key in Android Keystore) and encrypted backup files that the user exports.
- `allowBackup` is handled deliberately. No analytics or ads that read financial data.

## Out of scope for now
Family groups, cloud sync, sign-in, bank/UPI/SMS integration, notification auto-capture, LLM summaries.
