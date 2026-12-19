package com.souvikdutta.expensetracker.domain.invoice

import com.souvikdutta.expensetracker.data.db.PaymentMethodType
import com.souvikdutta.expensetracker.domain.money.Money
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

/**
 * Merchants whose invoice layout the parser knows. [merchantName] matches the merchant saved with the expense.
 * [defaultCategory] is used for items no keyword or rule matches, when the merchant has no usual category yet.
 */
enum class InvoiceMerchant(val merchantName: String?, private val markers: List<String>, val defaultCategory: String? = null) {
    INSTAMART("Instamart", listOf("instamart", "spwave", "swiggy")),
    BLINKIT("Blinkit", listOf("blinkit", "blink commerce", "grofers")),
    ZEPTO("Zepto", listOf("zepto", "kiranakart", "geddit")),
    NYKAA("Nykaa", listOf("nykaa"), "Personal care, salon and spa"),
    MYNTRA("Myntra", listOf("myntra"), "Clothing and footwear"),
    FLIPKART("Flipkart", listOf("flipkart"), ONLINE_SHOPPING),
    AMAZON("Amazon", listOf("amazon.in", "amazon seller services", "asspl-amazon", "amazon retail india"), ONLINE_SHOPPING),
    UNKNOWN(null, emptyList());

    companion object {
        fun detect(text: String): InvoiceMerchant {
            val lower = text.lowercase()
            return entries.firstOrNull { m -> m.markers.any { lower.contains(it) } } ?: UNKNOWN
        }
    }
}

private const val ONLINE_SHOPPING = "Online shopping: Amazon, Flipkart, Myntra"

data class InvoiceItem(val description: String, val amount: Money)
data class InvoiceFee(val label: String, val amount: Money)

data class ParsedInvoice(
    val merchant: InvoiceMerchant,
    val invoiceNumber: String?,
    val orderId: String?,
    val date: LocalDate?,
    val items: List<InvoiceItem>,
    val fees: List<InvoiceFee>,
    /** The total printed on the invoice, if one was found. For a merged file, the sum of its invoices' totals. */
    val statedTotal: Money?,
    /** How many invoices the file held. Blinkit merges one order's invoices from several sellers into one PDF. */
    val invoiceCount: Int = 1,
    /** How the invoice says it was paid (card, UPI, cash), or null when it does not say or only names a promotion. */
    val paymentType: PaymentMethodType? = null,
) {
    val computedTotal: Money get() = (items.map { it.amount } + fees.map { it.amount }).fold(Money.ZERO, Money::plus)
}

/**
 * Reads GST tax invoices from extracted PDF text (smart-split requirement 2).
 *
 * Item rows look like `qty UNIT HSN numbers... total`, for example
 * `1 NOS 73269099 1,903.81 952.38 951.43 2.5 23.79 2.5 23.79 0 0 0 999`. An item starts with `N.` and its
 * description may wrap over several lines, before or after the row. The last number on the row is the
 * item's final amount, after discount and tax.
 */
object InvoiceParser {

    private const val AMOUNT = "(?:\\d{1,3}(?:,\\d{2,3})+|\\d+)(?:\\.\\d{1,2})?"
    private val amountToken = Regex(AMOUNT)
    private val itemStart = Regex("^(\\d{1,3})\\.\\s*(.*)$")
    private val row = Regex("^(.*?)\\s*\\b(\\d+(?:\\.\\d+)?)\\s+([A-Z]{2,4})\\s+(\\d{4,8})\\s+((?:$AMOUNT\\s*)+)$")
    private val onlyAmount = Regex("^(?:Rs\\.?|₹|INR)?\\s*($AMOUNT)$")
    private val itemSectionEnd = Regex("^(invoice value|item total|items total|sub ?total|total value)\\b", RegexOption.IGNORE_CASE)
    private val grandTotal = Regex("^(grand total|total amount|amount payable|total payable|order total|net payable)\\b", RegexOption.IGNORE_CASE)
    private val stopWords = Regex("^(annexure|amount in words|terms|declaration|authori[sz]ed)", RegexOption.IGNORE_CASE)

    // "Invoice No: X", "Invoice Number : X", "Invoice Number # X", "INVOICE # : X". The value must contain a digit, so "Invoice Date" is not read as one.
    private val invoiceNumber = Regex("invoice\\s*(?:no|number)?\\.?\\s*#?\\s*:?\\s*(?=[A-Za-z0-9/-]*\\d)([A-Za-z0-9][A-Za-z0-9/-]{3,})", RegexOption.IGNORE_CASE)
    private val orderId = Regex("order\\s*(?:id|no|number|#)\\.?\\s*:?\\s*([A-Za-z0-9][A-Za-z0-9-]{3,})", RegexOption.IGNORE_CASE)
    private val dateLabel = Regex(
        "(?:date of invoice|invoice date|order date|date)\\s*:?\\s*([0-9]{4}-[0-9]{2}-[0-9]{2}|[0-9]{1,2}[-/. ][0-9A-Za-z]{1,9}[-/. ][0-9]{4})",
        RegexOption.IGNORE_CASE,
    )
    private val anyDate = Regex("\\b([0-9]{4}-[0-9]{2}-[0-9]{2}|[0-9]{1,2}[-/.][0-9]{1,2}[-/.][0-9]{4})\\b")

    private val dateFormats = listOf("yyyy-MM-dd", "d-M-yyyy", "d/M/yyyy", "d.M.yyyy", "d MMM yyyy", "d-MMM-yyyy", "d MMMM yyyy")
        .map { DateTimeFormatter.ofPattern(it, Locale.ENGLISH) }

    /** "Tax Invoice", Amazon's "Tax Invoice/Bill of Supply/Cash Memo", Flipkart's "Tax Invoice Order Id: ..." and Nykaa's "RETAIL / TAX INVOICE". */
    private val invoiceHeading = Regex("^(?:retail\\s*/\\s*)?tax invoice\\b", RegexOption.IGNORE_CASE)
    private val wholeAmount = Regex("^$AMOUNT$")
    private val upc = Regex("^\\d{6,14}$")
    private val feeRow = Regex("^-\\s+-\\s+(.+?)\\s+-\\s+-\\s+-\\s+(.+)$")
    private val hsn = Regex("\\(\\s*HSN\\s*-?\\s*\\d*\\s*\\)?", RegexOption.IGNORE_CASE)
    private val packaging = Regex("\\((?:pack|pouch|box|bottle|jar|packet|can|tin|tray|bunch|piece|pcs|combo)\\)", RegexOption.IGNORE_CASE)

    /** Columns after the description on a Blinkit-style row: MRP, discount, quantity, taxable value, 6 tax columns, total. */
    private const val TABLE_NUMBER_COLUMNS = 11
    private const val MIN_TABLE_NUMBER_COLUMNS = 8

    fun parse(text: String): ParsedInvoice {
        val lines = text.lines().map { it.replace('\u00A0', ' ').trim().replace(Regex("\\s+"), " ") }.filter { it.isNotEmpty() }
        val merchant = InvoiceMerchant.detect(text)
        val sections = splitInvoices(lines).map { parseSection(it, merchant) }
        val items = sections.flatMap { it.items }
        // The same fee on several invoices of one order (for example "Delivery and other charges") becomes one line.
        val fees = sections.flatMap { it.fees }
            .groupBy { it.label.lowercase() }
            .map { (_, same) -> InvoiceFee(same.first().label, same.fold(Money.ZERO) { a, f -> a + f.amount }) }
        val stated = when {
            sections.size == 1 -> sections.single().stated
            sections.all { it.stated != null } -> sections.fold(Money.ZERO) { a, s -> a + s.stated!! }
            else -> null
        }
        return ParsedInvoice(
            merchant = merchant,
            invoiceNumber = invoiceNumber.find(text)?.groupValues?.get(1),
            orderId = orderId.find(text)?.groupValues?.get(1),
            date = readDate(text),
            items = items,
            fees = fees,
            statedTotal = stated,
            invoiceCount = sections.size,
            paymentType = readPaymentType(text),
        )
    }

    private val paymentLabel = Regex("mode\\s+of\\s+payment\\s*:?\\s*([^\\n]*\\n?[^\\n]*)", RegexOption.IGNORE_CASE)

    /** The first "Mode of Payment" that names a card, UPI or cash. Promotions and gift balances are skipped. */
    internal fun readPaymentType(text: String): PaymentMethodType? =
        paymentLabel.findAll(text).firstNotNullOfOrNull { m ->
            val s = m.groupValues[1].lowercase().replace(Regex("\\s+"), " ").take(24)
            when {
                s.startsWith("credit card") -> PaymentMethodType.CREDIT_CARD
                s.startsWith("debit card") -> PaymentMethodType.DEBIT_CARD
                s.startsWith("upi") -> PaymentMethodType.UPI
                s.startsWith("cash") || s.startsWith("pay on delivery") -> PaymentMethodType.CASH
                else -> null
            }
        }

    /** A merged PDF repeats the "Tax Invoice" heading for each seller's invoice. */
    private fun splitInvoices(lines: List<String>): List<List<String>> {
        val starts = lines.indices.filter { invoiceHeading.containsMatchIn(lines[it]) }
        if (starts.size < 2) return listOf(lines)
        return starts.mapIndexed { i, start ->
            val from = if (i == 0) 0 else start
            val to = starts.getOrNull(i + 1) ?: lines.size
            lines.subList(from, to)
        }
    }

    /**
     * Each merchant's own layout first, then the others, so an invoice from a seller template we have not seen
     * still has a chance. A reader that finds nothing returns null or an empty section.
     */
    private fun parseSection(lines: List<String>, merchant: InvoiceMerchant): InvoiceSection {
        val quickCommerce = { readTable(lines) ?: readFeesAndTotal(lines).let { (fees, stated) -> InvoiceSection(readItems(lines), fees, stated) } }
        val readers: List<() -> InvoiceSection?> = when (merchant) {
            InvoiceMerchant.AMAZON -> listOf({ AmazonInvoice.read(lines) }, { ColumnInvoice.read(lines) }, quickCommerce)
            InvoiceMerchant.FLIPKART, InvoiceMerchant.NYKAA, InvoiceMerchant.MYNTRA ->
                listOf({ ColumnInvoice.read(lines) }, { AmazonInvoice.read(lines) }, quickCommerce)
            else -> listOf(quickCommerce, { AmazonInvoice.read(lines) }, { ColumnInvoice.read(lines) })
        }
        var fallback: InvoiceSection? = null
        for (read in readers) {
            val section = read() ?: continue
            if (section.items.isNotEmpty() || section.fees.isNotEmpty()) return section
            if (fallback == null || (fallback.stated == null && section.stated != null)) fallback = section
        }
        // Nothing readable: at least offer the total printed on the invoice, as one line to review.
        val found = fallback ?: InvoiceSection(emptyList(), emptyList(), null)
        return if (found.stated == null) found.copy(stated = printedTotal(lines)) else found
    }

    private val invoiceValue = Regex("invoice value\\s*:?\\s*(?:₹|Rs\\.?)?\\s*($AMOUNT)?\\s*$", RegexOption.IGNORE_CASE)
    private val totalLine = Regex("^total\\s*(?:amount)?\\s*:", RegexOption.IGNORE_CASE)

    /** "Invoice Value: 9,249.00" (the amount may be on the next line) or the last amount of a "TOTAL:" row. */
    private fun printedTotal(lines: List<String>): Money? {
        lines.forEachIndexed { i, line ->
            val iv = invoiceValue.find(line)
            if (iv != null) {
                val same = iv.groupValues[1].takeIf { it.isNotEmpty() }
                val next = lines.getOrNull(i + 1)?.let { onlyAmount.find(it)?.groupValues?.get(1) }
                (same ?: next)?.let(Money::parse)?.takeIf { it.isPositive }?.let { return it }
            }
        }
        return lines.firstNotNullOfOrNull { line ->
            if (totalLine.containsMatchIn(line)) amountToken.findAll(line).lastOrNull()?.value?.let(Money::parse)?.takeIf { it.isPositive } else null
        }
    }

    /**
     * Blinkit-style rows: `serial UPC description MRP discount qty taxable cgst% cgst sgst% sgst cess% cess total`.
     * The UPC and description wrap onto the next lines, fee rows start with "- -", and a `Total` row ends the table.
     * Returns null when the section has no such rows, so the other layout is tried.
     */
    private fun readTable(lines: List<String>): InvoiceSection? {
        val items = mutableListOf<InvoiceItem>()
        val fees = mutableListOf<InvoiceFee>()
        var stated: Money? = null
        var description: StringBuilder? = null
        var amount: Money? = null
        var sawRow = false

        fun flush() {
            val d = description?.toString()?.let(::cleanDescription)
            if (!d.isNullOrEmpty() && amount != null && amount!!.isPositive) items += InvoiceItem(d, amount!!)
            description = null; amount = null
        }

        for (line in lines) {
            val tokens = line.split(' ')
            val row = tableRow(tokens)
            when {
                row != null -> { flush(); sawRow = true; description = StringBuilder(row.first); amount = row.second }
                !sawRow -> continue
                feeRow.matches(line) -> {
                    flush()
                    val m = feeRow.find(line)!!
                    val total = m.groupValues[2].split(' ').lastOrNull()?.takeIf { wholeAmount.matches(it) }?.let(Money::parse)
                    if (total != null && total.isPositive) fees += InvoiceFee(m.groupValues[1].trim(), total)
                }
                tokens.first().equals("total", ignoreCase = true) && tokens.size >= 2 && tokens.drop(1).all { wholeAmount.matches(it) } -> {
                    flush(); stated = Money.parse(tokens.last()); break
                }
                stopWords.containsMatchIn(line) -> { flush(); break }
                description != null -> {
                    // The UPC wraps too: a continuation line can start with the rest of the barcode.
                    val rest = if (tokens.first().all(Char::isDigit)) tokens.drop(1) else tokens
                    if (rest.isNotEmpty()) description!!.append(' ').append(rest.joinToString(" "))
                }
            }
        }
        flush()
        if (!sawRow) return null
        return InvoiceSection(items, fees, stated)
    }

    /** Description and final amount of a table row, or null when [tokens] is not one. */
    private fun tableRow(tokens: List<String>): Pair<String, Money>? {
        if (tokens.size < 3 + MIN_TABLE_NUMBER_COLUMNS) return null
        if (tokens[0].toIntOrNull()?.let { it in 1..999 } != true || !upc.matches(tokens[1])) return null
        val trailing = tokens.asReversed().takeWhile { wholeAmount.matches(it) }.size
        if (trailing < MIN_TABLE_NUMBER_COLUMNS) return null
        val numbers = minOf(trailing, TABLE_NUMBER_COLUMNS)
        val description = tokens.subList(2, tokens.size - numbers).joinToString(" ")
        val total = Money.parse(tokens.last()) ?: return null
        if (description.isBlank()) return null
        return description to total
    }

    /** Drops HSN codes and packaging words: "Onion(Pack) (HSN-07081000)" becomes "Onion". */
    private fun cleanDescription(text: String): String =
        text.replace(hsn, " ").replace(packaging, " ").replace(Regex("\\s+"), " ").trim().trimEnd(',', '-', ' ')

    private fun readItems(lines: List<String>): List<InvoiceItem> {
        val items = mutableListOf<InvoiceItem>()
        var i = 0
        while (i < lines.size) {
            val start = itemStart.find(lines[i])
            if (start == null || itemSectionEnd.containsMatchIn(lines[i])) { i++; continue }
            // Collect this item's lines up to the next item, the end of the item table, or a stop word.
            val block = mutableListOf(start.groupValues[2])
            var j = i + 1
            while (j < lines.size && itemStart.find(lines[j]) == null &&
                !itemSectionEnd.containsMatchIn(lines[j]) && !stopWords.containsMatchIn(lines[j])
            ) { block += lines[j]; j++ }
            parseItem(block)?.let { items += it }
            i = j
        }
        return items
    }

    private fun parseItem(block: List<String>): InvoiceItem? {
        val rowIndex = block.indexOfFirst { row.matches(it) }
        if (rowIndex < 0) return null
        val m = row.find(block[rowIndex])!!
        val amount = amountToken.findAll(m.groupValues[5]).lastOrNull()?.value?.let(Money::parse) ?: return null
        if (!amount.isPositive) return null
        val description = (block.subList(0, rowIndex) + m.groupValues[1] + block.subList(rowIndex + 1, block.size))
            .joinToString(" ").replace(Regex("\\s+"), " ").trim()
        if (description.isEmpty()) return null
        return InvoiceItem(description, amount)
    }

    /** Fees and the printed total come after the item table ends. */
    private fun readFeesAndTotal(lines: List<String>): Pair<List<InvoiceFee>, Money?> {
        val end = lines.indexOfFirst { itemSectionEnd.containsMatchIn(it) }
        if (end < 0) return emptyList<InvoiceFee>() to lines.firstNotNullOfOrNull { grandTotalOf(it) }
        val fees = mutableListOf<InvoiceFee>()
        var stated: Money? = null
        for (line in lines.drop(end + 1)) {
            if (stopWords.containsMatchIn(line)) break
            grandTotalOf(line)?.let { stated = it }
            if (ItemCategorizer.isFee(line)) {
                val amount = amountToken.findAll(line).lastOrNull()?.value?.let(Money::parse)
                if (amount != null && amount.isPositive) fees += InvoiceFee(feeLabel(line), amount)
            } else {
                onlyAmount.find(line)?.groupValues?.get(1)?.let(Money::parse)?.let { stated = it }
            }
        }
        if (stated == null && fees.isEmpty()) {
            // No fees: the item table's own total is what was paid.
            stated = amountToken.findAll(lines[end]).lastOrNull()?.value?.let(Money::parse)
        }
        return fees to stated
    }

    private fun grandTotalOf(line: String): Money? =
        if (grandTotal.containsMatchIn(line)) amountToken.findAll(line).lastOrNull()?.value?.let(Money::parse) else null

    /** "Handling Fee (Inclusive of GST) 11.97" becomes "Handling Fee". */
    private fun feeLabel(line: String): String =
        line.replace(Regex("\\(.*?\\)"), " ").replace(amountToken, " ").replace(Regex("[₹:]|Rs\\.?"), " ")
            .replace(Regex("\\s+"), " ").trim().ifEmpty { "Fee" }

    private fun readDate(text: String): LocalDate? {
        val candidates = listOfNotNull(dateLabel.find(text)?.groupValues?.get(1)) + anyDate.findAll(text).map { it.value }.toList()
        for (raw in candidates) {
            val value = raw.replace(Regex("\\s+"), " ")
            for (f in dateFormats) {
                try { return LocalDate.parse(value, f) } catch (_: DateTimeParseException) { }
            }
        }
        return null
    }
}
