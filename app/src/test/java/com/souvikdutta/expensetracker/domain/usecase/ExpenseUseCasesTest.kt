package com.souvikdutta.expensetracker.domain.usecase

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.souvikdutta.expensetracker.data.db.AppDatabase
import com.souvikdutta.expensetracker.data.repo.CategoryRepositoryImpl
import com.souvikdutta.expensetracker.data.repo.ExpenseRepositoryImpl
import com.souvikdutta.expensetracker.data.repo.MerchantRepositoryImpl
import com.souvikdutta.expensetracker.data.repo.PaymentMethodRepositoryImpl
import com.souvikdutta.expensetracker.data.seed.CategorySeeder
import com.souvikdutta.expensetracker.data.seed.DefaultCategories
import com.souvikdutta.expensetracker.domain.model.ExpenseDraft
import com.souvikdutta.expensetracker.domain.model.ExpenseFilter
import com.souvikdutta.expensetracker.domain.money.Money
import com.souvikdutta.expensetracker.domain.split.SplitLine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExpenseUseCasesTest {

    private val ist = ZoneId.of("Asia/Kolkata")
    private val now = Instant.parse("2026-05-10T10:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)

    private lateinit var db: AppDatabase
    private lateinit var expenses: ExpenseRepositoryImpl
    private lateinit var merchants: MerchantRepositoryImpl
    private lateinit var categories: CategoryRepositoryImpl
    private lateinit var methods: PaymentMethodRepositoryImpl
    private lateinit var save: SaveExpense
    private lateinit var validate: ValidateExpense

    private var groceries = 0L
    private var snacks = 0L
    private var household = 0L
    private var fees = 0L
    private var upi = 0L

    @Before fun setUp() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        CategorySeeder(db).seedIfNeeded()
        expenses = ExpenseRepositoryImpl(db.expenseDao(), db.tagDao())
        merchants = MerchantRepositoryImpl(db.merchantDao())
        categories = CategoryRepositoryImpl(db.categoryDao())
        methods = PaymentMethodRepositoryImpl(db.paymentMethodDao())
        validate = ValidateExpense(clock)
        save = SaveExpense(validate, expenses, merchants, categories, methods, clock)
        groceries = categories.findByName("Groceries")!!.id
        snacks = categories.findByName("Snacks and beverages")!!.id
        household = categories.findByName("Household items and supplies")!!.id
        fees = categories.findByName(DefaultCategories.DELIVERY_FEES)!!.id
        upi = db.paymentMethodDao().observeActive().first().first { it.name == "UPI" }.id
    }

    @After fun tearDown() = db.close()

    private fun draft(
        total: Money = Money.rupees(850),
        lines: List<SplitLine> = listOf(SplitLine(groceries, total)),
        merchant: String? = null,
        at: Instant = now,
        id: Long? = null,
        tags: List<String> = emptyList(),
        method: Long? = null,
    ) = ExpenseDraft(id, total, at, ist, merchant, method, "", lines, tags)

    // --- ValidateExpense ---

    @Test fun `valid single line expense has no errors`() {
        assertTrue(validate(draft()).isEmpty())
    }

    @Test fun `zero or missing amount is rejected`() {
        assertTrue(ExpenseError.AmountNotPositive in validate(draft(total = Money.ZERO, lines = listOf(SplitLine(groceries, Money.ZERO)))))
    }

    @Test fun `lines that do not add up are rejected with the remaining amount`() {
        val errors = validate(draft(lines = listOf(SplitLine(groceries, Money.rupees(500)))))
        assertEquals(listOf<ExpenseError>(ExpenseError.LinesDoNotAddUp(Money.rupees(350))), errors)
    }

    @Test fun `no lines and zero lines are rejected`() {
        assertTrue(ExpenseError.NoLines in validate(draft(lines = emptyList())))
        val zero = validate(draft(lines = listOf(SplitLine(groceries, Money.rupees(850)), SplitLine(snacks, Money.ZERO))))
        assertTrue(ExpenseError.LineAmountZero in zero)
    }

    @Test fun `fees and discounts are accepted when lines add up to the amount paid`() {
        val lines = listOf(
            SplitLine(groceries, Money.rupees(500)), SplitLine(snacks, Money.rupees(180)), SplitLine(household, Money.rupees(150)),
            SplitLine(fees, Money.rupees(40)), SplitLine(fees, -Money.rupees(20)),
        )
        assertTrue(validate(draft(total = Money.rupees(850), lines = lines)).isEmpty())
    }

    @Test fun `future date needs confirmation but a moment ahead of the clock is fine`() = runTest {
        val future = now.plusSeconds(3 * 3600)
        assertTrue(ExpenseError.FutureDate in validate(draft(at = future)))
        assertTrue(validate(draft(at = now.plusSeconds(60))).isEmpty())
        assertTrue(save(draft(at = future)) is SaveResult.Invalid)
        assertTrue(save(draft(at = future), confirmFutureDate = true) is SaveResult.Saved)
    }

    // --- SaveExpense ---

    @Test fun `saves with defaults and stores paise, utc time and zone`() = runTest {
        val result = save(draft(total = Money(123456), lines = listOf(SplitLine(groceries, Money(123456))), method = upi)) as SaveResult.Saved
        val saved = expenses.get(result.id)!!
        assertEquals(Money(123456), saved.total)
        assertEquals(now, saved.occurredAt)
        assertEquals(ist, saved.zoneId)
        assertEquals(now, saved.createdAt)
        assertFalse(saved.needsReview)
        assertEquals(now.toEpochMilli(), db.paymentMethodDao().get(upi)!!.lastUsedAt)
    }

    @Test fun `invalid draft is not saved`() = runTest {
        val result = save(draft(lines = listOf(SplitLine(groceries, Money.rupees(1)))))
        assertTrue(result is SaveResult.Invalid)
        assertTrue(expenses.observe(ExpenseFilter()).first().isEmpty())
    }

    @Test fun `unsplit order from a mixed merchant goes to the review list`() = runTest {
        val id = (save(draft(merchant = "blinkit")) as SaveResult.Saved).id
        assertTrue(expenses.get(id)!!.needsReview)
        assertEquals(1, expenses.observeNeedsReviewCount().first())
        assertEquals("Blinkit", expenses.get(id)!!.merchant!!.name) // existing merchant matched case-insensitively
    }

    @Test fun `splitting an order from the review list removes it from the list and saves the usual split`() = runTest {
        val id = (save(draft(merchant = "Blinkit")) as SaveResult.Saved).id
        val split = listOf(
            SplitLine(groceries, Money.rupees(500)), SplitLine(snacks, Money.rupees(200)), SplitLine(household, Money.rupees(150)),
        )
        save(draft(id = id, merchant = "Blinkit", lines = split))
        assertEquals(0, expenses.observeNeedsReviewCount().first())
        val merchant = merchants.findByName("Blinkit")!!
        assertEquals(listOf(groceries, snacks, household), merchant.usualSplit.map { it.categoryId })
        assertEquals(10_000, merchant.usualSplit.sumOf { it.basisPoints })
    }

    @Test fun `fee lines are not part of the saved usual split`() = runTest {
        val lines = listOf(SplitLine(groceries, Money.rupees(800)), SplitLine(fees, Money.rupees(50)))
        save(draft(total = Money.rupees(850), merchant = "Blinkit", lines = lines))
        val usual = merchants.findByName("Blinkit")!!.usualSplit
        assertEquals(listOf(groceries), usual.map { it.categoryId })
    }

    @Test fun `apply usual split fills lines by percentage with the rounding remainder on the largest line`() = runTest {
        save(draft(total = Money.rupees(1000), merchant = "Blinkit", lines = listOf(
            SplitLine(groceries, Money.rupees(600)), SplitLine(snacks, Money.rupees(250)), SplitLine(household, Money.rupees(150)),
        )))
        val merchant = merchants.findByName("Blinkit")!!
        val lines = ApplyUsualSplit()(Money(100001), merchant)!!
        assertEquals(listOf(groceries, snacks, household), lines.map { it.categoryId })
        assertEquals(listOf(Money(60001), Money(25000), Money(15000)), lines.map { it.amount })
        assertEquals(Money(100001), lines.fold(Money.ZERO) { a, l -> a + l.amount })
    }

    @Test fun `apply usual split returns null when none is saved`() {
        val m = com.souvikdutta.expensetracker.domain.model.Merchant(1, "X", true, null, emptyList())
        assertNull(ApplyUsualSplit()(Money.rupees(100), m))
    }

    @Test fun `merchant remembers the last category and suggestions find it`() = runTest {
        save(draft(merchant = "Zomato", lines = listOf(SplitLine(snacks, Money.rupees(850)))))
        val m = merchants.findByName("zomato")!!
        assertEquals(snacks, m.lastCategoryId)
        assertFalse(m.isMixed)
        assertEquals(listOf("Zomato"), SuggestMerchants(merchants)("zo").map { it.name })
        assertTrue(SuggestMerchants(merchants)("  ").isEmpty())
    }

    @Test fun `editing keeps creation time and replaces lines and tags`() = runTest {
        val id = (save(draft(tags = listOf("#impulse", "treat"))) as SaveResult.Saved).id
        val later = Clock.fixed(now.plusSeconds(3600), ZoneOffset.UTC)
        val saveLater = SaveExpense(ValidateExpense(later), expenses, merchants, categories, methods, later)
        saveLater(draft(id = id, total = Money.rupees(900), lines = listOf(SplitLine(snacks, Money.rupees(900))), tags = listOf("needed")))
        val edited = expenses.get(id)!!
        assertEquals(now, edited.createdAt)
        assertEquals(now.plusSeconds(3600), edited.updatedAt)
        assertEquals(Money.rupees(900), edited.total)
        assertEquals(listOf(snacks), edited.lines.map { it.categoryId })
        assertEquals(listOf("needed"), edited.tags)
    }

    @Test fun `tags are trimmed, de-duplicated ignoring case and reused`() = runTest {
        save(draft(tags = listOf("#Impulse", "impulse", " Treat ")))
        save(draft(tags = listOf("IMPULSE")))
        assertEquals(listOf("Impulse", "Treat"), expenses.observeTags().first().map { it.name })
    }

    // --- Delete and undo ---

    @Test fun `delete hides the expense and undo restores it`() = runTest {
        val id = (save(draft()) as SaveResult.Saved).id
        DeleteExpense(expenses, clock)(id)
        assertTrue(expenses.observe(ExpenseFilter()).first().isEmpty())
        assertNull(expenses.get(id))
        UndoDeleteExpense(expenses)(id)
        assertNotNull(expenses.get(id))
        assertEquals(1, expenses.observe(ExpenseFilter()).first().size)
    }

    @Test fun `entry defaults use the most recently used payment method`() = runTest {
        save(draft(method = upi))
        val d = GetEntryDefaults(merchants, methods)("Blinkit")
        assertEquals(upi, d.paymentMethodId)
        assertTrue(d.merchant!!.isMixed)
    }
}
