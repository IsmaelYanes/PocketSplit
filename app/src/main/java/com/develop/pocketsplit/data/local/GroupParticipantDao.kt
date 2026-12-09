package com.develop.pocketsplit.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.develop.pocketsplit.model.GroupParticipant
import kotlinx.coroutines.flow.Flow

@Dao
interface GroupParticipantDao {

    @Query(
        "SELECT * FROM group_participants WHERE financeId = :financeId " +
            "ORDER BY createdAt, name COLLATE NOCASE"
    )
    fun observeByFinanceId(financeId: String): Flow<List<GroupParticipant>>

    @Query(
        "SELECT * FROM group_participants WHERE financeId = :financeId " +
            "ORDER BY createdAt, name COLLATE NOCASE"
    )
    suspend fun getByFinanceId(financeId: String): List<GroupParticipant>

    @Query("SELECT * FROM group_participants WHERE id = :id AND financeId = :financeId")
    suspend fun getById(financeId: String, id: String): GroupParticipant?

    @Query(
        "SELECT * FROM group_participants WHERE financeId = :financeId AND id IN (:participantIds)"
    )
    suspend fun getByIds(
        financeId: String,
        participantIds: List<String>
    ): List<GroupParticipant>

    @Query(
        "SELECT * FROM group_participants WHERE financeId = :financeId AND nameKey = :nameKey"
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
}
