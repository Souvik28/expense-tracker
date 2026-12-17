package com.souvikdutta.expensetracker.domain.usecase

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.souvikdutta.expensetracker.data.db.AppDatabase
import com.souvikdutta.expensetracker.data.db.IncomeSource
import com.souvikdutta.expensetracker.data.repo.IncomeRepositoryImpl
import com.souvikdutta.expensetracker.domain.model.IncomeDraft
import com.souvikdutta.expensetracker.domain.money.Money
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class IncomeUseCasesTest {
    private val now = Instant.parse("2026-05-10T10:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private val zone = ZoneId.of("Asia/Kolkata")
    private lateinit var db: AppDatabase
    private lateinit var repo: IncomeRepositoryImpl
    private lateinit var save: SaveIncome

    @Before fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = IncomeRepositoryImpl(db.incomeDao())
        save = SaveIncome(ValidateIncome(clock), repo, clock)
    }

    @After fun tearDown() = db.close()

    private fun draft(amount: Money = Money.rupees(50_000), at: Instant = now, source: IncomeSource = IncomeSource.SALARY) =
        IncomeDraft(amount = amount, source = source, occurredAt = at, zoneId = zone)

    private suspend fun all() = repo.observe(Instant.EPOCH, Instant.parse("9999-01-01T00:00:00Z")).first()

    @Test fun `saves amount as exact paise with source and zone`() = runTest {
        val result = save(draft(amount = Money.parse("1,23,456.78")!!, source = IncomeSource.BUSINESS))
        assertTrue(result is IncomeSaveResult.Saved)
        val saved = all().single()
        assertEquals(12_345_678L, saved.amount.paise)
        assertEquals(IncomeSource.BUSINESS, saved.source)
        assertEquals(zone, saved.zoneId)
        assertEquals(now, saved.createdAt)
    }

    @Test fun `zero or negative amount is rejected`() = runTest {
        assertEquals(IncomeSaveResult.Invalid(listOf(IncomeError.AmountNotPositive)), save(draft(amount = Money.ZERO)))
        assertEquals(IncomeSaveResult.Invalid(listOf(IncomeError.AmountNotPositive)), save(draft(amount = Money(-100))))
        assertTrue(all().isEmpty())
    }

    @Test fun `source defaults to other income`() {
        assertEquals(IncomeSource.OTHER, IncomeDraft(amount = Money.rupees(1), occurredAt = now, zoneId = zone).source)
    }

    @Test fun `a future date needs confirmation, a date within 2 minutes does not`() = runTest {
        val soon = now.plus(Duration.ofMinutes(1))
        assertTrue(save(draft(at = soon)) is IncomeSaveResult.Saved)
        val later = now.plus(Duration.ofDays(3))
        assertEquals(IncomeSaveResult.Invalid(listOf(IncomeError.FutureDate)), save(draft(at = later)))
        assertTrue(save(draft(at = later), confirmFutureDate = true) is IncomeSaveResult.Saved)
        assertEquals(2, all().size)
    }

    @Test fun `editing keeps the creation time and replaces the values`() = runTest {
        val id = (save(draft()) as IncomeSaveResult.Saved).id
        val later = Clock.fixed(now.plus(Duration.ofDays(1)), ZoneOffset.UTC)
        val edit = SaveIncome(ValidateIncome(later), repo, later)
        edit(draft(amount = Money.rupees(60_000), source = IncomeSource.GIFT).copy(id = id, note = "  bonus  "))
        val saved = all().single()
        assertEquals(Money.rupees(60_000), saved.amount)
        assertEquals(IncomeSource.GIFT, saved.source)
        assertEquals("bonus", saved.note)
        assertEquals(now, saved.createdAt)
        assertEquals(now.plus(Duration.ofDays(1)), saved.updatedAt)
    }

    @Test fun `delete hides the entry and undo restores it`() = runTest {
        val id = (save(draft()) as IncomeSaveResult.Saved).id
        DeleteIncome(repo, clock)(id)
        assertTrue(all().isEmpty())
        assertNull(repo.get(id))
        UndoDeleteIncome(repo)(id)
        assertEquals(Money.rupees(50_000), all().single().amount)
        assertEquals(Money.rupees(50_000), repo.get(id)!!.amount)
    }
}
