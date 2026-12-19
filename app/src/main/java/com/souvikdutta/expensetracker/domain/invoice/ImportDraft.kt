package com.souvikdutta.expensetracker.domain.invoice

import com.souvikdutta.expensetracker.data.db.PaymentMethodType
import com.souvikdutta.expensetracker.domain.money.Money
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** One line of an invoice ready for review. [isFee] lines are never learned as item rules. */
data class ImportLine(
    val label: String,
    val amount: Money,
    val categoryId: Long,
    val needsCheck: Boolean,
    val isFee: Boolean = false,
    /** The category the app chose. When the user picks another one, the choice is learned. */
    val suggestedCategoryId: Long = categoryId,
) {
    val changedByUser: Boolean get() = categoryId != suggestedCategoryId
}

/** An invoice turned into an expense the user can review and save (smart-split requirement 6). */
data class ImportDraft(
    val merchantName: String?,
    /**
     * Used to refuse duplicates: merchant plus order ID, or merchant plus invoice number when there is no order ID.
     * One order is one expense, even when it was billed as several invoices. Null when neither is printed.
     */
    val invoiceKey: String?,
    /** Shown as the expense note, for example "Order 1234567890" or "Invoice 261108ABC". */
    val reference: String? = null,
    val occurredAt: Instant,
    val zoneId: ZoneId,
    val lines: List<ImportLine>,
    val total: Money,
    /** How the invoice says it was paid. The matching payment method is chosen on save. Null when it does not say. */
    val paymentType: PaymentMethodType? = null,
) {
    val linesSum: Money get() = lines.fold(Money.ZERO) { a, l -> a + l.amount }

    /** Positive when lines are short of the total, negative when they exceed it. Must be zero to save. */
    val remaining: Money get() = total - linesSum

    val canSave: Boolean get() = remaining.isZero && total.isPositive && lines.isNotEmpty() && lines.none { it.amount.isZero }

    /** Requirement 6.2: pick another category. The choice is learned on save. */
    fun withCategory(index: Int, categoryId: Long): ImportDraft =
        copy(lines = lines.mapIndexed { i, l -> if (i == index) l.copy(categoryId = categoryId, needsCheck = false) else l })

    /** Requirement 6.2: drop a line, for example a returned item. The total goes down by its amount. */
    fun withoutLine(index: Int): ImportDraft {
        val line = lines.getOrNull(index) ?: return this
        return copy(lines = lines.filterIndexed { i, _ -> i != index }, total = total - line.amount)
    }

    /** Requirement 6.3: put the unexplained difference on its own line so the draft balances. */
    fun withUnmatchedLine(categoryId: Long): ImportDraft {
        if (remaining.isZero) return this
        return copy(lines = lines + ImportLine(UNMATCHED_LABEL, remaining, categoryId, needsCheck = true))
    }

    fun withDate(at: Instant): ImportDraft = copy(occurredAt = at)

    companion object {
        const val UNMATCHED_LABEL = "Unmatched amount"
    }
}

object BuildImportDraft {

    /** Requirement 2.5: differences up to ₹1 are rounding. */
    val ROUNDING_LIMIT = Money(100)
    const val ROUNDING_LABEL = "Rounding"
    val INVOICE_TIME: LocalTime = LocalTime.NOON

    /**
     * @param fallbackCategoryId category for items nothing matches (requirement 1.4)
     * @param feeCategoryId category for fee and rounding lines (requirement 1.5)
     */
    fun build(
        invoice: ParsedInvoice,
        categorizer: ItemCategorizer,
        rules: Map<String, Long>,
        fallbackCategoryId: Long,
        feeCategoryId: Long,
        clock: Clock,
        zone: ZoneId,
    ): ImportDraft {
        val lines = mutableListOf<ImportLine>()
        invoice.items.forEach { item ->
            val c = categorizer.categorize(item.description, rules, fallbackCategoryId)
            lines += ImportLine(item.description, item.amount, c.categoryId, c.needsCheck)
        }
        invoice.fees.forEach { lines += ImportLine(it.label, it.amount, feeCategoryId, needsCheck = false, isFee = true) }

        val stated = invoice.statedTotal?.takeIf { it.isPositive }
        val computed = invoice.computedTotal
        val total = when {
            lines.isEmpty() && stated != null -> {
                // Requirement 2.6: nothing readable, so offer the total as one line to review.
                lines += ImportLine("Order total", stated, fallbackCategoryId, needsCheck = true)
                stated
            }
            stated == null -> computed
            else -> {
                val diff = stated - computed
                val abs = if (diff.isNegative) -diff else diff
                if (!diff.isZero && abs <= ROUNDING_LIMIT) {
                    lines += ImportLine(ROUNDING_LABEL, diff, feeCategoryId, needsCheck = false, isFee = true)
                }
                stated
            }
        }

        return ImportDraft(
            merchantName = invoice.merchant.merchantName,
            invoiceKey = invoice.orderId?.let { "${invoice.merchant.name}:ORDER:${it.uppercase()}" }
                ?: invoice.invoiceNumber?.let { "${invoice.merchant.name}:${it.uppercase()}" },
            reference = invoice.orderId?.let { "Order $it" } ?: invoice.invoiceNumber?.let { "Invoice $it" },
            occurredAt = occurredAt(invoice.date, clock, zone),
            zoneId = zone,
            lines = lines,
            total = total,
            paymentType = invoice.paymentType,
        )
    }

    /** Requirement 2.7: today's invoice uses the current time, an older one uses 12:00 on its date. */
    fun occurredAt(date: LocalDate?, clock: Clock, zone: ZoneId): Instant {
        val now = clock.instant()
        if (date == null || date == now.atZone(zone).toLocalDate()) return now
        return date.atTime(INVOICE_TIME).atZone(zone).toInstant()
    }
}
