package com.develop.pocketsplit.model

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
    val createdAt: Long = System.currentTimeMillis()
)
