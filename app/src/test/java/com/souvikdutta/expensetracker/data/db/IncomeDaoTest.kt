package com.souvikdutta.expensetracker.data.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class IncomeDaoTest {
    private lateinit var db: AppDatabase

    @Before fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    }

    @After fun tearDown() = db.close()

    private fun income(paise: Long, at: Long, source: IncomeSource = IncomeSource.SALARY) = IncomeEntity(
        amountPaise = paise, source = source, occurredAtUtcMillis = at, zoneId = "Asia/Kolkata", createdAt = 1, updatedAt = 1,
    )

    @Test fun `range is start inclusive, end exclusive, newest first`() = runTest {
        val dao = db.incomeDao()
        dao.insert(income(100, at = 10))
        dao.insert(income(200, at = 20))
        dao.insert(income(300, at = 30))
        val inRange = dao.observeRange(10, 30).first()
        assertEquals(listOf(200L, 100L), inRange.map { it.amountPaise })
    }

    @Test fun `soft delete hides an entry and restore brings it back unchanged`() = runTest {
        val dao = db.incomeDao()
        val id = dao.insert(income(250_000, at = 10, source = IncomeSource.BUSINESS))
        dao.softDelete(id, at = 99)
        assertEquals(0, dao.observeRange(0, 100).first().size)
        assertNotNull(dao.get(id)!!.deletedAt)
        dao.restore(id)
        val back = dao.observeRange(0, 100).first().single()
        assertEquals(250_000L, back.amountPaise)
        assertEquals(IncomeSource.BUSINESS, back.source)
    }

    @Test fun `update changes the stored values`() = runTest {
        val dao = db.incomeDao()
        val id = dao.insert(income(100, at = 10))
        dao.update(dao.get(id)!!.copy(amountPaise = 999, source = IncomeSource.GIFT, note = "birthday"))
        val saved = dao.get(id)!!
        assertEquals(999L, saved.amountPaise)
        assertEquals(IncomeSource.GIFT, saved.source)
        assertEquals("birthday", saved.note)
    }
}
