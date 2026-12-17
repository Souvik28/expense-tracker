package com.souvikdutta.expensetracker.domain.invoice

import com.souvikdutta.expensetracker.domain.money.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * Fixtures follow the layout of a real Swiggy Instamart tax invoice. Names, addresses and numbers are made up.
 */
class InvoiceParserTest {

    private val instamart = """
        TAX INVOICE
        Invoice To: Test Customer Seller Name: Spwave Pvt Ltd - Sample Store
        GSTIN: Unregistered Seller GSTIN: 29AAAAA0000A1Z5
        Customer Address: Flat 1, Sample Street, Bengaluru,
        Karnataka 560001, India
        FSSAI: 10000000000000
        Order ID: 100000000000001 Address: Sample Road, Bengaluru560001
        Document: INV State: Karnataka
        Invoice No: 261108TESTX00001 Place of Supply: Karnataka
        Date of Invoice: 08-11-2026 Category: B2C
        Sr
        No
        Description of Goods Quantity UQC
        HSN
        /SAC
        Code
        Taxable
        Value
        Discount
        (Excluding
        Taxes)
        Net
        Taxable
        Value
        CGST% CGST SGST% SGST Cess% Cess
        Additional
        Cess
        Total
        Amount
        (Rs.)
        1. Rose Petals 1 NOS 06031900 56 1 55 0 0 0 0 0 0 0 55
        2.
        Home Centre Corsica
        Suvarna Iron Urli Bowl
        (25 x 6.5 cm)
        1 NOS 73269099 1,903.81 952.38 951.43 2.5 23.79 2.5 23.79 0 0 0 999
        Invoice Value 1,054
        Handling Fee (Inclusive of GST) 11.97
        1,065.97
        ANNEXURE
        Seller Name: Spwave Pvt Ltd - Sample Store
        Handling fee
        Tax Rate Taxable Value CGST SGST Total
        0% 0.62 0 0 0.62
        5% 10.81 0.27 0.27 11.35
        Amount in words: One Thousand Sixty Five Rupees Ninety Seven Paise Only
    """.trimIndent()

    @Test fun `reads the sample Instamart invoice`() {
        val inv = InvoiceParser.parse(instamart)
        assertEquals(InvoiceMerchant.INSTAMART, inv.merchant)
        assertEquals("261108TESTX00001", inv.invoiceNumber)
        assertEquals("100000000000001", inv.orderId)
        assertEquals(LocalDate.of(2026, 11, 8), inv.date)
        assertEquals(
            listOf(
                InvoiceItem("Rose Petals", Money.rupees(55)),
                InvoiceItem("Home Centre Corsica Suvarna Iron Urli Bowl (25 x 6.5 cm)", Money.rupees(999)),
            ),
            inv.items,
        )
        assertEquals(listOf(InvoiceFee("Handling Fee", Money(1197))), inv.fees)
        assertEquals(Money(106597), inv.statedTotal)
        assertEquals(Money(106597), inv.computedTotal)
    }

    @Test fun `annexure rows after the total are not read as fees or items`() {
        val inv = InvoiceParser.parse(instamart)
        assertEquals(2, inv.items.size)
        assertEquals(1, inv.fees.size)
    }

    @Test fun `description that wraps after the number row is kept`() {
        val text = """
            Spwave Pvt Ltd
            1. Amul Taaza Toned 1 NOS 04012000 30 0 30 0 0 0 0 0 0 0 30
            Milk 500 ml
            2. Onion 2 KGS 07031010 90 10 80 0 0 0 0 0 0 0 80
            Invoice Value 110
        """.trimIndent()
        val inv = InvoiceParser.parse(text)
        assertEquals(listOf("Amul Taaza Toned Milk 500 ml", "Onion"), inv.items.map { it.description })
        assertEquals(listOf(Money.rupees(30), Money.rupees(80)), inv.items.map { it.amount })
        assertTrue(inv.fees.isEmpty())
        assertEquals(Money.rupees(110), inv.statedTotal) // no fees: the invoice value is the total
    }

    @Test fun `several fees and a grand total line`() {
        val text = """
            Instamart
            1. Bread 1 NOS 19059010 40 0 40 0 0 0 0 0 0 0 40
            Item Total 40
            Delivery Fee 25
            Small Cart Fee 15.50
            Grand Total 80.50
        """.trimIndent()
        val inv = InvoiceParser.parse(text)
        assertEquals(listOf("Delivery Fee", "Small Cart Fee"), inv.fees.map { it.label })
        assertEquals(Money(8050), inv.statedTotal)
        assertEquals(Money(8050), inv.computedTotal)
    }

    @Test fun `rows that cannot be read are skipped, not guessed`() {
        val text = """
            1. Mystery item with no number row
            2. Sugar 1 NOS 17019910 50 0 50 0 0 0 0 0 0 0 50
            Invoice Value 50
        """.trimIndent()
        val inv = InvoiceParser.parse(text)
        assertEquals(listOf("Sugar"), inv.items.map { it.description })
        assertEquals(InvoiceMerchant.UNKNOWN, inv.merchant)
    }

    @Test fun `text with no items still gives the printed total`() {
        val inv = InvoiceParser.parse("Blinkit\nOrder summary\nGrand Total 345.00")
        assertEquals(InvoiceMerchant.BLINKIT, inv.merchant)
        assertTrue(inv.items.isEmpty())
        assertEquals(Money(34500), inv.statedTotal)
    }

    @Test fun `other date formats`() {
        assertEquals(LocalDate.of(2026, 12, 17), InvoiceParser.parse("Invoice Date: 17/12/2026").date)
        assertEquals(LocalDate.of(2026, 12, 7), InvoiceParser.parse("Invoice Date: 07 Dec 2026").date)
        assertEquals(LocalDate.of(2026, 12, 7), InvoiceParser.parse("Order Date: 07-Dec-2026").date)
        assertNull(InvoiceParser.parse("no date here").date)
    }

    @Test fun `merchant detection`() {
        assertEquals(InvoiceMerchant.ZEPTO, InvoiceMerchant.detect("Kiranakart Technologies"))
        assertEquals(InvoiceMerchant.BLINKIT, InvoiceMerchant.detect("Blink Commerce Pvt Ltd"))
        assertEquals(InvoiceMerchant.UNKNOWN, InvoiceMerchant.detect("Some Store"))
    }
}
