package com.develop.pocketsplit.data.repository

import com.develop.pocketsplit.data.local.PocketSplitDatabase
import com.develop.pocketsplit.data.sync.FirebaseOwnerProvider
import com.develop.pocketsplit.data.sync.OwnerProvider
import com.develop.pocketsplit.data.sync.SyncTrigger
import com.develop.pocketsplit.model.CategoryType
import com.develop.pocketsplit.model.FinanceTransaction
import com.develop.pocketsplit.model.SyncState
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.util.Random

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
        description: String,
        category: String = "General",
        date: String = LocalDate.now().toString()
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
                category = category.ifBlank { "General" },
                date = date.ifBlank { LocalDate.now().toString() },
                ownerId = owner.current()
            )
        )
        syncTrigger.requestSync()
    }

    suspend fun update(
        transactionId: String,
        amountCents: Long,
        type: CategoryType,
        description: String,
        category: String,
        date: String
    ) {
        require(amountCents > 0) { "El importe debe ser positivo" }
        val trimmedDescription = description.trim()
        require(trimmedDescription.isNotEmpty()) { "La descripción no puede estar vacía" }

        val existing = transactionDao.getById(transactionId) ?: return
        transactionDao.update(
            existing.copy(
                amountCents = amountCents,
                type = type,
                description = trimmedDescription,
                category = category.ifBlank { "General" },
                date = date.ifBlank { existing.date },
                syncState = SyncState.PENDING
            )
        )
        syncTrigger.requestSync()
    }

    suspend fun delete(transactionId: String) {
        transactionDao.deleteById(transactionId)
        syncTrigger.requestSync()
    }

    suspend fun generateSimulationData(financeId: String) {
        val categoriesIncome = listOf("Salario / Ingresos", "Inversiones", "Regalos", "Extras")
        val categoriesExpense = listOf("Alimentación", "Transporte", "Entretenimiento", "Vivienda", "Servicios", "Salud", "Educación", "Otros")
        
        val now = LocalDate.now()
        val random = Random(42)

        for (i in 0 until 12) {
            val targetDate = now.minusMonths(i.toLong())
            val dateStr = targetDate.toString()

            val numIncomes = 1 + random.nextInt(3)
            for (j in 0 until numIncomes) {
                val cat = categoriesIncome[random.nextInt(categoriesIncome.size)]
                val amountCents = (10000 + random.nextInt(40000)).toLong()
                transactionDao.insert(
                    FinanceTransaction(
                        financeId = financeId,
                        amountCents = amountCents,
                        type = CategoryType.INCOME,
                        description = "Ingreso $cat (${targetDate.month.name})",
                        category = cat,
                        date = dateStr,
                        ownerId = owner.current()
                    )
                )
            }

            val numExpenses = 4 + random.nextInt(6)
            for (j in 0 until numExpenses) {
                val cat = categoriesExpense[random.nextInt(categoriesExpense.size)]
                val amountCents = (1500 + random.nextInt(15000)).toLong()
                transactionDao.insert(
                    FinanceTransaction(
                        financeId = financeId,
                        amountCents = amountCents,
                        type = CategoryType.EXPENSE,
                        description = "Gasto $cat (${targetDate.month.name})",
                        category = cat,
                        date = dateStr,
                        ownerId = owner.current()
                    )
                )
            }
        }
        syncTrigger.requestSync()
    }
}
