package com.souvikdutta.expensetracker.data.db

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * Version history. Every change bumps the version with a tested migration, never a destructive fallback.
 * - 1: expenses, lines, categories, merchants, payment methods, tags.
 * - 2: item_rules and imported_invoices (smart-split).
 * - 3: incomes (income spec).
 */
@Database(
    entities = [
        CategoryGroupEntity::class,
        CategoryEntity::class,
        MerchantEntity::class,
        PaymentMethodEntity::class,
        ExpenseEntity::class,
        ExpenseLineEntity::class,
        TagEntity::class,
        ExpenseTagCrossRef::class,
        ItemRuleEntity::class,
        ImportedInvoiceEntity::class,
        IncomeEntity::class,
    ],
    version = 3,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun merchantDao(): MerchantDao
    abstract fun paymentMethodDao(): PaymentMethodDao
    abstract fun tagDao(): TagDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun invoiceDao(): InvoiceDao
    abstract fun incomeDao(): IncomeDao

    companion object {
        const val NAME = "expense_tracker.db"
    }
}
