package com.develop.pocketsplit.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.develop.pocketsplit.domain.SplitMethod
import java.time.LocalDate
import java.util.UUID

@Entity(
    tableName = "shared_expenses",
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
            childColumns = ["payerId"]
        )
    ],
    indices = [Index(value = ["financeId"]), Index(value = ["payerId"])]
)
data class SharedExpense(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val financeId: String,
    val payerId: String,
    val amountCents: Long,
    val description: String,
    val date: String = LocalDate.now().toString(),
    val splitMethod: SplitMethod,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "'PENDING'") val syncState: SyncState = SyncState.PENDING,
    /** Borrado lógico: se conserva hasta confirmar el borrado en Firestore. */
    @ColumnInfo(defaultValue = "0") val deleted: Boolean = false
)