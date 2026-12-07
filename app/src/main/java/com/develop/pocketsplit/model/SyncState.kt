package com.develop.pocketsplit.model

enum class SyncState {
    /** Cambio local aún no confirmado por Firestore. */
    PENDING,
    /** El servidor ya tiene esta versión. */
    SYNCED
}