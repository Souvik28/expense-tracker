package com.souvikdutta.expensetracker.domain.repository

import com.souvikdutta.expensetracker.data.db.CategoryKind
import com.souvikdutta.expensetracker.data.db.PaymentMethodType
import com.souvikdutta.expensetracker.domain.category.CategoryUsage
import com.souvikdutta.expensetracker.domain.model.Category
import com.souvikdutta.expensetracker.domain.model.CategoryGroup
import com.souvikdutta.expensetracker.domain.model.Expense
import com.souvikdutta.expensetracker.domain.model.ExpenseFilter
import com.souvikdutta.expensetracker.domain.model.Merchant
import com.souvikdutta.expensetracker.domain.model.PaymentMethod
import com.souvikdutta.expensetracker.domain.model.Tag
import com.souvikdutta.expensetracker.domain.split.SplitLine
import com.souvikdutta.expensetracker.domain.split.SplitShare
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.ZoneId

/** A fully resolved expense ready to be written. */
data class ExpenseRecord(
    val id: Long?,
    val totalPaise: Long,
    val occurredAt: Instant,
    val zoneId: ZoneId,
    val merchantId: Long?,
    val paymentMethodId: Long?,
    val note: String,
    val needsReview: Boolean,
    val lines: List<SplitLine>,
    val tagIds: List<Long>,
    val now: Instant,
)

interface ExpenseRepository {
    /** Inserts when [ExpenseRecord.id] is null, otherwise replaces lines and tags and keeps the creation time. */
    suspend fun save(record: ExpenseRecord): Long
    suspend fun get(id: Long): Expense?
    fun observe(filter: ExpenseFilter): Flow<List<Expense>>
    fun observeNeedsReview(): Flow<List<Expense>>
    fun observeNeedsReviewCount(): Flow<Int>
    suspend fun softDelete(id: Long, at: Instant)
    suspend fun restore(id: Long)
    suspend fun resolveTagIds(names: List<String>): List<Long>
    fun observeTags(): Flow<List<Tag>>
    /** Category use counts on live expenses since [since], for suggestions. */
    fun observeCategoryUsage(since: Instant): Flow<List<CategoryUsage>>
}

interface InvoiceRepository {
    /** Learned item rules: normalised item name to category ID. */
    suspend fun rules(): Map<String, Long>
    suspend fun learn(normalizedName: String, categoryId: Long, at: Instant)
    /** When [key] was imported, if its expense still exists. */
    suspend fun findImport(key: String): Instant?
    suspend fun recordImport(key: String, expenseId: Long, at: Instant)
}

interface MerchantRepository {
    suspend fun findByName(name: String): Merchant?
    suspend fun findOrCreate(name: String, at: Instant): Merchant
    suspend fun suggest(prefix: String, limit: Int = 5): List<Merchant>
    suspend fun recordUse(id: Long, categoryId: Long?, usualSplit: List<SplitShare>?, at: Instant)
    suspend fun setMixed(id: Long, isMixed: Boolean)
    suspend fun rename(id: Long, newName: String)
    fun observeAll(): Flow<List<Merchant>>
}

interface CategoryRepository {
    fun observeGroups(): Flow<List<CategoryGroup>>
    /** Every group, including archived ones. Used by reports. */
    fun observeAllGroups(): Flow<List<CategoryGroup>>
    fun observeActiveCategories(): Flow<List<Category>>
    fun observeAllCategories(): Flow<List<Category>>
    suspend fun findByName(name: String): Category?
    suspend fun addGroup(name: String): Long
    suspend fun renameGroup(id: Long, name: String)
    suspend fun archiveGroup(id: Long, archived: Boolean)
    suspend fun addCategory(groupId: Long, name: String, kind: CategoryKind): Long
    suspend fun renameCategory(id: Long, name: String)
    suspend fun moveCategory(id: Long, groupId: Long)
    suspend fun setKind(id: Long, kind: CategoryKind)
    suspend fun archiveCategory(id: Long, archived: Boolean)
}

interface PaymentMethodRepository {
    fun observeActive(): Flow<List<PaymentMethod>>
    suspend fun mostRecentlyUsed(): PaymentMethod?
    suspend fun touch(id: Long, at: Instant)
    suspend fun add(name: String, type: PaymentMethodType, last4: String?): Long
}
