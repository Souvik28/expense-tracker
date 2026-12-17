package com.souvikdutta.expensetracker.data.repo

import com.souvikdutta.expensetracker.data.db.CategoryDao
import com.souvikdutta.expensetracker.data.db.CategoryEntity
import com.souvikdutta.expensetracker.data.db.CategoryGroupEntity
import com.souvikdutta.expensetracker.data.db.CategoryKind
import com.souvikdutta.expensetracker.data.db.ExpenseDao
import com.souvikdutta.expensetracker.data.db.ExpenseEntity
import com.souvikdutta.expensetracker.data.db.ExpenseLineEntity
import com.souvikdutta.expensetracker.data.db.MerchantDao
import com.souvikdutta.expensetracker.data.db.MerchantEntity
import com.souvikdutta.expensetracker.data.db.PaymentMethodDao
import com.souvikdutta.expensetracker.data.db.PaymentMethodEntity
import com.souvikdutta.expensetracker.data.db.PaymentMethodType
import com.souvikdutta.expensetracker.data.db.TagDao
import com.souvikdutta.expensetracker.data.db.TagEntity
import com.souvikdutta.expensetracker.data.db.escapeLike
import com.souvikdutta.expensetracker.domain.category.CategoryUsage
import com.souvikdutta.expensetracker.domain.model.Category
import com.souvikdutta.expensetracker.domain.model.CategoryGroup
import com.souvikdutta.expensetracker.domain.model.Expense
import com.souvikdutta.expensetracker.domain.model.ExpenseFilter
import com.souvikdutta.expensetracker.domain.model.Merchant
import com.souvikdutta.expensetracker.domain.model.PaymentMethod
import com.souvikdutta.expensetracker.domain.model.Tag
import com.souvikdutta.expensetracker.domain.repository.CategoryRepository
import com.souvikdutta.expensetracker.domain.repository.ExpenseRecord
import com.souvikdutta.expensetracker.domain.repository.ExpenseRepository
import com.souvikdutta.expensetracker.domain.repository.MerchantRepository
import com.souvikdutta.expensetracker.domain.repository.PaymentMethodRepository
import com.souvikdutta.expensetracker.domain.split.SplitShare
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ExpenseRepositoryImpl @Inject constructor(
    private val dao: ExpenseDao,
    private val tags: TagDao,
) : ExpenseRepository {

    override suspend fun save(record: ExpenseRecord): Long {
        val lines = record.lines.map {
            ExpenseLineEntity(expenseId = record.id ?: 0, categoryId = it.categoryId, amountPaise = it.amount.paise, label = it.label)
        }
        val now = record.now.toEpochMilli()
        if (record.id == null) {
            val entity = ExpenseEntity(
                totalPaise = record.totalPaise,
                occurredAtUtcMillis = record.occurredAt.toEpochMilli(),
                zoneId = record.zoneId.id,
                merchantId = record.merchantId,
                paymentMethodId = record.paymentMethodId,
                note = record.note,
                needsReview = record.needsReview,
                createdAt = now,
                updatedAt = now,
            )
            return dao.insertWithDetails(entity, lines, record.tagIds)
        }
        val existing = requireNotNull(dao.getWithDetails(record.id)) { "Expense ${record.id} not found" }.expense
        dao.replaceWithDetails(
            existing.copy(
                totalPaise = record.totalPaise,
                occurredAtUtcMillis = record.occurredAt.toEpochMilli(),
                zoneId = record.zoneId.id,
                merchantId = record.merchantId,
                paymentMethodId = record.paymentMethodId,
                note = record.note,
                needsReview = record.needsReview,
                updatedAt = now,
            ),
            lines,
            record.tagIds,
        )
        return record.id
    }

    override suspend fun get(id: Long): Expense? = dao.getWithDetails(id)?.takeIf { it.expense.deletedAt == null }?.toDomain()

    override fun observe(filter: ExpenseFilter): Flow<List<Expense>> =
        dao.observeFiltered(
            filter.from.toEpochMilli(), filter.to.toEpochMilli(), filter.merchantId, filter.categoryId, filter.tagId
        ).map { list -> list.map { it.toDomain() } }

    override fun observeNeedsReview(): Flow<List<Expense>> = dao.observeNeedsReview().map { l -> l.map { it.toDomain() } }
    override fun observeNeedsReviewCount(): Flow<Int> = dao.observeNeedsReviewCount()

    override suspend fun softDelete(id: Long, at: Instant) = dao.softDelete(id, at.toEpochMilli())
    override suspend fun restore(id: Long) = dao.restore(id)

    override suspend fun resolveTagIds(names: List<String>): List<Long> =
        names.map { it.trim().removePrefix("#").trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }.map { name ->
            tags.findByName(name)?.id ?: tags.insert(TagEntity(name = name)).takeIf { it > 0 } ?: tags.findByName(name)!!.id
        }

    override fun observeTags(): Flow<List<Tag>> = tags.observeAll().map { l -> l.map { it.toDomain() } }

    override fun observeCategoryUsage(since: Instant): Flow<List<CategoryUsage>> =
        dao.observeCategoryUsage(since.toEpochMilli()).map { rows -> rows.map { CategoryUsage(it.categoryId, it.uses, it.lastUsedMillis) } }
}

@Singleton
class InvoiceRepositoryImpl @Inject constructor(
    private val dao: com.souvikdutta.expensetracker.data.db.InvoiceDao,
) : com.souvikdutta.expensetracker.domain.repository.InvoiceRepository {
    override suspend fun rules(): Map<String, Long> = dao.rules().associate { it.normalizedName to it.categoryId }

    override suspend fun learn(normalizedName: String, categoryId: Long, at: Instant) =
        dao.upsertRule(com.souvikdutta.expensetracker.data.db.ItemRuleEntity(normalizedName, categoryId, at.toEpochMilli()))

    override suspend fun findImport(key: String): Instant? = dao.findLiveImport(key)?.let { Instant.ofEpochMilli(it.importedAt) }

    override suspend fun recordImport(key: String, expenseId: Long, at: Instant) {
        dao.recordImport(com.souvikdutta.expensetracker.data.db.ImportedInvoiceEntity(invoiceKey = key, expenseId = expenseId, importedAt = at.toEpochMilli()))
    }
}

@Singleton
class MerchantRepositoryImpl @Inject constructor(private val dao: MerchantDao) : MerchantRepository {

    override suspend fun findByName(name: String): Merchant? = dao.findByName(name.trim())?.toDomain()

    override suspend fun findOrCreate(name: String, at: Instant): Merchant {
        val clean = name.trim()
        dao.findByName(clean)?.let { return it.toDomain() }
        val id = dao.insert(MerchantEntity(name = clean, lastUsedAt = at.toEpochMilli()))
        return dao.get(id)!!.toDomain()
    }

    override suspend fun suggest(prefix: String, limit: Int): List<Merchant> =
        dao.suggest(escapeLike(prefix.trim()), limit).map { it.toDomain() }

    override suspend fun recordUse(id: Long, categoryId: Long?, usualSplit: List<SplitShare>?, at: Instant) {
        val m = dao.get(id) ?: return
        dao.update(
            m.copy(
                lastCategoryId = categoryId ?: m.lastCategoryId,
                defaultSplitJson = usualSplit?.let(::sharesToJson) ?: m.defaultSplitJson,
                lastUsedAt = at.toEpochMilli(),
            )
        )
    }

    override suspend fun setMixed(id: Long, isMixed: Boolean) {
        val m = dao.get(id) ?: return
        dao.update(m.copy(isMixed = isMixed))
    }

    override suspend fun rename(id: Long, newName: String) {
        val clean = newName.trim()
        require(clean.isNotEmpty()) { "Name cannot be empty" }
        val clash = dao.findByName(clean)
        require(clash == null || clash.id == id) { "A merchant named $clean already exists" }
        val m = dao.get(id) ?: return
        dao.update(m.copy(name = clean))
    }

    override fun observeAll(): Flow<List<Merchant>> = dao.observeAll().map { l -> l.map { it.toDomain() } }
}

@Singleton
class CategoryRepositoryImpl @Inject constructor(private val dao: CategoryDao) : CategoryRepository {
    override fun observeGroups(): Flow<List<CategoryGroup>> = dao.observeGroups().map { l -> l.map { it.toDomain() } }
    override fun observeAllGroups(): Flow<List<CategoryGroup>> = dao.observeAllGroups().map { l -> l.map { it.toDomain() } }
    override fun observeActiveCategories(): Flow<List<Category>> = dao.observeActiveCategories().map { l -> l.map { it.toDomain() } }
    override fun observeAllCategories(): Flow<List<Category>> = dao.observeAllCategories().map { l -> l.map { it.toDomain() } }
    override suspend fun findByName(name: String): Category? = dao.findCategoryByName(name)?.toDomain()

    override suspend fun addGroup(name: String): Long {
        require(name.isNotBlank()) { "Name cannot be empty" }
        return dao.insertGroup(CategoryGroupEntity(name = name.trim(), sortOrder = Int.MAX_VALUE / 2))
    }

    override suspend fun renameGroup(id: Long, name: String) {
        require(name.isNotBlank()) { "Name cannot be empty" }
        val g = dao.getGroup(id) ?: return
        dao.updateGroup(g.copy(name = name.trim()))
    }

    override suspend fun archiveGroup(id: Long, archived: Boolean) {
        val g = dao.getGroup(id) ?: return
        dao.updateGroup(g.copy(archived = archived))
    }

    override suspend fun addCategory(groupId: Long, name: String, kind: CategoryKind): Long {
        require(name.isNotBlank()) { "Name cannot be empty" }
        return dao.insertCategory(CategoryEntity(groupId = groupId, name = name.trim(), kind = kind, sortOrder = Int.MAX_VALUE / 2))
    }

    private suspend fun edit(id: Long, change: (CategoryEntity) -> CategoryEntity) {
        val c = dao.getCategory(id) ?: return
        dao.updateCategory(change(c))
    }

    override suspend fun renameCategory(id: Long, name: String) {
        require(name.isNotBlank()) { "Name cannot be empty" }
        edit(id) { it.copy(name = name.trim()) }
    }
    override suspend fun moveCategory(id: Long, groupId: Long) = edit(id) { it.copy(groupId = groupId) }
    override suspend fun setKind(id: Long, kind: CategoryKind) = edit(id) { it.copy(kind = kind) }
    override suspend fun archiveCategory(id: Long, archived: Boolean) = edit(id) { it.copy(archived = archived) }
}

@Singleton
class PaymentMethodRepositoryImpl @Inject constructor(private val dao: PaymentMethodDao) : PaymentMethodRepository {
    override fun observeActive(): Flow<List<PaymentMethod>> = dao.observeActive().map { l -> l.map { it.toDomain() } }
    override suspend fun mostRecentlyUsed(): PaymentMethod? = dao.mostRecentlyUsed()?.toDomain()
    override suspend fun touch(id: Long, at: Instant) = dao.touch(id, at.toEpochMilli())
    override suspend fun add(name: String, type: PaymentMethodType, last4: String?): Long =
        dao.insert(PaymentMethodEntity(name = name.trim(), type = type, last4 = last4))
}
