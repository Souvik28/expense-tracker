package com.souvikdutta.expensetracker

import android.net.Uri
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.souvikdutta.expensetracker.data.db.AppDatabase
import com.souvikdutta.expensetracker.data.seed.CategorySeeder
import com.souvikdutta.expensetracker.ui.TestTags
import com.souvikdutta.expensetracker.ui.invoice.SharedInvoice
import com.souvikdutta.expensetracker.ui.invoice.SharedInvoiceInbox
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File
import javax.inject.Inject

/** Smart-split end to end: a PDF shared to the app is read, reviewed and saved, and shows up on the home list. */
@HiltAndroidTest
class InvoiceImportFlowTest {

    @get:Rule(order = 0) val hilt = HiltAndroidRule(this)
    @get:Rule(order = 1) val compose = createAndroidComposeRule<MainActivity>()

    @Inject lateinit var db: AppDatabase
    @Inject lateinit var seeder: CategorySeeder
    @Inject lateinit var inbox: SharedInvoiceInbox

    @Before fun setUp() {
        hilt.inject()
        runBlocking {
            withContext(Dispatchers.IO) { db.clearAllTables() }
            seeder.seedIfNeeded()
        }
    }

    /** A made-up invoice in the Swiggy Instamart layout. */
    private fun samplePdf(): Uri {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        PDFBoxResourceLoader.init(context)
        val lines = listOf(
            "TAX INVOICE",
            "Seller Name: Spwave Pvt Ltd - Sample Store",
            "Invoice No: 261108TESTX09999",
            "Date of Invoice: 08-11-2026",
            "1. Rose Petals 1 NOS 06031900 56 1 55 0 0 0 0 0 0 0 55",
            "2. Amul Butter 1 NOS 04051000 60 0 60 0 0 0 0 0 0 0 60",
            "Invoice Value 115",
            "Handling Fee (Inclusive of GST) 11.97",
            "126.97",
        )
        val file = File(context.cacheDir, "flow-test.pdf")
        PDDocument().use { doc ->
            val page = PDPage(); doc.addPage(page)
            PDPageContentStream(doc, page).use { s ->
                s.beginText(); s.setFont(PDType1Font.HELVETICA, 10f); s.setLeading(14f); s.newLineAtOffset(40f, 740f)
                lines.forEach { s.showText(it); s.newLine() }
                s.endText()
            }
            doc.save(file)
        }
        return Uri.fromFile(file)
    }

    /** Waits for [matcher]. On timeout the error lists the texts on screen, so a failure says where the flow stopped. */
    private fun waitFor(matcher: androidx.compose.ui.test.SemanticsMatcher, timeoutMs: Long = 15_000) {
        try {
            compose.waitUntil(timeoutMs) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
        } catch (e: androidx.compose.ui.test.ComposeTimeoutException) {
            val texts = compose.onAllNodes(androidx.compose.ui.test.isRoot()).fetchSemanticsNodes().flatMap { root ->
                fun walk(n: androidx.compose.ui.semantics.SemanticsNode): List<String> =
                    n.config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.Text) { emptyList() }.map { it.text } +
                        n.children.flatMap(::walk)
                walk(root)
            }
            throw AssertionError("Timed out waiting for ${matcher.description}. On screen: $texts", e)
        }
    }

    @Test fun sharedInvoiceIsReviewedSavedAndListed() {
        compose.waitForIdle()
        compose.runOnUiThread { inbox.pending.value = SharedInvoice.File(samplePdf()) }

        // The import screen opens and shows the categorised lines.
        waitFor(hasTestTag(TestTags.IMPORT_SAVE))
        waitFor(hasText("Rose Petals"))
        waitFor(hasText("Festivals and celebrations"))
        waitFor(hasText("Milk and dairy"))
        waitFor(hasText("Balanced", substring = true))

        compose.onNodeWithTag(TestTags.IMPORT_SAVE).performClick()
        waitFor(hasText("Saved ₹126.97"))

        compose.onNodeWithContentDescription("Back").performClick()
        // The expense takes the invoice date, 8 November, so it is in the November list.
        waitFor(hasText("December 2026"))
        compose.onNodeWithContentDescription("Previous month").performClick()
        waitFor(hasText("Instamart"))
        waitFor(hasText("₹126.97"))
    }
}
