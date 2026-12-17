package com.souvikdutta.expensetracker.domain.invoice

import com.souvikdutta.expensetracker.data.seed.DefaultCategories
import com.souvikdutta.expensetracker.domain.money.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Text as PdfBox extracts it from a real Blinkit "merged" invoice PDF: one order billed by two sellers.
 * Names, addresses, GSTINs, licence numbers, order and invoice numbers are made up. Items and amounts are kept.
 */
class BlinkitInvoiceTest {

    private val merged = """
        Tax	Invoice
        Sold	By	/	Seller
        Sample	Fresh	Foods	Private	Limited
        1,	Sample	Road,	Bengaluru,	Karnataka	560001
        560001
        GSTIN :	29AAAAA0000A1Z5
        FSSAI	License	Number :	10000000000001
        CIN :	U00000KA2015PTC000001 Invoice	Number:	C000001T00000001
        PAN :	AAAAA0000A
        Invoice	To Order	Id :	1234567890
        Name :	Test	Customer Invoice	Date :	2026-12-17
        Address :	Flat	1,	Sample	Street,	Bengaluru Place	of	Supply :	Karnataka
        Pin	code :	560001
        State :	Karnataka
        Sr. UPC Item	Description MRP Discou Qty. Taxable CGST CGST SGST SGST Cess Addition Total
        no nt Value (%) (INR) (%) (INR) (%) al	Cess
        Val
        1 8904043551 Modern	100%	Whole	Wheat	Bread 65.00 0.00 1 65.00 0.00 0.00 0.00 0.00 0.00 0.00 65.00
        548 (Zero	Maida)(Pack)	(HSN-
        19051000)
        - - Delivery	and	other	charges - - - 1.13 0.00 0.00 0.00 0.00 0.00 0.00 1.13
        2 5511803001 Coriander	(Without	Roots)(Pack) 19.00 0.00 1 19.00 0.00 0.00 0.00 0.00 0.00 0.00 19.00
        000 (HSN-09092190)
        - - Delivery	and	other	charges - - - 0.33 0.00 0.00 0.00 0.00 0.00 0.00 0.33
        3 9901133000 Potato(Pack)	(HSN-07011000) 32.00 0.00 1 32.00 0.00 0.00 0.00 0.00 0.00 0.00 32.00
        001
        - - Delivery	and	other	charges - - - 0.56 0.00 0.00 0.00 0.00 0.00 0.00 0.56
        4 5512458010 Onion(Pack)	(HSN-07081000) 57.00 0.00 1 57.00 0.00 0.00 0.00 0.00 0.00 0.00 57.00
        000
        - - Delivery	and	other	charges - - - 0.99 0.00 0.00 0.00 0.00 0.00 0.00 0.99
        5 8904305601 FreshToHome	Indian	Prawns 255.00 35.00 1 220.00 0.00 0.00 0.00 0.00 0.00 0.00 220.00
        783 (Peeled	&	Deveined)(Pouch)
        (HSN-03063500)
        - - Delivery	and	other	charges - - - 3.82 0.00 0.00 0.00 0.00 0.00 0.00 3.82
        6 8132100004 IFB	Fresh	Catch	Medium	Prawns 215.00 32.00 1 174.29 2.50 4.36 2.50 4.36 0.00 0.00 183.00
        14 (Peeled,	Deveined)	(HSN-
        03061790)
        - - Delivery	and	other	charges - - - 3.03 2.50 0.08 2.50 0.08 0.00 0.00 3.18
        Total 6 577.14 4.43 4.43 586.01
        Amount	in	Words:	Rupees	Five	Hundred	Eighty	Six	and	One	Paisa	Only
        Blink	Commerce	Private	Limited
        GSTIN 06AAAAA0000A1Z5 PAN AAAAA0000A
        Authorised	Signatory
        Annexure
        S.No. Nature	of	charge Tax	Rate Cess	Rate Taxable	Value CGST SGST Cess
        1 Handling	charge 0.00 0.00 6.830 0.000 0.000 0.000
        2 Handling	charge 5.00 0.00 3.029 0.076 0.076 0.000
        Total 9.859 0.076 0.076 0.000
        Terms	&	Conditions:
        1.	 If	you	have	any	issues	or	queries	in	respect	of	your	order,	please	contact	customer	chat	support	through	Blinkit	platform
        Tax	Invoice
        Sold	By	/	Seller
        BLINK	COMMERCE	PRIVATE	LIMITED
        1,	Sample	Road,	Bengaluru,	Karnataka	560001
        GSTIN :	29AAAAA0000A2Z5
        CIN :	U00000KA2015PTC000002 Invoice	Number:	C000002T00000002
        Invoice	To Order	Id :	1234567890
        Name :	Test	Customer Invoice	Date :	2026-12-17
        Sr. UPC Item	Description MRP Discou Qty. Taxable CGST CGST SGST SGST Cess Addition Total
        no nt Value (%) (INR) (%) (INR) (%) al	Cess
        Val
        1 8906007281 Fortune	Xpert	Pro	Sugar 220.00 48.00 1 163.81 2.50 4.09 2.50 4.09 0.00 0.00 172.00
        980 Conscious	Blended	Cooking
        Oil(Pack)	(HSN-15079010)
        - - Delivery	and	other	charges - - - 2.85 2.50 0.07 2.50 0.07 0.00 0.00 2.99
        Total 1 166.66 4.17 4.17 174.99
        Amount	in	Words:	Rupees	One	Hundred	Seventy	Four	and	Ninety	Nine	Paisa	Only
        Annexure
        S.No. Nature	of	charge Tax	Rate Cess	Rate Taxable	Value CGST SGST Cess
        1 Handling	charge 5.00 0.00 2.848 0.071 0.071 0.000
        Total 2.848 0.071 0.071 0.000
    """.trimIndent()

    @Test fun `reads both invoices of a merged Blinkit order`() {
        val inv = InvoiceParser.parse(merged)
        assertEquals(InvoiceMerchant.BLINKIT, inv.merchant)
        assertEquals(2, inv.invoiceCount)
        assertEquals("1234567890", inv.orderId)
        assertEquals(LocalDate.of(2026, 12, 17), inv.date)
        assertEquals(
            listOf(
                "Modern 100% Whole Wheat Bread (Zero Maida)",
                "Coriander (Without Roots)",
                "Potato",
                "Onion",
                "FreshToHome Indian Prawns (Peeled & Deveined)",
                "IFB Fresh Catch Medium Prawns (Peeled, Deveined)",
                "Fortune Xpert Pro Sugar Conscious Blended Cooking Oil",
            ),
            inv.items.map { it.description },
        )
        assertEquals(
            listOf(65, 19, 32, 57, 220, 183, 172).map { Money.rupees(it.toLong()) },
            inv.items.map { it.amount },
        )
    }

    @Test fun `per-item delivery charges become one fee and the annexure is not counted again`() {
        val inv = InvoiceParser.parse(merged)
        assertEquals(listOf(InvoiceFee("Delivery and other charges", Money.rupees(13))), inv.fees)
        assertEquals(Money.rupees(761), inv.statedTotal) // 586.01 + 174.99
        assertEquals(Money.rupees(761), inv.computedTotal)
    }

    @Test fun `becomes a balanced, categorised draft`() {
        val ids = DefaultCategories.groups.flatMap { it.categories }.mapIndexed { i, c -> c.name to (i + 1L) }.toMap()
        val names = ids.entries.associate { it.value to it.key }
        val clock = Clock.fixed(Instant.parse("2026-12-17T08:30:00Z"), ZoneOffset.UTC)
        val draft = BuildImportDraft.build(
            InvoiceParser.parse(merged), ItemCategorizer(ids), emptyMap(),
            ids.getValue("Groceries"), ids.getValue(DefaultCategories.DELIVERY_FEES), clock, ZoneId.of("Asia/Kolkata"),
        )
        assertEquals("Blinkit", draft.merchantName)
        assertEquals("BLINKIT:ORDER:1234567890", draft.invoiceKey)
        assertEquals(Money.rupees(761), draft.total)
        assertTrue(draft.canSave)
        assertEquals(
            listOf(
                "Groceries", "Fruits and vegetables", "Fruits and vegetables", "Fruits and vegetables",
                "Groceries", "Groceries", "Groceries", DefaultCategories.DELIVERY_FEES,
            ),
            draft.lines.map { names[it.categoryId] },
        )
        assertTrue(draft.lines.none { it.needsCheck })
    }

    @Test fun `the Instamart layout still works after the Blinkit changes`() {
        val text = """
            TAX INVOICE
            Seller Name: Spwave Pvt Ltd - Sample Store
            Invoice No: 261108TESTX00001
            Date of Invoice: 08-11-2026
            1. Rose Petals 1 NOS 06031900 56 1 55 0 0 0 0 0 0 0 55
            Invoice Value 55
            Handling Fee (Inclusive of GST) 11.97
            66.97
        """.trimIndent()
        val inv = InvoiceParser.parse(text)
        assertEquals(1, inv.invoiceCount)
        assertEquals(listOf(InvoiceItem("Rose Petals", Money.rupees(55))), inv.items)
        assertEquals(Money(6697), inv.statedTotal)
        assertEquals(LocalDate.of(2026, 11, 8), inv.date)
    }
}
