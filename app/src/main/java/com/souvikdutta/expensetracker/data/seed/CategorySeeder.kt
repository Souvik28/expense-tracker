package com.souvikdutta.expensetracker.data.seed

import androidx.room.withTransaction
import com.souvikdutta.expensetracker.data.db.AppDatabase
import com.souvikdutta.expensetracker.data.db.CategoryEntity
import com.souvikdutta.expensetracker.data.db.CategoryGroupEntity
import com.souvikdutta.expensetracker.data.db.MerchantEntity
import com.souvikdutta.expensetracker.data.db.PaymentMethodEntity
import com.souvikdutta.expensetracker.data.db.PaymentMethodType
import javax.inject.Inject
import javax.inject.Singleton

/** Loads default categories, mixed merchants and payment methods on first launch. Safe to call repeatedly. */
@Singleton
class CategorySeeder @Inject constructor(private val db: AppDatabase) {

    suspend fun seedIfNeeded() {
        db.withTransaction {
            val categories = db.categoryDao()
            if (categories.categoryCount() == 0) {
                DefaultCategories.groups.forEachIndexed { gi, group ->
                    val groupId = categories.insertGroup(CategoryGroupEntity(name = group.name, sortOrder = gi))
                    group.categories.forEachIndexed { ci, c ->
                        categories.insertCategory(
                            CategoryEntity(groupId = groupId, name = c.name, kind = c.kind, sortOrder = ci)
                        )
                    }
                }
            }
            val merchants = db.merchantDao()
            DefaultCategories.mixedMerchants.forEach { name ->
                if (merchants.findByName(name) == null) merchants.insert(MerchantEntity(name = name, isMixed = true))
            }
            val methods = db.paymentMethodDao()
            // Each default is added once, by type, so an upgrade adds the cards without touching existing methods.
            if (methods.count() == 0) {
                methods.insert(PaymentMethodEntity(name = "UPI", type = PaymentMethodType.UPI))
                methods.insert(PaymentMethodEntity(name = "Cash", type = PaymentMethodType.CASH))
            }
            if (methods.countOfType(PaymentMethodType.CREDIT_CARD) == 0) {
                methods.insert(PaymentMethodEntity(name = "Credit card", type = PaymentMethodType.CREDIT_CARD))
            }
            if (methods.countOfType(PaymentMethodType.DEBIT_CARD) == 0) {
                methods.insert(PaymentMethodEntity(name = "Debit card", type = PaymentMethodType.DEBIT_CARD))
            }
        }
    }
}
