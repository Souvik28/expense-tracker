package com.souvikdutta.expensetracker.ui.invoice

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.souvikdutta.expensetracker.data.db.AppDatabase
import com.souvikdutta.expensetracker.data.invoice.InvoiceFolder
import com.souvikdutta.expensetracker.data.invoice.InvoiceReader
import com.souvikdutta.expensetracker.data.repo.CategoryRepositoryImpl
import com.souvikdutta.expensetracker.data.repo.ExpenseRepositoryImpl
import com.souvikdutta.expensetracker.data.repo.InvoiceRepositoryImpl
import com.souvikdutta.expensetracker.data.repo.MerchantRepositoryImpl
import com.souvikdutta.expensetracker.data.repo.PaymentMethodRepositoryImpl
import com.souvikdutta.expensetracker.data.seed.CategorySeeder
import com.souvikdutta.expensetracker.domain.model.ExpenseFilter
import com.souvikdutta.expensetracker.domain.money.Money
import com.souvikdutta.expensetracker.domain.usecase.GetEntryDefaults
import com.souvikdutta.expensetracker.domain.usecase.PrepareInvoiceImport
import com.souvikdutta.expensetracker.domain.usecase.SaveExpense
import com.souvikdutta.expensetracker.domain.usecase.SaveInvoiceImport
import com.souvikdutta.expensetracker.domain.usecase.ValidateExpense
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ImportViewModelTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val clock = Clock.fixed(Instant.parse("2026-12-17T08:30:00Z"), ZoneOffset.UTC)
    private val storeScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private lateinit var db: AppDatabase
    private lateinit var expenses: ExpenseRepositoryImpl
    private lateinit var inbox: SharedInvoiceInbox

    @Before fun setUp() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        runBlocking { CategorySeeder(db).seedIfNeeded() }
        expenses = ExpenseRepositoryImpl(db.expenseDao(), db.tagDao())
        inbox = SharedInvoiceInbox()
    }

    @After fun tearDown() {
        storeScope.cancel()
        db.close()
        Dispatchers.resetMain()
    }

    private fun viewModel(): ImportViewModel {
        val categories = CategoryRepositoryImpl(db.categoryDao())
        val merchants = MerchantRepositoryImpl(db.merchantDao())
        val invoices = InvoiceRepositoryImpl(db.invoiceDao())
        val methods = PaymentMethodRepositoryImpl(db.paymentMethodDao())
        val store = PreferenceDataStoreFactory.create(scope = storeScope) { File(context.filesDir, "test-${System.nanoTime()}.preferences_pb") }
        return ImportViewModel(
            reader = InvoiceReader(context),
            folder = InvoiceFolder(context, store),
            prepare = PrepareInvoiceImport(categories, merchants, invoices, clock),
            saveImport = SaveInvoiceImport(SaveExpense(ValidateExpense(clock), expenses, merchants, categories, methods, clock), invoices, clock),
            defaults = GetEntryDefaults(merchants, methods),
            inbox = inbox,
            methods = methods,
            categories = categories,
        )
    }

    private fun samplePdf(): Uri {
        PDFBoxResourceLoader.init(context)
        val lines = listOf(
            "TAX INVOICE",
            "Seller Name: Spwave Pvt Ltd - Sample Store",
            "Invoice No: 261108TESTX00003",
            "Date of Invoice: 08-11-2026",
            "1. Rose Petals 1 NOS 06031900 56 1 55 0 0 0 0 0 0 0 55",
            "2. Amul Butter 1 NOS 04051000 60 0 60 0 0 0 0 0 0 0 60",
            "Invoice Value 115",
            "Handling Fee (Inclusive of GST) 11.97",
            "126.97",
        )
        val file = File(context.cacheDir, "sample-${System.nanoTime()}.pdf")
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

    private fun <T> ImportViewModel.await(predicate: (ImportUiState) -> Boolean, then: (ImportUiState) -> T): T =
        runBlocking { withTimeout(15_000) { then(state.first(predicate)) } }

    @Test fun `a picked PDF is read, categorised and saved`() {
        val vm = viewModel()
        vm.await({ it.categories.isNotEmpty() }) {}
        vm.readPickedFile(samplePdf())
        val review = vm.await({ it.review != null }) { it.review!! }
        assertEquals(Money(12697), review.draft.total)
        val names = vm.state.value.categoryNames
        assertEquals(
            listOf("Festivals and celebrations", "Milk and dairy", "Delivery, handling and surge fees"),
            review.draft.lines.map { names[it.categoryId] },
        )

        vm.onSave()
        vm.await({ it.review == null && it.savedCount == 1 }) { assertEquals("Saved ₹126.97", it.message) }
        val saved = runBlocking { expenses.observe(ExpenseFilter()).first() }.single()
        assertEquals("Instamart", saved.merchant?.name)
        assertEquals(3, saved.lines.size)
    }

    @Test fun `the same invoice is refused the second time`() {
        val vm = viewModel()
        vm.await({ it.categories.isNotEmpty() }) {}
        val pdf = samplePdf()
        vm.readPickedFile(pdf)
        vm.await({ it.review != null }) {}
        vm.onSave()
        vm.await({ it.savedCount == 1 && !it.busy }) {}
        vm.consumeMessage()

        vm.readPickedFile(pdf)
        vm.await({ it.message?.startsWith("This invoice was imported on") == true }) { assertNull(it.review) }
    }

    @Test fun `review edits change a category and remove a line`() {
        val vm = viewModel()
        vm.await({ it.categories.isNotEmpty() }) {}
        vm.readPickedFile(samplePdf())
        vm.await({ it.review != null }) {}
        val gifts = vm.state.value.categories.first { it.name == "Gifts" }.id
        vm.onLineCategory(0, gifts)
        assertEquals(gifts, vm.state.value.review!!.draft.lines[0].categoryId)
        vm.onRemoveLine(1)
        val draft = vm.state.value.review!!.draft
        assertEquals(Money(12697 - 6000), draft.total)
        assertTrue(draft.canSave)
    }

    @Test fun `a link from an unsupported site is refused without downloading`() {
        val vm = viewModel()
        vm.onLinkText("see https://example.com/invoice.pdf")
        vm.readLink()
        vm.await({ it.message != null }) { assertTrue(it.message!!.contains("not from a supported invoice service")) }
    }

    @Test fun `text shared from another app goes into the link field and is read`() {
        val vm = viewModel()
        inbox.pending.value = SharedInvoice.Text("Invoice: http://blinkit-invoicing-service.s3.ap-southeast-1.amazonaws.com/x.pdf")
        vm.await({ it.message != null }) {
            assertTrue(it.linkText.contains("blinkit-invoicing-service"))
            assertTrue(it.message!!.contains("https"))
        }
        assertNull(inbox.pending.value)
    }

    @Test fun `discarding a review saves nothing`() {
        val vm = viewModel()
        vm.await({ it.categories.isNotEmpty() }) {}
        vm.readPickedFile(samplePdf())
        vm.await({ it.review != null }) {}
        vm.onDiscard(deleteFile = false)
        vm.await({ it.review == null }) {}
        assertTrue(runBlocking { expenses.observe(ExpenseFilter()).first() }.isEmpty())
    }
}
