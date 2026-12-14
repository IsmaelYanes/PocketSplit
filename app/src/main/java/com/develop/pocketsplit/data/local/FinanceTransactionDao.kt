package com.develop.pocketsplit.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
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
        "SELECT t.* FROM finance_transactions t " +
                "INNER JOIN finances f ON f.id = t.financeId " +
                "WHERE t.ownerId = :ownerId AND f.deleted = 0 " +
                "ORDER BY t.createdAt DESC, t.rowid DESC"
    )
    fun observeAllByOwner(ownerId: String): Flow<List<FinanceTransaction>>

    @Query(
        "SELECT COALESCE(SUM(CASE WHEN type = 'INCOME' " +
                "THEN amountCents ELSE -amountCents END), 0) " +
                "FROM finance_transactions WHERE financeId = :financeId"
    )
    fun observeNetAmountCents(financeId: String): Flow<Long>

    @Insert
    suspend fun insert(transaction: FinanceTransaction)

    @androidx.room.Update
    suspend fun update(transaction: FinanceTransaction)

    @Query("SELECT * FROM finance_transactions WHERE id = :id")
    suspend fun getById(id: String): FinanceTransaction?

    @Query("DELETE FROM finance_transactions WHERE id = :id")
    suspend fun deleteById(id: String)

    /** Los movimientos son inmutables: si ya existe localmente, se conserva la fila local. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnoring(transactions: List<FinanceTransaction>)

    @Query(
        "SELECT * FROM finance_transactions " +
                "WHERE financeId = :financeId ORDER BY createdAt, rowid"
    )
    suspend fun getByFinanceId(financeId: String): List<FinanceTransaction>

    // ------------------------------------------------------- sincronización

    /** Pendientes de subir, excluyendo los de finanzas ya marcadas como borradas. */
    @Query(
        "SELECT t.* FROM finance_transactions t " +
                "INNER JOIN finances f ON f.id = t.financeId " +
                "WHERE t.ownerId = :ownerId AND t.syncState = 'PENDING' AND f.deleted = 0 " +
                "ORDER BY t.createdAt"
    )
    suspend fun getPending(ownerId: String): List<FinanceTransaction>

    @Query("UPDATE finance_transactions SET syncState = 'SYNCED' WHERE id = :id")
    suspend fun markSynced(id: String)

    @Query("SELECT id FROM finance_transactions WHERE financeId = :financeId")
    suspend fun getIdsByFinanceId(financeId: String): List<String>

    @Query("UPDATE finance_transactions SET ownerId = :ownerId, syncState = 'PENDING' WHERE ownerId = ''")
    suspend fun adoptLocal(ownerId: String)

    @Query("SELECT COUNT(*) FROM finance_transactions WHERE ownerId = :ownerId AND syncState = 'PENDING'")
    fun observePendingCount(ownerId: String): Flow<Int>
}