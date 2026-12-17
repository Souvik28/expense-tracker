package com.souvikdutta.expensetracker.data.invoice

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.souvikdutta.expensetracker.domain.invoice.InvoiceMerchant
import com.souvikdutta.expensetracker.domain.money.Money
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream

/** Writes a small made-up invoice PDF with PdfBox, then reads it back through [InvoiceReader]. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class InvoiceReaderPdfTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun pdf(lines: List<String>): ByteArray {
        PDFBoxResourceLoader.init(context)
        PDDocument().use { doc ->
            val page = PDPage()
            doc.addPage(page)
            PDPageContentStream(doc, page).use { s ->
                s.beginText()
                s.setFont(PDType1Font.HELVETICA, 10f)
                s.setLeading(14f)
                s.newLineAtOffset(40f, 740f)
                lines.forEach { s.showText(it); s.newLine() }
                s.endText()
            }
            return ByteArrayOutputStream().also { doc.save(it) }.toByteArray()
        }
    }

    @Test fun `reads items, fees and total from a PDF`() = runBlocking {
        val bytes = pdf(
            listOf(
                "TAX INVOICE",
                "Seller Name: Spwave Pvt Ltd - Sample Store",
                "Invoice No: 261108TESTX00002",
                "Date of Invoice: 08-11-2026",
                "1. Rose Petals 1 NOS 06031900 56 1 55 0 0 0 0 0 0 0 55",
                "2. Amul Butter 1 NOS 04051000 60 0 60 0 0 0 0 0 0 0 60",
                "Invoice Value 115",
                "Handling Fee (Inclusive of GST) 11.97",
                "126.97",
            )
        )
        val result = InvoiceReader(context).fromBytes(bytes)
        assertTrue(result.toString(), result is ReadResult.Ok)
        val inv = (result as ReadResult.Ok).invoice
        assertEquals(InvoiceMerchant.INSTAMART, inv.merchant)
        assertEquals(listOf("Rose Petals", "Amul Butter"), inv.items.map { it.description })
        assertEquals(Money(12697), inv.statedTotal)
        assertEquals(64, result.sha256.length)
    }

    @Test fun `a file that is not a PDF is refused`() = runBlocking {
        assertEquals(ReadResult.Failed(ReadFailure.NotPdf), InvoiceReader(context).fromBytes("hello".toByteArray()))
    }

    @Test fun `a broken PDF is reported as unreadable`() = runBlocking {
        assertEquals(ReadResult.Failed(ReadFailure.Unreadable), InvoiceReader(context).fromBytes("%PDF-1.4 broken".toByteArray()))
    }

    @Test fun `a PDF without invoice content is reported as unreadable`() = runBlocking {
        assertEquals(ReadResult.Failed(ReadFailure.Unreadable), InvoiceReader(context).fromBytes(pdf(listOf("Hello world"))))
    }
}
