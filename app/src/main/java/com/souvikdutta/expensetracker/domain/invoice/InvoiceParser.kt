package com.souvikdutta.expensetracker.domain.invoice

import com.souvikdutta.expensetracker.domain.money.Money
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

/** Merchants whose invoice layout the parser knows. [merchantName] matches the seeded merchant. */
enum class InvoiceMerchant(val merchantName: String?, private val markers: List<String>) {
    INSTAMART("Instamart", listOf("instamart", "spwave", "swiggy")),
    BLINKIT("Blinkit", listOf("blinkit", "blink commerce", "grofers")),
    ZEPTO("Zepto", listOf("zepto", "kiranakart", "geddit")),
    UNKNOWN(null, emptyList());

    companion object {
        fun detect(text: String): InvoiceMerchant {
            val lower = text.lowercase()
            return entries.firstOrNull { m -> m.markers.any { lower.contains(it) } } ?: UNKNOWN
        }
    }
}

data class InvoiceItem(val description: String, val amount: Money)
data class InvoiceFee(val label: String, val amount: Money)

data class ParsedInvoice(
    val merchant: InvoiceMerchant,
    val invoiceNumber: String?,
    val orderId: String?,
    val date: LocalDate?,
    val items: List<InvoiceItem>,
    val fees: List<InvoiceFee>,
    /** The total printed on the invoice, if one was found. */
    val statedTotal: Money?,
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

    private val invoiceNumber = Regex("invoice\\s*(?:no|number|#)\\.?\\s*:?\\s*([A-Za-z0-9][A-Za-z0-9/-]{3,})", RegexOption.IGNORE_CASE)
    private val orderId = Regex("order\\s*(?:id|no|number|#)\\.?\\s*:?\\s*([A-Za-z0-9][A-Za-z0-9-]{3,})", RegexOption.IGNORE_CASE)
    private val dateLabel = Regex("(?:date of invoice|invoice date|order date|date)\\s*:?\\s*([0-9]{1,2}[-/ ][0-9A-Za-z]{2,9}[-/ ][0-9]{4})", RegexOption.IGNORE_CASE)
    private val anyDate = Regex("\\b([0-9]{1,2}[-/][0-9]{1,2}[-/][0-9]{4})\\b")

    private val dateFormats = listOf("d-M-yyyy", "d/M/yyyy", "d MMM yyyy", "d-MMM-yyyy", "d MMMM yyyy")
        .map { DateTimeFormatter.ofPattern(it, Locale.ENGLISH) }

    fun parse(text: String): ParsedInvoice {
        val lines = text.lines().map { it.replace('\u00A0', ' ').trim().replace(Regex("\\s+"), " ") }.filter { it.isNotEmpty() }
        val items = readItems(lines)
        val (fees, stated) = readFeesAndTotal(lines)
        return ParsedInvoice(
            merchant = InvoiceMerchant.detect(text),
            invoiceNumber = invoiceNumber.find(text)?.groupValues?.get(1),
            orderId = orderId.find(text)?.groupValues?.get(1),
            date = readDate(text),
            items = items,
            fees = fees,
            statedTotal = stated,
        )
    }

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
