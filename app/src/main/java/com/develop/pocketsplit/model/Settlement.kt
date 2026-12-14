package com.develop.pocketsplit.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "settlements",
    foreignKeys = [
        ForeignKey(
            entity = Finance::class,
            parentColumns = ["id"],
            childColumns = ["financeId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = GroupParticipant::class,
            parentColumns = ["id"],
            childColumns = ["fromParticipantId"]
        ),
        ForeignKey(
            entity = GroupParticipant::class,
            parentColumns = ["id"],
            childColumns = ["toParticipantId"]
        )
    ],
    indices = [
        Index(value = ["financeId"]),
        Index(value = ["fromParticipantId"]),
        Index(value = ["toParticipantId"])
    ]
)
data class Settlement(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val financeId: String,
    val fromParticipantId: String,
    val toParticipantId: String,
    val amountCents: Long,
    val createdAt: Long = System.currentTimeMillis(),
    val voidedAt: Long? = null,
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "'PENDING'") val syncState: SyncState = SyncState.PENDING
)