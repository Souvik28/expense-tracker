# Release notes

## 1.1 (versionCode 2)

Paste into the Play Console "What's new" box (limit 500 characters per language):

```
- Credit and debit cards: choose a card when you add an expense, or add your own cards (name and last 4 digits).
- The dashboard has a new "Paid with" card. It shows spending by UPI, cash, debit card and each credit card, with the total on credit cards.
- Fixed Amazon invoices whose total and items were not read. The payment method printed on the invoice is picked up automatically.
- Home appliances such as air fryers now go to Electronics and gadgets.
```

### Changes

- Fix: Amazon invoices whose PDF text runs the table headings together ("UnitPrice", "NetAmount") were not read at all. They are now.
- Fix: when no known layout matches, the invoice's printed total (Invoice Value or TOTAL) is offered as one line to review, instead of nothing.
- Feat: default payment methods Credit card and Debit card are added on upgrade. Existing methods and expenses are untouched. No database schema change.
- Feat: add a named credit or debit card from the payment chip on Add expense.
- Feat: dashboard "Paid with" card, grouped by payment method.
- Feat: an invoice that says it was paid by credit card, debit card, UPI or cash is saved with that method when one exists. Promotion or gift balances are ignored.
- Feat: new keywords for home appliances.
