package com.souvikdutta.expensetracker.ui.income

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.souvikdutta.expensetracker.data.db.AppDatabase
import com.souvikdutta.expensetracker.data.db.IncomeSource
import com.souvikdutta.expensetracker.data.repo.IncomeRepositoryImpl
import com.souvikdutta.expensetracker.domain.money.AmountInput
import com.souvikdutta.expensetracker.domain.money.Money
import com.souvikdutta.expensetracker.domain.usecase.DeleteIncome
import com.souvikdutta.expensetracker.domain.usecase.SaveIncome
import com.souvikdutta.expensetracker.domain.usecase.ValidateIncome
import com.souvikdutta.expensetracker.ui.navigation.Routes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AddIncomeViewModelTest {
    private val now = Instant.parse("2026-05-10T10:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private lateinit var db: AppDatabase
    private lateinit var repo: IncomeRepositoryImpl

    @Before fun setUp() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = IncomeRepositoryImpl(db.incomeDao())
    }

    @After fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    private fun viewModel(incomeId: Long? = null) = AddIncomeViewModel(
        savedState = SavedStateHandle(if (incomeId != null) mapOf(Routes.INCOME_ID to incomeId) else emptyMap()),
        saveIncome = SaveIncome(ValidateIncome(clock), repo, clock),
        deleteIncome = DeleteIncome(repo, clock),
        incomes = repo,
        clock = clock,
    )

    private fun AddIncomeViewModel.type(text: String) = text.forEach { onKey(it.toString()) }

    /** Room runs suspend queries on its own executor, so wait for the state instead of assuming it is instant. */
    private fun AddIncomeViewModel.await(predicate: (AddIncomeUiState) -> Boolean): AddIncomeUiState =
        runBlocking { withTimeout(10_000) { state.first(predicate) } }
    private fun all() = runBlocking { repo.observe(Instant.EPOCH, Instant.parse("9999-01-01T00:00:00Z")).first() }

    @Test fun `quick add saves the amount with the current time and Other income when no source is picked`() {
        val vm = viewModel()
        vm.type("50000")
        vm.onSave()
        vm.await { it.saved }
        val saved = all().single()
        assertEquals(Money.rupees(50_000), saved.amount)
        assertEquals(IncomeSource.OTHER, saved.source)
        assertEquals(now, saved.occurredAt)
    }

    @Test fun `empty amount blocks saving and shows an error`() {
        val vm = viewModel()
        vm.onSave()
        assertFalse(vm.state.value.saved)
        assertTrue(vm.state.value.amountError)
        assertTrue(all().isEmpty())
    }

    @Test fun `zero amount blocks saving`() {
        val vm = viewModel()
        vm.type("0")
        vm.onSave()
        assertFalse(vm.state.value.saved)
        assertTrue(vm.state.value.amountError)
    }

    @Test fun `decimals are stored as exact paise`() {
        val vm = viewModel()
        vm.type("1250.55"); vm.onSource(IncomeSource.INTEREST)
        vm.onSave()
        vm.await { it.saved }
        val saved = all().single()
        assertEquals(125_055L, saved.amount.paise)
        assertEquals(IncomeSource.INTEREST, saved.source)
    }

    @Test fun `future date asks for confirmation then saves when confirmed`() {
        val vm = viewModel()
        vm.type("100"); vm.onDateTime(now.plus(Duration.ofDays(5)))
        vm.onSave()
        vm.await { it.askFutureConfirmation }
        assertTrue(all().isEmpty())
        vm.onSave(confirmFutureDate = true)
        vm.await { it.saved }
        assertEquals(1, all().size)
    }

    @Test fun `editing loads the saved values and saves changes to the same entry`() {
        val first = viewModel()
        first.type("900"); first.onSource(IncomeSource.GIFT); first.onNote("diwali")
        first.onSave()
        first.await { it.saved }
        val original = all().single()

        val edit = viewModel(original.id)
        edit.await { it.loaded && it.amountText.isNotEmpty() }
        assertEquals("900", edit.state.value.amountText)
        assertEquals(IncomeSource.GIFT, edit.state.value.source)
        assertEquals("diwali", edit.state.value.note)
        repeat(3) { edit.onKey(AmountInput.BACKSPACE) }
        edit.type("1200")
        edit.onSave()
        edit.await { it.saved }
        val after = all().single()
        assertEquals(original.id, after.id)
        assertEquals(Money.rupees(1200), after.amount)
        assertEquals(original.createdAt, after.createdAt)
    }

    @Test fun `deleting from the edit screen removes the entry and closes the screen`() {
        val first = viewModel()
        first.type("300"); first.onSave()
        first.await { it.saved }
        val id = all().single().id
        val edit = viewModel(id)
        edit.await { it.loaded && it.amountText.isNotEmpty() }
        edit.onDelete()
        edit.await { it.saved }
        assertTrue(all().isEmpty())
    }
}
