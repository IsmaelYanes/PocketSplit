package com.develop.pocketsplit.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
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

    // ------------------------------------------------------- sincronización

    @Query(
        "SELECT s.* FROM settlements s " +
                "INNER JOIN finances f ON f.id = s.financeId " +
                "WHERE f.ownerId = :ownerId AND s.syncState = 'PENDING'"
    )
    suspend fun getPending(ownerId: String): List<Settlement>

    @Query(
        "SELECT COUNT(*) FROM settlements s " +
                "INNER JOIN finances f ON f.id = s.financeId " +
                "WHERE f.ownerId = :ownerId AND s.syncState = 'PENDING'"
    )
    fun observePendingCount(ownerId: String): Flow<Int>

    @Upsert
    suspend fun upsert(settlement: Settlement)

    /** Solo si no se ha vuelto a editar mientras se subía; si no, sigue PENDING. */
    @Query("UPDATE settlements SET syncState = 'SYNCED' WHERE id = :id AND updatedAt = :updatedAt")
    suspend fun markSynced(id: String, updatedAt: Long)
}