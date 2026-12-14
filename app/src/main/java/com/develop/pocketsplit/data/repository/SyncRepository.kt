package com.develop.pocketsplit.data.repository

import androidx.room.withTransaction
import com.develop.pocketsplit.data.local.PocketSplitDatabase
import com.develop.pocketsplit.data.remote.FinanceRemoteDataSource
import com.develop.pocketsplit.data.remote.RemoteSnapshot
import com.develop.pocketsplit.model.Finance
import com.develop.pocketsplit.model.FinanceTransaction
import com.develop.pocketsplit.model.SyncState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.retryWhen

/**
 * Motor de sincronización entre Room (fuente de verdad) y Firestore.
 *
 * - SUBIDA ([pushPending]): sube lo que está PENDING. Reintentable e idempotente.
 * - BAJADA ([pullChanges]): escucha Firestore y fusiona en Room.
 * - Conflictos: una fila local PENDING nunca se pisa; gana la última modificación.
 */
class SyncRepository(
    private val database: PocketSplitDatabase,
    private val remote: FinanceRemoteDataSource = FinanceRemoteDataSource()
) {

    private val financeDao = database.financeDao()
    private val transactionDao = database.financeTransactionDao()

    /** Lo creado sin cuenta pasa a ser del usuario que inicia sesión y se marca para subir. */
    suspend fun adoptLocalData(ownerId: String) {
        database.withTransaction {
            financeDao.adoptLocal(ownerId, System.currentTimeMillis())
            transactionDao.adoptLocal(ownerId)
        }
    }

    // --------------------------------------------------------------- SUBIDA

    /**
     * Lanza excepción si falla (el Worker reintenta). Vuelve a consultar por si el usuario
     * ha escrito algo mientras se subía.
     */
    suspend fun pushPending(ownerId: String) {
        repeat(MAX_PASSES) {
            val finances = financeDao.getPending(ownerId).filterNot { it.isGroup }
            val transactions = transactionDao.getPending(ownerId)
            if (finances.isEmpty() && transactions.isEmpty()) return

            // Primero las finanzas y después sus movimientos.
            finances.forEach { pushFinance(ownerId, it) }
            transactions.forEach { transaction ->
                remote.upsertTransaction(ownerId, transaction)
                transactionDao.markSynced(transaction.id)
            }
        }
    }

    private suspend fun pushFinance(ownerId: String, finance: Finance) {
        if (finance.deleted) {
            remote.deleteFinance(ownerId, finance.id, transactionDao.getIdsByFinanceId(finance.id))
            financeDao.deleteById(finance.id) // borrado real; la cascada limpia sus movimientos
        } else {
            remote.upsertFinance(ownerId, finance)
            financeDao.markSynced(finance.id, finance.updatedAt)
        }
    }

    // --------------------------------------------------------------- BAJADA

    /**
     * Suspende mientras haya sesión y se esté colectando. Reintenta con espera creciente
     * si el listener falla (red, permisos transitorios...).
     */
    suspend fun pullChanges(ownerId: String) {
        combine(
            remote.observeFinances(ownerId),
            remote.observeTransactions(ownerId)
        ) { finances, transactions -> finances to transactions }
            .retryWhen { _, attempt ->
                delay((2_000L shl attempt.coerceAtMost(5L).toInt()).coerceAtMost(60_000L))
                true
            }
            .collect { (finances, transactions) -> applyRemote(ownerId, finances, transactions) }
    }

    /**
     * Fusiona el estado remoto completo en Room (idempotente, en una sola transacción):
     * 1. Finanza remota: se inserta si no existe, o se actualiza si la fila local está
     *    SYNCED y la remota es más reciente. Una fila PENDING local no se toca.
     * 2. Si el snapshot viene del servidor, las filas SYNCED que ya no existen en remoto
     *    se borran (otro dispositivo las eliminó). Una snapshot de caché no sirve para esto.
     * 3. Movimientos: se insertan los nuevos cuya finanza existe localmente.
     */
    suspend fun applyRemote(
        ownerId: String,
        finances: RemoteSnapshot<Finance>,
        transactions: RemoteSnapshot<FinanceTransaction>
    ) {
        database.withTransaction {
            val local = financeDao.getAllByOwner(ownerId)
                .filterNot { it.isGroup }
                .associateBy { it.id }

            finances.items.filterNot { it.isGroup }.forEach { incoming ->
                val current = local[incoming.id]
                val shouldApply = current == null ||
                        (current.syncState == SyncState.SYNCED && incoming.updatedAt > current.updatedAt)
                if (shouldApply) financeDao.upsert(incoming)
            }

            if (finances.isAuthoritative) {
                val remoteIds = finances.items.filterNot { it.isGroup }.mapTo(HashSet()) { it.id }
                local.values
                    .filter { it.syncState == SyncState.SYNCED && it.id !in remoteIds }
                    .map { it.id }
                    .chunked(500)
                    .forEach { financeDao.deleteByIds(it) }
            }

            val financeIds = financeDao.getAllByOwner(ownerId).mapTo(HashSet()) { it.id }
            transactionDao.insertAllIgnoring(
                transactions.items.filter { it.financeId in financeIds }
            )
        }
    }

    /** Cambios locales pendientes de subir (finanzas + movimientos). */
    fun observePendingCount(ownerId: String): Flow<Int> =
        combine(
            financeDao.observePendingCount(ownerId),
            transactionDao.observePendingCount(ownerId)
        ) { finances, transactions -> finances + transactions }

    private companion object {
        const val MAX_PASSES = 3
    }
}