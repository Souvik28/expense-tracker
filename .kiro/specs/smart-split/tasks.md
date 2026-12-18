# Smart Split: Tasks

Prerequisite: the expense-entry spec is complete. Real invoices stay outside the repository.

- [x] 1. `ItemCategorizer` with `ItemKeywords` and name normalisation. JVM tests. _Requirements: 1.1, 1.2, 1.4, 1.5_
- [x] 2. `ParsedInvoice` and `InvoiceParser` for GST tax invoices, starting with Swiggy Instamart. JVM tests with a made-up fixture. _Requirements: 2.2, 2.3, 2.4, 2.5_
- [x] 3. `BuildImportDraft`: categories, rounding line, remaining amount, invoice date and time. JVM tests. _Requirements: 1.3, 1.4, 2.5, 2.7, 6.4_
- [x] 4. Room version 2 with `item_rules` and `imported_invoices`, auto-migration and a migration test. DAO tests. _Requirements: 1.3, 6.5_
- [x] 5. `ImportInvoice` use case: save the expense, learn rules from changed categories, record the invoice, refuse duplicates. Robolectric tests. _Requirements: 1.3, 6.4, 6.5_
- [x] 6. PdfBox-Android text extraction, `InvoiceDownloader` with the host allowlist and limits, link extraction, `INTERNET` permission. JVM tests for URL rules. _Requirements: 2.1, 3.1 to 3.6_
- [x] 7. `InvoiceFolder` (choose, persist, scan, delete, release) with DataStore. _Requirements: 5.1 to 5.5_
- [x] 8. Import screen and review screen, share intents, home entry point and waiting banner. ViewModel tests. _Requirements: 3.1, 3.4, 4.1, 5.2, 5.3, 5.4, 6.1, 6.2, 6.3_
- [x] 9. Instrumented test of the review and save flow, then update the README.
- [x] 10. Blinkit layout and merged invoices, from a real Blinkit PDF (anonymized fixture in `BlinkitInvoiceTest`). Duplicate key by order ID. _Requirements: 2.7, 2.8, 2.9, 6.5_
- [ ] 11. Check a real Swiggy Instamart PDF on the phone and add its anonymized text as a fixture. _Requirements: 2.3, 2.7_
- [ ] 12. Zepto layout, once a sample is available. _Requirements: 2.2, 2.7_
- [x] 13. Amazon, Flipkart, Nykaa and Myntra layouts (`MarketplaceParsers.kt`), store default categories, and keywords for clothing, beauty, electronics and furniture. Checked against 5 public Amazon and Flipkart PDFs and the user's Nykaa invoice; tests use made-up fixtures in `MarketplaceInvoiceTest`. _Requirements: 2.2, 2.9, 2.11 to 2.14_
- [ ] 14. Check a real Myntra PDF and a real Nykaa PDF on the phone and adjust the readers if needed. _Requirements: 2.11_

Developer tool: `InvoiceDumpTool` (unit test source) writes the extracted text of every PDF in the folder named by `INVOICE_DUMP_DIR`. It is skipped unless that variable is set. Use it only on a private folder outside the repository.

Each task ends with a passing build and tests, and one Conventional Commit.
