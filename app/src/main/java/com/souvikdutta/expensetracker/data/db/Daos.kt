package com.souvikdutta.expensetracker.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** Escapes %, _ and \ so user text is matched literally by a LIKE ... ESCAPE '\' query. */
fun escapeLike(text: String): String = text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

@Dao
interface CategoryDao {
    @Insert suspend fun insertGroup(group: CategoryGroupEntity): Long
    @Insert suspend fun insertCategory(category: CategoryEntity): Long
    @Update suspend fun updateGroup(group: CategoryGroupEntity)
    @Update suspend fun updateCategory(category: CategoryEntity)

    @Query("SELECT COUNT(*) FROM categories") suspend fun categoryCount(): Int
    @Query("SELECT * FROM category_groups WHERE archived = 0 ORDER BY sortOrder, name")
    fun observeGroups(): Flow<List<CategoryGroupEntity>>
    /** Includes archived groups, so reports can still name the group of an old expense. */
    @Query("SELECT * FROM category_groups ORDER BY sortOrder, name")
    fun observeAllGroups(): Flow<List<CategoryGroupEntity>>

    @Query("SELECT * FROM categories WHERE archived = 0 ORDER BY groupId, sortOrder, name")
    fun observeActiveCategories(): Flow<List<CategoryEntity>>
    @Query("SELECT * FROM categories ORDER BY groupId, sortOrder, name")
    fun observeAllCategories(): Flow<List<CategoryEntity>>
    @Query("SELECT * FROM category_groups WHERE id = :id") suspend fun getGroup(id: Long): CategoryGroupEntity?
    @Query("SELECT * FROM categories WHERE id = :id") suspend fun getCategory(id: Long): CategoryEntity?
    @Query("SELECT * FROM categories WHERE name = :name LIMIT 1") suspend fun findCategoryByName(name: String): CategoryEntity?
}

@Dao
interface MerchantDao {
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insert(merchant: MerchantEntity): Long
    @Update suspend fun update(merchant: MerchantEntity)
    @Query("SELECT * FROM merchants WHERE id = :id") suspend fun get(id: Long): MerchantEntity?
    @Query("SELECT * FROM merchants WHERE name = :name COLLATE NOCASE LIMIT 1") suspend fun findByName(name: String): MerchantEntity?
    @Query("SELECT * FROM merchants ORDER BY name COLLATE NOCASE") fun observeAll(): Flow<List<MerchantEntity>>

    /** Prefix match first, most recently used first. [escapedQuery] must have % and _ escaped with a backslash. */
    @Query(
        "SELECT * FROM merchants WHERE name LIKE :escapedQuery || '%' ESCAPE '\\' COLLATE NOCASE " +
            "ORDER BY lastUsedAt DESC, name COLLATE NOCASE LIMIT :limit"
    )
    suspend fun suggest(escapedQuery: String, limit: Int): List<MerchantEntity>
}

@Dao
interface PaymentMethodDao {
    @Insert suspend fun insert(method: PaymentMethodEntity): Long
    @Update suspend fun update(method: PaymentMethodEntity)
    @Query("SELECT COUNT(*) FROM payment_methods") suspend fun count(): Int
    @Query("SELECT COUNT(*) FROM payment_methods WHERE type = :type") suspend fun countOfType(type: PaymentMethodType): Int
    @Query("SELECT * FROM payment_methods WHERE id = :id") suspend fun get(id: Long): PaymentMethodEntity?
    @Query("SELECT * FROM payment_methods WHERE archived = 0 ORDER BY lastUsedAt DESC, name")
    fun observeActive(): Flow<List<PaymentMethodEntity>>
    @Query("SELECT * FROM payment_methods WHERE archived = 0 ORDER BY lastUsedAt DESC LIMIT 1")
    suspend fun mostRecentlyUsed(): PaymentMethodEntity?
    @Query("UPDATE payment_methods SET lastUsedAt = :at WHERE id = :id") suspend fun touch(id: Long, at: Long)
}

@Dao
interface TagDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insert(tag: TagEntity): Long
    @Query("SELECT * FROM tags WHERE name = :name COLLATE NOCASE LIMIT 1") suspend fun findByName(name: String): TagEntity?
    @Query("SELECT * FROM tags ORDER BY name COLLATE NOCASE") fun observeAll(): Flow<List<TagEntity>>
}

@Dao
interface InvoiceDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertRule(rule: ItemRuleEntity)
    @Query("SELECT * FROM item_rules") suspend fun rules(): List<ItemRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun recordImport(record: ImportedInvoiceEntity): Long

    /** The import for [key] whose expense still exists. A deleted expense lets the invoice be imported again. */
    @Query(
        "SELECT i.* FROM imported_invoices i JOIN expenses e ON e.id = i.expenseId " +
            "WHERE i.invoiceKey = :key AND e.deletedAt IS NULL LIMIT 1"
    )
    suspend fun findLiveImport(key: String): ImportedInvoiceEntity?
}

@Dao
interface ExpenseDao {
    @Insert suspend fun insertExpense(expense: ExpenseEntity): Long
    @Update suspend fun updateExpense(expense: ExpenseEntity)
    @Insert suspend fun insertLines(lines: List<ExpenseLineEntity>)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertTagRefs(refs: List<ExpenseTagCrossRef>)
    @Query("DELETE FROM expense_lines WHERE expenseId = :expenseId") suspend fun deleteLines(expenseId: Long)
    @Query("DELETE FROM expense_tags WHERE expenseId = :expenseId") suspend fun deleteTagRefs(expenseId: Long)

    /** Inserts an expense with its lines and tags in one transaction. */
    @Transaction
    suspend fun insertWithDetails(expense: ExpenseEntity, lines: List<ExpenseLineEntity>, tagIds: List<Long>): Long {
        val id = insertExpense(expense.copy(id = 0))
        insertLines(lines.map { it.copy(id = 0, expenseId = id) })
        insertTagRefs(tagIds.map { ExpenseTagCrossRef(id, it) })
        return id
    }

    /** Replaces an expense's lines and tags in one transaction. The creation time is preserved. */
    @Transaction
    suspend fun replaceWithDetails(expense: ExpenseEntity, lines: List<ExpenseLineEntity>, tagIds: List<Long>) {
        updateExpense(expense)
        deleteLines(expense.id)
        deleteTagRefs(expense.id)
        insertLines(lines.map { it.copy(id = 0, expenseId = expense.id) })
        insertTagRefs(tagIds.map { ExpenseTagCrossRef(expense.id, it) })
    }

    @Query("UPDATE expenses SET deletedAt = :at WHERE id = :id") suspend fun softDelete(id: Long, at: Long)
    @Query("UPDATE expenses SET deletedAt = NULL WHERE id = :id") suspend fun restore(id: Long)
    @Query("UPDATE expenses SET needsReview = :needsReview, updatedAt = :at WHERE id = :id")
    suspend fun setNeedsReview(id: Long, needsReview: Boolean, at: Long)

    @Transaction
    @Query("SELECT * FROM expenses WHERE id = :id")
    suspend fun getWithDetails(id: Long): ExpenseWithDetails?

    @Transaction
    @Query(
        "SELECT DISTINCT e.* FROM expenses e " +
            "LEFT JOIN expense_lines l ON l.expenseId = e.id " +
            "LEFT JOIN expense_tags t ON t.expenseId = e.id " +
            "WHERE e.deletedAt IS NULL AND e.occurredAtUtcMillis >= :fromMillis AND e.occurredAtUtcMillis < :toMillis " +
            "AND (:merchantId IS NULL OR e.merchantId = :merchantId) " +
            "AND (:categoryId IS NULL OR l.categoryId = :categoryId) " +
            "AND (:tagId IS NULL OR t.tagId = :tagId) " +
            "ORDER BY e.occurredAtUtcMillis DESC, e.id DESC"
    )
    fun observeFiltered(
        fromMillis: Long,
        toMillis: Long,
        merchantId: Long?,
        categoryId: Long?,
        tagId: Long?,
    ): Flow<List<ExpenseWithDetails>>

    @Transaction
    @Query("SELECT * FROM expenses WHERE deletedAt IS NULL AND needsReview = 1 ORDER BY occurredAtUtcMillis DESC")
    fun observeNeedsReview(): Flow<List<ExpenseWithDetails>>

    @Query("SELECT COUNT(*) FROM expenses WHERE deletedAt IS NULL AND needsReview = 1")
    fun observeNeedsReviewCount(): Flow<Int>

    /** How often each category was used on live expenses since [sinceMillis]. Feeds the category suggestions. */
    @Query(
        "SELECT l.categoryId AS categoryId, COUNT(*) AS uses, MAX(e.occurredAtUtcMillis) AS lastUsedMillis " +
            "FROM expense_lines l JOIN expenses e ON e.id = l.expenseId " +
            "WHERE e.deletedAt IS NULL AND e.occurredAtUtcMillis >= :sinceMillis GROUP BY l.categoryId"
    )
    fun observeCategoryUsage(sinceMillis: Long): Flow<List<CategoryUsageRow>>
}
