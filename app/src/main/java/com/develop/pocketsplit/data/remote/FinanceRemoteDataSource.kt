package com.develop.pocketsplit.data.remote

import com.develop.pocketsplit.model.CategoryType
import com.develop.pocketsplit.model.Finance
import com.develop.pocketsplit.model.FinanceTransaction
import com.develop.pocketsplit.model.SyncState
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException

/**
 * Contenido de una colección remota. `isAuthoritative` es true cuando viene del
 * servidor: solo entonces la ausencia de un documento significa que se borró.
 */
class RemoteSnapshot<T>(val items: List<T>, val isAuthoritative: Boolean)

/**
 * Acceso a Firestore: users/{uid}/finances y users/{uid}/transactions.
 * No conoce Room ni la UI.
 */
class FinanceRemoteDataSource(
    firestoreProvider: () -> FirebaseFirestore = { FirebaseFirestore.getInstance() }
) {
    // Perezoso: no inicializa Firebase hasta que se necesita de verdad (útil en tests).
    private val firestore by lazy(firestoreProvider)

    private fun finances(uid: String) =
        firestore.collection("users").document(uid).collection("finances")

    private fun transactions(uid: String) =
        firestore.collection("users").document(uid).collection("transactions")

    // ------------------------------------------------------------ escritura

    suspend fun upsertFinance(uid: String, finance: Finance) = withDeadline {
        finances(uid).document(finance.id).set(finance.toRemote()).await()
    }

    suspend fun upsertTransaction(uid: String, transaction: FinanceTransaction) = withDeadline {
        transactions(uid).document(transaction.id).set(transaction.toRemote()).await()
    }

    /** Firestore no tiene borrado en cascada: se borran los movimientos y luego la finanza. */
    suspend fun deleteFinance(uid: String, financeId: String, transactionIds: List<String>) =
        withDeadline {
            transactionIds.chunked(BATCH_LIMIT).forEach { chunk ->
                firestore.batch().apply {
                    chunk.forEach { delete(transactions(uid).document(it)) }
                }.commit().await()
            }
            finances(uid).document(financeId).delete().await()
        }

    /**
     * Borra todos los datos del usuario en la nube (movimientos y finanzas).
     * Lee con Source.SERVER: sin conexión falla en lugar de usar la caché, para no dar
     * por borrado algo que sigue en el servidor.
     */
    suspend fun deleteAllUserData(uid: String) = withDeadline(DELETE_ACCOUNT_TIMEOUT_MS) {
        val references = transactions(uid).get(Source.SERVER).await().documents.map { it.reference } +
                finances(uid).get(Source.SERVER).await().documents.map { it.reference }

        references.chunked(BATCH_LIMIT).forEach { chunk ->
            firestore.batch().apply { chunk.forEach { delete(it) } }.commit().await()
        }
    }

    // ------------------------------------------------------------- lectura

    fun observeFinances(uid: String): Flow<RemoteSnapshot<Finance>> =
        observe(finances(uid)) { it.toFinance(uid) }

    fun observeTransactions(uid: String): Flow<RemoteSnapshot<FinanceTransaction>> =
        observe(transactions(uid)) { it.toTransaction(uid) }

    private fun <T> observe(
        query: Query,
        map: (DocumentSnapshot) -> T?
    ): Flow<RemoteSnapshot<T>> = callbackFlow {
        val registration = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error) // el llamador decide si reintentar
                return@addSnapshotListener
            }
            if (snapshot != null) {
                trySend(
                    RemoteSnapshot(
                        items = snapshot.documents.mapNotNull(map),
                        isAuthoritative = !snapshot.metadata.isFromCache
                    )
                )
            }
        }
        awaitClose { registration.remove() }
    }

    /**
     * Sin conexión, la Task de Firestore no se completa hasta que el servidor responde.
     * Se limita la espera y se falla con IOException: la escritura sigue encolada en el SDK
     * y es idempotente (mismo id), así que reintentar no duplica nada.
     */
    private suspend fun withDeadline(
        timeoutMs: Long = WRITE_TIMEOUT_MS,
        block: suspend () -> Unit
    ) {
        withTimeoutOrNull(timeoutMs) { block() }
            ?: throw IOException("Firestore no respondió en $timeoutMs ms")
    }

    // ------------------------------------------------------------- mapeo

    private fun Finance.toRemote() = mapOf(
        "id" to id,
        "name" to name,
        "isGroup" to isGroup,
        "createdAt" to createdAt,
        "openingBalanceCents" to openingBalanceCents,
        "updatedAt" to updatedAt
    )

    private fun FinanceTransaction.toRemote() = mapOf(
        "id" to id,
        "financeId" to financeId,
        "amountCents" to amountCents,
        "type" to type.name,
        "description" to description,
        "category" to category,
        "date" to date,
        "createdAt" to createdAt
    )

    private fun DocumentSnapshot.toFinance(ownerId: String): Finance? {
        val name = getString("name") ?: return null
        return Finance(
            id = id,
            name = name,
            isGroup = getBoolean("isGroup") ?: false,
            createdAt = getLong("createdAt") ?: 0L,
            openingBalanceCents = getLong("openingBalanceCents") ?: 0L,
            ownerId = ownerId,
            updatedAt = getLong("updatedAt") ?: 0L,
            syncState = SyncState.SYNCED
        )
    }

    private fun DocumentSnapshot.toTransaction(ownerId: String): FinanceTransaction? {
        val financeId = getString("financeId") ?: return null
        val amountCents = getLong("amountCents") ?: return null
        val type = getString("type")
            ?.let { runCatching { CategoryType.valueOf(it) }.getOrNull() }
            ?: return null
        return FinanceTransaction(
            id = id,
            financeId = financeId,
            amountCents = amountCents,
            type = type,
            description = getString("description").orEmpty(),
            category = getString("category") ?: "General",
            date = getString("date").orEmpty(),
            createdAt = getLong("createdAt") ?: 0L,
            ownerId = ownerId,
            syncState = SyncState.SYNCED
        )
    }

    private companion object {
        const val WRITE_TIMEOUT_MS = 20_000L
        const val DELETE_ACCOUNT_TIMEOUT_MS = 60_000L
        const val BATCH_LIMIT = 400 // Firestore admite 500 operaciones por lote
    }
}