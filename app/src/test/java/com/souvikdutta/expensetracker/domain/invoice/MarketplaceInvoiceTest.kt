package com.souvikdutta.expensetracker.domain.invoice

import com.souvikdutta.expensetracker.data.db.PaymentMethodType
import com.souvikdutta.expensetracker.data.seed.DefaultCategories
import com.souvikdutta.expensetracker.domain.money.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * Fixtures copy the layout of real Amazon.in, Flipkart and Nykaa invoices as PdfBox extracts them
 * (sorted by position, the way the app reads them). Every name, address, number and ID is made up.
 * The Myntra fixture follows Myntra's published column headings; it has not been checked against a real file yet.
 */
class MarketplaceInvoiceTest {

    private fun money(text: String) = Money.parse(text)!!
    private fun ParsedInvoice.labels() = items.map { it.description }

    // ----- Amazon -----

    private val amazon = """
        Tax Invoice/Bill of Supply/Cash Memo
        (Original for Recipient)
        Sold By : Billing Address :
        SAMPLE TRADERS PRIVATE LIMITED Test Customer
        * Unit 1, Sample Industrial Area Flat 2, Sample Street
        Bengaluru, KARNATAKA, 560001 Bengaluru, KARNATAKA, 560002
        PAN No: AAAAA0000A
        GST Registration No: 29AAAAA0000A1Z5 Shipping Address :
        Place of supply: KARNATAKA
        Order Number: 408-1111111-2222222 Invoice Number : TST1-123456
        Order Date: 05.11.2026 Invoice Details : KA-TST1-1-2627
        Invoice Date : 06.11.2026
        Sl. Net Tax Tax Tax Total
        Description Unit Price Qty
        No Amount Rate Type Amount Amount
        1 Sample Wireless Earbuds with 40H Playtime | Bluetooth 5.3 |
        Black | B0TESTASIN ( SKU-1 ) ₹1,270.34 1 ₹1,270.34 18% IGST ₹228.66 ₹1,499.00
        HSN:85183020
        2 Sample Cotton Bedsheet for Double Bed ₹421.88 2 ₹843.76 12% IGST ₹101.24 ₹945.00
        HSN:63041990
        Shipping Charges ₹33.90 ₹33.90 18% IGST ₹6.10 ₹40.00
        TOTAL: ₹336.00 ₹2,484.00
        Amount in Words:
        Two Thousand Four Hundred Eighty-four only
        For SAMPLE TRADERS PRIVATE LIMITED:
        Authorized Signatory
        *ASSPL-Amazon Seller Services Pvt. Ltd., ARIPL-Amazon Retail India Pvt. Ltd. (only where Amazon Retail India Pvt. Ltd. fulfillment center is co-located)
        Page 1 of 1
    """.trimIndent()

    @Test fun `Amazon items, wrapped titles, quantity and shipping`() {
        val inv = InvoiceParser.parse(amazon)
        assertEquals(InvoiceMerchant.AMAZON, inv.merchant)
        assertEquals("408-1111111-2222222", inv.orderId)
        assertEquals("TST1-123456", inv.invoiceNumber)
        assertEquals(LocalDate.of(2026, 11, 5), inv.date)
        assertEquals(listOf("Sample Wireless Earbuds with 40H Playtime", "Sample Cotton Bedsheet for Double Bed"), inv.labels())
        assertEquals(listOf(money("1499"), money("945")), inv.items.map { it.amount })
        assertEquals(listOf(InvoiceFee("Shipping Charges", money("40"))), inv.fees)
        assertEquals(money("2484"), inv.statedTotal)
        assertEquals(inv.statedTotal, inv.computedTotal)
    }

    @Test fun `Amazon with CGST and SGST on two lines`() {
        val text = """
            Tax Invoice/Bill of Supply/Cash Memo
            Order Number: 404-0000000-0000001 Invoice Number : TST2-1
            Order Date: 01.12.2026
            Sl. No Description Unit Price Qty Net Amount Tax Rate Tax Type Tax Amount Total Amount
            1 Sample Herbal Face Wash 100 ml ₹168.64 1 ₹168.64 9% CGST ₹15.18 ₹199.00
            9% SGST ₹15.18
            HSN:34013019
            TOTAL: ₹30.36 ₹199.00
            amazon.in
        """.trimIndent()
        val inv = InvoiceParser.parse(text)
        assertEquals(listOf(InvoiceItem("Sample Herbal Face Wash 100 ml", money("199"))), inv.items)
        assertEquals(money("199"), inv.statedTotal)
    }

    // Layout of a real Amazon invoice with the column headings run together ("UnitPrice", "NetAmount") and two payments.
    private val amazonRunTogether = """
        Tax Invoice/Bill of Supply/Cash Memo
        (Original for Recipient)
        Please note that this invoice is not a demand for payment
        Page 1 of 1
        For SAMPLE RETAIL PRIVATE LIMITED:
        Authorized Signatory
        Order Number: 407-0000000-1111111 Invoice Number : TSTQ-111111
        Order Date: 29.11.2026 Invoice Details : KA-TSTQ-1-2627
        Invoice Date : 29.11.2026
        Sl.
        No Description UnitPrice Qty NetAmount
        Tax
        Rate
        Tax
        Type
        Tax
        Amount
        Total
        Amount
        1 SAMPLE Air Fryer AF100/00, touch panel, 6.2L, Extra Large,
        100% Food Safe | with touch panel, uses up to 90% less fat,
        1700W, with Rapid Air Technology (Black),Cooking window |
        B0TESTASIN ( B0TESTASIN )
        HSN:85166000
        ₹7,838.14 1 ₹7,838.14 9% CGST ₹705.43 ₹9,249.00
        9% SGST ₹705.43
        TOTAL: ₹1,410.86 ₹9,249.00
        Amount in Words:
        Nine Thousand Two Hundred Forty-nine only
        Whether tax is payable under reverse charge - No
        Payment Transaction ID:
        1112kLWekbnCoRJXmLE4OgKuU
        Date & Time: 29/11/2026, 16:57:53
        hrs Invoice Value:
        9,249.00
        Mode of Payment:
        Promotion
        Payment Transaction ID: 2cDFwC7cPCXvoTygBT8S Date & Time: 29/11/2026, 16:57:46
        hrs
        Mode of Payment: Credit
        Card
        Sold By :
        SAMPLE RETAIL PRIVATE LIMITED
        *ASSPL-Amazon Seller Services Pvt. Ltd., ARIPL-Amazon Retail India Pvt. Ltd.
    """.trimIndent()
    @Test fun `Amazon invoice with run-together column headings is read, and its payment mode is found`() {
        val inv = InvoiceParser.parse(amazonRunTogether)
        assertEquals(listOf("SAMPLE Air Fryer AF100/00, touch panel, 6.2L, Extra Large, 100% Food Safe"), inv.labels())
        assertEquals(listOf(money("9249")), inv.items.map { it.amount })
        assertEquals(money("9249"), inv.statedTotal)
        assertEquals(PaymentMethodType.CREDIT_CARD, inv.paymentType)
    }
    @Test fun `an Amazon invoice with an unknown table still offers its printed total`() {
        val text = """
            Tax Invoice/Bill of Supply/Cash Memo
            Order Number: 407-0000000-2222222 Invoice Number : TSTQ-2
            Order Date: 02.12.2026
            Item Cost Whatever
            1 Some product the parser cannot place 4,999.00
            Invoice Value:
            4,999.00
            Mode of Payment: UPI
            amazon.in
        """.trimIndent()
        val inv = InvoiceParser.parse(text)
        assertEquals(money("4999"), inv.statedTotal)
        assertEquals(PaymentMethodType.UPI, inv.paymentType)
    }
    @Test fun `payment mode is read from Amazon text and ignores promotions`() {
        fun mode(s: String) = InvoiceParser.parse("amazon.in\n$s").paymentType
        assertEquals(PaymentMethodType.DEBIT_CARD, mode("Mode of Payment: Debit\nCard"))
        assertEquals(PaymentMethodType.CASH, mode("Mode of Payment: Cash on Delivery"))
        assertEquals(null, mode("Mode of Payment:\nPromotion"))
        assertEquals(null, mode("no payment section"))
    }
    @Test fun `Amazon file with a fee invoice and a goods invoice adds both`() {
        val fee = """
            Tax Invoice/Bill of Supply/Cash Memo
            Sold By : Billing Address :
            Amazon Seller Services Private Limited Test Customer
            Order Number: 408-3333333-4444444 Invoice Number : IBD-26-0000001
            Order Date: 24.09.2026
            Sl. No Description Unit Price Qty Net Amount Tax Rate Tax Type Tax Amount Total Amount
            1 Offer Processing Fees ₹168.64 ₹168.64 18% IGST ₹30.36 ₹199.00
            TOTAL: ₹30.36 ₹199.00
            Amount in Words:
        """.trimIndent()
        val goods = amazon.replace("408-1111111-2222222", "408-3333333-4444444")
        val inv = InvoiceParser.parse(fee + "\n" + goods)
        assertEquals(2, inv.invoiceCount)
        assertEquals(listOf("Offer Processing Fees", "Shipping Charges"), inv.fees.map { it.label })
        assertEquals(money("2683"), inv.statedTotal)
        assertEquals(inv.statedTotal, inv.computedTotal)
    }

    // ----- Flipkart -----

    private val flipkart = """
        Tax Invoice
        Sold By: Sample Retail Private Limited ,
        Ship-from Address: Sample Warehouse, Sample Village, Bengaluru, Karnataka, India - 560100, IN-KA
        GSTIN - 29AAAAA1111A1Z1
        Invoice Number # TESTFEE0000001
        Order ID: OD100000000000000001 Billing Address
        Order Date: 03-10-2026 Test Customer
        Invoice Date: 04-10-2026 Sample Town 560003 Karnataka
        Description Qty Gross Discount Taxable IGST ₹ Total ₹
        Amount ₹ value ₹
        SAC: 998599 Offer Handling Fee 1 99.00 0.00 83.90 15.10 99.00
        IGST: 18.0 %
        Total 1 99.00 0.00 83.90 15.10 99.00
        Grand Total ₹ 99.00
        Sample Retail Private Limited
        Contact Flipkart: 1800 000 0000 || www.flipkart.com/helpcentre
        Tax Invoice
        Sold By: Sample Retail Private Limited ,
        Invoice Number # TESTGDS0000001
        Order ID: OD100000000000000001 Bill To Ship To
        Order Date: 03-10-2026 Test Customer Test Customer
        Total items: 2
        Product Title Qty Gross Discount ₹ Taxable IGST ₹ Total ₹
        Amount ₹ Value ₹
        Handsets SAMPLE Phone 5G (Blue, 128 1 19999.00 -1000.00 16100.85 2898.15 18999.00
        FSN: GB)
        MOBTESTFSN000001 Warranty: Brand Warranty for 1 Year
        HSN/SAC: 85171300 1. [IMEI/Serial No: 000000000000001 ]
        IGST: 18.0 %
        Product Exchange Exchange of Old Phone 1 -2000.00 0.00 0.00 0.00 -2000.00
        FSN: PEXTESTFSN00001 2
        HSN/SAC: 85171300
        Total 2 17999.00 -1000.00 16100.85 2898.15 16999.00
        Grand Total ₹ 16999.00
        Returns Policy: At Flipkart we try to deliver perfectly each and every time.
    """.trimIndent()

    @Test fun `Flipkart goods with a wrapped title, an exchange credit and a fee invoice`() {
        val inv = InvoiceParser.parse(flipkart)
        assertEquals(InvoiceMerchant.FLIPKART, inv.merchant)
        assertEquals("OD100000000000000001", inv.orderId)
        assertEquals("TESTFEE0000001", inv.invoiceNumber)
        assertEquals(LocalDate.of(2026, 10, 3), inv.date)
        assertEquals(2, inv.invoiceCount)
        assertEquals(listOf("Handsets SAMPLE Phone 5G (Blue, 128 GB)", "Product Exchange Exchange of Old Phone 2"), inv.labels())
        assertEquals(listOf(money("18999"), -money("2000")), inv.items.map { it.amount })
        assertEquals(listOf(InvoiceFee("Offer Handling Fee", money("99"))), inv.fees)
        assertEquals(money("17098"), inv.statedTotal)
        assertEquals(inv.statedTotal, inv.computedTotal)
    }

    @Test fun `Flipkart seller template with the title above the row`() {
        val text = """
            Tax Invoice Order Id: OD200000000000000002 Invoice No: FAATEST0000001 GSTIN: 29AAAAA2222A1Z2
            Order Date: 02-10-2026, 11:34 PM Invoice Date: 02-10-2026, 11:34 PM PAN: AAAAA2222A
            Sold By Shipping ADDRESS Billing Address
            SAMPLE FURNITURE PRIVATE LIMITED, Test Customer, Test Customer,
            Product Description Qty Gross
            Amount Discount Taxable
            Value IGST CESS Total
            Sample Engineered Wood 3
            Door Wardrobe Walnut with
            Drawer | HSN: 94036000 | IGST: 18.00%
            TESTSKU0000WARD | IMEI/SrNo: | CESS: 0.00% 1 18000.00 -6000.00 10169.49 1830.51 0.00 12000.00
            [[]]
            Handling Fee 1 0.00 0 0.00 0.00 0.00 0.00
            TOTAL QTY: 1 TOTAL PRICE: 12000.00
            All values are in INR
            Declaration
            Ordered Through Flipkart
        """.trimIndent()
        val inv = InvoiceParser.parse(text)
        assertEquals(InvoiceMerchant.FLIPKART, inv.merchant)
        assertEquals("FAATEST0000001", inv.invoiceNumber)
        assertEquals(listOf(InvoiceItem("Sample Engineered Wood 3 Door Wardrobe Walnut with Drawer", money("12000"))), inv.items)
        assertTrue(inv.fees.isEmpty()) // a zero handling fee is left out
        assertEquals(money("12000"), inv.statedTotal)
    }

    // ----- Nykaa -----

    private val nykaa = """
        Registered Address for Nykaa E-Retail Limited
        For more information on your order or to return an item write to support@nykaa.com
        PAGE 1 / 3
        RETAIL / TAX INVOICE
        SHIPPING & BILLING
        ADDRESS :
        Order# : NYK-100000000-2000000-1
        Date : 14/11/2026
        Test Customer
        1 Sample Street Kolkata
        INDIA - 700001
        Delivery # : KOL000000001
        INVOICE # : KOL000000002 SOLD BY : KOL-NYKAA E-RETAIL LIMITED | GSTIN # :
        19AAAAA3333A1Z3
        Product Description SALE
        PRICE
        QTY DISC CGST SGST/UGST IGST NET
        AMT
        Rate Amt Rate Amt Rate Amt
        Sample Black Liquid
        Eyeliner(1ml)(Black)
        SKU # SAMPL00000001
        HSN# : 33042000
        259.00 1 0.00 9.00 19.75 9.00 19.75 0.00 0.00 259.00
        Sample Lip - Therapy
        Cocoa Butter(17gm)
        SKU # SAMPL00000002
        HSN# : 33041000
        272.00 1 0.00 9.00 20.75 9.00 20.75 0.00 0.00 272.00
        Registered Address for Nykaa E-Retail Limited
        PAGE 2 / 3
        INVOICE # : KOL000000002 SOLD BY : KOL-NYKAA E-RETAIL LIMITED | GSTIN # :
        Product Description SALE
        PRICE
        QTY DISC CGST SGST/UGST IGST NET
        AMT
        Rate Amt Rate Amt Rate Amt
        Sample Hyaluron Purifying
        Shampoo(340 ml)
        SKU # SAMPL00000003
        HSN# : 33051090
        493.00 1 0.00 2.50 11.74 2.50 11.74 0.00 0.00 493.00
        COD Charge
        HSN# : 999799
        0.00 0.00 0.00 0.00 0.00 0.00 0.00 0.00 0.00
        Shipping & Platform
        Fees
        HSN# : 996819
        5.00 0.00 9.00 0.38 9.00 0.38 0.00 0.00 5.00
        GiftWrap Charge
        HSN# : 998541
        0.00 0.00 0.00 0.00 0.00 0.00 0.00 0.00 0.00
        1029.00
        PAGE 3 / 3
        DISCOUNT () : INR 0.00
        WALLET : INR 0.00
        TAX AMOUNT : INR 105.48
        ROUND OFF : INR 0.00
        GRAND TOTAL : INR 1029.00
        Declaration I : Tax is not payable on reverse charge basis.
    """.trimIndent()

    @Test fun `Nykaa items across pages, fee rows and the grand total`() {
        val inv = InvoiceParser.parse(nykaa)
        assertEquals(InvoiceMerchant.NYKAA, inv.merchant)
        assertEquals("NYK-100000000-2000000-1", inv.orderId)
        assertEquals("KOL000000002", inv.invoiceNumber)
        assertEquals(LocalDate.of(2026, 11, 14), inv.date)
        assertEquals(1, inv.invoiceCount)
        assertEquals(
            listOf("Sample Black Liquid Eyeliner(1ml)(Black)", "Sample Lip - Therapy Cocoa Butter(17gm)", "Sample Hyaluron Purifying Shampoo(340 ml)"),
            inv.labels(),
        )
        assertEquals(listOf(money("259"), money("272"), money("493")), inv.items.map { it.amount })
        assertEquals(listOf(InvoiceFee("Shipping & Platform Fees", money("5"))), inv.fees) // zero COD and gift wrap are left out
        assertEquals(money("1029"), inv.statedTotal)
        assertEquals(inv.statedTotal, inv.computedTotal)
    }

    // ----- Myntra (assumed layout) -----

    @Test fun `Myntra seller invoice and Myntra fee invoice, with Rs before amounts`() {
        val text = """
            Tax Invoice
            Sold by: Sample Fashion Retail Private Limited
            Order Number: 1234567890123456 Invoice Number: TSTMYN0000001
            Order Date: 12-11-2026 Invoice Date: 12-11-2026
            Product Description HSN Qty Gross Amount Discount Other Charges Taxable Amount CGST SGST/ Ugst Igst Cess Total Amount
            1 Sample Men Slim Fit Jeans 62034200 1 Rs 2499.00 Rs 1500.00 Rs 0.00 Rs 891.96 Rs 0.00 Rs 0.00 Rs 107.04 Rs 0.00 Rs 999.00
            TOTAL Rs 999.00
            Tax Invoice
            Sold by: Myntra Designs Private Limited
            Order Number: 1234567890123456 Invoice Number: TSTMYNSVC0001
            Description SAC Qty Gross Amount Discount Taxable Amount IGST Total Amount
            1 Platform Fee 999799 1 Rs 20.00 Rs 0.00 Rs 16.95 Rs 3.05 Rs 20.00
            TOTAL Rs 20.00
        """.trimIndent()
        val inv = InvoiceParser.parse(text)
        assertEquals(InvoiceMerchant.MYNTRA, inv.merchant)
        assertEquals(2, inv.invoiceCount)
        assertEquals(listOf(InvoiceItem("Sample Men Slim Fit Jeans", money("999"))), inv.items)
        assertEquals(listOf(InvoiceFee("Platform Fee", money("20"))), inv.fees)
        assertEquals(money("1019"), inv.statedTotal)
    }

    // ----- shared -----

    @Test fun `store default categories exist in the seeded list`() {
        val names = DefaultCategories.groups.flatMap { g -> g.categories.map { it.name } }.toSet()
        InvoiceMerchant.entries.mapNotNull { it.defaultCategory }.forEach { assertTrue(it, it in names) }
    }

    @Test fun `marketplace items land in sensible categories`() {
        val ids = DefaultCategories.groups.flatMap { g -> g.categories.map { it.name } }.withIndex().associate { (i, n) -> n to i.toLong() }
        val c = ItemCategorizer(ids)
        fun cat(name: String) = ids.entries.first { it.value == c.categorize(name, emptyMap(), -1).categoryId }.key
        assertEquals("Personal care, salon and spa", cat("Sample Black Liquid Eyeliner(1ml)(Black)"))
        assertEquals("Personal care, salon and spa", cat("Sample Lip - Therapy Cocoa Butter(17gm)"))
        assertEquals("Clothing and footwear", cat("Sample Men Slim Fit Jeans"))
        assertEquals("Electronics and gadgets", cat("Handsets SAMPLE Phone 5G (Blue, 128 GB)"))
        assertEquals("Home decor and furniture", cat("Sample Engineered Wood 3 Door Wardrobe Walnut with Drawer"))
        assertEquals("Electronics and gadgets", cat("SAMPLE Air Fryer AF100/00, touch panel, 6.2L, Extra Large, 100% Food Safe"))
        assertTrue(ItemCategorizer.isFee("Shipping & Platform Fees"))
        assertTrue(ItemCategorizer.isFee("Offer Processing Fees"))
    }
}
