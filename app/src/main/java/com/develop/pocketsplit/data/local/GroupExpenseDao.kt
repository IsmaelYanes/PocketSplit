package com.develop.pocketsplit.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.develop.pocketsplit.model.ExpenseShare
import com.develop.pocketsplit.model.SharedExpense
import kotlinx.coroutines.flow.Flow

@Dao
interface GroupExpenseDao {

    @Query("SELECT * FROM shared_expenses WHERE id = :expenseId AND deleted = 0")
    suspend fun getById(expenseId: String): SharedExpense?

    @Query("SELECT * FROM shared_expenses WHERE financeId = :financeId AND deleted = 0")
    suspend fun getByFinanceId(financeId: String): List<SharedExpense>

    @Query(
        "SELECT * FROM shared_expenses WHERE financeId = :financeId AND deleted = 0 " +
                "ORDER BY createdAt, id"
    )
    fun observeByFinanceId(financeId: String): Flow<List<SharedExpense>>

    @Query(
        "SELECT expense_shares.* FROM expense_shares " +
                "INNER JOIN shared_expenses ON shared_expenses.id = expense_shares.expenseId " +
                "WHERE shared_expenses.financeId = :financeId AND shared_expenses.deleted = 0"
    )
    fun observeSharesByFinanceId(financeId: String): Flow<List<ExpenseShare>>

    @Query("SELECT * FROM expense_shares WHERE expenseId = :expenseId")
    suspend fun getSharesByExpenseId(expenseId: String): List<ExpenseShare>

    @Query(
        "SELECT expense_shares.* FROM expense_shares " +
                "INNER JOIN shared_expenses ON shared_expenses.id = expense_shares.expenseId " +
                "WHERE shared_expenses.financeId = :financeId AND shared_expenses.deleted = 0"
    )
    suspend fun getSharesByFinanceId(financeId: String): List<ExpenseShare>

    @Insert
    suspend fun insert(expense: SharedExpense)

    @Insert
    suspend fun insertShares(shares: List<ExpenseShare>)

    @Update
    suspend fun update(expense: SharedExpense)

    @Query("DELETE FROM expense_shares WHERE expenseId = :expenseId")
    suspend fun deleteSharesByExpenseId(expenseId: String)

    @Query("DELETE FROM shared_expenses WHERE id = :expenseId")
    suspend fun deleteById(expenseId: String)

    // ------------------------------------------------------- sincronización

    /** Incluye los borrados lógicos: hacen falta para fusionar con Firestore. */
    @Query("SELECT * FROM shared_expenses WHERE financeId = :financeId")
    suspend fun getAllIncludingDeleted(financeId: String): List<SharedExpense>

    @Query(
        "SELECT e.* FROM shared_expenses e " +
                "INNER JOIN finances f ON f.id = e.financeId " +
                "WHERE f.ownerId = :ownerId AND e.syncState = 'PENDING'"
    )
    suspend fun getPending(ownerId: String): List<SharedExpense>

    @Query(
        "SELECT COUNT(*) FROM shared_expenses e " +
                "INNER JOIN finances f ON f.id = e.financeId " +
                "WHERE f.ownerId = :ownerId AND e.syncState = 'PENDING'"
    )
    fun observePendingCount(ownerId: String): Flow<Int>

    @Upsert
    suspend fun upsert(expense: SharedExpense)

    /** Solo si no se ha vuelto a editar mientras se subía; si no, sigue PENDING. */
    @Query(
        "UPDATE shared_expenses SET syncState = 'SYNCED' " +
                "WHERE id = :id AND updatedAt = :updatedAt"
    )
    suspend fun markSynced(id: String, updatedAt: Long)

    @Query(
        "UPDATE shared_expenses SET deleted = 1, syncState = 'PENDING', updatedAt = :now " +
                "WHERE id = :id"
    )
    suspend fun markDeleted(id: String, now: Long)

    @Query("DELETE FROM shared_expenses WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)
}