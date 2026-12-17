package com.souvikdutta.expensetracker.domain.usecase

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.souvikdutta.expensetracker.data.db.AppDatabase
import com.souvikdutta.expensetracker.data.repo.CategoryRepositoryImpl
import com.souvikdutta.expensetracker.data.repo.ExpenseRepositoryImpl
import com.souvikdutta.expensetracker.data.repo.InvoiceRepositoryImpl
import com.souvikdutta.expensetracker.data.repo.MerchantRepositoryImpl
import com.souvikdutta.expensetracker.data.repo.PaymentMethodRepositoryImpl
import com.souvikdutta.expensetracker.data.seed.CategorySeeder
import com.souvikdutta.expensetracker.data.seed.DefaultCategories
import com.souvikdutta.expensetracker.domain.invoice.InvoiceFee
import com.souvikdutta.expensetracker.domain.invoice.InvoiceItem
import com.souvikdutta.expensetracker.domain.invoice.InvoiceMerchant
import com.souvikdutta.expensetracker.domain.invoice.ParsedInvoice
import com.souvikdutta.expensetracker.domain.model.ExpenseFilter
import com.souvikdutta.expensetracker.domain.money.Money
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class InvoiceImportTest {

    private val ist = ZoneId.of("Asia/Kolkata")
    private val now = Instant.parse("2026-12-17T08:30:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)

    private lateinit var db: AppDatabase
    private lateinit var expenses: ExpenseRepositoryImpl
    private lateinit var categories: CategoryRepositoryImpl
    private lateinit var merchants: MerchantRepositoryImpl
    private lateinit var invoices: InvoiceRepositoryImpl
    private lateinit var prepare: PrepareInvoiceImport
    private lateinit var save: SaveInvoiceImport

    @Before fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        runBlocking { CategorySeeder(db).seedIfNeeded() }
        expenses = ExpenseRepositoryImpl(db.expenseDao(), db.tagDao())
        categories = CategoryRepositoryImpl(db.categoryDao())
        merchants = MerchantRepositoryImpl(db.merchantDao())
        invoices = InvoiceRepositoryImpl(db.invoiceDao())
        val methods = PaymentMethodRepositoryImpl(db.paymentMethodDao())
        prepare = PrepareInvoiceImport(categories, merchants, invoices, clock)
        save = SaveInvoiceImport(SaveExpense(ValidateExpense(clock), expenses, merchants, categories, methods, clock), invoices, clock)
    }

    @After fun tearDown() = db.close()

    private fun sample(number: String? = "261108TESTX00001", order: String? = "1") = ParsedInvoice(
        merchant = InvoiceMerchant.INSTAMART,
        invoiceNumber = number,
        orderId = order,
        date = LocalDate.of(2026, 11, 8),
        items = listOf(
            InvoiceItem("Rose Petals", Money.rupees(55)),
            InvoiceItem("Home Centre Corsica Suvarna Iron Urli Bowl (25 x 6.5 cm)", Money.rupees(999)),
        ),
        fees = listOf(InvoiceFee("Handling Fee", Money(1197))),
        statedTotal = Money(106597),
    )

    private suspend fun id(name: String) = categories.findByName(name)!!.id

    @Test fun `import saves one expense with a line per item and fee`() = runTest {
        val ready = prepare(sample(), zone = ist) as PrepareResult.Ready
        val result = save(ready.draft, ready.fileKey)
        val saved = expenses.get((result as SaveResult.Saved).id)!!
        assertEquals(Money(106597), saved.total)
        assertEquals("Instamart", saved.merchant?.name)
        assertEquals(listOf("Rose Petals", "Home Centre Corsica Suvarna Iron Urli Bowl (25 x 6.5 cm)", "Handling Fee"), saved.lines.map { it.label })
        assertEquals(listOf(id("Festivals and celebrations"), id("Home decor and furniture"), id(DefaultCategories.DELIVERY_FEES)), saved.lines.map { it.categoryId })
        assertEquals(LocalDate.of(2026, 11, 8), saved.occurredAt.atZone(ist).toLocalDate())
        assertTrue(!saved.needsReview) // split into several lines, so nothing to review
        assertEquals("Instamart Order 1", saved.note)
    }

    @Test fun `the same invoice cannot be imported twice, unless its expense was deleted`() = runTest {
        val first = prepare(sample(), zone = ist) as PrepareResult.Ready
        val id = (save(first.draft, first.fileKey) as SaveResult.Saved).id
        val again = prepare(sample(), zone = ist)
        assertTrue(again is PrepareResult.AlreadyImported)
        assertEquals(now, (again as PrepareResult.AlreadyImported).importedAt)

        DeleteExpense(expenses, clock)(id)
        assertTrue(prepare(sample(), zone = ist) is PrepareResult.Ready)
    }

    @Test fun `the same file is refused even without an invoice number`() = runTest {
        val noNumber = sample(number = null, order = null)
        val first = prepare(noNumber, fileSha256 = "abc", zone = ist) as PrepareResult.Ready
        save(first.draft, first.fileKey)
        assertTrue(prepare(noNumber, fileSha256 = "abc", zone = ist) is PrepareResult.AlreadyImported)
        assertTrue(prepare(noNumber, fileSha256 = "def", zone = ist) is PrepareResult.Ready)
    }

    @Test fun `a category the user changes is learned for the next invoice`() = runTest {
        val ready = prepare(sample(), zone = ist) as PrepareResult.Ready
        val decor = id("Home decor and furniture")
        val changed = ready.draft.copy(lines = ready.draft.lines.map { if (it.label == "Rose Petals") it.copy(categoryId = decor) else it })
        save(changed, ready.fileKey)

        assertEquals(mapOf("rose petals" to decor), invoices.rules())
        val next = prepare(sample(number = "OTHER-2", order = "2"), zone = ist) as PrepareResult.Ready
        val rose = next.draft.lines.first { it.label == "Rose Petals" }
        assertEquals(decor, rose.categoryId)
        assertTrue(!rose.needsCheck)
    }

    @Test fun `fee lines are never learned`() = runTest {
        val ready = prepare(sample(), zone = ist) as PrepareResult.Ready
        val other = id("Miscellaneous")
        val changed = ready.draft.copy(lines = ready.draft.lines.map { if (it.isFee) it.copy(categoryId = other) else it })
        save(changed, ready.fileKey)
        assertTrue(invoices.rules().isEmpty())
    }

    @Test fun `an unbalanced draft is not saved and not recorded`() = runTest {
        val ready = prepare(sample(), zone = ist) as PrepareResult.Ready
        val broken = ready.draft.copy(lines = ready.draft.lines.drop(1))
        assertTrue(save(broken, ready.fileKey) is SaveResult.Invalid)
        assertTrue(expenses.observe(ExpenseFilter()).first().isEmpty())
        assertTrue(prepare(sample(), zone = ist) is PrepareResult.Ready)
    }
}
