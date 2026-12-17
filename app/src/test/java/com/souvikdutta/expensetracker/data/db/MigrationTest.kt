package com.souvikdutta.expensetracker.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Builds a real version 1 database from the exported schema, adds data, then opens it with the current
 * Room database so the migration runs, and checks nothing was lost.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MigrationTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val schemaDir = File("schemas/${AppDatabase::class.java.name}")

    private fun createFromSchema(version: Int, file: File) {
        val json = JSONObject(File(schemaDir, "$version.json").readText()).getJSONObject("database")
        file.parentFile?.mkdirs()
        file.delete()
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        val entities = json.getJSONArray("entities")
        for (i in 0 until entities.length()) {
            val e = entities.getJSONObject(i)
            val table = e.getString("tableName")
            db.execSQL(e.getString("createSql").replace("\${TABLE_NAME}", table))
            val indices = e.optJSONArray("indices")
            if (indices != null) for (j in 0 until indices.length()) {
                db.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
            }
        }
        val setup = json.getJSONArray("setupQueries")
        for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
        db.version = version
        db.close()
    }

    @Test fun `version 1 data survives the migration to version 2`() = runBlocking {
        val file = context.getDatabasePath("migration-test.db")
        createFromSchema(1, file)
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL("INSERT INTO category_groups (id, name, sortOrder, archived) VALUES (1, 'Food', 0, 0)")
            db.execSQL("INSERT INTO categories (id, groupId, name, kind, icon, sortOrder, archived) VALUES (1, 1, 'Groceries', 'NEED', '', 0, 0)")
            db.execSQL("INSERT INTO merchants (id, name, isMixed, lastCategoryId, defaultSplitJson, lastUsedAt) VALUES (1, 'Instamart', 1, 1, NULL, 5)")
            db.execSQL(
                "INSERT INTO expenses (id, totalPaise, occurredAtUtcMillis, zoneId, merchantId, paymentMethodId, note, needsReview, createdAt, updatedAt, deletedAt) " +
                    "VALUES (1, 106597, 1000, 'Asia/Kolkata', 1, NULL, 'kept', 0, 1, 1, NULL)"
            )
            db.execSQL("INSERT INTO expense_lines (id, expenseId, categoryId, amountPaise, label) VALUES (1, 1, 1, 106597, '')")
        }

        val room = Room.databaseBuilder(context, AppDatabase::class.java, file.path).allowMainThreadQueries().build()
        try {
            val expense = room.expenseDao().getWithDetails(1)
            assertNotNull(expense)
            assertEquals(106597L, expense!!.expense.totalPaise)
            assertEquals("kept", expense.expense.note)
            assertEquals("Instamart", expense.merchant?.name)
            assertEquals(1, room.expenseDao().observeFiltered(0, Long.MAX_VALUE, null, null, null).first().size)

            // The new tables work.
            room.invoiceDao().upsertRule(ItemRuleEntity("rose petals", 1, 10))
            assertEquals(listOf("rose petals"), room.invoiceDao().rules().map { it.normalizedName })
            room.invoiceDao().recordImport(ImportedInvoiceEntity(invoiceKey = "INSTAMART:X1", expenseId = 1, importedAt = 10))
            assertNotNull(room.invoiceDao().findLiveImport("INSTAMART:X1"))
        } finally {
            room.close()
            file.delete()
        }
    }

    @Test fun `version 2 data survives the migration to version 3 and income works`() = runBlocking {
        val file = context.getDatabasePath("migration-test-v2.db")
        createFromSchema(2, file)
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL("INSERT INTO expenses (id, totalPaise, occurredAtUtcMillis, zoneId, merchantId, paymentMethodId, note, needsReview, createdAt, updatedAt, deletedAt) " +
                "VALUES (1, 5000, 1000, 'Asia/Kolkata', NULL, NULL, 'kept', 0, 1, 1, NULL)")
        }
        val room = Room.databaseBuilder(context, AppDatabase::class.java, file.path).allowMainThreadQueries().build()
        try {
            assertEquals("kept", room.expenseDao().getWithDetails(1)!!.expense.note)
            val id = room.incomeDao().insert(
                IncomeEntity(amountPaise = 5_000_000, source = IncomeSource.SALARY, occurredAtUtcMillis = 10, zoneId = "Asia/Kolkata", createdAt = 1, updatedAt = 1)
            )
            assertEquals(1, room.incomeDao().observeRange(0, 100).first().size)
            assertEquals(IncomeSource.SALARY, room.incomeDao().get(id)!!.source)
        } finally {
            room.close()
            file.delete()
        }
    }

    @Test fun `a deleted expense lets its invoice be imported again`() = runBlocking {
        val room = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        try {
            val id = room.expenseDao().insertExpense(
                ExpenseEntity(totalPaise = 100, occurredAtUtcMillis = 1, zoneId = "Asia/Kolkata", createdAt = 1, updatedAt = 1)
            )
            room.invoiceDao().recordImport(ImportedInvoiceEntity(invoiceKey = "K", expenseId = id, importedAt = 1))
            assertNotNull(room.invoiceDao().findLiveImport("K"))
            room.expenseDao().softDelete(id, at = 2)
            assertNull(room.invoiceDao().findLiveImport("K"))
            // Importing again replaces the old record.
            room.invoiceDao().recordImport(ImportedInvoiceEntity(invoiceKey = "K", expenseId = id, importedAt = 3))
            room.expenseDao().restore(id)
            assertEquals(3L, room.invoiceDao().findLiveImport("K")!!.importedAt)
        } finally {
            room.close()
        }
    }
}
