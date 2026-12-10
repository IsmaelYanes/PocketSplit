package com.develop.pocketsplit.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.develop.pocketsplit.model.GroupParticipant
import kotlinx.coroutines.flow.Flow

@Dao
interface GroupParticipantDao {

    @Query(
        "SELECT * FROM group_participants WHERE financeId = :financeId AND deleted = 0 " +
                "ORDER BY createdAt, name COLLATE NOCASE"
    )
    fun observeByFinanceId(financeId: String): Flow<List<GroupParticipant>>

    @Query(
        "SELECT * FROM group_participants WHERE financeId = :financeId AND deleted = 0 " +
                "ORDER BY createdAt, name COLLATE NOCASE"
    )
    suspend fun getByFinanceId(financeId: String): List<GroupParticipant>

    @Query(
        "SELECT * FROM group_participants " +
                "WHERE id = :id AND financeId = :financeId AND deleted = 0"
    )
    suspend fun getById(financeId: String, id: String): GroupParticipant?

    @Query(
        "SELECT * FROM group_participants " +
                "WHERE financeId = :financeId AND id IN (:participantIds) AND deleted = 0"
    )
    suspend fun getByIds(
        financeId: String,
        participantIds: List<String>
    ): List<GroupParticipant>

    @Query(
        "SELECT * FROM group_participants " +
                "WHERE financeId = :financeId AND nameKey = :nameKey AND deleted = 0"
    )
    suspend fun getByNameKey(financeId: String, nameKey: String): GroupParticipant?

    @Query(
        "SELECT EXISTS(SELECT 1 FROM shared_expenses WHERE payerId = :participantId) " +
                "OR EXISTS(SELECT 1 FROM expense_shares WHERE participantId = :participantId) " +
                "OR EXISTS(SELECT 1 FROM settlements WHERE fromParticipantId = :participantId " +
                "OR toParticipantId = :participantId)"
    )
    suspend fun hasHistory(participantId: String): Boolean

    @Insert
    suspend fun insert(participant: GroupParticipant)

    @Query(
        "DELETE FROM group_participants WHERE financeId = :financeId AND id = :participantId"
    )
    suspend fun delete(financeId: String, participantId: String)

    @Update
    suspend fun update(participant: GroupParticipant)

    // ------------------------------------------------------- sincronización

    /** Incluye los borrados lógicos: hacen falta para fusionar con Firestore. */
    @Query("SELECT * FROM group_participants WHERE financeId = :financeId")
    suspend fun getAllIncludingDeleted(financeId: String): List<GroupParticipant>

    @Query(
        "SELECT p.* FROM group_participants p " +
                "INNER JOIN finances f ON f.id = p.financeId " +
                "WHERE f.ownerId = :ownerId AND p.syncState = 'PENDING'"
    )
    suspend fun getPending(ownerId: String): List<GroupParticipant>

    @Query(
        "SELECT COUNT(*) FROM group_participants p " +
                "INNER JOIN finances f ON f.id = p.financeId " +
                "WHERE f.ownerId = :ownerId AND p.syncState = 'PENDING'"
    )
    fun observePendingCount(ownerId: String): Flow<Int>

    @Upsert
    suspend fun upsert(participant: GroupParticipant)

    /** Solo si no se ha vuelto a editar mientras se subía; si no, sigue PENDING. */
    @Query(
        "UPDATE group_participants SET syncState = 'SYNCED' " +
                "WHERE id = :id AND updatedAt = :updatedAt"
    )
    suspend fun markSynced(id: String, updatedAt: Long)

    @Query("DELETE FROM group_participants WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)
}