package com.souvikdutta.expensetracker.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

enum class CategoryKind { NEED, WANT, SAVINGS }

enum class PaymentMethodType { CREDIT_CARD, DEBIT_CARD, UPI, CASH, BANK_LOAN, NBFC, OTHER }

@Entity(tableName = "category_groups")
data class CategoryGroupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val sortOrder: Int = 0,
    val archived: Boolean = false,
)

@Entity(
    tableName = "categories",
    foreignKeys = [ForeignKey(CategoryGroupEntity::class, ["id"], ["groupId"], onDelete = ForeignKey.RESTRICT)],
    indices = [Index("groupId")],
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val groupId: Long,
    val name: String,
    val kind: CategoryKind,
    val icon: String = "",
    val sortOrder: Int = 0,
    val archived: Boolean = false,
)

@Entity(
    tableName = "merchants",
    indices = [Index(value = ["name"], unique = true)],
)
data class MerchantEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val isMixed: Boolean = false,
    val lastCategoryId: Long? = null,
    /** JSON array of {categoryId, basisPoints}, or null when no usual split is saved. */
    val defaultSplitJson: String? = null,
    val lastUsedAt: Long = 0,
)

@Entity(tableName = "payment_methods")
data class PaymentMethodEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: PaymentMethodType,
    val last4: String? = null,
    val lastUsedAt: Long = 0,
    val archived: Boolean = false,
)

@Entity(
    tableName = "expenses",
    foreignKeys = [
        ForeignKey(MerchantEntity::class, ["id"], ["merchantId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(PaymentMethodEntity::class, ["id"], ["paymentMethodId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("occurredAtUtcMillis"), Index("merchantId"), Index("paymentMethodId"), Index("needsReview")],
)
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val totalPaise: Long,
    val occurredAtUtcMillis: Long,
    val zoneId: String,
    val merchantId: Long? = null,
    val paymentMethodId: Long? = null,
    val note: String = "",
    val needsReview: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    /** Set when soft deleted, so the user can undo. */
    val deletedAt: Long? = null,
)

@Entity(
    tableName = "expense_lines",
    foreignKeys = [
        ForeignKey(ExpenseEntity::class, ["id"], ["expenseId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(CategoryEntity::class, ["id"], ["categoryId"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index("expenseId"), Index("categoryId")],
)
data class ExpenseLineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val expenseId: Long,
    val categoryId: Long,
    /** Negative for discounts. */
    val amountPaise: Long,
    val label: String = "",
)

@Entity(tableName = "tags", indices = [Index(value = ["name"], unique = true)])
data class TagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
)

@Entity(
    tableName = "expense_tags",
    primaryKeys = ["expenseId", "tagId"],
    foreignKeys = [
        ForeignKey(ExpenseEntity::class, ["id"], ["expenseId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(TagEntity::class, ["id"], ["tagId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("tagId")],
)
data class ExpenseTagCrossRef(val expenseId: Long, val tagId: Long)

/** A category the user taught for an invoice item name (smart-split requirement 1.3). Added in version 2. */
@Entity(
    tableName = "item_rules",
    foreignKeys = [ForeignKey(CategoryEntity::class, ["id"], ["categoryId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("categoryId")],
)
data class ItemRuleEntity(
    @PrimaryKey val normalizedName: String,
    val categoryId: Long,
    val updatedAt: Long,
)

/** An invoice that was imported, so it is not imported twice (smart-split requirement 6.4). Added in version 2. */
@Entity(
    tableName = "imported_invoices",
    foreignKeys = [ForeignKey(ExpenseEntity::class, ["id"], ["expenseId"], onDelete = ForeignKey.SET_NULL)],
    indices = [Index(value = ["invoiceKey"], unique = true), Index("expenseId")],
)
data class ImportedInvoiceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** "MERCHANT:INVOICE_NO", or "sha256:<hex>" of the file when there is no invoice number. */
    val invoiceKey: String,
    val expenseId: Long?,
    val importedAt: Long,
)

/** Result row of [ExpenseDao.observeCategoryUsage]. */
data class CategoryUsageRow(val categoryId: Long, val uses: Int, val lastUsedMillis: Long)

data class ExpenseWithDetails(
    @Embedded val expense: ExpenseEntity,
    @Relation(parentColumn = "id", entityColumn = "expenseId")
    val lines: List<ExpenseLineEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = androidx.room.Junction(ExpenseTagCrossRef::class, parentColumn = "expenseId", entityColumn = "tagId"),
    )
    val tags: List<TagEntity>,
    @Relation(parentColumn = "merchantId", entityColumn = "id")
    val merchant: MerchantEntity?,
    @Relation(parentColumn = "paymentMethodId", entityColumn = "id")
    val paymentMethod: PaymentMethodEntity?,
)
