package com.develop.pocketsplit.data.repository

import com.develop.pocketsplit.data.local.PocketSplitDatabase
import com.develop.pocketsplit.model.Finance
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class FinanceRepository(database: PocketSplitDatabase) {

    private val financeDao = database.financeDao()
    private val transactionDao = database.financeTransactionDao()

    fun observeFinances(): Flow<List<Finance>> = financeDao.observeAll()

    fun observeFinance(id: String): Flow<Finance?> = financeDao.observeById(id)

    fun observeBalanceCents(id: String): Flow<Long> =
        combine(
            financeDao.observeById(id),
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
                openingBalanceCents = openingBalanceCents
            )
        )
    }

    suspend fun addFinance(name: String, isGroup: Boolean) =
        financeDao.insert(Finance(name = name.trim(), isGroup = isGroup))

    suspend fun renameFinance(finance: Finance, newName: String) =
        financeDao.update(finance.copy(name = newName.trim()))

    suspend fun deleteFinance(id: String) = financeDao.deleteById(id)
}