package com.souvikdutta.expensetracker.domain.invoice

import com.souvikdutta.expensetracker.domain.money.Money

/** What one invoice inside a file holds. A file can hold several (one per seller, plus a fee invoice). */
internal data class InvoiceSection(val items: List<InvoiceItem>, val fees: List<InvoiceFee>, val stated: Money?)

private const val AMT = "(?:\\d{1,3}(?:,\\d{2,3})+|\\d+)(?:\\.\\d{1,2})?"
private const val MAX_LABEL = 90

/** Turns "₹1,234.50", "-₹38.14", "Rs. 99" or "1,234.50" into [Money]. */
internal fun parseSignedMoney(token: String): Money? {
    val t = token.replace("₹", "").replace(Regex("(?i)rs\\.?"), "").replace(" ", "")
    val negative = t.startsWith("-")
    val value = Money.parse(t.removePrefix("-")) ?: return null
    return if (negative) -value else value
}

/** Removes SKU, HSN, FSN, IMEI, tax rates and product codes from a description line, so only the name is left. */
internal fun cleanItemText(line: String): String {
    var s = line
    s = s.replace(Regex("(?i)warranty\\s*:.*$"), " ")
    s = s.replace(Regex("(?i)\\b(?:hsn\\s*/\\s*sac|hsn|sac)\\s*#?\\s*[:#]?\\s*\\d{4,8}\\b"), " ")
    s = s.replace(Regex("(?i)\\bsku\\s*#?\\s*:?\\s*\\S+"), " ")
    s = s.replace(Regex("(?i)\\bfsn\\s*:\\s*(?:[A-Z0-9]{10,}\\b)?"), " ")
    s = s.replace(Regex("(?i)\\d+\\.\\s*\\[\\s*imei.*$"), " ")
    s = s.replace(Regex("(?i)\\[?imei\\s*/\\s*(?:srno|serial no)\\s*:?\\s*\\]?"), " ")
    s = s.replace(Regex("(?i)\\b(?:igst|cgst|sgst|utgst|cess)\\s*:\\s*[\\d.]+\\s*%"), " ")
    s = s.replace(Regex("(?i)\\btotal items\\s*:\\s*\\d+"), " ")
    s = s.replace(Regex("\\[\\[\\]\\]"), " ")
    // Amazon ASIN with its seller SKU in brackets, for example "B09F5KMH9L ( Inspiron 3511 )".
    s = s.replace(Regex("\\bB0[A-Z0-9]{8}\\b\\s*(?:\\([^)]*\\)?)?"), " ")
    // Long product codes (FSN, seller SKU): letters and digits together, 12 or more characters.
    s = s.split(' ').filterNot { it.length >= 12 && it.all(Char::isLetterOrDigit) && it.any(Char::isDigit) && it.any(Char::isLetter) }
        .joinToString(" ")
    s = s.replace('|', ' ')
    return s.replace(Regex("\\s+"), " ").trim()
}

/** Joins cleaned description lines, removes a leading serial number and a bare HSN code, and shortens long names. */
internal fun finishLabel(parts: List<String>): String {
    var s = parts.map(::cleanItemText).filter { it.isNotEmpty() }.joinToString(" ")
    s = s.replace(Regex("^\\d{1,3}\\.?\\s+(?=\\D)"), "")
    s = s.replace(Regex("\\b\\d{6,8}\\b"), " ")
    s = s.replace(Regex("\\s+"), " ").trim().trimEnd('(', ',', '-', ' ').trim()
    if (s.length > MAX_LABEL) s = s.take(MAX_LABEL).substringBeforeLast(' ').trimEnd(',', '-', '(', ' ')
    return s
}

/** Service lines (SAC codes) and known fee words become fee lines, not items. */
private fun isFeeLine(rawLabel: String, label: String): Boolean =
    Regex("(?i)\\bsac\\s*:").containsMatchIn(rawLabel) || ItemCategorizer.isFee(label)

private fun toSection(entries: List<Pair<String, Money>>, stated: Money?, feeFlags: List<Boolean>): InvoiceSection {
    val items = mutableListOf<InvoiceItem>()
    val fees = mutableListOf<InvoiceFee>()
    entries.forEachIndexed { i, (label, amount) ->
        if (amount.isZero) return@forEachIndexed
        if (feeFlags[i]) fees += InvoiceFee(label.ifEmpty { "Fee" }, amount)
        else if (label.isNotEmpty()) items += InvoiceItem(label, amount)
    }
    return InvoiceSection(items, fees, stated)
}

/**
 * Amazon.in "Tax Invoice/Bill of Supply/Cash Memo".
 *
 * Items are numbered 1, 2, 3 ... and their description wraps over several lines. One line carries the amounts:
 * `₹unit [qty] ₹net rate% IGST ₹tax ₹total`, sometimes at the end of a description line. With CGST and SGST the
 * second tax is on its own line (`9% SGST ₹x`). Fee invoices (for example "Offer Processing Fees") use the same
 * table without a quantity. The table ends at `TOTAL: ₹tax ₹total`.
 */
internal object AmazonInvoice {
    private const val M = "-?(?:₹|Rs\\.?)\\s?$AMT"
    private val row = Regex("($M)\\s+(?:(\\d{1,4})\\s+)?($M)\\s+\\d+(?:\\.\\d+)?%\\s+(?:IGST|CGST|SGST|UTGST)\\s+($M)\\s+($M)")
    private val taxOnly = Regex("^\\d+(?:\\.\\d+)?%\\s+(?:IGST|CGST|SGST|UTGST)\\s+$M$")
    private val total = Regex("^TOTAL\\s*:", RegexOption.IGNORE_CASE)
    private val serial = Regex("^(\\d{1,3})\\s+(.*)$")
    private val moneyToken = Regex(M)

    fun read(lines: List<String>): InvoiceSection? {
        // PDF text sometimes runs the words together: "UnitPrice Qty NetAmount".
        val header = lines.indexOfFirst { Regex("unit\\s*price", RegexOption.IGNORE_CASE).containsMatchIn(it) }
        if (header < 0) return null
        val blocks = mutableListOf<MutableList<String>>()
        var expected = 1
        var stated: Money? = null
        for (line in lines.drop(header + 1)) {
            if (total.containsMatchIn(line)) {
                stated = moneyToken.findAll(line).lastOrNull()?.value?.let(::parseSignedMoney)
                break
            }
            val s = serial.find(line)
            // Item numbers count up from 1. "16 GB Ram" on a wrapped line is not item 16.
            if (s != null && s.groupValues[1].toInt() == expected) {
                blocks += mutableListOf(s.groupValues[2]); expected++
            } else blocks.lastOrNull()?.add(line)
        }
        if (blocks.isEmpty()) return null

        val entries = mutableListOf<Pair<String, Money>>()
        val feeFlags = mutableListOf<Boolean>()
        for (block in blocks) {
            val description = mutableListOf<String>()
            var mainAmount: Money? = null
            val extra = mutableListOf<Pair<String, Money>>()
            for (line in block) {
                if (taxOnly.matches(line) || line.startsWith("HSN", ignoreCase = true)) continue
                val m = row.find(line)
                if (m == null) { description += line; continue }
                val amount = parseSignedMoney(m.groupValues[5]) ?: continue
                val before = line.substring(0, m.range.first)
                val after = line.substring(m.range.last + 1)
                if (mainAmount == null) {
                    mainAmount = amount
                    description += before; description += after
                } else {
                    // A second row in the same item, for example "Shipping Charges".
                    extra += finishLabel(listOf(before)) to amount
                }
            }
            val amount = mainAmount ?: continue
            // Amazon titles list features after "|": keep the product name before the first one.
            val full = description.joinToString(" ")
            val name = full.split(Regex("\\s*\\|\\|?\\s*")).first().takeIf { it.trim().length >= 12 } ?: full
            val label = finishLabel(listOf(name))
            entries += label to amount; feeFlags += ItemCategorizer.isFee(label)
            extra.forEach { (l, a) -> entries += l to a; feeFlags += (ItemCategorizer.isFee(l) || l.isEmpty()) }
        }
        if (entries.isEmpty()) return null
        return toSection(entries, stated, feeFlags)
    }
}

/**
 * Column tables where each row ends with a run of amounts: Flipkart, Nykaa and Myntra.
 *
 * - Flipkart: `title qty gross discount taxable igst total` with the title on the row and wrapping below it,
 *   or (seller templates) the title on the lines above the row and codes on the row.
 * - Nykaa: the description and `SKU # / HSN#` lines come first, then a row of numbers only:
 *   `sale qty disc cgst% cgst sgst% sgst igst% igst net`. Fee rows (COD, shipping, gift wrap) have no quantity.
 * - Myntra: `qty gross discount other taxable cgst sgst igst cess total`, amounts sometimes written with "Rs".
 *
 * The last amount on a row is what was paid for it. "Grand Total" wins over a "Total" row as the stated total.
 */
internal object ColumnInvoice {
    private val decimal = Regex("^-?(?:\\d{1,3}(?:,\\d{2,3})+|\\d+)\\.\\d{1,2}$")
    private val integer = Regex("^\\d{1,4}$")
    private val currency = Regex("^(?:₹|rs\\.?|inr)$", RegexOption.IGNORE_CASE)
    private val headerWords = setOf(
        "qty", "gross", "discount", "disc", "taxable", "igst", "cgst", "sgst", "ugst", "sgst/ugst", "sgst/", "cess",
        "total", "value", "amount", "amt", "rate", "price", "mrp", "net", "sale", "charges",
    )
    private val grandTotal = Regex("^(?:grand total|total price|net payable|amount payable)\\b|\\btotal price\\s*:", RegexOption.IGNORE_CASE)
    private val totalRow = Regex("^total\\b", RegexOption.IGNORE_CASE)
    private val stop = Regex("^(?:amount in words|declaration|terms|authori[sz]ed|returns policy|customer self declaration)", RegexOption.IGNORE_CASE)
    private const val MIN_AMOUNTS = 4
    private const val MIN_NUMBER_ONLY_ROW = 5

    private class Entry(val rawLabel: String, var label: String, val amount: Money, val continues: Boolean) {
        val more = mutableListOf<String>()
    }

    private fun tokens(line: String): List<String> =
        line.replace("₹", " ").split(' ').filter { it.isNotEmpty() && !currency.matches(it) }

    private fun isHeader(line: String): Boolean {
        val t = tokens(line)
        if (t.any { decimal.matches(it) }) return false
        return t.count { it.lowercase().trim(':', '(', ')') in headerWords } >= 2
    }

    /** The text before the amounts and the row's final amount, or null when [t] is not an item row. */
    private fun rowOf(t: List<String>): Pair<String, Money>? {
        if (t.size >= MIN_NUMBER_ONLY_ROW && t.all { decimal.matches(it) || integer.matches(it) }) {
            return "" to (parseSignedMoney(t.last()) ?: return null)
        }
        val amounts = t.asReversed().takeWhile { decimal.matches(it) }.size
        if (amounts < MIN_AMOUNTS) return null
        var start = t.size - amounts
        if (start > 0 && integer.matches(t[start - 1])) start--
        return t.subList(0, start).joinToString(" ") to (parseSignedMoney(t.last()) ?: return null)
    }

    private fun lastAmount(line: String): Money? = tokens(line).lastOrNull { decimal.matches(it) }?.let(::parseSignedMoney)

    fun read(lines: List<String>): InvoiceSection? {
        val entries = mutableListOf<Entry>()
        val pending = mutableListOf<String>()
        var current: Entry? = null
        var sawHeader = false
        var ended = false
        var grand: Money? = null
        var tableTotal: Money? = null

        for (line in lines) {
            if (grandTotal.containsMatchIn(line)) { lastAmount(line)?.let { grand = it }; ended = true; continue }
            if (ended) continue
            if (isHeader(line)) { sawHeader = true; pending.clear(); current = null; continue }
            if (!sawHeader) continue
            if (stop.containsMatchIn(line)) { ended = true; continue }
            if (totalRow.containsMatchIn(line)) { tableTotal = lastAmount(line); ended = true; continue }
            val row = rowOf(tokens(line))
            if (row != null) {
                val (prefix, amount) = row
                val own = finishLabel(listOf(prefix))
                current = if (own.isNotEmpty()) {
                    Entry(prefix, own, amount, continues = true)
                } else {
                    Entry(pending.joinToString(" "), finishLabel(pending), amount, continues = false)
                }
                entries += current!!
                pending.clear()
            } else {
                current?.takeIf { it.continues }?.more?.add(line)
                pending += line
            }
        }
        if (entries.isEmpty()) return null
        entries.forEach { e -> if (e.continues && e.more.isNotEmpty()) e.label = finishLabel(listOf(e.label) + e.more) }
        val flags = entries.map { isFeeLine(it.rawLabel, it.label) }
        return toSection(entries.map { it.label to it.amount }, grand ?: tableTotal, flags)
    }
}
