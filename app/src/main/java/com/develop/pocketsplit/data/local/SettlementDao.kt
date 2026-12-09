package com.develop.pocketsplit.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.develop.pocketsplit.model.Settlement
import kotlinx.coroutines.flow.Flow

@Dao
interface SettlementDao {

    @Query("SELECT * FROM settlements WHERE id = :settlementId")
    suspend fun getById(settlementId: String): Settlement?

    @Query("SELECT * FROM settlements WHERE financeId = :financeId ORDER BY createdAt, id")
    fun observeByFinanceId(financeId: String): Flow<List<Settlement>>

    @Query("SELECT * FROM settlements WHERE financeId = :financeId ORDER BY createdAt, id")
    suspend fun getByFinanceId(financeId: String): List<Settlement>

    @Insert
    suspend fun insert(settlement: Settlement)

    @Update
    suspend fun update(settlement: Settlement)
}
