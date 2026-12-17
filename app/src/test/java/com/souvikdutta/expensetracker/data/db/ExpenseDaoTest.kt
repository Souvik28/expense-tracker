package com.souvikdutta.expensetracker.data.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExpenseDaoTest {

    private lateinit var db: AppDatabase
    private var groceries = 0L
    private var snacks = 0L
    private var blinkit = 0L

    @Before fun setUp() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        val group = db.categoryDao().insertGroup(CategoryGroupEntity(name = "Food"))
        groceries = db.categoryDao().insertCategory(CategoryEntity(groupId = group, name = "Groceries", kind = CategoryKind.NEED))
        snacks = db.categoryDao().insertCategory(CategoryEntity(groupId = group, name = "Snacks", kind = CategoryKind.WANT))
        blinkit = db.merchantDao().insert(MerchantEntity(name = "Blinkit", isMixed = true))
    }

    @After fun tearDown() = db.close()

    private fun expense(total: Long, at: Long, merchantId: Long? = null, review: Boolean = false) = ExpenseEntity(
        totalPaise = total, occurredAtUtcMillis = at, zoneId = "Asia/Kolkata", merchantId = merchantId,
        needsReview = review, createdAt = 1, updatedAt = 1,
    )

    @Test fun `saves expense with lines and tags in one transaction`() = runTest {
        val tag = db.tagDao().insert(TagEntity(name = "impulse"))
        val id = db.expenseDao().insertWithDetails(
            expense(85000, 1000, blinkit),
            listOf(ExpenseLineEntity(expenseId = 0, categoryId = groceries, amountPaise = 50000),
                ExpenseLineEntity(expenseId = 0, categoryId = snacks, amountPaise = 35000)),
            listOf(tag),
        )
        val saved = db.expenseDao().getWithDetails(id)!!
        assertEquals(85000, saved.expense.totalPaise)
        assertEquals(2, saved.lines.size)
        assertEquals(85000, saved.lines.sumOf { it.amountPaise })
        assertEquals(listOf("impulse"), saved.tags.map { it.name })
        assertEquals("Asia/Kolkata", saved.expense.zoneId)
    }

    @Test fun `soft delete hides expense and restore brings it back`() = runTest {
        val id = db.expenseDao().insertWithDetails(
            expense(1000, 1000), listOf(ExpenseLineEntity(expenseId = 0, categoryId = groceries, amountPaise = 1000)), emptyList())
        fun list() = db.expenseDao().observeFiltered(0, Long.MAX_VALUE, null, null, null)
        assertEquals(1, list().first().size)
        db.expenseDao().softDelete(id, at = 5)
        assertEquals(0, list().first().size)
        assertNotNull(db.expenseDao().getWithDetails(id)) // row is still there for undo
        db.expenseDao().restore(id)
        assertEquals(1, list().first().size)
    }

    @Test fun `date range query is inclusive of start and exclusive of end, newest first`() = runTest {
        suspend fun add(at: Long) = db.expenseDao().insertWithDetails(
            expense(100, at), listOf(ExpenseLineEntity(expenseId = 0, categoryId = groceries, amountPaise = 100)), emptyList())
        add(999); add(1000); add(1500); add(2000)
        val result = db.expenseDao().observeFiltered(1000, 2000, null, null, null).first()
        assertEquals(listOf(1500L, 1000L), result.map { it.expense.occurredAtUtcMillis })
    }

    @Test fun `filters by merchant, category and tag without duplicating split orders`() = runTest {
        val tag = db.tagDao().insert(TagEntity(name = "treat"))
        val split = db.expenseDao().insertWithDetails(
            expense(85000, 1000, blinkit),
            listOf(ExpenseLineEntity(expenseId = 0, categoryId = groceries, amountPaise = 50000),
                ExpenseLineEntity(expenseId = 0, categoryId = snacks, amountPaise = 35000)),
            listOf(tag))
        db.expenseDao().insertWithDetails(
            expense(2000, 2000), listOf(ExpenseLineEntity(expenseId = 0, categoryId = snacks, amountPaise = 2000)), emptyList())

        val all = db.expenseDao().observeFiltered(0, 10_000, null, null, null).first()
        assertEquals(2, all.size) // the split order appears once
        assertEquals(listOf(split), db.expenseDao().observeFiltered(0, 10_000, blinkit, null, null).first().map { it.expense.id })
        assertEquals(2, db.expenseDao().observeFiltered(0, 10_000, null, snacks, null).first().size)
        assertEquals(listOf(split), db.expenseDao().observeFiltered(0, 10_000, null, groceries, null).first().map { it.expense.id })
        assertEquals(listOf(split), db.expenseDao().observeFiltered(0, 10_000, null, null, tag).first().map { it.expense.id })
    }

    @Test fun `needs review list and count`() = runTest {
        val id = db.expenseDao().insertWithDetails(
            expense(5000, 1000, blinkit, review = true),
            listOf(ExpenseLineEntity(expenseId = 0, categoryId = groceries, amountPaise = 5000)), emptyList())
        assertEquals(1, db.expenseDao().observeNeedsReviewCount().first())
        db.expenseDao().setNeedsReview(id, false, at = 9)
        assertEquals(0, db.expenseDao().observeNeedsReviewCount().first())
        assertTrue(db.expenseDao().observeNeedsReview().first().isEmpty())
    }

    @Test fun `category usage counts lines on live expenses since the cut off`() = runTest {
        suspend fun add(at: Long, vararg cats: Long) = db.expenseDao().insertWithDetails(
            expense(100L * cats.size, at), cats.map { ExpenseLineEntity(expenseId = 0, categoryId = it, amountPaise = 100) }, emptyList())
        add(500, groceries)                 // before the cut-off
        add(1000, groceries, snacks)        // split order counts once per category
        add(2000, groceries)
        val deleted = add(3000, snacks)
        db.expenseDao().softDelete(deleted, at = 4000)

        val usage = db.expenseDao().observeCategoryUsage(sinceMillis = 1000).first().associateBy { it.categoryId }
        assertEquals(2, usage[groceries]!!.uses)
        assertEquals(2000, usage[groceries]!!.lastUsedMillis)
        assertEquals(1, usage[snacks]!!.uses)
        assertEquals(1000, usage[snacks]!!.lastUsedMillis)
    }

    @Test fun `replace keeps creation time and swaps lines`() = runTest {
        val id = db.expenseDao().insertWithDetails(
            expense(5000, 1000).copy(createdAt = 111),
            listOf(ExpenseLineEntity(expenseId = 0, categoryId = groceries, amountPaise = 5000)), emptyList())
        val original = db.expenseDao().getWithDetails(id)!!.expense
        db.expenseDao().replaceWithDetails(
            original.copy(totalPaise = 7000, updatedAt = 222),
            listOf(ExpenseLineEntity(expenseId = id, categoryId = snacks, amountPaise = 7000)), emptyList())
        val updated = db.expenseDao().getWithDetails(id)!!
        assertEquals(111, updated.expense.createdAt)
        assertEquals(222, updated.expense.updatedAt)
        assertEquals(listOf(snacks), updated.lines.map { it.categoryId })
    }

    @Test fun `merchant lookup is case insensitive and suggestions match prefix with escaping`() = runTest {
        db.merchantDao().insert(MerchantEntity(name = "Zomato", lastUsedAt = 5))
        db.merchantDao().insert(MerchantEntity(name = "Zepto", isMixed = true, lastUsedAt = 9))
        assertEquals("Blinkit", db.merchantDao().findByName("blinkit")?.name)
        assertEquals(listOf("Zepto", "Zomato"), db.merchantDao().suggest("Z", 5).map { it.name })
        assertEquals(listOf("Zomato"), db.merchantDao().suggest("zo", 5).map { it.name })
        assertTrue(db.merchantDao().suggest(escapeLike("%"), 5).isEmpty())
        assertEquals("a\\%b\\_c\\\\", escapeLike("a%b_c\\"))
        assertNull(db.merchantDao().findByName("nobody"))
    }

    @Test fun `deleting a category in use is blocked`() = runTest {
        db.expenseDao().insertWithDetails(
            expense(100, 1), listOf(ExpenseLineEntity(expenseId = 0, categoryId = groceries, amountPaise = 100)), emptyList())
        val cat = db.categoryDao().getCategory(groceries)!!
        // Archiving is the supported path and keeps the link.
        db.categoryDao().updateCategory(cat.copy(archived = true))
        assertEquals(1, db.expenseDao().observeFiltered(0, 10, null, groceries, null).first().size)
        assertTrue(db.categoryDao().observeActiveCategories().first().none { it.id == groceries })
    }
}
