package com.develop.pocketsplit.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.develop.pocketsplit.model.ExpenseShare
import com.develop.pocketsplit.model.SharedExpense
import kotlinx.coroutines.flow.Flow

@Dao
interface GroupExpenseDao {

    @Query("SELECT * FROM shared_expenses WHERE id = :expenseId")
    suspend fun getById(expenseId: String): SharedExpense?

    @Query("SELECT * FROM shared_expenses WHERE financeId = :financeId")
    suspend fun getByFinanceId(financeId: String): List<SharedExpense>

    @Query(
        "SELECT * FROM shared_expenses WHERE financeId = :financeId ORDER BY createdAt, id"
    )
    fun observeByFinanceId(financeId: String): Flow<List<SharedExpense>>

    @Query(
        "SELECT expense_shares.* FROM expense_shares " +
            "INNER JOIN shared_expenses ON shared_expenses.id = expense_shares.expenseId " +
            "WHERE shared_expenses.financeId = :financeId"
    )
    fun observeSharesByFinanceId(financeId: String): Flow<List<ExpenseShare>>

    @Query("SELECT * FROM expense_shares WHERE expenseId = :expenseId")
    suspend fun getSharesByExpenseId(expenseId: String): List<ExpenseShare>

    @Query(
        "SELECT expense_shares.* FROM expense_shares " +
            "INNER JOIN shared_expenses ON shared_expenses.id = expense_shares.expenseId " +
            "WHERE shared_expenses.financeId = :financeId"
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
}
