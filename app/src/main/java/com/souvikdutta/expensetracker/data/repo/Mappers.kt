package com.souvikdutta.expensetracker.data.repo

import com.souvikdutta.expensetracker.data.db.CategoryEntity
import com.souvikdutta.expensetracker.data.db.CategoryGroupEntity
import com.souvikdutta.expensetracker.data.db.ExpenseWithDetails
import com.souvikdutta.expensetracker.data.db.MerchantEntity
import com.souvikdutta.expensetracker.data.db.PaymentMethodEntity
import com.souvikdutta.expensetracker.data.db.TagEntity
import com.souvikdutta.expensetracker.domain.model.Category
import com.souvikdutta.expensetracker.domain.model.CategoryGroup
import com.souvikdutta.expensetracker.domain.model.Expense
import com.souvikdutta.expensetracker.domain.model.Merchant
import com.souvikdutta.expensetracker.domain.model.PaymentMethod
import com.souvikdutta.expensetracker.domain.model.Tag
import com.souvikdutta.expensetracker.domain.money.Money
import com.souvikdutta.expensetracker.domain.split.SplitLine
import com.souvikdutta.expensetracker.domain.split.SplitShare
import org.json.JSONArray
import org.json.JSONObject
import java.time.DateTimeException
import java.time.Instant
import java.time.ZoneId

internal fun zoneOrDefault(id: String): ZoneId =
    try { ZoneId.of(id) } catch (_: DateTimeException) { ZoneId.systemDefault() }

internal fun sharesToJson(shares: List<SplitShare>): String =
    JSONArray().also { arr ->
        shares.forEach { arr.put(JSONObject().put("categoryId", it.categoryId).put("basisPoints", it.basisPoints)) }
    }.toString()

internal fun sharesFromJson(json: String?): List<SplitShare> {
    if (json.isNullOrBlank()) return emptyList()
    return try {
        val arr = JSONArray(json)
        (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            SplitShare(o.getLong("categoryId"), o.getInt("basisPoints"))
        }
    } catch (_: Exception) {
        emptyList() // A damaged value must never crash the entry screen.
    }
}

internal fun MerchantEntity.toDomain() = Merchant(id, name, isMixed, lastCategoryId, sharesFromJson(defaultSplitJson))
internal fun CategoryGroupEntity.toDomain() = CategoryGroup(id, name, archived)
internal fun CategoryEntity.toDomain() = Category(id, groupId, name, kind, archived)
internal fun PaymentMethodEntity.toDomain() = PaymentMethod(id, name, type, last4)
internal fun TagEntity.toDomain() = Tag(id, name)

internal fun ExpenseWithDetails.toDomain() = Expense(
    id = expense.id,
    total = Money(expense.totalPaise),
    occurredAt = Instant.ofEpochMilli(expense.occurredAtUtcMillis),
    zoneId = zoneOrDefault(expense.zoneId),
    merchant = merchant?.toDomain(),
    paymentMethod = paymentMethod?.toDomain(),
    note = expense.note,
    needsReview = expense.needsReview,
    lines = lines.sortedBy { it.id }.map { SplitLine(it.categoryId, Money(it.amountPaise), it.label) },
    tags = tags.map { it.name }.sorted(),
    createdAt = Instant.ofEpochMilli(expense.createdAt),
    updatedAt = Instant.ofEpochMilli(expense.updatedAt),
)
