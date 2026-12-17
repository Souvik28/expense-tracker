package com.souvikdutta.expensetracker.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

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
    ],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun merchantDao(): MerchantDao
    abstract fun paymentMethodDao(): PaymentMethodDao
    abstract fun tagDao(): TagDao
    abstract fun expenseDao(): ExpenseDao

    companion object {
        const val NAME = "expense_tracker.db"
    }
}
