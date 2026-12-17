package com.souvikdutta.expensetracker.domain.model

import com.souvikdutta.expensetracker.data.db.CategoryKind
import com.souvikdutta.expensetracker.data.db.PaymentMethodType
import com.souvikdutta.expensetracker.domain.money.Money
import com.souvikdutta.expensetracker.domain.split.SplitLine
import com.souvikdutta.expensetracker.domain.split.SplitShare
import java.time.Instant
import java.time.ZoneId

data class CategoryGroup(val id: Long, val name: String, val archived: Boolean = false)

data class Category(
    val id: Long,
    val groupId: Long,
    val name: String,
    val kind: CategoryKind,
    val archived: Boolean = false,
)

data class Merchant(
    val id: Long,
    val name: String,
    val isMixed: Boolean,
    val lastCategoryId: Long?,
    val usualSplit: List<SplitShare>,
)

data class PaymentMethod(val id: Long, val name: String, val type: PaymentMethodType, val last4: String? = null)

data class Expense(
    val id: Long,
    val total: Money,
    val occurredAt: Instant,
    val zoneId: ZoneId,
    val merchant: Merchant?,
    val paymentMethod: PaymentMethod?,
    val note: String,
    val needsReview: Boolean,
    val lines: List<SplitLine>,
    val tags: List<String>,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    val isSplit get() = lines.size > 1
}

/** What the add or edit screen produces. [id] is null for a new expense. */
data class ExpenseDraft(
    val id: Long? = null,
    val total: Money,
    val occurredAt: Instant,
    val zoneId: ZoneId,
    val merchantName: String? = null,
    val paymentMethodId: Long? = null,
    val note: String = "",
    val lines: List<SplitLine>,
    val tags: List<String> = emptyList(),
)

data class ExpenseFilter(
    val from: Instant = Instant.EPOCH,
    val to: Instant = Instant.parse("9999-01-01T00:00:00Z"),
    val merchantId: Long? = null,
    val categoryId: Long? = null,
    val tagId: Long? = null,
)

data class Tag(val id: Long, val name: String)
