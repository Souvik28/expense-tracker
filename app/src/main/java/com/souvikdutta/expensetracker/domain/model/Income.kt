package com.souvikdutta.expensetracker.domain.model

import com.souvikdutta.expensetracker.data.db.IncomeSource
import com.souvikdutta.expensetracker.domain.money.Money
import java.time.Instant
import java.time.ZoneId

data class Income(
    val id: Long,
    val amount: Money,
    val source: IncomeSource,
    val occurredAt: Instant,
    val zoneId: ZoneId,
    val note: String,
    val createdAt: Instant,
    val updatedAt: Instant,
)

/** What the add or edit income screen produces. [id] is null for a new entry. */
data class IncomeDraft(
    val id: Long? = null,
    val amount: Money,
    val source: IncomeSource = IncomeSource.OTHER,
    val occurredAt: Instant,
    val zoneId: ZoneId,
    val note: String = "",
)
