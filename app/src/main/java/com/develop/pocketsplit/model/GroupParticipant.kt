package com.develop.pocketsplit.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "group_participants",
    foreignKeys = [
        ForeignKey(
            entity = Finance::class,
            parentColumns = ["id"],
            childColumns = ["financeId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["financeId"]),
        Index(value = ["financeId", "nameKey"], unique = true)
    ]
)
data class GroupParticipant(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val financeId: String,
    val name: String,
    val nameKey: String,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    /** uid de la cuenta que corresponde a este participante (null = persona sin cuenta). */
    val linkedUid: String? = null,
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "'PENDING'") val syncState: SyncState = SyncState.PENDING,
    /** Borrado lógico: se conserva hasta confirmar el borrado en Firestore. */
    @ColumnInfo(defaultValue = "0") val deleted: Boolean = false
)