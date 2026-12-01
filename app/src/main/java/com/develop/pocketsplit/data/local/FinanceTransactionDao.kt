package com.develop.pocketsplit.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.develop.pocketsplit.model.FinanceTransaction
import kotlinx.coroutines.flow.Flow

@Dao
interface FinanceTransactionDao {
    @Query(
        "SELECT * FROM finance_transactions " +
            "WHERE financeId = :financeId ORDER BY createdAt, rowid"
    )
    fun observeByFinanceId(financeId: String): Flow<List<FinanceTransaction>>

    @Query(
        "SELECT COALESCE(SUM(CASE WHEN type = 'INCOME' " +
            "THEN amountCents ELSE -amountCents END), 0) " +
            "FROM finance_transactions WHERE financeId = :financeId"
    )
    fun observeNetAmountCents(financeId: String): Flow<Long>

    @Insert
    suspend fun insert(transaction: FinanceTransaction)

    @Query(
        "SELECT * FROM finance_transactions " +
            "WHERE financeId = :financeId ORDER BY createdAt, rowid"
    )
    suspend fun getByFinanceId(financeId: String): List<FinanceTransaction>
}
