# Smart Split: Requirements

## Introduction
Read invoices from quick-commerce and food apps (Swiggy Instamart, Blinkit, Zepto and others), turn each item into an expense line, and put each line in a category automatically. The user always confirms before anything is saved. Invoices arrive in three ways: an invoice link the user shares or pastes, a PDF the user shares or picks, and PDFs the user saves into a chosen folder (for example `Download/Invoices`). All reading happens on the phone. Invoice files are never kept.

## Requirements

### 1. Item categorizer
**User story:** As a user, I want each item on an invoice put in the right category without me choosing, so that a mixed order is split in seconds.

Acceptance criteria
1. The system SHALL assign each item a category from a built-in keyword list covering common Indian groceries, dairy, produce, snacks, household, personal care, baby, pet, puja and decor items.
2. Keyword matching SHALL ignore case, pack sizes and quantities (for example "500 g", "1 L", "(25 x 6.5 cm)"), and SHALL prefer the longest matching keyword.
3. WHEN the user changes the category of an imported item and saves THEN the system SHALL remember that item name, and SHALL use the remembered category before the keyword list from then on.
4. IF no keyword or remembered rule matches THEN the system SHALL use the merchant's usual category, or Groceries for a mixed merchant, and SHALL mark the item "Check category".
5. Handling, delivery, platform, small-cart and surge fees SHALL go to the "Delivery, handling and surge fees" category.

### 2. Invoice reading
**User story:** As a user, I want the app to read the items, amounts and fees from an invoice PDF, so that I do not type them.

Acceptance criteria
1. The system SHALL extract text from the PDF on the device.
2. The system SHALL detect the merchant (Swiggy Instamart, Blinkit, Zepto, Amazon, Flipkart, Myntra, Nykaa, or Unknown), the invoice number, the order ID and the invoice date when present.
3. The system SHALL read each item's description and final amount, including descriptions that span several lines.
4. The system SHALL read fees listed after the items, such as "Handling Fee (Inclusive of GST)".
5. The amount paid SHALL be the sum of the item amounts and fees. IF the invoice states a grand total and it differs from that sum by ₹1 or less THEN the system SHALL add a rounding line so the lines add up exactly. IF it differs by more THEN the system SHALL show the difference and let the user fix it before saving.
6. IF no items can be read THEN the system SHALL still offer the stated total as one line in the Needs review list, or say the file could not be read.
7. The system SHALL read both layouts seen so far: Swiggy Instamart (numbered items with quantity, unit and HSN) and Blinkit (serial number, barcode, description, MRP, discount, quantity, tax columns and total, with per-item "Delivery and other charges" rows). Barcode fragments, HSN codes and packaging words such as "(Pack)" SHALL be removed from item names.
8. WHEN one PDF holds several invoices for one order (Blinkit "merged" invoices from several sellers) THEN the system SHALL read each invoice, combine their items, add up repeated fees into one line, and use the sum of the invoice totals. Annexure tables that break down charges already on the invoice SHALL NOT be counted again.
9. Dates SHALL be read in the forms dd-MM-yyyy, dd/MM/yyyy, dd.MM.yyyy, dd MMM yyyy and yyyy-MM-dd.
11. The system SHALL read marketplace invoices: Amazon.in (numbered items with wrapped titles and a `unit [qty] net rate% tax-type tax total` row, CGST and SGST on two lines, `TOTAL:`), Flipkart (title on the row or above it, Gross, Discount, Taxable, tax and Total columns, SAC service rows), Nykaa (description and SKU lines followed by a row of numbers, fee rows for COD, shipping and gift wrap, `GRAND TOTAL`) and Myntra (seller invoice plus Myntra's fee invoice, amounts written with Rs).
12. WHEN a file holds a fee invoice and a goods invoice for the same order (Amazon, Flipkart, Myntra) THEN the system SHALL read both. Service rows and fee words (shipping, COD, platform, offer processing, credit card fee) SHALL become fee lines. Rows of zero SHALL be left out. A negative row, such as a Flipkart exchange credit, SHALL be kept as a negative line.
13. Product names SHALL be shortened: Amazon titles to the part before the first `|`, and SKU, FSN, ASIN, IMEI, HSN and tax-rate text removed.
14. Items no keyword or rule matches SHALL fall back to the store's default category: Nykaa to personal care, Myntra to clothing, Amazon and Flipkart to online shopping.
10. The invoice date SHALL become the expense date. Invoices carry no time of day, so the time SHALL be the current time when the invoice is from today, and 12:00 otherwise.

### 3. Invoice links (share or paste)
**User story:** As a user, I want to share or paste an invoice link from the app, so that I do not download the file first.

Acceptance criteria
1. WHEN the user shares text or pastes a link into the import screen THEN the system SHALL find the first https link in it.
2. The system SHALL download only from allowed invoice hosts (initially Blinkit's invoice storage). Other links SHALL be refused with a message.
3. The download SHALL use https only, follow no redirects, send no cookies or credentials, stop after 15 seconds, and accept at most 5 MB of data that starts with the PDF header.
4. IF the link has expired or the download fails THEN the system SHALL say so and suggest opening the invoice again in the merchant's app.
5. The downloaded file SHALL be read in memory and never written to shared storage.
6. The system SHALL make network requests only when the user shares or pastes a link. Nothing runs in the background.

### 4. Shared and picked PDFs
Acceptance criteria
1. WHEN the user shares a PDF to the app, or picks one on the import screen, THEN the system SHALL read it like a downloaded invoice.

### 5. Folder auto-import
**User story:** As a user, I want invoices I save into one folder to be imported automatically and then removed, so that my Downloads do not fill up.

Acceptance criteria
1. The user SHALL be able to choose one folder (for example `Download/Invoices`) once. The system SHALL keep access to it across restarts.
2. WHEN the app opens THEN the system SHALL look for PDFs in that folder that were not imported before, and SHALL show how many are waiting.
3. WHEN the user confirms an imported invoice THEN the system SHALL save the expense and delete that PDF from the folder.
4. WHEN the user discards an invoice THEN the system SHALL delete the PDF only if the user asks it to.
5. The user SHALL be able to stop using the folder, which releases the app's access.

### 6. Review before saving
Acceptance criteria
1. Before saving, the system SHALL show the merchant, date, total, and each line with its name, amount and category.
2. The user SHALL be able to change a line's category with the category picker, change the date, and remove a line. Removing a line SHALL lower the total by its amount, for an item that was returned or not paid for.
3. IF the lines and the total differ by more than ₹1 THEN the system SHALL show the difference and offer to add it as an "Unmatched amount" line marked "Check category". Saving SHALL be blocked until the difference is zero.
4. Saving SHALL create one expense with one line per item and fee, using item names as line labels.
5. The system SHALL refuse to import the same order twice (same merchant and order ID, or invoice number when there is no order ID, or the same file contents), and SHALL say when it was imported before. The expense note SHALL show the merchant and the order or invoice number.

## Non-functional
- Works on API 24 and above. All reading is on the device.
- Libraries are open source: PdfBox-Android (Apache-2.0) for text extraction. No new network library; the platform `HttpsURLConnection` is enough.
- Amounts are parsed with `Money.parse` and stay in paise. No floating point.
- Invoices contain the user's name and address. Test fixtures use made-up details, and real invoices never go into the repository.
