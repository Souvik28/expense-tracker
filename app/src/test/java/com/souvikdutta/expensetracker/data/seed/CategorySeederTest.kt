package com.souvikdutta.expensetracker.data.seed

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.souvikdutta.expensetracker.data.db.AppDatabase
import com.souvikdutta.expensetracker.data.db.CategoryKind
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CategorySeederTest {

    private lateinit var db: AppDatabase

    @Before fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    }

    @After fun tearDown() = db.close()

    @Test fun `seeds groups, categories, mixed merchants and payment methods`() = runTest {
        CategorySeeder(db).seedIfNeeded()
        val expectedCategories = DefaultCategories.groups.sumOf { it.categories.size }
        val categories = db.categoryDao().observeActiveCategories().first()
        assertEquals(expectedCategories, categories.size)
        assertEquals(DefaultCategories.groups.size, db.categoryDao().observeGroups().first().size)
        DefaultCategories.mixedMerchants.forEach { assertTrue(db.merchantDao().findByName(it)!!.isMixed) }
        assertEquals(4, db.paymentMethodDao().count())
    }

    @Test fun `running twice does not duplicate anything`() = runTest {
        CategorySeeder(db).seedIfNeeded()
        CategorySeeder(db).seedIfNeeded()
        assertEquals(DefaultCategories.groups.sumOf { it.categories.size }, db.categoryDao().categoryCount())
        assertEquals(DefaultCategories.mixedMerchants.size, db.merchantDao().observeAll().first().size)
        assertEquals(4, db.paymentMethodDao().count())
    }

    @Test fun `contains the categories the user asked for with sensible need or want marks`() = runTest {
        CategorySeeder(db).seedIfNeeded()
        suspend fun kind(name: String) = db.categoryDao().findCategoryByName(name)!!.kind
        assertEquals(CategoryKind.NEED, kind("Electricity bill"))
        assertEquals(CategoryKind.NEED, kind("Water bill"))
        assertEquals(CategoryKind.NEED, kind("Wifi and broadband"))
        assertEquals(CategoryKind.NEED, kind("Mobile and telephone"))
        assertEquals(CategoryKind.WANT, kind("Gym membership"))
        assertEquals(CategoryKind.NEED, kind("Books and stationery"))
        assertEquals(CategoryKind.WANT, kind("Art, craft and music classes"))
        assertEquals(CategoryKind.NEED, kind("Car EMI"))
        assertEquals(CategoryKind.SAVINGS, kind("SIP and mutual funds"))
        assertNotNull(db.categoryDao().findCategoryByName(DefaultCategories.DELIVERY_FEES))
        assertNotNull(db.categoryDao().findCategoryByName(DefaultCategories.UNCATEGORIZED))
    }

    @Test fun `category names are unique`() {
        val names = DefaultCategories.groups.flatMap { g -> g.categories.map { it.name } }
        assertEquals(names.size, names.toSet().size)
    }
}
