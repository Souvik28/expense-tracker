package com.souvikdutta.expensetracker.data.repo

import com.souvikdutta.expensetracker.data.db.IncomeDao
import com.souvikdutta.expensetracker.data.db.IncomeEntity
import com.souvikdutta.expensetracker.domain.model.Income
import com.souvikdutta.expensetracker.domain.model.IncomeDraft
import com.souvikdutta.expensetracker.domain.money.Money
import com.souvikdutta.expensetracker.domain.repository.IncomeRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import javax.inject.Inject

internal fun IncomeEntity.toDomain() = Income(
    id = id,
    amount = Money(amountPaise),
    source = source,
    occurredAt = Instant.ofEpochMilli(occurredAtUtcMillis),
    zoneId = zoneOrDefault(zoneId),
    note = note,
    createdAt = Instant.ofEpochMilli(createdAt),
    updatedAt = Instant.ofEpochMilli(updatedAt),
)

class IncomeRepositoryImpl @Inject constructor(private val dao: IncomeDao) : IncomeRepository {

    override suspend fun save(draft: IncomeDraft, now: Instant): Long {
        val existing = draft.id?.let { dao.get(it) }
        val entity = IncomeEntity(
            id = existing?.id ?: 0,
            amountPaise = draft.amount.paise,
            source = draft.source,
            occurredAtUtcMillis = draft.occurredAt.toEpochMilli(),
            zoneId = draft.zoneId.id,
            note = draft.note,
            createdAt = existing?.createdAt ?: now.toEpochMilli(),
            updatedAt = now.toEpochMilli(),
            deletedAt = existing?.deletedAt,
        )
        return if (existing == null) dao.insert(entity) else { dao.update(entity); entity.id }
    }

    override suspend fun get(id: Long): Income? = dao.get(id)?.takeIf { it.deletedAt == null }?.toDomain()

    override fun observe(from: Instant, to: Instant): Flow<List<Income>> =
        dao.observeRange(from.toEpochMilli(), to.toEpochMilli()).map { list -> list.map { it.toDomain() } }

    override suspend fun softDelete(id: Long, at: Instant) = dao.softDelete(id, at.toEpochMilli())

    override suspend fun restore(id: Long) = dao.restore(id)
}
