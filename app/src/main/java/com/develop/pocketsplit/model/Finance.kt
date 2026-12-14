package com.develop.pocketsplit.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "finances")
data class Finance(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val isGroup: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "0") val openingBalanceCents: Long = 0,
    /** uid de Firebase del propietario; "" = creada sin cuenta. */
    val ownerId: String = "",
    /** Última modificación (ms). Ante un conflicto gana la más reciente. */
    val updatedAt: Long = System.currentTimeMillis(),
    val syncState: SyncState = SyncState.PENDING,
    /** Borrado lógico: se conserva hasta confirmar el borrado en Firestore. */
    val deleted: Boolean = false,
    /** uid del propietario real de un grupo compartido en la nube ("" = el propio usuario). */
    @ColumnInfo(defaultValue = "''") val groupOwnerId: String = "",
    /** Nº de miembros del grupo; > 1 indica que está compartido. */
    @ColumnInfo(defaultValue = "1") val memberCount: Int = 1
)