package com.develop.pocketsplit.data.repository

import com.develop.pocketsplit.data.local.PocketSplitDatabase
import com.develop.pocketsplit.data.sync.FirebaseOwnerProvider
import com.develop.pocketsplit.data.sync.OwnerProvider
import com.develop.pocketsplit.data.sync.SyncTrigger
import com.develop.pocketsplit.model.Finance
import com.develop.pocketsplit.model.SyncState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest

class FinanceRepository(
    database: PocketSplitDatabase,
    private val owner: OwnerProvider = FirebaseOwnerProvider(),
    private val syncTrigger: SyncTrigger = SyncTrigger.None
) {

    private val financeDao = database.financeDao()
    private val transactionDao = database.financeTransactionDao()

    // Se reconsulta si cambia el usuario (login / logout): cada uno ve solo sus datos.
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeFinances(): Flow<List<Finance>> =
        owner.observe().flatMapLatest { financeDao.observeAll(it) }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeFinance(id: String): Flow<Finance?> =
        owner.observe().flatMapLatest { financeDao.observeById(id, it) }

    fun observeBalanceCents(id: String): Flow<Long> =
        combine(
            observeFinance(id),
            transactionDao.observeNetAmountCents(id)
        ) { finance, netAmountCents ->
            finance?.let { Math.addExact(it.openingBalanceCents, netAmountCents) } ?: 0L
        }

    suspend fun createPersonalFinance(name: String, openingBalanceCents: Long = 0) {
        val trimmedName = name.trim()
        require(trimmedName.isNotEmpty()) { "El nombre de la cuenta no puede estar vacío" }
        require(openingBalanceCents >= 0) { "El saldo inicial no puede ser negativo" }

        financeDao.insert(
            Finance(
                name = trimmedName,
                isGroup = false,
                openingBalanceCents = openingBalanceCents,
                ownerId = owner.current()
            )
        )
        syncTrigger.requestSync()
    }

    suspend fun addFinance(name: String, isGroup: Boolean) {
        financeDao.insert(
            Finance(name = name.trim(), isGroup = isGroup, ownerId = owner.current())
        )
        syncTrigger.requestSync()
    }

    suspend fun renameFinance(finance: Finance, newName: String) {
        financeDao.update(
            finance.copy(
                name = newName.trim(),
                updatedAt = System.currentTimeMillis(),
                syncState = SyncState.PENDING
            )
        )
        syncTrigger.requestSync()
    }

    suspend fun deleteFinance(id: String) {
        if (owner.current().isEmpty()) {
            // Sin cuenta no hay nada en la nube: borrado directo.
            financeDao.deleteById(id)
        } else {
            // Con cuenta se conserva como "borrada" hasta confirmar el borrado remoto.
            financeDao.markDeleted(id, System.currentTimeMillis())
            syncTrigger.requestSync()
        }
    }
}