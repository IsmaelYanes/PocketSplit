package com.develop.pocketsplit.data.repository

import com.develop.pocketsplit.data.local.PocketSplitDatabase
import com.develop.pocketsplit.data.sync.FirebaseOwnerProvider
import com.develop.pocketsplit.data.sync.OwnerProvider
import com.develop.pocketsplit.data.sync.SyncTrigger
import com.develop.pocketsplit.model.CategoryType
import com.develop.pocketsplit.model.FinanceTransaction
import kotlinx.coroutines.flow.Flow

class FinanceTransactionRepository(
    database: PocketSplitDatabase,
    private val owner: OwnerProvider = FirebaseOwnerProvider(),
    private val syncTrigger: SyncTrigger = SyncTrigger.None
) {

    private val financeDao = database.financeDao()
    private val transactionDao = database.financeTransactionDao()

    fun observeTransactions(financeId: String): Flow<List<FinanceTransaction>> =
        transactionDao.observeByFinanceId(financeId)

    suspend fun add(
        financeId: String,
        amountCents: Long,
        type: CategoryType,
        description: String
    ) {
        require(financeId.isNotBlank()) { "La cuenta debe existir" }
        require(amountCents > 0) { "El importe debe ser positivo" }
        val trimmedDescription = description.trim()
        require(trimmedDescription.isNotEmpty()) { "La descripción no puede estar vacía" }
        require(financeDao.getById(financeId) != null) { "La cuenta no existe" }

        transactionDao.insert(
            FinanceTransaction(
                financeId = financeId,
                amountCents = amountCents,
                type = type,
                description = trimmedDescription,
                ownerId = owner.current()
            )
        )
        syncTrigger.requestSync()
    }
}