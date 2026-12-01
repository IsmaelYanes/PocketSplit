package com.develop.pocketsplit.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "expense_shares",
    primaryKeys = ["expenseId", "participantId"],
    foreignKeys = [
        ForeignKey(
            entity = SharedExpense::class,
            parentColumns = ["id"],
            childColumns = ["expenseId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = GroupParticipant::class,
            parentColumns = ["id"],
            childColumns = ["participantId"]
        )
    ],
    indices = [Index(value = ["participantId"])]
)
data class ExpenseShare(
    val expenseId: String,
    val participantId: String,
    val amountCents: Long,
    val inputValue: Long?,
    val isBeneficiary: Boolean? = null
)
