package com.souvikdutta.expensetracker.domain.repository

import com.souvikdutta.expensetracker.domain.model.Income
import com.souvikdutta.expensetracker.domain.model.IncomeDraft
import kotlinx.coroutines.flow.Flow
import java.time.Instant

interface IncomeRepository {
    /** Inserts when [IncomeDraft.id] is null, otherwise updates and keeps the creation time. Returns the ID. */
    suspend fun save(draft: IncomeDraft, now: Instant): Long
    /** The income with [id], or null when it does not exist or was deleted. */
    suspend fun get(id: Long): Income?
    /** Live income in a half-open range ([from] inclusive, [to] exclusive), newest first. */
    fun observe(from: Instant, to: Instant): Flow<List<Income>>
    suspend fun softDelete(id: Long, at: Instant)
    suspend fun restore(id: Long)
}
