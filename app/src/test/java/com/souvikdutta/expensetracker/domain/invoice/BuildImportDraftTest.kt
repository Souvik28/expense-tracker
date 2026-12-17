package com.souvikdutta.expensetracker.domain.invoice

import com.souvikdutta.expensetracker.data.seed.DefaultCategories
import com.souvikdutta.expensetracker.domain.money.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class BuildImportDraftTest {

    private val ist = ZoneId.of("Asia/Kolkata")
    private val now = Instant.parse("2026-12-17T08:30:00Z") // 2:00 PM IST on 17 Dec
    private val clock = Clock.fixed(now, ZoneOffset.UTC)

    private val ids = DefaultCategories.groups.flatMap { it.categories }.mapIndexed { i, c -> c.name to (i + 1L) }.toMap()
    private val categorizer = ItemCategorizer(ids)
    private val groceries = ids.getValue("Groceries")
    private val fees = ids.getValue(DefaultCategories.DELIVERY_FEES)

    private fun invoice(
        items: List<InvoiceItem>,
        feeList: List<InvoiceFee> = emptyList(),
        stated: Money? = null,
        date: LocalDate? = LocalDate.of(2026, 11, 8),
        number: String? = "261108TESTX00001",
        merchant: InvoiceMerchant = InvoiceMerchant.INSTAMART,
        order: String? = "1",
    ) = ParsedInvoice(merchant, number, order, date, items, feeList, stated)

    private fun build(inv: ParsedInvoice, rules: Map<String, Long> = emptyMap()) =
        BuildImportDraft.build(inv, categorizer, rules, groceries, fees, clock, ist)

    private val sampleItems = listOf(
        InvoiceItem("Rose Petals", Money.rupees(55)),
        InvoiceItem("Home Centre Corsica Suvarna Iron Urli Bowl (25 x 6.5 cm)", Money.rupees(999)),
    )

    @Test fun `sample invoice becomes balanced, categorised lines`() {
        val d = build(invoice(sampleItems, listOf(InvoiceFee("Handling Fee", Money(1197))), Money(106597)))
        assertEquals("Instamart", d.merchantName)
        assertEquals(Money(106597), d.total)
        assertTrue(d.remaining.isZero)
        assertEquals(listOf("Rose Petals", "Home Centre Corsica Suvarna Iron Urli Bowl (25 x 6.5 cm)", "Handling Fee"), d.lines.map { it.label })
        assertEquals(
            listOf(ids["Festivals and celebrations"], ids["Home decor and furniture"], fees),
            d.lines.map { it.categoryId },
        )
        assertTrue(d.lines.none { it.needsCheck })
        assertTrue(d.lines.last().isFee)
        assertEquals("INSTAMART:ORDER:1", d.invoiceKey)
        assertEquals("Order 1", d.reference)
    }

    @Test fun `a difference of up to one rupee becomes a rounding line`() {
        val up = build(invoice(listOf(InvoiceItem("Sugar", Money(4960))), stated = Money.rupees(50)))
        assertEquals(Money(40), up.lines.single { it.label == BuildImportDraft.ROUNDING_LABEL }.amount)
        assertTrue(up.remaining.isZero)

        val down = build(invoice(listOf(InvoiceItem("Sugar", Money(5040))), stated = Money.rupees(50)))
        assertEquals(Money(-40), down.lines.single { it.label == BuildImportDraft.ROUNDING_LABEL }.amount)
        assertTrue(down.remaining.isZero)
    }

    @Test fun `a larger difference is left for the user to fix`() {
        val d = build(invoice(listOf(InvoiceItem("Sugar", Money.rupees(40))), stated = Money.rupees(50)))
        assertEquals(Money.rupees(10), d.remaining)
        assertTrue(d.lines.none { it.label == BuildImportDraft.ROUNDING_LABEL })
    }

    @Test fun `no stated total uses the sum of lines`() {
        val d = build(invoice(sampleItems, stated = null))
        assertEquals(Money.rupees(1054), d.total)
        assertTrue(d.remaining.isZero)
    }

    @Test fun `no readable items offers the total as one line to review`() {
        val d = build(invoice(emptyList(), stated = Money.rupees(345), merchant = InvoiceMerchant.BLINKIT))
        val line = d.lines.single()
        assertEquals(Money.rupees(345), line.amount)
        assertEquals(groceries, line.categoryId)
        assertTrue(line.needsCheck)
        assertEquals("Blinkit", d.merchantName)
    }

    @Test fun `unknown items need a check, and learned rules apply`() {
        val items = listOf(InvoiceItem("Zxq Gadget", Money.rupees(10)))
        assertTrue(build(invoice(items)).lines.single().needsCheck)
        val taught = build(invoice(items), rules = mapOf("zxq gadget" to ids.getValue("Electronics and gadgets")))
        assertFalse(taught.lines.single().needsCheck)
        assertEquals(ids["Electronics and gadgets"], taught.lines.single().categoryId)
    }

    @Test fun `older invoice is dated at noon, today's invoice uses the current time`() {
        val old = build(invoice(sampleItems))
        assertEquals(LocalDate.of(2026, 11, 8).atTime(12, 0).atZone(ist).toInstant(), old.occurredAt)
        val today = build(invoice(sampleItems, date = LocalDate.of(2026, 12, 17)))
        assertEquals(now, today.occurredAt)
        assertEquals(now, build(invoice(sampleItems, date = null)).occurredAt)
    }

    @Test fun `review edits keep the draft consistent`() {
        val d = build(invoice(sampleItems, listOf(InvoiceFee("Handling Fee", Money(1197))), Money(106597)))
        assertTrue(d.canSave)

        val recat = d.withCategory(0, ids.getValue("Gifts"))
        assertEquals(ids["Gifts"], recat.lines[0].categoryId)
        assertTrue(recat.lines[0].changedByUser)
        assertTrue(recat.canSave)

        val removed = d.withoutLine(1) // the urli bowl was returned
        assertEquals(Money(106597 - 99900), removed.total)
        assertTrue(removed.remaining.isZero)
        assertEquals(2, removed.lines.size)
        assertEquals(d, d.withoutLine(99))
    }

    @Test fun `an unmatched difference can be added as its own line`() {
        val d = build(invoice(listOf(InvoiceItem("Sugar", Money.rupees(40))), stated = Money.rupees(50)))
        assertTrue(!d.canSave)
        val fixed = d.withUnmatchedLine(groceries)
        assertTrue(fixed.canSave)
        val line = fixed.lines.last()
        assertEquals(ImportDraft.UNMATCHED_LABEL, line.label)
        assertEquals(Money.rupees(10), line.amount)
        assertTrue(line.needsCheck)
        assertEquals(fixed, fixed.withUnmatchedLine(groceries))
    }

    @Test fun `duplicate key prefers the order ID, then the invoice number`() {
        assertEquals("INSTAMART:261108TESTX00001", build(invoice(sampleItems, order = null)).invoiceKey)
        assertEquals("Invoice 261108TESTX00001", build(invoice(sampleItems, order = null)).reference)
        assertNull(build(invoice(sampleItems, number = null, order = null)).invoiceKey)
    }
}
