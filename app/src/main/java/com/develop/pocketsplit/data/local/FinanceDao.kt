package com.develop.pocketsplit.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.develop.pocketsplit.model.Finance
import kotlinx.coroutines.flow.Flow

@Dao
interface FinanceDao {
    @Query("SELECT * FROM finances WHERE ownerId = :ownerId AND deleted = 0 ORDER BY createdAt")
    fun observeAll(ownerId: String): Flow<List<Finance>>

    @Query("SELECT * FROM finances WHERE id = :id AND ownerId = :ownerId AND deleted = 0")
    fun observeById(id: String, ownerId: String): Flow<Finance?>

    @Query("SELECT * FROM finances WHERE id = :id AND deleted = 0")
    suspend fun getById(id: String): Finance?

    @Insert
    suspend fun insert(finance: Finance)

    @Update
    suspend fun update(finance: Finance)

    /** Upsert (no REPLACE): REPLACE borraría la fila y, por la cascada, sus movimientos. */
    @Upsert
    suspend fun upsert(finance: Finance)

    @Query("DELETE FROM finances WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM finances WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("UPDATE finances SET deleted = 1, syncState = 'PENDING', updatedAt = :now WHERE id = :id")
    suspend fun markDeleted(id: String, now: Long)

    // ------------------------------------------------------- sincronización

    @Query("SELECT * FROM finances WHERE ownerId = :ownerId AND syncState = 'PENDING'")
    suspend fun getPending(ownerId: String): List<Finance>

    /** Grupos compartidos con cambios locales sin subir (se publican en groups/{id}). */
    @Query("SELECT * FROM finances WHERE ownerId = :ownerId AND isGroup = 1 AND syncState = 'PENDING'")
    suspend fun getPendingGroups(ownerId: String): List<Finance>

    @Query("SELECT * FROM finances WHERE ownerId = :ownerId")
    suspend fun getAllByOwner(ownerId: String): List<Finance>

    /** Solo si no se ha vuelto a editar mientras se subía; si no, sigue PENDING. */
    @Query("UPDATE finances SET syncState = 'SYNCED' WHERE id = :id AND updatedAt = :updatedAt")
    suspend fun markSynced(id: String, updatedAt: Long)

    @Query("UPDATE finances SET ownerId = :ownerId, syncState = 'PENDING', updatedAt = :now WHERE ownerId = ''")
    suspend fun adoptLocal(ownerId: String, now: Long)

    @Query("SELECT COUNT(*) FROM finances WHERE ownerId = :ownerId AND syncState = 'PENDING'")
    fun observePendingCount(ownerId: String): Flow<Int>

    /** Borra todas las finanzas del usuario; los movimientos caen por la cascada. */
    @Query("DELETE FROM finances WHERE ownerId = :ownerId")
    suspend fun deleteByOwner(ownerId: String)
}