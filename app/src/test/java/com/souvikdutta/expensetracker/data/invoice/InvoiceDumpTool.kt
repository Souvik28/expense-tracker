package com.souvikdutta.expensetracker.data.invoice

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.souvikdutta.expensetracker.domain.invoice.InvoiceParser
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Developer tool, not a real test. Reads every PDF in the folder named by the INVOICE_DUMP_DIR environment
 * variable and writes the extracted text and the parse result next to each file. Skipped when the variable
 * is not set, so it never runs in normal builds. Point it only at a private folder outside the repository.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class InvoiceDumpTool {

    @Test fun dump() {
        val dir = System.getenv("INVOICE_DUMP_DIR")?.let(::File)
        assumeTrue("INVOICE_DUMP_DIR not set", dir != null && dir.isDirectory)
        val context = ApplicationProvider.getApplicationContext<Context>()
        PDFBoxResourceLoader.init(context)
        dir!!.listFiles { f -> f.extension.equals("pdf", true) }!!.forEach { pdf ->
            val out = StringBuilder()
            PDDocument.load(pdf).use { doc ->
                out.appendLine("pages=${doc.numberOfPages} encrypted=${doc.isEncrypted}")
                for (sorted in listOf(true, false)) {
                    val text = PDFTextStripper().apply { sortByPosition = sorted }.getText(doc)
                    out.appendLine("===== sortByPosition=$sorted, ${text.length} chars =====")
                    out.appendLine(text)
                }
                val parsed = InvoiceParser.parse(PDFTextStripper().apply { sortByPosition = true }.getText(doc))
                out.appendLine("===== parse result =====")
                out.appendLine(parsed.toString())
            }
            File(dir, pdf.nameWithoutExtension + ".txt").writeText(out.toString())
        }
    }
}
