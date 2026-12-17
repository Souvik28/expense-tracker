package com.souvikdutta.expensetracker.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** Where income came from. Stored by name, so never rename a value without a migration. */
enum class IncomeSource { SALARY, BUSINESS, INTEREST, RENT_RECEIVED, REFUND, GIFT, OTHER }

/** Money received. Added in database version 3 (income spec). */
@Entity(tableName = "incomes", indices = [Index("occurredAtUtcMillis")])
data class IncomeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amountPaise: Long,
    val source: IncomeSource,
    val occurredAtUtcMillis: Long,
    val zoneId: String,
    val note: String = "",
    val createdAt: Long,
    val updatedAt: Long,
    /** Set when soft deleted, so the user can undo. */
    val deletedAt: Long? = null,
)

@Dao
interface IncomeDao {
    @Insert suspend fun insert(income: IncomeEntity): Long
    @Update suspend fun update(income: IncomeEntity)
    @Query("SELECT * FROM incomes WHERE id = :id") suspend fun get(id: Long): IncomeEntity?

    /** Live income in a half-open range, newest first. */
    @Query(
        "SELECT * FROM incomes WHERE deletedAt IS NULL AND occurredAtUtcMillis >= :fromMillis " +
            "AND occurredAtUtcMillis < :toMillis ORDER BY occurredAtUtcMillis DESC, id DESC"
    )
    fun observeRange(fromMillis: Long, toMillis: Long): Flow<List<IncomeEntity>>

    @Query("UPDATE incomes SET deletedAt = :at WHERE id = :id") suspend fun softDelete(id: Long, at: Long)
    @Query("UPDATE incomes SET deletedAt = NULL WHERE id = :id") suspend fun restore(id: Long)
}
