package com.souvikdutta.expensetracker.data.db

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * Version history. Every change bumps the version with a tested migration, never a destructive fallback.
 * - 1: expenses, lines, categories, merchants, payment methods, tags.
 * - 2: item_rules and imported_invoices (smart-split).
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
    ],
    version = 2,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun merchantDao(): MerchantDao
    abstract fun paymentMethodDao(): PaymentMethodDao
    abstract fun tagDao(): TagDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun invoiceDao(): InvoiceDao

    companion object {
        const val NAME = "expense_tracker.db"
    }
}
