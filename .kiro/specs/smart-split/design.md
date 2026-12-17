# Smart Split: Design

## Flow
```
link (share/paste) --InvoiceDownloader--> bytes --+
PDF (share/pick)   ------------------------------>+--PdfTextExtractor--> text --InvoiceParser--> ParsedInvoice
folder (SAF tree)  --InvoiceFolder.scan---------->+
ParsedInvoice --BuildImportDraft(ItemCategorizer, rules)--> ImportDraft --review screen--> SaveExpense + learn rules + mark imported (+ delete file)
```

## Domain (pure Kotlin, JVM tests)
- `domain/invoice/ParsedInvoice`: merchant (`InvoiceMerchant` enum), invoice number, order ID, `LocalDate?`, items (`description`, `amount: Money`), fees (`label`, `amount`), stated total (`Money?`).
- `domain/invoice/InvoiceParser`: works on extracted text lines.
  - Merchant detection by keywords (Instamart: "Spwave", "Instamart", "Swiggy"; Blinkit: "Blinkit", "Blink Commerce", "Grofers"; Zepto: "Zepto", "Kiranakart", "Geddit").
  - Items: a line starting with `N.` begins an item. Description lines are collected until a "row" line that has `quantity UNIT HSN number...`. Description text before the quantity on the row line is kept. The last number on the row line is the item's total amount.
  - The item section ends at "Invoice Value", "Item Total", "Sub Total" or "Total".
  - Fee lines after the items: labels containing handling, delivery, platform, packaging, small cart, surge or late night fee, with the last number on the line as the amount.
  - Stated total: the line after the fees that is only an amount, or a "Grand Total", "Total Amount" or "Amount Payable" line. "Amount in words" is ignored.
  - Merged files: split at each "Tax Invoice" heading, parse each part, then combine items, merge fees with the same label, and sum the parts' totals.
  - Blinkit table rows: `serial UPC description` followed by 8 to 11 number columns, the last being the total. Continuation lines drop a leading barcode fragment. Rows starting with "- -" are fees. A `Total` row ends the table and gives that invoice's total. The annexure is skipped.
  - Each part tries the Blinkit table reader first, and falls back to the Instamart reader when it finds no table rows.
  - Dates: `yyyy-MM-dd`, `dd-MM-yyyy`, `dd/MM/yyyy`, `dd MMM yyyy`, `dd-MMM-yyyy`.
  - Numbers are parsed with `Money.parse` after removing commas. A row with an amount that does not parse is skipped, not guessed.
- `domain/invoice/ItemCategorizer`: normalises names (lowercase, remove brackets, digits, pack-size units such as g, kg, ml, l, pcs, pack, cm, x, punctuation; collapse spaces). Order: learned rule for the normalised name, then the longest keyword from `ItemKeywords` (category name to keywords), then the fallback (requirement 1.4). Returns category ID and whether it was a guess.
- `domain/invoice/BuildImportDraft`: turns a `ParsedInvoice` into `ImportDraft` (merchant name, date and time, lines with label, amount, category and `needsCheck`), applies the ₹1 rounding rule with a line labelled "Rounding" in the fee category, and computes the remaining amount.

## Data (Room version 2)
Auto-migration 1 to 2 adds two tables. The migration is tested with `MigrationTestHelper` under Robolectric using the exported schemas.
- `item_rules`: `normalizedName` (primary key), `categoryId` (foreign key, cascade on delete), `updatedAt`.
- `imported_invoices`: `id`, `invoiceKey` (unique: merchant plus order ID, else merchant plus invoice number, or `sha256:` of the file), `expenseId` (nullable, set null on delete), `importedAt`.

## Platform
- `data/invoice/PdfTextExtractor`: PdfBox-Android `PDFTextStripper` with `sortByPosition = true`. `PDFBoxResourceLoader.init` runs once in `ExpenseTrackerApp`. Encrypted or broken PDFs return an error result.
- `data/invoice/InvoiceDownloader`: `HttpsURLConnection`, `instanceFollowRedirects = false`, `useCaches = false`, connect and read timeouts 15 s, reads at most 5 MB, checks the `%PDF` header. Host allowlist in `InvoiceSources.allowedHosts`. Runs on `Dispatchers.IO`.
- `data/invoice/InvoiceFolder`: Storage Access Framework. `ACTION_OPEN_DOCUMENT_TREE` from the screen, `takePersistableUriPermission` (read and write), tree URI kept in DataStore. `scan()` lists `application/pdf` documents. Imported files are deleted after saving, so every PDF still in the folder counts as waiting; one that was imported before is caught by the duplicate check and offered for deletion. `delete(uri)` uses `DocumentsContract.deleteDocument`, which the tree grant allows without a further prompt.
- `AndroidManifest`: `INTERNET` permission. `MainActivity` gets `ACTION_SEND` filters for `text/plain` and `application/pdf`, and opens the import screen with the shared content.

## UI
- Route `import`: the import screen with three actions (paste a link, choose a PDF, invoices folder), and the waiting count from the folder.
- After reading: a review screen built on the same components as the add screen (`AppCard`, `CategoryPickerSheet`, `AmountInput` display). Each line shows the item name, amount and category chip. A "Check category" label sits on guessed lines. The remaining amount uses the same balanced, short and over messages as the split editor.
- Home screen: an "Import invoice" action in the header, and a banner when the folder has waiting invoices.

## Error handling
Every step returns a sealed result (`Ok`, `NotAllowedHost`, `Expired`, `TooLarge`, `NotPdf`, `Unreadable`, `NetworkError`, `AlreadyImported`). The screen shows one plain sentence per error.

## Testing
- JVM: `InvoiceParser` with a made-up Instamart text fixture shaped like the real invoice (multi-line description, discount column, handling fee, stated total), plus edge cases. `ItemCategorizer` with typical item names. `BuildImportDraft` rounding and mismatch.
- Robolectric: migration 1 to 2, `item_rules` and `imported_invoices` DAOs, the import use case end to end with an in-memory database (lines saved, rules learned, duplicates refused).
- `InvoiceDownloader` URL checks (allowlist, https only, link extraction) are JVM tests. Network calls are not made in tests.
- Instrumented: the review screen saves an imported draft and the expense appears in the list.
