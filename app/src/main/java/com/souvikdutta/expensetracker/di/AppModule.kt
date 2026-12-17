package com.souvikdutta.expensetracker.di

import android.content.Context
import androidx.room.Room
import com.souvikdutta.expensetracker.data.db.AppDatabase
import com.souvikdutta.expensetracker.data.db.CategoryDao
import com.souvikdutta.expensetracker.data.db.ExpenseDao
import com.souvikdutta.expensetracker.data.db.MerchantDao
import com.souvikdutta.expensetracker.data.db.PaymentMethodDao
import com.souvikdutta.expensetracker.data.db.TagDao
import com.souvikdutta.expensetracker.data.repo.CategoryRepositoryImpl
import com.souvikdutta.expensetracker.data.repo.ExpenseRepositoryImpl
import com.souvikdutta.expensetracker.data.repo.MerchantRepositoryImpl
import com.souvikdutta.expensetracker.data.repo.PaymentMethodRepositoryImpl
import com.souvikdutta.expensetracker.domain.repository.CategoryRepository
import com.souvikdutta.expensetracker.domain.repository.ExpenseRepository
import com.souvikdutta.expensetracker.domain.repository.MerchantRepository
import com.souvikdutta.expensetracker.domain.repository.PaymentMethodRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides @Singleton
    fun database(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, AppDatabase.NAME).build()

    @Provides fun categoryDao(db: AppDatabase): CategoryDao = db.categoryDao()
    @Provides fun merchantDao(db: AppDatabase): MerchantDao = db.merchantDao()
    @Provides fun paymentMethodDao(db: AppDatabase): PaymentMethodDao = db.paymentMethodDao()
    @Provides fun tagDao(db: AppDatabase): TagDao = db.tagDao()
    @Provides fun expenseDao(db: AppDatabase): ExpenseDao = db.expenseDao()
    @Provides fun incomeDao(db: AppDatabase): com.souvikdutta.expensetracker.data.db.IncomeDao = db.incomeDao()
    @Provides fun invoiceDao(db: AppDatabase): com.souvikdutta.expensetracker.data.db.InvoiceDao = db.invoiceDao()

    /** App settings, such as the invoices folder. */
    @Provides @Singleton
    fun settings(@ApplicationContext context: Context): androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences> =
        SettingsStore.get(context)

    /** UTC clock. Screens convert to the user's zone for display. */
    @Provides @Singleton
    fun clock(): Clock = Clock.systemUTC()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds abstract fun expenses(impl: ExpenseRepositoryImpl): ExpenseRepository
    @Binds abstract fun merchants(impl: MerchantRepositoryImpl): MerchantRepository
    @Binds abstract fun categories(impl: CategoryRepositoryImpl): CategoryRepository
    @Binds abstract fun paymentMethods(impl: PaymentMethodRepositoryImpl): PaymentMethodRepository
    @Binds abstract fun incomes(impl: com.souvikdutta.expensetracker.data.repo.IncomeRepositoryImpl): com.souvikdutta.expensetracker.domain.repository.IncomeRepository
    @Binds abstract fun invoices(impl: com.souvikdutta.expensetracker.data.repo.InvoiceRepositoryImpl): com.souvikdutta.expensetracker.domain.repository.InvoiceRepository
}

/**
 * DataStore allows only one instance per file in a process. Hilt can build its graph more than once in a
 * process (for example in instrumented tests), so the instance lives here rather than in the graph.
 */
object SettingsStore {
    @Volatile private var instance: androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences>? = null

    fun get(context: Context): androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences> =
        instance ?: synchronized(this) {
            instance ?: androidx.datastore.preferences.core.PreferenceDataStoreFactory.create(
                produceFile = { java.io.File(context.applicationContext.filesDir, "datastore/settings.preferences_pb") },
            ).also { instance = it }
        }
}
