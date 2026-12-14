package com.develop.pocketsplit.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate
import java.util.UUID

@Entity(
    tableName = "finance_transactions",
    foreignKeys = [
        ForeignKey(
            entity = Finance::class,
            parentColumns = ["id"],
            childColumns = ["financeId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["financeId"])]
)
data class FinanceTransaction(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val financeId: String,
    val amountCents: Long,
    val type: CategoryType,
    val description: String,
    val category: String = "General",
    val date: String = LocalDate.now().toString(),
    val createdAt: Long = System.currentTimeMillis(),
    val ownerId: String = "",
    val syncState: SyncState = SyncState.PENDING
)
